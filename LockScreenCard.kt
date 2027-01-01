package com.kakao.taxi.ui.home

import android.app.KeyguardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kakao.taxi.NowBriefActivity
import com.kakao.taxi.brief.tr

private const val PREFS = "lock_screen"
private const val KEY = "view_when_locked"

fun Context.isKeyguardUp(): Boolean =
    getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

/** On unless the person switched it off. */
fun Context.viewWhenLocked(): Boolean =
    getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)

/** Applies the choice to the screen the Now Bar opens; other screens keep their own rule. */
fun Context.applyViewWhenLocked() {
    (this as? NowBriefActivity)?.setShowWhenLocked(viewWhenLocked())
}

@Composable
fun LockScreenCard(isLight: Boolean) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(context.viewWhenLocked()) }
    SectionCaption(tr("ดู Now brief ของคุณโดยไม่ต้องปลดล็อก", "See your Now brief without unlocking"))
    Spacer(Modifier.height(8.dp))
    GlassCard(isLight) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔓", fontSize = 30.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("ดูบนหน้าจอล็อก", "View on lock screen"), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    tr("แตะ Now brief ใน Now Bar เพื่อดูสรุปได้เลย คนที่หยิบเครื่องคุณจะเห็นนัดหมายและข้อมูลสุขภาพด้วย",
                        "Tap Now brief in the Now Bar to read it. Anyone holding your phone can also see your schedule and health data."),
                    fontSize = 13.sp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = on, onCheckedChange = {
                on = it
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, it).apply()
                context.applyViewWhenLocked()
            })
        }
    }
}
