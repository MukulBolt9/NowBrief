package com.kakao.taxi.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.kakao.taxi.brief.BriefSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BriefSettings(
    val schedulesEnabled: Boolean,
    val slotMinutes: Map<BriefSlot, Int>,
    val autoDismiss: Boolean,
    val geminiApiKey: String,
    val spotifyClientId: String,
) {
    fun minuteOf(slot: BriefSlot): Int = slotMinutes[slot] ?: slot.defaultMinuteOfDay
}

data class SpotifyTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
)

/**
 * Settings and credentials for Now Brief.
 *
 * SharedPreferences rather than DataStore because broadcast receivers need to read these
 * synchronously. The file is private to the app and excluded from backup
 * (see res/xml/backup_rules.xml); it is not additionally encrypted.
 */
class BriefPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<BriefSettings> = _settings.asStateFlow()

    private val _spotifyConnected = MutableStateFlow(prefs.contains(KEY_REFRESH_TOKEN))
    val spotifyConnected: StateFlow<Boolean> = _spotifyConnected.asStateFlow()

    private fun readSettings() = BriefSettings(
        schedulesEnabled = prefs.getBoolean(KEY_SCHEDULES, true),
        slotMinutes = BriefSlot.entries.associateWith {
            prefs.getInt(slotKey(it), it.defaultMinuteOfDay)
        },
        autoDismiss = prefs.getBoolean(KEY_AUTO_DISMISS, true),
        geminiApiKey = prefs.getString(KEY_GEMINI, "").orEmpty(),
        spotifyClientId = prefs.getString(KEY_CLIENT_ID, "").orEmpty(),
    )

    private fun update(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit(action = block)
        _settings.value = readSettings()
        _spotifyConnected.value = prefs.contains(KEY_REFRESH_TOKEN)
    }

    fun setSchedulesEnabled(value: Boolean) = update { putBoolean(KEY_SCHEDULES, value) }
    fun setSlotMinute(slot: BriefSlot, minute: Int) = update { putInt(slotKey(slot), minute) }
    fun setAutoDismiss(value: Boolean) = update { putBoolean(KEY_AUTO_DISMISS, value) }
    fun setGeminiApiKey(value: String) = update { putString(KEY_GEMINI, value.trim()) }

    /** Tokens belong to the client that issued them, so changing the ID signs out. */
    fun setSpotifyClientId(value: String) {
        val id = value.trim()
        if (id == settings.value.spotifyClientId) return
        clearSpotifyTokens()
        update { putString(KEY_CLIENT_ID, id) }
    }

    fun savePendingAuth(verifier: String, state: String) = update {
        putString(KEY_VERIFIER, verifier)
        putString(KEY_STATE, state)
    }

    /** Returns (verifier, state) for the sign-in in progress, if any. */
    fun pendingAuth(): Pair<String, String>? {
        val verifier = prefs.getString(KEY_VERIFIER, null) ?: return null
        val state = prefs.getString(KEY_STATE, null) ?: return null
        return verifier to state
    }

    fun spotifyTokens(): SpotifyTokens? {
        val refresh = prefs.getString(KEY_REFRESH_TOKEN, null) ?: return null
        return SpotifyTokens(
            accessToken = prefs.getString(KEY_ACCESS_TOKEN, "").orEmpty(),
            refreshToken = refresh,
            expiresAtMillis = prefs.getLong(KEY_EXPIRES_AT, 0L),
        )
    }

    fun saveSpotifyTokens(tokens: SpotifyTokens) = update {
        putString(KEY_ACCESS_TOKEN, tokens.accessToken)
        putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
        putLong(KEY_EXPIRES_AT, tokens.expiresAtMillis)
        remove(KEY_VERIFIER)
        remove(KEY_STATE)
    }

    fun clearSpotifyTokens() = update {
        remove(KEY_ACCESS_TOKEN)
        remove(KEY_REFRESH_TOKEN)
        remove(KEY_EXPIRES_AT)
        remove(KEY_VERIFIER)
        remove(KEY_STATE)
    }

    private fun slotKey(slot: BriefSlot) = "slot_${slot.name}"

    companion object {
        const val FILE = "brief_prefs"
        private const val KEY_SCHEDULES = "schedules_enabled"
        private const val KEY_AUTO_DISMISS = "auto_dismiss"
        private const val KEY_GEMINI = "gemini_api_key"
        private const val KEY_CLIENT_ID = "spotify_client_id"
        private const val KEY_VERIFIER = "spotify_verifier"
        private const val KEY_STATE = "spotify_state"
        private const val KEY_ACCESS_TOKEN = "spotify_access_token"
        private const val KEY_REFRESH_TOKEN = "spotify_refresh_token"
        private const val KEY_EXPIRES_AT = "spotify_expires_at"
    }
}
