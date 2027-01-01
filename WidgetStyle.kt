package com.kakao.taxi.widget

import com.kakao.taxi.R
import com.kakao.taxi.brief.DayPeriod

/** Badge and sky for the current part of the day; night shares the evening look. */
fun DayPeriod.badge(): Int = when (this) {
    DayPeriod.MORNING -> R.drawable.ic_now_brief_badge
    DayPeriod.AFTERNOON -> R.drawable.ic_now_brief_badge_teal
    else -> R.drawable.ic_now_brief_badge_evening
}

fun DayPeriod.sky(): Int = when (this) {
    DayPeriod.MORNING -> R.drawable.brief_sky_morning
    DayPeriod.AFTERNOON -> R.drawable.brief_sky_day
    else -> R.drawable.brief_sky_evening
}
