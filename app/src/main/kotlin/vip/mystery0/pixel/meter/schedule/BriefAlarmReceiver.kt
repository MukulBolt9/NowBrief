package com.kakao.taxi.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kakao.taxi.service.NowBriefService
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Fires at a briefing time, and re-arms alarms after the clock, time zone or app changes. */
class BriefAlarmReceiver : BroadcastReceiver(), KoinComponent {
    private val scheduler: BriefScheduler by inject()

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_BRIEF -> {
                NowBriefService.start(context, forceRefresh = true)
                scheduler.rescheduleAll()
            }
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> scheduler.rescheduleAll()
        }
    }

    companion object {
        const val ACTION_BRIEF = "com.kakao.taxi.action.SCHEDULED_BRIEF"
    }
}
