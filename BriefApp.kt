package com.kakao.taxi.ui.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kakao.taxi.NowBriefScreen
import com.kakao.taxi.data.prefs.BriefPreferences
import com.kakao.taxi.data.repository.NetworkRepository
import com.kakao.taxi.data.repository.NowBriefRepository
import com.kakao.taxi.ui.MainViewModel
import com.kakao.taxi.ui.theme.PixelPulseTheme
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private const val STALE_AFTER_MILLIS = 15 * 60 * 1000L

private fun Context.has(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/**
 * Root of the app: the Now Brief home screen, its settings sheet, and the detailed tabs.
 *
 * @param onLeaveForSubtask called before opening a screen the user will come back from,
 *        so that leaving for it does not count as having finished reading.
 */
@Composable
fun BriefApp(viewModel: MainViewModel, onLeaveForSubtask: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository: NowBriefRepository = koinInject()
    val networkRepository: NetworkRepository = koinInject()
    val preferences: BriefPreferences = koinInject()

    val spotifyConnected by preferences.spotifyConnected.collectAsStateWithLifecycle()
    var detailsPage by rememberSaveable { mutableStateOf<Int?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    fun refresh() {
        scope.launch { repository.refreshAll() }
    }

    fun refreshIfStale() {
        val last = repository.briefState.value.lastUpdated
        val periodChanged = com.kakao.taxi.brief.DayPeriod.fromHour(
            java.time.Instant.ofEpochMilli(last).atZone(com.kakao.taxi.brief.BANGKOK).hour
        ) != com.kakao.taxi.brief.DayPeriod.now()
        if (periodChanged || System.currentTimeMillis() - last > STALE_AFTER_MILLIS) refresh()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        repository.clearLocationCache()
        refresh()
    }

    LaunchedEffect(Unit) {
        context.applyViewWhenLocked()
        // A permission dialog would demand an unlock, so ask another time.
        if (context.isKeyguardUp()) {
            refreshIfStale()
            return@LaunchedEffect
        }
        val wanted = buildList {
            if (!context.has(Manifest.permission.ACCESS_COARSE_LOCATION)) {
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !context.has(Manifest.permission.POST_NOTIFICATIONS)
            ) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (wanted.isEmpty()) refreshIfStale() else permissionLauncher.launch(wanted.toTypedArray())
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (repository.briefState.value.lastUpdated > 0L) refreshIfStale()
    }

    val introPrefs = androidx.compose.runtime.remember {
        context.getSharedPreferences("intro", android.content.Context.MODE_PRIVATE)
    }
    var started by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(introPrefs.getBoolean("started", false))
    }
    if (!started) {
        BriefIntro {
            introPrefs.edit().putBoolean("started", true).apply()
            started = true
            com.kakao.taxi.widget.BriefWidget.refresh(context)
        }
        return
    }

    val locked = rememberDeviceLocked()
    val page = detailsPage
    if (page == null) {
        BriefHomeScreen(
            onRefresh = ::refresh,
            onOpenSettings = { showSettings = true },
            onOpenDetails = { detailsPage = it },
        )
    } else {
        BackHandler { detailsPage = null }
        val isDark by networkRepository.isDarkThemeEnabled.collectAsStateWithLifecycle()
        val isOled by networkRepository.isOledThemeEnabled.collectAsStateWithLifecycle()
        val isNeo by networkRepository.isNeoThemeEnabled.collectAsStateWithLifecycle()
        PixelPulseTheme(darkTheme = isDark, isOledTheme = isOled, isNeoTheme = isNeo) {
            NowBriefScreen(repository, networkRepository, page, showSuggestedMusic = !spotifyConnected)
        }
    }

    if (showSettings && !locked) {
        BriefSettingsSheet(
            viewModel = viewModel,
            onDismiss = { showSettings = false },
            onLeaveForSubtask = onLeaveForSubtask,
            onGeminiKeyChanged = ::refresh,
        )
    }
}
