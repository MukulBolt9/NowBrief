package com.kakao.taxi.brief

/** The four parts of the day that drive the greeting, the background gradient and the music pick. */
enum class DayPeriod(val greeting: String) {
    MORNING("อรุณสวัสดิ์"),
    AFTERNOON("สวัสดีตอนบ่าย"),
    EVENING("สวัสดีตอนเย็น"),
    NIGHT("ราตรีสวัสดิ์");

    companion object {
        /** @param hour hour of day, 0..23 */
        fun fromHour(hour: Int): DayPeriod = when (hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..20 -> EVENING
            else -> NIGHT
        }

        fun now(): DayPeriod = fromHour(java.time.LocalTime.now(BANGKOK).hour)
    }
}

/** Short weather line for the Now Bar, e.g. "31°C • Clear". */
fun conciseWeather(temperature: Double, condition: String): String {
    val shortCondition = if (condition == "Clear Sky") "Clear" else condition
    return "${Math.round(temperature)}°C • $shortCondition"
}
