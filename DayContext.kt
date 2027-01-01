package com.kakao.taxi.brief

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Instances
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val BANGKOK: ZoneId = ZoneId.of("Asia/Bangkok")

val HEALTH_PERMISSIONS = setOf(
    HealthPermission.getReadPermission(StepsRecord::class),
    HealthPermission.getReadPermission(SleepSessionRecord::class),
)

data class Event(val time: String, val title: String)

/** null means "no permission or couldn't read", which is different from empty or zero. */
data class DayContext(val events: List<Event>?, val steps: Long?, val sleep: Duration?, val tomorrow: List<Event>? = null) {
    fun toPrompt(): String {
        val schedule = when {
            events == null -> "unknown"
            events.isEmpty() -> "no remaining events"
            else -> events.take(8).joinToString("; ") { "${it.time} ${it.title}" }
        }
        val slept = sleep?.let { "${it.toHours()}h ${it.toMinutes() % 60}m" } ?: "unknown"
        val next = tomorrow?.take(5)?.joinToString("; ") { "${it.time} ${it.title}" }?.ifEmpty { "no events" } ?: "unknown"
        return "Schedule today: $schedule\nSchedule tomorrow: $next\nSteps today: ${steps ?: "unknown"}\nSleep last night: $slept"
    }
}

fun Context.canReadCalendar() =
    checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

private fun Context.eventsOn(offset: Long): List<Event>? {
    if (!canReadCalendar()) return null
    return try {
        // By-day query (Julian day) expands recurrences and handles all-day events correctly.
        val day = LocalDate.now(BANGKOK).toEpochDay() + offset + 2440588
        val uri = Instances.CONTENT_BY_DAY_URI.buildUpon().also {
            ContentUris.appendId(it, day)
            ContentUris.appendId(it, day)
        }.build()
        contentResolver.query(
            uri,
            arrayOf(Instances.BEGIN, Instances.END, Instances.TITLE, Instances.ALL_DAY),
            "${Instances.VISIBLE} = 1", null, "${Instances.BEGIN} ASC",
        )?.use { c ->
            val format = DateTimeFormatter.ofPattern("HH:mm")
            buildList {
                while (c.moveToNext()) {
                    val allDay = c.getInt(3) == 1
                    if (!allDay && c.getLong(1) <= System.currentTimeMillis()) continue
                    val time = if (allDay) tr("ทั้งวัน", "All day")
                    else Instant.ofEpochMilli(c.getLong(0)).atZone(BANGKOK).format(format)
                    add(Event(time, c.getString(2) ?: tr("(ไม่มีชื่อ)", "(No title)")))
                }
            }
        }
    } catch (e: Exception) {
        null
    }
}

suspend fun Context.readDayContext(): DayContext = withContext(Dispatchers.IO) {
    var steps: Long? = null
    var sleep: Duration? = null
    if (HealthConnectClient.getSdkStatus(this@readDayContext) == HealthConnectClient.SDK_AVAILABLE) {
        val client = HealthConnectClient.getOrCreate(this@readDayContext)
        val now = ZonedDateTime.now(BANGKOK)
        try {
            val start = now.toLocalDate().atStartOfDay(BANGKOK).toInstant()
            steps = client.aggregate(
                AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(start, now.toInstant()))
            )[StepsRecord.COUNT_TOTAL]
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { }
        try {
            // Before 04:00, "last night" still means the previous night.
            val wakeDay = now.toLocalDate().minusDays(if (now.hour < 4) 1 else 0)
            val from = wakeDay.minusDays(1).atTime(18, 0).atZone(BANGKOK).toInstant()
            val to = minOf(wakeDay.atTime(12, 0).atZone(BANGKOK).toInstant(), now.toInstant())
            sleep = client.aggregate(
                AggregateRequest(setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL), TimeRangeFilter.between(from, to))
            )[SleepSessionRecord.SLEEP_DURATION_TOTAL]
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { }
    }
    DayContext(eventsOn(0), steps, sleep, eventsOn(1))
}
