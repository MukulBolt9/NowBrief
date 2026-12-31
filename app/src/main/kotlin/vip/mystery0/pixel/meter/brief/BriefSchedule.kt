package com.kakao.taxi.brief

import java.time.LocalTime
import java.time.ZonedDateTime

/** One daily briefing time. [minuteOfDay] is minutes after local midnight. */
enum class BriefSlot(val label: String, val defaultMinuteOfDay: Int) {
    MORNING("Morning", 7 * 60 + 30),
    AFTERNOON("Afternoon", 12 * 60),
    EVENING("Evening", 18 * 60),
}

fun formatMinuteOfDay(minuteOfDay: Int): String =
    "%02d:%02d".format(java.util.Locale.US, minuteOfDay / 60, minuteOfDay % 60)

/**
 * Next time strictly after [now] at which the wall clock reads [minuteOfDay].
 * Uses calendar days, so the result stays correct across daylight-saving changes.
 */
fun nextTrigger(now: ZonedDateTime, minuteOfDay: Int): ZonedDateTime {
    val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
    val today = ZonedDateTime.of(now.toLocalDate(), time, now.zone)
    return if (today.isAfter(now)) today
    else ZonedDateTime.of(now.toLocalDate().plusDays(1), time, now.zone)
}
