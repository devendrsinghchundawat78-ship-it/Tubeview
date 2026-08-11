package com.tubeview.ui.screens

import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeview.data.auth.SessionManager
import com.tubeview.data.local.AccountStore
import com.tubeview.data.local.AppTheme
import com.tubeview.data.local.ThemeStore
import com.tubeview.data.ota.UpdateManager
import com.tubeview.util.CrashHandler
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onLoginClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themeStore = remember { ThemeStore(context) }
    val updateManager = remember { UpdateManager(context) }
    val accountStore = remember { AccountStore(context) }
    val isLoggedIn by accountStore.isLoggedInFlow().collectAsState(initial = false)

    val dynamicEnabled by themeStore.dynamicEnabled.collectAsState(initial = false)
    val videoDynamicEnabled by themeStore.videoDynamicEnabled.collectAsState(initial = true)
    val currentTheme by themeStore.appTheme.collectAsState(initial = AppTheme.Dark)

    var checking by remember { mutableStateOf(false) }
    var updateMsg by remember { mutableStateOf<String?>(null) }
    var downloadingUpdate by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf(0) }
    var updateReady by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<com.tubeview.data.ota.UpdateInfo?>(null) }

    var crashLog by remember { mutableStateOf(CrashHandler.getCrashLog(context)) }
    var showCrashDialog by remember { mutableStateOf(false) }

    val pkgInfo = try { context.packageManager.getPackageInfo(context.packageName, 0) } catch (_: Exception) { null }
    val versionName = pkgInfo?.versionName ?: "1.0"
    val versionCode = if (android.os.Build.VERSION.SDK_INT >= 28) (pkgInfo?.longVersionCode?.toInt() ?: 1) else (pkgInfo?.versionCode ?: 1)

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings", color = Color.White) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // App info
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Text("T", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("TubeView v$versionName ($versionCode)", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Standalone YouTube video app", color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }

            // Account (YouTube login)
            Text("Account", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (isLoggedIn) Icons.Default.AccountCircle else Icons.Default.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (isLoggedIn) "Signed in to YouTube" else "Not signed in",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            if (isLoggedIn) "Subscriptions & age-restricted videos unlocked" else "Sign in to get subscriptions, history sync & age-restricted videos",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isLoggedIn) {
                                scope.launch {
                                    accountStore.clear()
                                    SessionManager.clear()
                                }
                            } else {
                                onLoginClick()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(if (isLoggedIn) "Sign out" else "Sign in", fontSize = 12.sp)
                    }
                }
            }

            // Diagnostics / crash log
            Text("Diagnostics", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Crash Log", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (crashLog != null) "Last crash recorded — tap View to inspect" else "No crashes recorded ✓",
                                color = if (crashLog != null) Color(0xFFFF6B6B) else Color.Gray,
                                fontSize = 11.sp
                            )
                        }
                        if (crashLog != null) {
                            Button(
                                onClick = { showCrashDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = Color.White),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text("View", fontSize = 12.sp) }
                            Spacer(Modifier.width(6.dp))
                            TextButton(
                                onClick = {
                                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(android.content.Intent.EXTRA_SUBJECT, "TubeView crash log")
                                        putExtra(android.content.Intent.EXTRA_TEXT, crashLog)
                                    }
                                    context.startActivity(android.content.Intent.createChooser(send, "Share crash log"))
                                }
                            ) { Text("Share", color = Color.White, fontSize = 12.sp) }
                        }
                    }
                }
            }

            // Dynamic theme section
            Text("Appearance", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Dynamic Theme (Material You)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Use system wallpaper colors (Android 12+)", color = Color.Gray, fontSize = 11.sp)
                        }
                        Switch(checked = dynamicEnabled, onCheckedChange = { scope.launch { themeStore.setDynamic(it) } }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MaterialTheme.colorScheme.primary))
                    }
                    Divider(color = Color(0xFF333333), modifier = Modifier.padding(vertical = 10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Video Dynamic Theme", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Tint theme with video thumbnail color while playing", color = Color.Gray, fontSize = 11.sp)
                        }
                        Switch(checked = videoDynamicEnabled, onCheckedChange = { scope.launch { themeStore.setVideoDynamic(it) } }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MaterialTheme.colorScheme.primary))
                    }
                }
            }

            // Theme options
            Text("Choose Theme", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(8.dp)) {
                    for (theme in AppTheme.values()) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { scope.launch { themeStore.setTheme(theme) } }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val previewColor = when (theme) {
                                AppTheme.Dark -> MaterialTheme.colorScheme.background
                                AppTheme.Amoled -> Color.Black
                                AppTheme.Red -> Color(0xFFE50914)
                                AppTheme.Blue -> Color(0xFF1E88E5)
                                AppTheme.Green -> Color(0xFF43A047)
                                AppTheme.Purple -> Color(0xFF7B1FA2)
                            }
                            Box(Modifier.size(24.dp).clip(CircleShape).background(previewColor).let { if (theme == AppTheme.Dark) it else it })
                            Spacer(Modifier.width(12.dp))
                            Text(theme.displayName, color = Color.White, modifier = Modifier.weight(1f), fontSize = 14.sp)
                            RadioButton(selected = currentTheme == theme, onClick = { scope.launch { themeStore.setTheme(theme) } }, colors = RadioButtonDefaults.colors(selectedColor = Color.White))
                        }
                    }
                }
            }

            // OTA Update — fully working: check → auto-download with progress → install
            Text("Updates", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("OTA Updates", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(
                                when {
                                    downloadingUpdate -> "Downloading update… $updateProgress%"
                                    updateReady -> "Update ready — tap Install"
                                    updateInfo != null -> "Update ${updateInfo?.versionName} available (${if (updateInfo?.forceUpdate == true) "force" else "optional"})"
                                    else -> "Check for updates & auto-install"
                                },
                                color = Color.Gray, fontSize = 11.sp
                            )
                        }
                        when {
                            downloadingUpdate -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            updateReady -> Button(
                                onClick = {
                                    if (updateManager.canInstallUnknownApps()) {
                                        if (updateManager.installApk()) {
                                            updateReady = false
                                            updateMsg = "Install prompt opened — confirm to complete update."
                                        } else updateMsg = "Install failed. Check storage."
                                    } else {
                                        updateManager.requestInstallPermission()
                                        updateMsg = "Please allow 'Install unknown apps' for TubeView, then tap Install."
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White),
                                shape = RoundedCornerShape(20.dp)
                            ) { Text("Install", fontSize = 12.sp) }
                            else -> Button(
                                onClick = {
                                    checking = true; updateMsg = null; updateInfo = null; updateReady = false
                                    scope.launch {
                                        val res = updateManager.checkForUpdate(versionCode)
                                        checking = false
                                        res.onSuccess { info ->
                                            if (info != null) {
                                                updateInfo = info
                                                updateMsg = "Downloading ${info.versionName}…"
                                                downloadingUpdate = true
                                                updateProgress = 0
                                                val dl = updateManager.downloadApk(info.apkUrl) { p -> updateProgress = p }
                                                downloadingUpdate = false
                                                dl.onSuccess {
                                                    updateReady = true
                                                    updateMsg = "Download complete."
                                                }.onFailure { updateMsg = "Download failed: ${it.message}" }
                                            } else {
                                                updateMsg = "Already on the latest version ✓"
                                            }
                                        }.onFailure { updateMsg = "Check failed: ${it.message}" }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                shape = RoundedCornerShape(20.dp)
                            ) { if (checking) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp) else Text("Check", fontSize = 12.sp) }
                        }
                    }
                    if (downloadingUpdate) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { updateProgress / 100f },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                    updateMsg?.let { Text(it, color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Host update.json + APK on GitHub Releases (see update.json / release.yml). " +
                            "Set \"forceUpdate\": true to force every user to update.",
                        color = Color(0xFF666666), fontSize = 10.sp
                    )
                }
            }

            // Info
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Extraction: NewPipe + InnerTube WEB/ANDROID fallback", color = Color.Gray, fontSize = 11.sp)
                    Text("Player: Media3 ExoPlayer HLS/Progressive/Muxed", color = Color.Gray, fontSize = 11.sp)
                }
            }

            // Connect Developer - Instagram
            Text("Developer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.clickable {
                    try {
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.instagram.com/official_devraj__999?igsh=MXN2bDFiNnh2ZGFmdQ=="))
                        context.startActivity(intent)
                    } catch (_: Exception) {}
                }
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF515BD4)))), contentAlignment = Alignment.Center) {
                        Text("D", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Connect Developer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("DEVRAJ • @official_devraj__999", color = Color.Gray, fontSize = 12.sp)
                        Text("Tap to open Instagram", color = Color(0xFFE1306C), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showCrashDialog && crashLog != null) {
        AlertDialog(
            onDismissRequest = { showCrashDialog = false },
            title = { Text("Crash Log", color = Color.White) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(crashLog!!, color = Color.Gray, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                }
            },
            confirmButton = { TextButton(onClick = { showCrashDialog = false }) { Text("Close", color = Color.White) } },
            dismissButton = {
                TextButton(onClick = {
                    CrashHandler.clear(context)
                    crashLog = null
                    showCrashDialog = false
                }) { Text("Clear", color = Color.Gray) }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}
