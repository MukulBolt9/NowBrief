package com.kakao.taxi.data.spotify

import android.net.Uri
import android.util.Log
import com.kakao.taxi.brief.DayPeriod
import com.kakao.taxi.data.prefs.BriefPreferences
import com.kakao.taxi.data.prefs.SpotifyTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate

class SpotifyException(message: String) : IOException(message)

/** Spotify sign-in (PKCE, no client secret, no backend) and the few Web API reads the app needs. */
class SpotifyRepository(private val prefs: BriefPreferences) {

    /** Builds the authorization page URL and remembers the verifier for the callback. */
    fun authorizationUri(): Uri? {
        val clientId = prefs.settings.value.spotifyClientId
        if (clientId.isBlank()) return null
        val verifier = Pkce.randomString()
        val state = Pkce.randomString(16)
        prefs.savePendingAuth(verifier, state)
        return Uri.parse(AUTHORIZE_URL).buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", Pkce.challenge(verifier))
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", SCOPES)
            .build()
    }

    /** Handles the redirect back from Spotify and exchanges the code for tokens. */
    suspend fun completeAuthorization(callback: Uri) = withContext(Dispatchers.IO) {
        val (verifier, state) = prefs.pendingAuth()
            ?: throw SpotifyException("No Spotify sign-in is in progress")
        if (callback.getQueryParameter("state") != state) {
            throw SpotifyException("Sign-in response did not match the request")
        }
        callback.getQueryParameter("error")?.let { throw SpotifyException("Spotify sign-in: $it") }
        val code = callback.getQueryParameter("code")
            ?: throw SpotifyException("Spotify returned no authorization code")

        val json = postToken(
            mapOf(
                "grant_type" to "authorization_code",
                "code" to code,
                "redirect_uri" to REDIRECT_URI,
                "client_id" to prefs.settings.value.spotifyClientId,
                "code_verifier" to verifier,
            )
        )
        store(json, previousRefresh = null)
    }

    fun disconnect() = prefs.clearSpotifyTokens()

    /**
     * Picks music for [period] from the user's own listening.
     * Returns null if the account has nothing to suggest; throws if Spotify cannot be reached.
     */
    suspend fun pickFor(period: DayPeriod): SpotifyPick? = withContext(Dispatchers.IO) {
        var failure: IOException? = null
        fun fetch(block: () -> List<SpotifyPick>): List<SpotifyPick> = try {
            block()
        } catch (e: IOException) {
            failure = e
            emptyList()
        } catch (e: org.json.JSONException) {
            Log.w(TAG, "Unexpected Spotify response", e)
            emptyList()
        }

        val token = validAccessToken()
        val candidates = mapOf(
            MusicSource.RECENT to fetch { recentlyPlayed(token) },
            MusicSource.TOP to fetch { topTracks(token) },
            MusicSource.PLAYLISTS to fetch { playlists(token) },
        )
        val pick = MusicPicker.choose(period, LocalDate.now().toEpochDay(), candidates)
        if (pick == null) failure?.let { throw it }
        pick
    }

    private fun recentlyPlayed(token: String): List<SpotifyPick> {
        val items = get("$API/me/player/recently-played?limit=20", token).getJSONArray("items")
        return (0 until items.length())
            .mapNotNull { toTrack(items.getJSONObject(it).optJSONObject("track"), "You played this recently") }
            .distinctBy { it.openUrl }
    }

    private fun topTracks(token: String): List<SpotifyPick> {
        val items = get("$API/me/top/tracks?time_range=short_term&limit=20", token).getJSONArray("items")
        return (0 until items.length())
            .mapNotNull { toTrack(items.optJSONObject(it), "One of your top tracks") }
    }

    private fun playlists(token: String): List<SpotifyPick> {
        val items = get("$API/me/playlists?limit=50", token).getJSONArray("items")
        return (0 until items.length()).mapNotNull { index ->
            val playlist = items.optJSONObject(index) ?: return@mapNotNull null
            val url = playlist.optJSONObject("external_urls")?.optString("spotify").orEmpty()
            if (url.isBlank()) return@mapNotNull null
            val owner = playlist.optJSONObject("owner")?.optString("display_name").orEmpty()
            SpotifyPick(
                title = playlist.optString("name"),
                subtitle = if (owner.isBlank()) "Playlist" else "Playlist • $owner",
                imageUrl = firstImage(playlist),
                openUrl = url,
                reason = "From your library",
            )
        }
    }

    private fun toTrack(track: JSONObject?, reason: String): SpotifyPick? {
        if (track == null) return null
        val url = track.optJSONObject("external_urls")?.optString("spotify").orEmpty()
        if (url.isBlank()) return null
        val artists = track.optJSONArray("artists")
        val names = (0 until (artists?.length() ?: 0))
            .joinToString(", ") { artists!!.getJSONObject(it).optString("name") }
        return SpotifyPick(
            title = track.optString("name"),
            subtitle = names,
            imageUrl = track.optJSONObject("album")?.let(::firstImage),
            openUrl = url,
            reason = reason,
        )
    }

    private fun firstImage(holder: JSONObject): String? =
        holder.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }

    /** Returns a usable access token, refreshing it first when it is about to expire. */
    private suspend fun validAccessToken(): String = refreshLock.withLock {
        val tokens = prefs.spotifyTokens() ?: throw SpotifyException("Spotify is not connected")
        if (tokens.accessToken.isNotBlank() && System.currentTimeMillis() < tokens.expiresAtMillis - 60_000) {
            return@withLock tokens.accessToken
        }
        val json = postToken(
            mapOf(
                "grant_type" to "refresh_token",
                "refresh_token" to tokens.refreshToken,
                "client_id" to prefs.settings.value.spotifyClientId,
            )
        )
        store(json, previousRefresh = tokens.refreshToken)
        json.getString("access_token")
    }

    private val refreshLock = Mutex()

    private fun store(json: JSONObject, previousRefresh: String?) {
        // PKCE rotates refresh tokens; keep the old one only when no new one is sent.
        val refresh = json.optString("refresh_token").ifBlank { previousRefresh.orEmpty() }
        if (refresh.isBlank()) throw SpotifyException("Spotify returned no refresh token")
        prefs.saveSpotifyTokens(
            SpotifyTokens(
                accessToken = json.getString("access_token"),
                refreshToken = refresh,
                expiresAtMillis = System.currentTimeMillis() + json.optLong("expires_in", 3600) * 1000,
            )
        )
    }

    private fun postToken(form: Map<String, String>): JSONObject {
        val body = form.entries.joinToString("&") { (key, value) ->
            "$key=${URLEncoder.encode(value, "UTF-8")}"
        }
        val connection = open(TOKEN_URL)
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write(body.toByteArray()) }
            val code = connection.responseCode
            if (code !in 200..299) {
                val error = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if ("invalid_grant" in error && form["grant_type"] == "refresh_token") {
                    prefs.clearSpotifyTokens()
                    throw SpotifyException("Spotify session expired. Connect again in Settings.")
                }
                throw SpotifyException("Spotify sign-in failed (HTTP $code)")
            }
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun get(url: String, token: String): JSONObject {
        val connection = open(url)
        try {
            connection.setRequestProperty("Authorization", "Bearer $token")
            when (val code = connection.responseCode) {
                in 200..299 -> return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                403 -> throw SpotifyException(
                    "Spotify refused the request. Check that this account is added to your Spotify app " +
                        "and that the app owner has Premium."
                )
                429 -> throw SpotifyException("Spotify is rate limiting. Try again later.")
                else -> throw SpotifyException("Spotify request failed (HTTP $code)")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 10_000
    }

    companion object {
        private const val TAG = "SpotifyRepository"
        /** Must match the redirect URI registered in the Spotify dashboard and the manifest filter. */
        const val REDIRECT_URI = "nowbrief-app://spotify-callback"
        private const val AUTHORIZE_URL = "https://accounts.spotify.com/authorize"
        private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
        private const val API = "https://api.spotify.com/v1"
        private const val SCOPES = "user-read-recently-played user-top-read playlist-read-private"
    }
}
