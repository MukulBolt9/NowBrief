package com.kakao.taxi.ui.home

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kakao.taxi.brief.*

private const val STEP_GOAL = 6000

@Composable
fun DayCards(
    isLight: Boolean,
    refreshKey: Long,
    onPermissionGranted: () -> Unit,
    health: Boolean,
    showTomorrow: Boolean = false,
) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val data by produceState<DayContext?>(null, refreshKey, tick) { value = context.readDayContext() }
    var healthGranted by remember { mutableStateOf(false) }
    var healthDenied by remember { mutableStateOf(false) }
    var calendarDenied by remember { mutableStateOf(false) }
    val available = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    LaunchedEffect(tick) {
        healthGranted = available && runCatching {
            HealthConnectClient.getOrCreate(context).permissionController
                .getGrantedPermissions().containsAll(HEALTH_PERMISSIONS)
        }.getOrDefault(false)
    }

    val calendarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        calendarDenied = !it
        tick++
        if (it) onPermissionGranted()
    }
    val healthLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        healthDenied = !granted.containsAll(HEALTH_PERMISSIONS)
        tick++
        if (granted.isNotEmpty()) onPermissionGranted()
    }

    if (!health) GlassCard(isLight) {
        val label = if (showTomorrow) "พรุ่งนี้" else "วันนี้"
        Title("ตารางนัดหมาย$label")
        val events = if (showTomorrow) data?.tomorrow else data?.events
        when {
            !context.canReadCalendar() -> TextButton(onClick = {
                if (calendarDenied) context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                ) else calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
            }) { Text(if (calendarDenied) "เปิดสิทธิ์ในการตั้งค่า" else "อนุญาตให้อ่านปฏิทิน") }
            data == null -> Text("กำลังโหลด…")
            events == null -> Text("อ่านปฏิทินไม่ได้")
            events.isEmpty() -> Text("ไม่มีตารางนัดหมาย$label")
            else -> events.take(3).forEach {
                Row(Modifier.padding(vertical = 4.dp)) {
                    Text(it.time, Modifier.width(64.dp), fontWeight = FontWeight.SemiBold)
                    Text(it.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    if (health) GlassCard(isLight) {
        Title("ข้อมูลสุขภาพ")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                val steps = data?.steps
                Text("ก้าววันนี้", fontSize = 13.sp)
                Text(steps?.let { "%,d".format(it) } ?: "–", fontSize = 28.sp, fontWeight = FontWeight.Light)
                LinearProgressIndicator(
                    progress = { ((steps ?: 0L).toFloat() / STEP_GOAL).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                )
                Text("เป้าหมาย %,d".format(STEP_GOAL), fontSize = 12.sp)
            }
            Column(Modifier.weight(1f)) {
                val sleep = data?.sleep
                Text("การนอนเมื่อคืน", fontSize = 13.sp)
                Text(
                    sleep?.let { "${it.toHours()} ชม. ${it.toMinutes() % 60} น." } ?: "–",
                    fontSize = 24.sp, fontWeight = FontWeight.Light,
                )
            }
        }
        when {
            !available -> Text("Health Connect ยังไม่พร้อมใช้งาน กรุณาติดตั้งหรืออัปเดต", fontSize = 12.sp)
            !healthGranted -> TextButton(onClick = {
                if (healthDenied) context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
                else healthLauncher.launch(HEALTH_PERMISSIONS)
            }) { Text(if (healthDenied) "เปิดการตั้งค่า Health Connect" else "เชื่อมต่อ Health Connect") }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(10.dp))
}
