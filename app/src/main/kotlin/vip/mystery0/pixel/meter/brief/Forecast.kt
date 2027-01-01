package com.kakao.taxi.brief

/** One column of the hourly strip. [time] is "yyyy-MM-ddTHH:mm" local time. */
data class HourForecast(val time: String, val temperature: Double, val code: Int)

data class DayForecast(val date: String, val code: Int, val rain: Int, val high: Double, val low: Double)

/** Filled by the last weather fetch. */
object Forecast {
    @Volatile var hours: List<HourForecast> = emptyList()
    @Volatile var days: List<DayForecast> = emptyList()
    @Volatile var sunset: String = ""
}

/** Emoji for a WMO weather code. */
fun weatherEmoji(code: Int): String = when (code) {
    0, 1 -> "☀️"
    2 -> "⛅"
    3, 45, 48 -> "☁️"
    in 71..77, 85, 86 -> "❄️"
    in 95..99 -> "⛈️"
    else -> "🌧️"
}
