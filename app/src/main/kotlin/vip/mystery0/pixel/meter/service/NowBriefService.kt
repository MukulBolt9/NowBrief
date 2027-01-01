package com.kakao.taxi.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import com.kakao.taxi.brief.DayPeriod
import com.kakao.taxi.brief.conciseWeather
import com.kakao.taxi.data.repository.DataStoreRepository
import com.kakao.taxi.data.repository.HealthConnectRepository
import com.kakao.taxi.data.repository.NowBriefRepository
import com.kakao.taxi.data.repository.dataStore
import java.util.Calendar

class NowBriefService : Service() {

    companion object {
        private const val TAG = "NowBriefService"
        const val NOTIFICATION_ID = 2001

        // ── Two separate channels ──────────────────────────────────────────────
        //
        // SAMSUNG_CHANNEL_ID  → IMPORTANCE_MIN
        //   Invisible in notification drawer — no sound, no badge, no peek.
        //   The Now Bar reads content from the notification's bundle extras
        //   regardless of channel importance, so the pill works perfectly.
        //   We use this on Samsung so ONLY the Now Bar chip is visible.
        //
        // LIVE_CHANNEL_ID     → IMPORTANCE_LOW
        //   Quiet persistent notification — required for the Android 16
        //   Live Update chip (POST_PROMOTED_ONGOING). IMPORTANCE_MIN would
        //   disqualify it from promotion, so we keep it at LOW here.
        //
        internal const val SAMSUNG_CHANNEL_ID = "nowbrief_samsung_nowbar"
        internal const val LIVE_CHANNEL_ID    = "nowbrief_live"

        fun createNotificationChannels(context: android.content.Context) {
            val manager = context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager

            // Samsung-only: completely silent, hidden channel
            if (manager.getNotificationChannel(SAMSUNG_CHANNEL_ID) == null) {
                NotificationChannel(
                    SAMSUNG_CHANNEL_ID,
                    "Now brief Now Bar",                     // name shown in settings
                    NotificationManager.IMPORTANCE_MIN      // hidden from drawer
                ).apply {
                    description = "Powers the Samsung Now Bar pill — invisible in notification drawer"
                    setShowBadge(false)
                    setSound(null, null)
                    enableLights(false)
                    enableVibration(false)
                }.also { manager.createNotificationChannel(it) }
            }

            // Non-Samsung: quiet but visible channel for Android 16 Live Update
            if (manager.getNotificationChannel(LIVE_CHANNEL_ID) == null) {
                NotificationChannel(
                    LIVE_CHANNEL_ID,
                    "Now brief Live",
                    NotificationManager.IMPORTANCE_LOW      // must NOT be MIN for promotion
                ).apply {
                    description = "Now brief live brief — weather, news and AI summary"
                    setShowBadge(false)
                    setSound(null, null)
                    enableLights(false)
                    enableVibration(false)
                }.also { manager.createNotificationChannel(it) }
            }
        }

        // Keep old name for callers in MainApplication
        fun createNotificationChannel(context: android.content.Context) =
            createNotificationChannels(context)

        private const val EXTRA_FORCE_REFRESH = "force_refresh"

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        /** Shows the capsule. Safe to call when it is already showing. */
        fun start(context: Context, forceRefresh: Boolean = false) {
            val intent = Intent(context, NowBriefService::class.java)
                .putExtra(EXTRA_FORCE_REFRESH, forceRefresh)
            try {
                context.startForegroundService(intent)
            } catch (e: IllegalStateException) {
                // Background start refused (no exact alarm, battery-restricted).
                // Post the capsule directly so the briefing is still visible.
                Log.w(TAG, "Foreground service start refused", e)
                createNotificationChannels(context)
                val manager = context.getSystemService(NotificationManager::class.java)
                manager.notify(
                    NOTIFICATION_ID,
                    NowBarNotification.build(
                        context, DayPeriod.now().greeting, "Tap to open your brief", "Brief"
                    )
                )
            }
        }

        /** Hides the capsule until the next start. */
        fun dismiss(context: Context) {
            context.stopService(Intent(context, NowBriefService::class.java))
            context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        }
    }

    private val briefRepository: NowBriefRepository by inject()
    private val healthRepository: HealthConnectRepository by inject()
    private val notificationManager by lazy {
        getSystemService(NOTIFICATION_SERVICE) as NotificationManager
    }

    // Main dispatcher: a notify() can then never run after onDestroy() has removed the capsule.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var refreshJob: Job? = null
    private var updateJob: Job? = null
    private var hcJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels(this)
        // delay() stands still while the phone sleeps, so the capsule could keep an old
        // period for hours. Refresh it the moment the screen or the clock changes.
        registerReceiver(wakeReceiver, android.content.IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
    }

    private val wakeReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) {
            if (updateJob?.isActive == true) startUpdatingCapsule()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val initial = currentNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, initial,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, initial,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            }
        } catch (e: Exception) {
            Log.e(TAG, "startForeground error", e)
            stopSelf()
            return START_NOT_STICKY
        }
        _running.value = true

        startUpdatingCapsule()
        val force = intent?.getBooleanExtra(EXTRA_FORCE_REFRESH, false) == true
        if (force || refreshJob == null) startPeriodicRefresh()
        if (hcJob == null) startPeriodicHealthSnapshot()
        return START_STICKY
    }

    private fun currentNotification(): Notification {
        val weather = briefRepository.briefState.value.weather
        val hasWeather = weather.isAvailable
        return NowBarNotification.build(
            context = this,
            greeting = DayPeriod.now().greeting,
            weatherLine = if (hasWeather) conciseWeather(weather.temperature, weather.condition)
                          else "Tap to open your brief",
            chipText = if (hasWeather) "${Math.round(weather.temperature)}°C" else "Brief",
        )
    }

    /** Re-posts when the weather arrives or changes, and each minute so the greeting stays right. */
    private fun startUpdatingCapsule() {
        updateJob?.cancel()
        updateJob = scope.launch {
            briefRepository.briefState.collectLatest {
                while (true) {
                    notificationManager.notify(NOTIFICATION_ID, currentNotification())
                    delay(60_000L)
                }
            }
        }
    }

    /**
     * Fires HC snapshot immediately on service start, then:
     *  • Every 15 min: refresh snapshot (steps, HR, SpO₂, etc.)
     *  • On day change (midnight): force-reset step baseline + immediate snapshot
     *    so the day's step counter starts from 0 correctly.
     *
     * Day-change detection: compare last-snapshot date stored in DataStore to today.
     * This works even if the phone was off at midnight.
     */
    private fun startPeriodicHealthSnapshot() {
        hcJob?.cancel()
        hcJob = scope.launch(Dispatchers.IO) {
            val ds = DataStoreRepository(this@NowBriefService.dataStore)

            // ── Ring-1: immediate on service start ────────────────────
            runCatching { healthRepository.snapshot() }
                .onSuccess { ds.setLastSnapshotDate(todayDateStr()) }
                .onFailure { Log.e(TAG, "hc initial: ${it.message}") }

            // ── Periodic loop ─────────────────────────────────────────
            while (true) {
                delay(15 * 60 * 1000L)  // every 15 min

                // Day-change check: if DataStore date ≠ today → midnight crossed
                if (ds.isNewDay()) {
                    Log.d(TAG, "Day change detected — resetting step baseline, forcing HC re-fetch")
                    // Reset step baseline: HC steps come from todayStart() so they auto-reset.
                    // Sensor steps need the DataStore baseline reset (getDailySteps handles this
                    // automatically on first call of the new day, but we reset explicitly here
                    // so the sensor composable gets 0 immediately rather than waiting for a read).
                    ds.resetStepBaseline(0L)   // 0 = unknown until next sensor event; getDailySteps handles reboot case
                    ds.setLastSnapshotDate(todayDateStr())
                }

                runCatching { healthRepository.snapshot() }
                    .onFailure { Log.e(TAG, "hc periodic: ${it.message}") }
            }
        }
    }

    private fun todayDateStr(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())

    private fun startPeriodicRefresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            while (true) {
                briefRepository.refreshAll()   // reports its own errors in briefState
                delay(30 * 60 * 1000L)
            }
        }
    }

    override fun onDestroy() {
        unregisterReceiver(wakeReceiver)
        scope.cancel()
        _running.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
