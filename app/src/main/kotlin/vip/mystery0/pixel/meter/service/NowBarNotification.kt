package com.kakao.taxi.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.kakao.taxi.NowBriefActivity
import com.kakao.taxi.R
import com.kakao.taxi.brief.DayPeriod
import java.time.LocalDate
import kotlin.random.Random

/**
 * Builds the Now Brief capsule.
 *
 * Samsung: a silent IMPORTANCE_MIN notification carrying the undocumented
 * "android.ongoingActivityNoti.*" extras and semFlags bit that One UI reads for the Now Bar.
 * Elsewhere: an Android 16 promoted-ongoing (Live Update) notification.
 */
object NowBarNotification {

    fun build(context: Context, greeting: String, weatherLine: String, chipText: String): Notification {
        val openIntent = Intent(context, NowBriefActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NowBriefActivity.EXTRA_FROM_NOW_BAR, true)
        }
        val contentIntent = PendingIntent.getActivity(
            context, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val isSamsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true)
        val channel = if (isSamsung) NowBriefService.SAMSUNG_CHANNEL_ID else NowBriefService.LIVE_CHANNEL_ID

        val builder = NotificationCompat.Builder(context, channel)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSmallIcon(R.drawable.ic_galaxy_sparkle)
            .setContentTitle(greeting)
            .setContentText(weatherLine)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (!isSamsung) {
            return builder
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setShortCriticalText(chipText)
                .setRequestPromotedOngoing(true)
                .setStyle(NotificationCompat.BigTextStyle().bigText(weatherLine).setBigContentTitle(greeting))
                .build()
        }

        // Title, badge and colour follow the time of day, like Samsung's own Now brief.
        // Only the daytime capsule has a second line.
        val period = DayPeriod.now()
        val isMorning = period == DayPeriod.MORNING
        val isDay = period == DayPeriod.AFTERNOON
        val title = when {
            isMorning -> "Morning brief"
            isDay -> "Now brief"
            else -> "Evening brief"   // evening and night
        }
        val subtitle = if (isDay) "Get today's highlights" else null
        // Daytime picks one of two badges by date: it looks random, but does not
        // flicker when the capsule is re-posted every minute.
        val badgeRes = when {
            isMorning -> R.drawable.ic_now_brief_badge
            !isDay -> R.drawable.ic_now_brief_badge_evening
            Random(LocalDate.now().toEpochDay()).nextBoolean() -> R.drawable.ic_now_brief_badge_teal
            else -> R.drawable.ic_now_brief_badge
        }
        // A bitmap keeps the gradient colours; it is also set as the large icon.
        val badgeBitmap = ContextCompat.getDrawable(context, badgeRes)!!.toBitmap(192, 192)
        val badge = Icon.createWithBitmap(badgeBitmap)
        builder.setLargeIcon(badgeBitmap)
        val bgColor = when {
            isMorning -> 0xFF3D5A66.toInt()
            isDay -> 0xFF4A9CC0.toInt()
            else -> 0xFFA97BD1.toInt()
        }
        builder.setContentTitle(title).setContentText(subtitle)
        val extras = Bundle().apply {
            putInt("android.ongoingActivityNoti.style", 1)
            putString("android.ongoingActivityNoti.primaryInfo", title)
            subtitle?.let { putString("android.ongoingActivityNoti.secondaryInfo", it) }
            putString("android.ongoingActivityNoti.nowbarPrimaryInfo", title)
            subtitle?.let { putString("android.ongoingActivityNoti.nowbarSecondaryInfo", it) }
            putString("android.ongoingActivityNoti.chipExpandedText", title)
            putParcelable("android.ongoingActivityNoti.chipIcon", badge)
            putParcelable("android.ongoingActivityNoti.nowbarIcon", badge)
            putInt("android.ongoingActivityNoti.chipBgColor", bgColor)
        }
        val notification = builder.addExtras(extras).build()

        // semFlags bit 32768 asks One UI to show this in the Now Bar.
        try {
            val field = Notification::class.java.getDeclaredField("semFlags")
            field.isAccessible = true
            field.setInt(notification, field.getInt(notification) or 32768)
        } catch (_: ReflectiveOperationException) {
            // Not a One UI build that has the field.
        }
        return notification
    }
}
