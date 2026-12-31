package com.kakao.taxi.ui.home

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kakao.taxi.brief.DayContext
import com.kakao.taxi.brief.readDayContext
import com.kakao.taxi.brief.situationalAlerts

@Composable
fun AlertCards(temperature: Double?, isLight: Boolean, refreshKey: Long) {
    val context = LocalContext.current
    val day by produceState<DayContext?>(null, refreshKey) { value = context.readDayContext() }
    situationalAlerts(temperature, day).take(2).forEach {
        GlassCard(isLight) { Text(it, fontSize = 16.sp, fontWeight = FontWeight.Medium) }
    }
}
