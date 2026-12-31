package com.kakao.taxi.ui.home

import android.app.KeyguardManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

/** True while the lock screen is up; private content stays hidden until it is false. */
@Composable
fun rememberDeviceLocked(): Boolean {
    val keyguard = LocalContext.current.getSystemService(KeyguardManager::class.java)
    val locked by produceState(keyguard.isKeyguardLocked) {
        while (true) {
            value = keyguard.isKeyguardLocked
            delay(500L)
        }
    }
    return locked
}
