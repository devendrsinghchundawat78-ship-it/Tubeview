package com.tubeview.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Videocam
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
import com.tubeview.data.upload.YouTubeUploader
import kotlinx.coroutines.launch
import java.io.File

/**
 * Upload screen — pick a video from the gallery, add title/description/privacy
 * and publish it to your YouTube channel. Requires a signed-in account
 * (Settings → Account → Sign in).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadScreen(
    onBack: () -> Unit,
    onLoginClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accountStore = remember { AccountStore(context) }
    val uploader = remember { YouTubeUploader() }
    val isLoggedIn by accountStore.isLoggedInFlow().collectAsState(initial = false)

    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var privacy by remember { mutableStateOf("public") }
    var preparing by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
    var resultMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pickedUri = uri
            pickedName = queryDisplayName(context, uri) ?: "video.mp4"
            resultMsg = null
            errorMsg = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) } },
                title = { Text("Upload to YouTube", color = Color.White) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (!isLoggedIn) {
            // ---- Not signed in ----
            Column(
                Modifier.padding(padding).fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.CloudUpload, null, tint = Color.Gray, modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(16.dp))
                Text("Sign in to upload videos", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Text("You need a signed-in YouTube account to publish videos.", color = Color.Gray, fontSize = 13.sp)
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onLoginClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    shape = RoundedCornerShape(24.dp)
                ) { Text("Sign in") }
            }
        } else {
            // ---- Signed in ----
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Video picker card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !uploading) { pickVideo.launch("video/*") }
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Videocam, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                pickedName ?: "Choose a video file",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text("Tap to pick from gallery", color = Color.Gray, fontSize = 11.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title", color = Color.Gray) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.Gray, unfocusedBorderColor = Color(0xFF333333)
                    )
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)", color = Color.Gray) },
                    minLines = 2, maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.Gray, unfocusedBorderColor = Color(0xFF333333)
                    )
                )

                // Privacy
                Text("Privacy", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(4.dp)) {
                        listOf("public" to "Public", "unlisted" to "Unlisted", "private" to "Private").forEach { (key, label) ->
                            Row(
                                Modifier.fillMaxWidth().clickable(enabled = !uploading) { privacy = key }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = privacy == key,
                                    onClick = { privacy = key },
                                    colors = RadioButtonDefaults.colors(selectedColor = Color.White)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(label, color = Color.White, fontSize = 14.sp)
                            }
                        }
                    }
                }

                if (preparing) {
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(10.dp))
                            Text("Preparing video…", color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                }

                if (uploading) {
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(Modifier.width(10.dp))
                                Text("Uploading… $progress%", color = Color.Gray, fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color(0xFF333333)
                            )
                        }
                    }
                }

                resultMsg?.let {
                    Surface(color = Color(0xFF1F3B2C), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(it, color = Color(0xFF7CE38B), fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    }
                }
                errorMsg?.let {
                    Surface(color = Color(0xFF3B1F1F), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(it, color = Color(0xFFFF6B6B), fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    }
                }

                Button(
                    onClick = {
                        val uri = pickedUri ?: return@Button
                        resultMsg = null
                        errorMsg = null
                        preparing = true
                        scope.launch {
                            val file = copyToCache(context, uri)
                            preparing = false
                            if (file == null) {
                                errorMsg = "Could not read the selected file"
                                return@launch
                            }
                            uploading = true
                            progress = 0
                            val res = uploader.upload(file, title.trim().ifEmpty { "TubeView upload" }, description, privacy) { p -> progress = p }
                            uploading = false
                            res.onSuccess { r -> resultMsg = r.message; errorMsg = null }
                                .onFailure { e -> errorMsg = e.message ?: "Upload failed" }
                            file.delete()
                        }
                    },
                    enabled = pickedUri != null && title.isNotBlank() && !uploading && !preparing,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Upload video", fontWeight = FontWeight.Bold)
                }

                Text(
                    "Upload publishes to your signed-in YouTube channel. Requires internet. Note: YouTube's web upload flow may change over time.",
                    color = Color(0xFF666666), fontSize = 10.sp
                )
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    } catch (_: Exception) { null }
}

private fun copyToCache(context: android.content.Context, uri: Uri): File? {
    return try {
        val name = queryDisplayName(context, uri) ?: "upload_${System.currentTimeMillis()}.mp4"
        val file = File(context.cacheDir, name)
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        file.takeIf { it.exists() && it.length() > 0 }
    } catch (_: Exception) { null }
}
