package com.kakao.taxi.widget

import com.kakao.taxi.R
import com.kakao.taxi.brief.DayPeriod

/** Badge and sky for the current part of the day; night shares the evening look. */
fun DayPeriod.badge(): Int = when (this) {
    DayPeriod.MORNING -> R.drawable.ic_nb_morning
    DayPeriod.AFTERNOON -> R.drawable.ic_nb_afternoon
    else -> R.drawable.ic_nb_evening
}

fun DayPeriod.sky(): Int = when (this) {
    DayPeriod.MORNING -> R.drawable.brief_sky_morning
    DayPeriod.AFTERNOON -> R.drawable.brief_sky_day
    else -> R.drawable.brief_sky_evening
}
