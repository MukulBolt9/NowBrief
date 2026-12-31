package com.kakao.taxi

import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kakao.taxi.ui.MainViewModel
import com.kakao.taxi.ui.home.BriefApp
import com.kakao.taxi.ui.theme.PixelPulseTheme

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val isOledTheme by viewModel.isOledThemeEnabled.collectAsState(initial = false)
            val isDarkTheme by viewModel.isDarkThemeEnabled.collectAsState(initial = false)
            PixelPulseTheme(darkTheme = isDarkTheme, isOledTheme = isOledTheme) {
                HomeScreen()
            }
        }
    }

    @Composable
    fun HomeScreen() {
        val context = LocalContext.current
        val view = LocalView.current
        val updateInfo by viewModel.updateAvailable.collectAsState()
        val skippedVersion by viewModel.skippedUpdateVersion.collectAsState(initial = "")
        val isBetaMode by viewModel.isBetaModeEnabled.collectAsState(initial = false)

        LaunchedEffect(skippedVersion, isBetaMode) {
            viewModel.checkForUpdates(BuildConfig.VERSION_NAME, skippedVersion, isBetaMode)
        }

        BriefApp(viewModel)

        val downloadState by viewModel.downloadState.collectAsState()
        val downloadProgress by viewModel.downloadProgress.collectAsState()

        if (updateInfo != null) {
            AlertDialog(
                onDismissRequest = { if (downloadState != MainViewModel.DownloadState.DOWNLOADING) viewModel.clearUpdateDialog() },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Update Available")
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Version ${updateInfo!!.versionName} is ready to install.")
                        when (downloadState) {
                            MainViewModel.DownloadState.DOWNLOADING -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LinearProgressIndicator(
                                        progress = { downloadProgress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        "Downloading… ${(downloadProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            MainViewModel.DownloadState.READY_TO_INSTALL -> {
                                Text("✅ Download complete — tap Install to apply.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            MainViewModel.DownloadState.ERROR -> {
                                Text("⚠️ Download failed. Tap below to open in browser.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error)
                            }
                            else -> {}
                        }
                    }
                },
                confirmButton = {
                    when (downloadState) {
                        MainViewModel.DownloadState.IDLE, MainViewModel.DownloadState.ERROR -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (downloadState == MainViewModel.DownloadState.ERROR) {
                                    TextButton(onClick = {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, updateInfo!!.url.toUri()))
                                    }) { Text("Browser") }
                                }
                                Button(onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    viewModel.downloadAndInstallUpdate()
                                }) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download & Install")
                                }
                            }
                        }
                        MainViewModel.DownloadState.READY_TO_INSTALL -> {
                            Button(onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                viewModel.installDownloadedApk()
                            }) {
                                Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Install Now")
                            }
                        }
                        MainViewModel.DownloadState.DOWNLOADING -> {
                            TextButton(onClick = {}) { Text("Downloading…") }
                        }
                    }
                },
                dismissButton = {
                    if (downloadState != MainViewModel.DownloadState.DOWNLOADING) {
                        TextButton(onClick = { viewModel.skipUpdate(updateInfo!!.versionName) }) { Text("Skip") }
                    }
                }
            )
        }
    }
}
