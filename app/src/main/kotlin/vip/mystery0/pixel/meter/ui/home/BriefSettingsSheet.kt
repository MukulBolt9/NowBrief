package com.kakao.taxi.ui.home

import android.Manifest
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kakao.taxi.brief.BriefSlot
import com.kakao.taxi.brief.formatMinuteOfDay
import com.kakao.taxi.data.prefs.BriefPreferences
import com.kakao.taxi.data.spotify.SpotifyRepository
import com.kakao.taxi.schedule.BriefScheduler
import com.kakao.taxi.service.NowBriefService
import com.kakao.taxi.ui.MainViewModel
import com.kakao.taxi.ui.settings.SettingsActivity
import org.koin.compose.koinInject

@Composable
fun BriefSettingsSheet(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onLeaveForSubtask: () -> Unit,
    onGeminiKeyChanged: () -> Unit,
) {
    val context = LocalContext.current
    val preferences: BriefPreferences = koinInject()
    val scheduler: BriefScheduler = koinInject()
    val spotify: SpotifyRepository = koinInject()

    val settings by preferences.settings.collectAsStateWithLifecycle()
    val connected by preferences.spotifyConnected.collectAsStateWithLifecycle()
    val capsuleShowing by NowBriefService.running.collectAsStateWithLifecycle()
    val meterRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
    val meterError by viewModel.serviceStartError.collectAsStateWithLifecycle()
    val isDark by viewModel.isDarkThemeEnabled.collectAsStateWithLifecycle()

    var geminiKey by rememberSaveable { mutableStateOf(settings.geminiApiKey) }
    var clientId by rememberSaveable { mutableStateOf(settings.spotifyClientId) }

    fun notificationsAllowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    val power = remember { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    var canNotify by remember { mutableStateOf(notificationsAllowed()) }
    var batteryExempt by remember { mutableStateOf(power.isIgnoringBatteryOptimizations(context.packageName)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canNotify = notificationsAllowed()
        batteryExempt = power.isIgnoringBatteryOptimizations(context.packageName)
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        canNotify = granted
        if (granted) viewModel.clearError()
    }

    fun open(intent: Intent) {
        onLeaveForSubtask()
        context.startActivity(intent)
    }

    val packageUri = "package:${context.packageName}".toUri()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)

            SectionTitle("Now Bar")
            Text(if (capsuleShowing) "The capsule is showing." else "The capsule is hidden.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !capsuleShowing,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!Settings.canDrawOverlays(context)) {
                            open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri))
                        } else {
                            NowBriefService.start(context, forceRefresh = true)
                        }
                    },
                ) { Text("Start") }
                OutlinedButton(
                    enabled = capsuleShowing,
                    modifier = Modifier.weight(1f),
                    onClick = { NowBriefService.dismiss(context) },
                ) { Text("Stop") }
            }
            SwitchRow("Hide after I've read it", settings.autoDismiss, preferences::setAutoDismiss)

            if (!canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TextButton(onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text("Allow notifications (required for the Now Bar)")
                }
            }
            if (!batteryExempt) {
                TextButton(onClick = {
                    open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri))
                }) { Text("Allow background activity (keeps briefings on time)") }
            }

            HorizontalDivider()
            SectionTitle("Scheduled briefings")
            SwitchRow("Show briefings automatically", settings.schedulesEnabled) {
                preferences.setSchedulesEnabled(it)
                scheduler.rescheduleAll()
            }
            BriefSlot.entries.forEach { slot ->
                val minute = settings.minuteOf(slot)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(slot.label, Modifier.weight(1f))
                    TextButton(
                        enabled = settings.schedulesEnabled,
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hour, min ->
                                    preferences.setSlotMinute(slot, hour * 60 + min)
                                    scheduler.rescheduleAll()
                                },
                                minute / 60, minute % 60, true,
                            ).show()
                        },
                    ) { Text(formatMinuteOfDay(minute)) }
                }
            }

            HorizontalDivider()
            SectionTitle("Gemini")
            OutlinedTextField(
                value = geminiKey,
                onValueChange = { geminiKey = it },
                label = { Text("Gemini API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = geminiKey.trim() != settings.geminiApiKey,
                onClick = {
                    preferences.setGeminiApiKey(geminiKey)
                    onGeminiKeyChanged()
                    Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
                },
            ) { Text("Save key") }

            HorizontalDivider()
            SectionTitle("Spotify")
            Text(
                "Create an app at developer.spotify.com, add the redirect URI below, then paste its Client ID.",
                fontSize = 13.sp,
            )
            TextButton(onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Redirect URI", SpotifyRepository.REDIRECT_URI))
            }) { Text("Copy ${SpotifyRepository.REDIRECT_URI}") }
            OutlinedTextField(
                value = clientId,
                onValueChange = { clientId = it },
                label = { Text("Spotify Client ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (connected && clientId.trim() == settings.spotifyClientId) {
                Text("Connected")
                OutlinedButton(onClick = spotify::disconnect) { Text("Disconnect") }
            } else {
                Button(
                    enabled = clientId.isNotBlank(),
                    onClick = {
                        preferences.setSpotifyClientId(clientId)
                        spotify.authorizationUri()?.let { uri ->
                            onLeaveForSubtask()
                            try {
                                CustomTabsIntent.Builder().build().launchUrl(context, uri)
                            } catch (_: android.content.ActivityNotFoundException) {
                                Toast.makeText(context, "No browser found", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                ) { Text("Log in with Spotify") }
            }

            HorizontalDivider()
            SectionTitle("Network speed meter")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !meterRunning, modifier = Modifier.weight(1f), onClick = { viewModel.startService() }) {
                    Text("Start")
                }
                OutlinedButton(enabled = meterRunning, modifier = Modifier.weight(1f), onClick = { viewModel.stopService() }) {
                    Text("Stop")
                }
            }
            meterError?.let { (message, action) ->
                Text(message, color = MaterialTheme.colorScheme.error)
                Row {
                    TextButton(onClick = {
                        if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val intent = Intent(action)
                            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                                intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            } else {
                                intent.data = packageUri
                            }
                            open(intent)
                            viewModel.clearError()
                        }
                    }) { Text("Fix") }
                    TextButton(onClick = { viewModel.clearError() }) { Text("Dismiss") }
                }
            }

            HorizontalDivider()
            SwitchRow("Dark theme for detail screens", isDark) { viewModel.toggleDarkTheme() }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { open(Intent(context, SettingsActivity::class.java)) },
            ) { Text("Advanced settings") }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
