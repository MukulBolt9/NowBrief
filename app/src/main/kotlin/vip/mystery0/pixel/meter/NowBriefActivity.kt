package com.kakao.taxi

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.kakao.taxi.data.prefs.BriefPreferences
import com.kakao.taxi.service.NowBriefService
import com.kakao.taxi.ui.MainViewModel
import com.kakao.taxi.ui.home.BriefApp
import org.koin.android.ext.android.inject

/** The screen the Now Bar capsule opens. */
class NowBriefActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()
    private val preferences: BriefPreferences by inject()

    private var openedFromNowBar = false
    private var leavingForSubtask = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        openedFromNowBar = savedInstanceState?.getBoolean(EXTRA_FROM_NOW_BAR)
            ?: isFromNowBar(intent)
        setContent {
            BriefApp(viewModel = viewModel, onLeaveForSubtask = { leavingForSubtask = true })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isFromNowBar(intent)) openedFromNowBar = true
    }

    override fun onResume() {
        super.onResume()
        leavingForSubtask = false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(EXTRA_FROM_NOW_BAR, openedFromNowBar)
        super.onSaveInstanceState(outState)
    }

    /** Once the brief has been read, hide the capsule until the next briefing. */
    override fun onStop() {
        super.onStop()
        if (openedFromNowBar && !leavingForSubtask && !isChangingConfigurations &&
            preferences.settings.value.autoDismiss
        ) {
            openedFromNowBar = false
            NowBriefService.dismiss(this)
        }
    }

    // Reopening from Recents replays the old intent; that is not a fresh capsule tap.
    private fun isFromNowBar(intent: Intent): Boolean =
        intent.getBooleanExtra(EXTRA_FROM_NOW_BAR, false) &&
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

    companion object {
        const val EXTRA_FROM_NOW_BAR = "from_now_bar"
    }
}
