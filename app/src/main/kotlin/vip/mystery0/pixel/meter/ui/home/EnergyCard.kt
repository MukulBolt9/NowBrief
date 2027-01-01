package com.kakao.taxi.ui.home

import com.kakao.taxi.brief.tr
import android.app.Activity
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kakao.taxi.brief.readEnergyScore
import com.kakao.taxi.brief.requestEnergyPermission
import kotlinx.coroutines.launch

@Composable
fun EnergyCard(isLight: Boolean, refreshKey: Long) {
    val activity = LocalView.current.context as? Activity ?: return
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val score by produceState<Int?>(null, refreshKey, tick) { value = activity.readEnergyScore() }
    GlassCard(isLight) {
        Text(tr("คะแนนพลังงาน", "Energy Score"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        val current = score
        if (current != null) {
            Text("⚡ $current", fontSize = 44.sp, fontWeight = FontWeight.Light)
        } else {
            Text(tr("ยังไม่มีคะแนนของวันนี้", "No score for today yet"))
            TextButton(onClick = { scope.launch { requestEnergyPermission(activity); tick++ } }) {
                Text(tr("เชื่อมต่อ Samsung Health", "Connect Samsung Health"))
            }
        }
    }
}
