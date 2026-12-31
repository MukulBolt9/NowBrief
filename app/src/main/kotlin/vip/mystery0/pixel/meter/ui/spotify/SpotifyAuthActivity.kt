package com.kakao.taxi.ui.spotify

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.kakao.taxi.MainActivity
import com.kakao.taxi.data.spotify.SpotifyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** Receives the nowbrief-app://spotify-callback redirect, finishes sign-in, returns to the app. */
class SpotifyAuthActivity : ComponentActivity() {
    private val spotify: SpotifyRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        val callback = intent.data
        if (callback == null) {
            finish()
            return
        }
        lifecycleScope.launch {
            val message = try {
                spotify.completeAuthorization(callback)
                "Spotify connected"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SpotifyAuth", "authorization failed", e)
                e.message ?: "Spotify sign-in failed"
            }
            Toast.makeText(this@SpotifyAuthActivity, message, Toast.LENGTH_LONG).show()
            // CLEAR_TOP closes the browser tab left underneath.
            startActivity(
                Intent(this@SpotifyAuthActivity, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
        }
    }
}
