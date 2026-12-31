package com.kakao.taxi.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import com.kakao.taxi.NowBriefActivity
import com.kakao.taxi.R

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

        val sparkle = Icon.createWithResource(context, R.drawable.ic_galaxy_sparkle)
        val extras = Bundle().apply {
            putInt("android.ongoingActivityNoti.style", 1)
            putString("android.ongoingActivityNoti.primaryInfo", greeting)
            putString("android.ongoingActivityNoti.secondaryInfo", weatherLine)
            putString("android.ongoingActivityNoti.nowbarPrimaryInfo", greeting)
            putString("android.ongoingActivityNoti.nowbarSecondaryInfo", weatherLine)
            putString("android.ongoingActivityNoti.chipExpandedText", greeting)
            putParcelable("android.ongoingActivityNoti.chipIcon", sparkle)
            putParcelable("android.ongoingActivityNoti.nowbarIcon", sparkle)
            putInt("android.ongoingActivityNoti.chipBgColor", 0xFF4B4FA8.toInt())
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
