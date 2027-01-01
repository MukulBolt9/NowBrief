package com.kakao.taxi.brief

import com.kakao.taxi.data.repository.NowBriefRepository

/** Hourly rain chance from the last weather fetch: "yyyy-MM-ddTHH:00" to percent. */
object RainForecast {
    @Volatile var hours: Map<String, Int> = emptyMap()
}

private const val RAIN = 50

/** Cards that appear only when relevant, most urgent first. Unknown data never raises one. */
fun situationalAlerts(temperature: Double?, day: DayContext?, now: java.time.LocalDateTime =
    java.time.LocalDateTime.now(BANGKOK)): List<String> = buildList {
    fun chance(t: java.time.LocalDateTime) =
        RainForecast.hours[t.toString().take(13) + ":00"] ?: 0

    val rainyEvent = day?.events?.firstOrNull { e ->
        val time = runCatching { java.time.LocalTime.parse(e.time) }.getOrNull() ?: return@firstOrNull false
        val at = now.toLocalDate().atTime(time)
        at.isAfter(now) && maxOf(chance(at), chance(at.minusHours(1))) >= RAIN
    }
    if (rainyEvent != null) {
        add(tr("☔ ฝนอาจตกช่วงนัด ${rainyEvent.time} (${rainyEvent.title}) พกร่มด้วย", "☔ Rain likely around ${rainyEvent.time} (${rainyEvent.title}). Take an umbrella"))
    } else {
        (0L..3L).map { now.plusHours(it) }.firstOrNull { chance(it) >= RAIN }?.let {
            add(tr("☔ ช่วง %02d:00 น. มีโอกาสฝน ${chance(it)}%% พกร่มด้วย", "☔ Around %02d:00, ${chance(it)}%% chance of rain").format(it.hour))
        }
    }
    val sleep = day?.sleep
    if (sleep != null && !sleep.isZero && sleep.toMinutes() < 360 && now.hour in 5..20) {
        add(tr("😴 เมื่อคืนนอนน้อย วันนี้พักบ้างนะ", "😴 Short sleep last night. Take it easy"))
    }
    if (temperature != null && temperature >= 36 && now.hour in 9..17) add(tr("🥵 อากาศร้อนมาก ดื่มน้ำบ่อย ๆ นะ", "🥵 Very hot. Drink water often"))
    val steps = day?.steps
    if (steps != null && steps < 2000 && now.hour in 17..20) add(tr("🚶 วันนี้ยังเดินน้อย ลองเดินสั้น ๆ สักหน่อย", "🚶 Few steps today. Try a short walk"))
}
