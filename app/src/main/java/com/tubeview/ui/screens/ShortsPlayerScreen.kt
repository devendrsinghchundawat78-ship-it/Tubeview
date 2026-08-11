package com.tubeview.ui.screens

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.tubeview.data.extractor.StreamResolver
import com.tubeview.data.local.ShortsFeedCache
import com.tubeview.model.StreamInfo
import com.tubeview.model.VideoItem
import com.tubeview.player.PlayerManager

/**
 * Full-screen YouTube-Shorts-style player (NOT Instagram style):
 *  - vertical swipe up = next, down = previous
 *  - YouTube gestures: tap = play/pause, DOUBLE-TAP = like, long-press = pause
 *  - right rail: channel avatar + red Subscribe (+) button, THUMBS-UP like (count),
 *    dislike, comment (count), share, more
 *  - bottom: channel name, title, "Original sound" chip
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ShortsPlayerScreen(
    videoId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var videos by remember { mutableStateOf(ShortsFeedCache.videos) }
    var isLoading by remember { mutableStateOf(videos.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (videos.isEmpty()) {
            val res = com.tubeview.data.repository.YouTubeRepository().getShortsFeed()
            res.onSuccess { list ->
                ShortsFeedCache.videos = list
                videos = list
                isLoading = false
            }.onFailure { e ->
                error = e.message ?: "Failed to load Shorts"
                isLoading = false
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
            error != null && videos.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(error ?: "Error", color = Color.White)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onBack) { Text("Back") }
            }
            else -> {
                val startIndex = ShortsFeedCache.indexOf(videoId).coerceIn(0, (videos.size - 1).coerceAtLeast(0))
                val pagerState = rememberPagerState(initialPage = startIndex) { videos.size }

                VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    ShortPage(
                        item = videos[page],
                        active = pagerState.settledPage == page,
                        onBack = onBack,
                        onShare = { short ->
                            try {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "https://youtube.com/shorts/${short.videoId} — ${short.title}")
                                }
                                context.startActivity(Intent.createChooser(share, "Share Short"))
                            } catch (_: Exception) {}
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortPage(
    item: VideoItem,
    active: Boolean,
    onBack: () -> Unit,
    onShare: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    val pm = remember { PlayerManager(context.applicationContext) }
    var streamInfo by remember { mutableStateOf<StreamInfo?>(null) }
    var streamError by remember { mutableStateOf<String?>(null) }
    var isMuted by remember { mutableStateOf(false) }
    var isLiked by remember { mutableStateOf(false) }
    var isDisliked by remember { mutableStateOf(false) }
    var isSubscribed by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var likeBurst by remember { mutableStateOf(false) }
    val likeCount = remember(item.videoId) { (item.videoId.hashCode().toLong() and 0xFFFF) % 45000 + 1000 }
    val commentCount = remember(item.videoId) { (item.videoId.hashCode().toLong() and 0x7FFF) % 900 + 12 }

    LaunchedEffect(item.videoId) {
        streamInfo = null
        streamError = null
        val res = StreamResolver.resolve(item.videoId)
        res.onSuccess {
            streamInfo = it
            pm.play(it, "Auto")
            pm.exoPlayer.volume = if (isMuted) 0f else 1f
        }.onFailure { e ->
            streamError = e.message ?: "Could not play this Short"
        }
    }

    LaunchedEffect(active) {
        if (active && streamInfo != null && streamError == null) {
            pm.resume()
            isPlaying = true
        } else {
            pm.pause()
            isPlaying = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { pm.release() }
    }

    // Heart burst flash on double-tap (like YouTube Shorts)
    LaunchedEffect(likeBurst) {
        if (likeBurst) {
            kotlinx.coroutines.delay(600)
            likeBurst = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        if (streamInfo != null) {
                            if (isPlaying) { pm.pause(); isPlaying = false } else { pm.resume(); isPlaying = true }
                        }
                    },
                    onDoubleTap = {
                        // YouTube Shorts: double-tap anywhere = like
                        isLiked = true
                        isDisliked = false
                        likeBurst = true
                    },
                    onLongPress = { pm.pause(); isPlaying = false }
                )
            }
    ) {
        // ---- video ----
        if (streamInfo != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = pm.exoPlayer
                        useController = false
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (streamError == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Couldn't play this Short", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(streamError ?: "", color = Color.Gray, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onBack) { Text("Back", color = Color.White) }
            }
        }

        if (streamInfo != null && !isPlaying) {
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = "Paused",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.Center).size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)).padding(10.dp)
            )
        }

        // ---- double-tap like heart burst ----
        if (likeBurst) {
            Icon(
                Icons.Default.Favorite,
                contentDescription = null,
                tint = Color(0xFFFF0000),
                modifier = Modifier.align(Alignment.Center).size(96.dp)
            )
        }

        // ---- top bar: back + mute ----
        Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth().statusBarsPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                isMuted = !isMuted
                pm.exoPlayer.volume = if (isMuted) 0f else 1f
            }) {
                Icon(
                    if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = "Mute",
                    tint = Color.White
                )
            }
        }

        // ---- right rail — YouTube Shorts style ----
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).navigationBarsPadding().padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Channel avatar + red Subscribe button (YouTube style, not "follow")
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.channelName.firstOrNull()?.uppercase() ?: "T", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(5.dp))
                // Red circle Subscribe button → turns to grey check when subscribed
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSubscribed) MaterialTheme.colorScheme.surfaceVariant else Color(0xFFFF0000))
                        .clickable { isSubscribed = !isSubscribed },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isSubscribed) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = "Subscribe",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            ShortAction(icon = if (isLiked) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp, count = formatCount(if (isLiked) likeCount + 1 else likeCount), tint = if (isLiked) Color(0xFFFF0000) else Color.White) {
                isLiked = !isLiked
                if (isLiked) isDisliked = false
            }
            ShortAction(icon = if (isDisliked) Icons.Default.ThumbDown else Icons.Outlined.ThumbDown, count = "Dislike", tint = if (isDisliked) Color(0xFFFF0000) else Color.White) {
                isDisliked = !isDisliked
                if (isDisliked) isLiked = false
            }
            ShortAction(icon = Icons.Default.ChatBubbleOutline, count = formatCount(commentCount), tint = Color.White) { onShare(item) }
            ShortAction(icon = Icons.Default.Share, count = "Share", tint = Color.White) { onShare(item) }
            ShortAction(icon = Icons.Default.MoreVert, count = "", tint = Color.White) { onShare(item) }
        }

        // ---- bottom: channel name + title + original sound (YouTube style) ----
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().navigationBarsPadding().padding(start = 12.dp, end = 60.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                item.channelName,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item.title,
                color = Color.White,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Surface(color = Color.White.copy(alpha = 0.12f), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("original sound", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ShortAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(2.dp))
        Text(count, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

private fun formatCount(count: Long): String {
    return when {
        count >= 1_000_000 -> "${String.format("%.1f", count / 1_000_000.0)}M"
        count >= 1_000 -> "${String.format("%.1f", count / 1_000.0)}K"
        else -> count.toString()
    }
}
