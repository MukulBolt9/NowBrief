package com.kakao.taxi.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kakao.taxi.brief.BANGKOK
import com.kakao.taxi.brief.Forecast
import com.kakao.taxi.brief.tr
import com.kakao.taxi.brief.weatherEmoji
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val faded = Color.White.copy(alpha = 0.75f)

@Composable
fun SectionCaption(text: String) {
    Text(text, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 8.dp))
}

@Composable
private fun BlueCard(title: String, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF7FA0EC), Color(0xFF6BBBF0))))
            .clickable(onClick = onClick).padding(20.dp),
    ) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

/** The next hours, with sunset slotted in where it falls. Hidden until a forecast has loaded. */
@Composable
fun HourlyCard(onClick: () -> Unit) {
    val hourStart = LocalDateTime.now(BANGKOK).withMinute(0).withSecond(0).withNano(0)
    val hours = Forecast.hours.filter { !LocalDateTime.parse(it.time).isBefore(hourStart) }.take(6)
    if (hours.isEmpty()) return
    val clock = DateTimeFormatter.ofPattern("HH:mm")
    val sunset = runCatching { LocalDateTime.parse(Forecast.sunset) }.getOrNull()
    val columns = hours.map {
        val t = LocalDateTime.parse(it.time)
        Triple(t, weatherEmoji(it.code), "${it.temperature.roundToInt()}°")
    }.toMutableList()
    if (sunset != null && sunset.isAfter(columns.first().first) && sunset.isBefore(columns.last().first)) {
        columns.add(Triple(sunset, "🌇", tr("ตก", "Sunset")))
        columns.sortBy { it.first }
        columns.removeAt(columns.lastIndex)
    }
    BlueCard(tr("สภาพอากาศปัจจุบัน", "Current weather"), onClick) {
        Row(Modifier.fillMaxWidth()) {
            columns.forEach { (time, icon, label) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(time.format(clock), color = faded, fontSize = 11.sp)
                    Text(icon, fontSize = 20.sp)
                    Text(label, color = Color.White, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
        if (sunset != null && sunset.isAfter(LocalDateTime.now(BANGKOK))) {
            Spacer(Modifier.height(14.dp))
            Text(tr("อย่าพลาดชมอาทิตย์ตก", "Don't miss the sunset"), color = faded, fontSize = 12.sp)
            Text(tr("อาทิตย์จะตกเวลา ${sunset.format(clock)}", "Sunset at ${sunset.format(clock)}"),
                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun WeekCard(onClick: () -> Unit) {
    val today = LocalDate.now(BANGKOK)
    val days = Forecast.days.filter { !LocalDate.parse(it.date).isBefore(today) }
    if (days.isEmpty()) return
    val name = DateTimeFormatter.ofPattern("EEEE", java.util.Locale(tr("th", "en")))
    SectionCaption(tr("ตรวจสอบการพยากรณ์อากาศ 7 วัน", "Check the 7-day forecast"))
    Spacer(Modifier.height(8.dp))
    BlueCard(tr("พยากรณ์ล่วงหน้า 7 วัน", "7-day forecast"), onClick) {
        days.forEach {
            val date = LocalDate.parse(it.date)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (date == today) tr("วันนี้", "Today") else date.format(name).removePrefix("วัน"),
                    Modifier.weight(1f), color = Color.White, fontSize = 14.sp)
                Text("☂ ${it.rain}%", color = faded, fontSize = 12.sp)
                Text(weatherEmoji(it.code), Modifier.padding(horizontal = 12.dp), fontSize = 18.sp)
                Text("${it.high.roundToInt()}°", Modifier.width(36.dp), color = Color.White, textAlign = TextAlign.End)
                Text("${it.low.roundToInt()}°", Modifier.width(36.dp), color = faded, textAlign = TextAlign.End)
            }
        }
    }
}

/** Invitation to arrange the cards, until the person answers it once. */
@Composable
fun CustomiseCard(isLight: Boolean, onStart: () -> Unit, onLater: () -> Unit) {
    SectionCaption(tr("ปรับแต่ง Now brief ของคุณ", "Make Now brief yours"))
    Spacer(Modifier.height(8.dp))
    GlassCard(isLight) {
        Text(tr("✨ จัดการ์ดของคุณเอง", "✨ Arrange your cards"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(tr("เรียงการ์ดตามข้อมูลที่สำคัญสำหรับคุณ", "Order the cards by what matters to you"), fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(tr("ไม่ใช่ตอนนี้", "Not now"), Modifier.weight(1f), onLater)
            PillButton(tr("เริ่มต้น", "Start"), Modifier.weight(1f), onStart)
        }
    }
}

@Composable
private fun PillButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    Text(
        text,
        modifier.clip(RoundedCornerShape(50)).background(Color.Gray.copy(alpha = 0.18f))
            .clickable(onClick = onClick).padding(vertical = 10.dp),
        textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
    )
}
