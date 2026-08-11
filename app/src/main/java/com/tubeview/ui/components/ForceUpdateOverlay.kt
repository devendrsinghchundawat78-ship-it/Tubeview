package com.tubeview.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeview.data.ota.UpdateInfo

/**
 * OTA update state machine.
 *  - Checking   : reading update.json on launch
 *  - Downloading: APK is being downloaded (progress 0..100)
 *  - Ready      : APK downloaded, ready to install
 *  - Error      : something failed (message shown, Retry available)
 * The [force] flag decides whether the app blocks the UI until updated.
 */
sealed interface UpdateState {
    object None : UpdateState
    object Checking : UpdateState
    data class Downloading(val progress: Int, val force: Boolean) : UpdateState
    data class Ready(val force: Boolean) : UpdateState
    data class Error(val message: String, val force: Boolean) : UpdateState
}

/**
 * Full-screen blocking overlay shown when an update is marked forceUpdate=true.
 * The user cannot dismiss it — they must install the update to keep using the app.
 */
@Composable
fun ForceUpdateOverlay(
    state: UpdateState,
    updateInfo: UpdateInfo?,
    onInstall: () -> Unit,
    onRetry: () -> Unit
) {
    val forceActive = when (state) {
        is UpdateState.Downloading -> state.force
        is UpdateState.Ready -> state.force
        is UpdateState.Error -> state.force
        else -> false
    }
    if (!forceActive) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Logo
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text("T", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(20.dp))

            Text(
                "Update Required",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))

            updateInfo?.let {
                Text(
                    "TubeView ${it.versionName} is available",
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                    fontSize = 14.sp
                )
                if (it.changelog.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        it.changelog,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(24.dp))

            when (state) {
                is UpdateState.Downloading -> {
                    LinearProgressIndicator(
                        progress = { state.progress / 100f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Downloading update… ${state.progress}%",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )
                }
                is UpdateState.Ready -> {
                    Text(
                        "Update downloaded. Tap Install to finish.",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onInstall,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Install Now", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
                is UpdateState.Error -> {
                    Text(
                        "Update failed: ${state.message}",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Retry", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
                else -> {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "This version requires the latest update to continue.",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
