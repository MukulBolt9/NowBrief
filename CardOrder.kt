package com.kakao.taxi.ui.home

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

private val NAMES = linkedMapOf(
    "weather" to "อากาศ", "calendar" to "ตารางนัดหมาย", "health" to "ข้อมูลสุขภาพ",
    "energy" to "คะแนนพลังงาน", "music" to "เพลงตามอารมณ์", "summary" to "สรุปและข่าว",
)

/** The order the user chose. Empty means "follow the time of day". */
@Composable
fun rememberCardOrder(): MutableState<List<String>> {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("card_order", Context.MODE_PRIVATE) }
    val state = remember {
        val saved = prefs.getString("order", "").orEmpty().split(",").filter { it in NAMES }
        // Cards added in a later version go to the end.
        mutableStateOf(if (saved.isEmpty()) saved else saved + (NAMES.keys - saved.toSet()))
    }
    LaunchedEffect(state.value) {
        prefs.edit().putString("order", state.value.joinToString(",")).apply()
    }
    return state
}

@Composable
fun CardOrderEditor(order: List<String>, custom: Boolean, isLight: Boolean, onChange: (List<String>) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    TextButton(onClick = { editing = !editing }) {
        Text(if (editing) "เสร็จแล้ว" else "จัดเรียงการ์ด")
    }
    if (!editing) return
    fun move(from: Int, to: Int) =
        onChange(order.toMutableList().apply { add(to, removeAt(from)) })
    GlassCard(isLight) {
        order.forEachIndexed { i, id ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(NAMES[id] ?: id, Modifier.weight(1f))
                TextButton(onClick = { move(i, i - 1) }, enabled = i > 0) { Text("▲") }
                TextButton(onClick = { move(i, i + 1) }, enabled = i < order.lastIndex) { Text("▼") }
            }
        }
        if (custom) TextButton(onClick = { onChange(emptyList()) }) { Text("กลับไปเรียงตามช่วงเวลา") }
    }
}
