package com.kakao.taxi.ui.home

import com.kakao.taxi.brief.tr
import android.icu.text.BreakIterator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.background
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.kakao.taxi.brief.readNickname
import com.kakao.taxi.brief.requestEnergyPermission
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kakao.taxi.brief.DayPeriod

/** Shown until the person has pressed start once. */
@Composable
fun BriefIntro(onStart: () -> Unit) {
    val period = DayPeriod.now()
    val sky = when (period) {
        DayPeriod.MORNING -> listOf(Color(0xFF8DBFEA), Color(0xFFF8E8CF))
        DayPeriod.AFTERNOON -> listOf(Color(0xFF8DBFEA), Color(0xFFEAF6D5))
        else -> listOf(Color(0xFFC8C4EE), Color(0xFFF6D3DC), Color(0xFFFBEBC4))
    }
    val ink = Color(0xFF17181C)
    val activity = androidx.compose.ui.platform.LocalView.current.context as? android.app.Activity
    var name by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (activity == null) return@LaunchedEffect
        name = activity.readNickname()
        if (name == null && !activity.isKeyguardUp()) {
            requestEnergyPermission(activity)
            name = activity.readNickname()
        }
    }
    // Same order as the reference video: greeting, then description, then button.
    val title = remember { Animatable(0f) }
    val settle = remember { Animatable(0f) }
    val body = remember { Animatable(0f) }
    val button = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        title.animateTo(1f, tween(900, easing = LinearEasing))
        settle.animateTo(1f, tween(350))
        body.animateTo(1f, tween(700, easing = LinearEasing))
        button.animateTo(1f, tween(450))
    }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(sky))
            .safeDrawingPadding().padding(24.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Twinkle(Modifier.size(34.dp).alpha(1f - button.value))
        Spacer(Modifier.height(8.dp))
        val greeting = period.greeting + (name?.let { ",\n$it" } ?: "") + " ☀️"
        Text(
            typed(greeting, title.value),
            style = TextStyle(
                brush = Brush.linearGradient(listOf(
                    lerp(Color(0xFFF2A65A), ink, settle.value),
                    lerp(Color(0xFF55C08A), ink, settle.value),
                    lerp(Color(0xFFF2A65A), ink, settle.value),
                )),
                fontSize = 34.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(Modifier.height(12.dp))
        Text(typed(tr("รับข้อมูลสรุปแบบส่วนตัวที่เปลี่ยนแปลงตลอดทั้งวัน", "A personal brief that changes throughout the day"), body.value),
            color = ink, fontSize = 17.sp)
        Spacer(Modifier.weight(3f))
        Button(
            onClick = onStart,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xD9FFFFFF), contentColor = ink),
            enabled = button.value > 0f,
            modifier = Modifier.alpha(button.value).align(Alignment.CenterHorizontally).fillMaxWidth(0.65f).height(52.dp),
        ) { Text(tr("เริ่ม Now brief", "Start Now brief")) }
    }
}

/** Reveals [text] letter by letter. Hidden letters still take space, so nothing jumps, and
 *  Thai vowels and tone marks stay with their consonant. */
internal fun typed(text: String, fraction: Float): AnnotatedString {
    val breaks = BreakIterator.getCharacterInstance().apply { setText(text) }
    val wanted = (text.length * fraction).toInt()
    val end = if (wanted >= text.length) text.length else breaks.preceding(wanted + 1).coerceAtLeast(0)
    return buildAnnotatedString {
        append(text)
        if (end < text.length) addStyle(SpanStyle(color = Color.Transparent), end, text.length)
    }
}

/** Our own sparkle: one soft star with a small companion, gently pulsing. */
@Composable
internal fun Twinkle(modifier: Modifier) {
    val beat by rememberInfiniteTransition(label = "twinkle").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "beat",
    )
    Canvas(modifier) {
        fun star(x: Float, y: Float, r: Float) {
            val path = Path().apply {
                moveTo(x, y - r)
                quadraticTo(x, y, x + r, y)
                quadraticTo(x, y, x, y + r)
                quadraticTo(x, y, x - r, y)
                quadraticTo(x, y, x, y - r)
                close()
            }
            drawPath(path, Brush.linearGradient(
                listOf(Color(0xFF2FBFA5), Color(0xFF3B6FE0)),
                start = Offset(x - r, y - r), end = Offset(x + r, y + r),
            ))
        }
        val w = size.width
        star(w * 0.42f, w * 0.56f, w * (0.34f + 0.08f * beat))
        star(w * 0.80f, w * 0.20f, w * (0.20f - 0.08f * beat))
    }
}
