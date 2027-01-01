package com.kakao.taxi.service

import com.kakao.taxi.brief.tr
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import com.kakao.taxi.NowBriefActivity
import com.kakao.taxi.R
import com.kakao.taxi.brief.DayPeriod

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
        val period = DayPeriod.now()
        val isMorning = period == DayPeriod.MORNING
        val isDay = period == DayPeriod.AFTERNOON
        // Each part of the day has two looks: its own name on one line, or "Now brief" with a
        // second line. Chosen by date and period, so the capsule does not flicker when re-posted.
        val named = (java.time.LocalDate.now().toEpochDay() + period.ordinal) % 2 == 0L
        val periodTitle = when (period) {
            DayPeriod.MORNING -> tr("สรุปยามเช้า", "Morning brief")
            DayPeriod.AFTERNOON -> tr("สวัสดีตอนบ่าย", "Good Afternoon")
            DayPeriod.EVENING -> tr("สรุปยามเย็น", "Evening brief")
            DayPeriod.NIGHT -> tr("ทบทวนก่อนนอน", "Late night recap")
        }
        val title = if (named) periodTitle else "Now Brief"
        val subtitle = if (named) null else tr("รับไฮไลท์ของวันนี้", "Get today's highlight")
        // The morning and late-night "Now Brief" looks use the sparkle logo instead of the sun.
        val sparkle = !named && (isMorning || period == DayPeriod.NIGHT)
        val badgeRes = when {
            sparkle -> R.drawable.ic_nb_sparkle
            isMorning -> R.drawable.ic_nb_morning
            !isDay -> R.drawable.ic_nb_evening
            else -> R.drawable.ic_nb_afternoon
        }
        // A bitmap keeps the gradient colours; it is also set as the large icon.
        val badgeBitmap = ContextCompat.getDrawable(context, badgeRes)!!.toBitmap(192, 192)
        val badge = Icon.createWithBitmap(badgeBitmap)
        builder.setLargeIcon(badgeBitmap)
        // One UI draws the app icon by default. Offer the badge as the small icon too, and ask
        // for it to be shown (together with "android.showSmallIcon" below).
        builder.setSmallIcon(IconCompat.createWithBitmap(badgeBitmap))
        // One colour per look, taken from the middle of each pill in the reference picture.
        // The Now Bar accepts a single solid colour, not a gradient.
        val bgColor = when (period) {
            DayPeriod.MORNING -> if (named) 0xFF69C6E5.toInt() else 0xFF5A90BC.toInt()
            DayPeriod.AFTERNOON -> if (named) 0xFF9CA878.toInt() else 0xFF8BA878.toInt()
            DayPeriod.EVENING -> if (named) 0xFF9E89CE.toInt() else 0xFFA88AC8.toInt()
            DayPeriod.NIGHT -> if (named) 0xFF4661BC.toInt() else 0xFFBABFC3.toInt()
        }
        builder.setColor(bgColor)
        builder.setContentTitle(title).setContentText(subtitle)
        val extras = Bundle().apply {
            putInt("android.ongoingActivityNoti.style", 1)
            putBoolean("android.showSmallIcon", true)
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
