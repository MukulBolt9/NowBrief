package com.kakao.taxi.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.kakao.taxi.brief.BriefSlot
import com.kakao.taxi.brief.nextTrigger
import com.kakao.taxi.data.prefs.BriefPreferences
import java.time.ZonedDateTime

/**
 * Arms one alarm per briefing slot. Alarms are one-shot; [BriefAlarmReceiver] re-arms after each.
 *
 * AlarmManager rather than WorkManager: an exact alarm fires at the chosen minute and also
 * permits starting a foreground service from the background on Android 12+.
 */
class BriefScheduler(
    private val context: Context,
    private val prefs: BriefPreferences,
) {
    private val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun rescheduleAll() {
        val settings = prefs.settings.value
        BriefSlot.entries.forEach { slot ->
            val operation = pendingIntent(slot)
            alarms.cancel(operation)
            if (!settings.schedulesEnabled) return@forEach
            val at = nextTrigger(ZonedDateTime.now(), settings.minuteOf(slot)).toInstant().toEpochMilli()
            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
                } else {
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
                }
            } catch (e: SecurityException) {
                Log.w("BriefScheduler", "Exact alarm refused, using inexact", e)
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
            }
        }
    }

    private fun pendingIntent(slot: BriefSlot): PendingIntent = PendingIntent.getBroadcast(
        context,
        slot.ordinal,
        Intent(context, BriefAlarmReceiver::class.java).setAction(BriefAlarmReceiver.ACTION_BRIEF),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
