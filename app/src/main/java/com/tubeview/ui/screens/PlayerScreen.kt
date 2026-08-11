package com.tubeview.ui.screens

import androidx.compose.material3.ExperimentalMaterial3Api

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    videoId: String,
    onBack: () -> Unit,
    viewModel: PlayerViewModel = viewModel(factory = PlayerViewModelFactory(videoId))
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    var isFullscreen by remember { mutableStateOf(false) }
    var isSubscribed by remember { mutableStateOf(false) }
    var isLiked by remember { mutableStateOf(false) }
    var isDisliked by remember { mutableStateOf(false) }
    var isSaved by remember { mutableStateOf(false) }
    var descExpanded by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableStateOf(1f) }
    val downloadManager = remember { com.tubeview.data.download.VideoDownloadManager(context) }
    val store = remember { com.tubeview.data.local.LibraryStore(context) }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    DisposableEffect(isFullscreen) {
        activity?.requestedOrientation = if (isFullscreen) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose {}
    }
    DisposableEffect(Unit) { onDispose { viewModel.release() } }

    // Quality bottom sheet
    if (showQualitySheet && uiState.streamInfo != null) {
        ModalBottomSheet(onDismissRequest = { showQualitySheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp)) {
                Text("Quality", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                for (q in uiState.streamInfo!!.availableQualities()) {
                    Row(
                        Modifier.fillMaxWidth().clickable { viewModel.selectQuality(q); showQualitySheet = false }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = uiState.selectedQuality == q, onClick = { viewModel.selectQuality(q); showQualitySheet = false }, colors = RadioButtonDefaults.colors(selectedColor = Color.White))
                        Spacer(Modifier.width(12.dp))
                        Text(q, color = Color.White, fontSize = 16.sp)
                        if (q == "Auto") Text("  • Adaptive", color = Color.Gray, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(16.dp))
                // Speed selector
                Text("Playback speed", color = Color.White, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (s in listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)) {
                        FilterChip(
                            selected = playbackSpeed == s,
                            onClick = { playbackSpeed = s; viewModel.playerManager.exoPlayer.setPlaybackSpeed(s) },
                            label = { Text(if (s == 1f) "Normal" else "${s}x") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color.White, selectedLabelColor = Color.Black, containerColor = MaterialTheme.colorScheme.surfaceVariant, labelColor = Color.White)
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Download quality chooser - multi-quality (video with audio + audio only)
    if (showDownloadSheet && uiState.streamInfo != null) {
        val videoOptions = remember(uiState.streamInfo) { downloadManager.getVideoOptions(uiState.streamInfo!!) }
        val audioOptions = remember(uiState.streamInfo) { downloadManager.getAudioOptions(uiState.streamInfo!!) }
        ModalBottomSheet(onDismissRequest = { showDownloadSheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                Text("Download", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Video + audio combined • Audio only also available", color = Color.Gray, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Text("Video", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                if (videoOptions.isEmpty()) {
                    Text("No combined video file for this video.", color = Color(0xFFFF6B6B), fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
                } else {
                    for (opt in videoOptions) {
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                scope.launch { downloadManager.enqueueDownload(uiState.streamInfo!!, opt.format); showDownloadSheet = false }
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Videocam, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(opt.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(opt.format.mimeType + " • with audio", color = Color.Gray, fontSize = 11.sp)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                        }
                        Divider(color = Color(0xFF333333), thickness = 0.5.dp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Audio only (song)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("Sirf gana chahiye to yaha se download karo", color = Color.Gray, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                if (audioOptions.isEmpty()) {
                    Text("No audio formats found", color = Color.Gray, fontSize = 12.sp)
                } else {
                    for (opt in audioOptions.take(4)) {
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                scope.launch { downloadManager.enqueueDownload(uiState.streamInfo!!, opt.format); showDownloadSheet = false }
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(opt.label, color = Color.White, fontSize = 13.sp)
                                Text("Audio only • for music", color = Color.Gray, fontSize = 11.sp)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                        }
                        Divider(color = Color(0xFF333333), thickness = 0.5.dp)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Video player area - YouTube style black
        Box(
            modifier = Modifier.fillMaxWidth()
                .let { if (isFullscreen) it.fillMaxSize() else it.aspectRatio(16f / 9f) }
                .background(Color.Black)
        ) {
            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color.White)
                        Spacer(Modifier.height(8.dp))
                        Text("Resolving stream...", color = Color.White, fontSize = 13.sp)
                        Text(uiState.streamInfo?.title ?: "", color = Color.Gray, fontSize = 11.sp, maxLines = 1)
                    }
                }
                uiState.error != null && uiState.streamInfo == null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.ErrorOutline, null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(uiState.error!!, color = Color.White, fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { viewModel.retry() }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)) { Text("Retry") }
                        TextButton(onClick = onBack) { Text("Go back", color = Color.Gray) }
                    }
                }
                else -> {
                    AndroidView(factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = viewModel.playerManager.exoPlayer
                            useController = true
                            controllerShowTimeoutMs = 3500
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        }
                    }, modifier = Modifier.fillMaxSize())
                    // Top overlay - YouTube style
                    Row(
                        Modifier.align(Alignment.TopStart).fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (isFullscreen) isFullscreen = false else onBack() }) {
                            Icon(Icons.Default.ArrowBack, null, tint = Color.White)
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { /* cast placeholder */ }) { Icon(Icons.Default.Cast, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                        IconButton(onClick = { showQualitySheet = true }) { Icon(Icons.Default.MoreVert, null, tint = Color.White) }
                        IconButton(onClick = { isFullscreen = !isFullscreen }) {
                            Icon(if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, null, tint = Color.White)
                        }
                    }
                    if (uiState.isBuffering) CircularProgressIndicator(Modifier.align(Alignment.Center).size(44.dp), color = Color.White, strokeWidth = 3.dp)
                    // Double-tap seek hint overlay (visual only)
                    if (!isFullscreen) {
                        Row(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 40.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Box(Modifier.clip(CircleShape).background(Color.Black.copy(0.5f)).clickable { viewModel.playerManager.seekBack() }.padding(12.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Replay10, null, tint = Color.White, modifier = Modifier.size(28.dp))
                                    Text("10s", color = Color.White, fontSize = 10.sp)
                                }
                            }
                            Box(Modifier.clip(CircleShape).background(Color.Black.copy(0.5f)).clickable { viewModel.playerManager.seekForward() }.padding(12.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Forward10, null, tint = Color.White, modifier = Modifier.size(28.dp))
                                    Text("10s", color = Color.White, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isFullscreen) {
            val pm = viewModel.playerManager
            val isPlaying by pm.isPlaying.collectAsState()
            val pos by pm.currentPosition.collectAsState()
            val dur by pm.duration.collectAsState()

            // Keep position polling smooth - ExoPlayer events already update, this ensures Slider moves
            var sliderPos by remember { mutableStateOf(0f) }
            var isDragging by remember { mutableStateOf(false) }
            LaunchedEffect(pos, dur) { if (!isDragging && dur > 0) sliderPos = pos.toFloat() / dur }

            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Title + views + date - YouTube style
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(uiState.streamInfo?.title ?: "Loading...", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = if (descExpanded) 10 else 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { descExpanded = !descExpanded })
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${uiState.streamInfo?.formats?.size ?: 0} formats • ${if (uiState.streamInfo?.isLive == true) "LIVE" else "VOD"} • Auto quality",
                            color = Color.Gray, fontSize = 12.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(4.dp)) { Text(uiState.selectedQuality, color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) }
                    }
                }

                // YouTube transport bar - custom Slider with red progress
                Column(Modifier.padding(horizontal = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { pm.seekBack() }, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Replay10, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                        IconButton(
                            onClick = { if (isPlaying) pm.pause() else pm.resume() },
                            modifier = Modifier.size(42.dp).clip(CircleShape).background(Color.White)
                        ) { Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(28.dp)) }
                        IconButton(onClick = { pm.seekForward() }, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Forward10, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                        Spacer(Modifier.width(4.dp))
                        Text(formatMs(if (isDragging) (sliderPos * dur).toLong() else pos), color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = sliderPos,
                            onValueChange = { isDragging = true; sliderPos = it },
                            onValueChangeFinished = { pm.seekTo((sliderPos * dur).toLong()); isDragging = false },
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(activeTrackColor = MaterialTheme.colorScheme.primary, inactiveTrackColor = Color(0xFF555555), thumbColor = MaterialTheme.colorScheme.primary)
                        )
                        Text(formatMs(dur), color = Color.White, fontSize = 12.sp)
                    }
                }

                Divider(color = Color(0xFF222222), thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))

                // Channel row - YouTube style
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Text((uiState.streamInfo?.author?.firstOrNull()?.toString() ?: "T").uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(uiState.streamInfo?.author ?: "Unknown channel", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                        Text("1.2M subscribers", color = Color.Gray, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { isSubscribed = !isSubscribed },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isSubscribed) MaterialTheme.colorScheme.surfaceVariant else Color.White, contentColor = if (isSubscribed) Color.White else Color.Black),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) { Text(if (isSubscribed) "Subscribed" else "Subscribe", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    IconButton(onClick = { }) { Icon(Icons.Default.NotificationsNone, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                }

                // Action bar - like YouTube
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionChip(icon = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp, label = "12K", selected = isLiked, onClick = { isLiked = !isLiked; if (isLiked) isDisliked = false })
                    ActionChip(icon = if (isDisliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown, label = "", selected = isDisliked, onClick = { isDisliked = !isDisliked; if (isDisliked) isLiked = false })
                    ActionChip(icon = Icons.Default.Share, label = "Share", onClick = {
                        try {
                            val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_SUBJECT, uiState.streamInfo?.title ?: "Check this video")
                                putExtra(android.content.Intent.EXTRA_TEXT, "https://youtube.com/watch?v=$videoId — ${uiState.streamInfo?.title ?: ""}")
                            }
                            context.startActivity(android.content.Intent.createChooser(share, "Share video"))
                        } catch (_: Exception) {}
                    })
                    ActionChip(icon = Icons.Default.Download, label = "Download", onClick = { if (uiState.streamInfo != null) showDownloadSheet = true })
                    ActionChip(icon = if (isSaved) Icons.Filled.Bookmark else Icons.Default.BookmarkBorder, label = if (isSaved) "Saved" else "Save", selected = isSaved, onClick = {
                        val s = uiState.streamInfo ?: return@ActionChip
                        isSaved = !isSaved
                        scope.launch {
                            try {
                                val item = com.tubeview.model.VideoItem(
                                    videoId = s.videoId,
                                    title = s.title,
                                    channelName = s.author,
                                    thumbnailUrl = "https://img.youtube.com/vi/${s.videoId}/hqdefault.jpg"
                                )
                                store.toggleFavorite(item)
                            } catch (_: Exception) {}
                        }
                    })
                    ActionChip(icon = Icons.Default.MoreHoriz, label = "", onClick = { showQualitySheet = true })
                }

                // Description box - YouTube style
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(12.dp)).clickable { descExpanded = !descExpanded },
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("215K views  •  2 days ago", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Spacer(Modifier.weight(1f))
                            Icon(if (descExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (descExpanded) "Description: ${uiState.streamInfo?.title ?: ""}\n\nChannel: ${uiState.streamInfo?.author}\nVideo ID: $videoId\nFormats: ${uiState.streamInfo?.formats?.size} • HLS: ${uiState.streamInfo?.hlsUrl != null}\n\nTap to collapse" else "Tap to expand description...",
                            color = Color.Gray, fontSize = 13.sp, maxLines = if (descExpanded) 20 else 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Quality / Speed quick row
                Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(onClick = { showQualitySheet = true }, label = { Text("${uiState.selectedQuality} • ${playbackSpeed}x") }, leadingIcon = { Icon(Icons.Default.Settings, null, modifier = Modifier.size(16.dp)) }, colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, labelColor = Color.White, leadingIconContentColor = Color.White))
                    AssistChip(onClick = { pm.seekBack(15000) }, label = { Text("15s back") }, colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, labelColor = Color.White))
                    AssistChip(onClick = { /* theatre mode - just toggle fullscreen hint */ isFullscreen = true }, label = { Text("Theatre") }, leadingIcon = { Icon(Icons.Default.Crop169, null, modifier = Modifier.size(16.dp)) }, colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, labelColor = Color.White, leadingIconContentColor = Color.White))
                }

                if (uiState.error != null && uiState.streamInfo != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.padding(horizontal = 12.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF3B1F1F)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WarningAmber, null, tint = Color(0xFFFF6B6B))
                        Spacer(Modifier.width(8.dp))
                        Text(uiState.error!!, color = Color(0xFFFF6B6B), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.retry() }) { Text("Refresh", color = Color.White) }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Divider(color = Color(0xFF222222))
                // Comments placeholder - YouTube style
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Comments", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("1.2K", color = Color.Gray, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).fillMaxWidth().padding(10.dp)) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF555555)))
                        Spacer(Modifier.width(8.dp))
                        Text("Add a comment...", color = Color.Gray, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    repeat(2) { idx ->
                        Row(Modifier.padding(vertical = 6.dp)) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0xFF444444)))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("@user${idx + 1}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.width(6.dp))
                                    Text("2h ago", color = Color.Gray, fontSize = 11.sp)
                                }
                                Text("Great video! Thanks for sharing.", color = Color.White, fontSize = 13.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                    Icon(Icons.Outlined.ThumbUp, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("234", color = Color.Gray, fontSize = 11.sp)
                                    Spacer(Modifier.width(12.dp))
                                    Icon(Icons.Outlined.ThumbDown, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ActionChip(icon: ImageVector, label: String, selected: Boolean = false, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Color.White else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (selected) Color.Black else Color.White, modifier = Modifier.size(18.dp))
            if (label.isNotEmpty()) { Spacer(Modifier.width(6.dp)); Text(label, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

private fun formatMs(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = (ms / 1000) % 60
    val m = (ms / 1000 / 60) % 60
    val h = ms / 1000 / 3600
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}
