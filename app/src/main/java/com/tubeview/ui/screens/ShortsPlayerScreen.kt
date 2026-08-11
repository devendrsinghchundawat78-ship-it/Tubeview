package com.tubeview.ui.screens

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * Full-screen Shorts player with an Instagram-Reels-style UI:
 *  - vertical swipe (up = next, down = previous)
 *  - right rail: gradient-ring avatar + follow, like ♥ (count), comment (count),
 *    share, more — icons with counts, no labels
 *  - bottom: username (bold), caption, animated "original sound" row
 *  - tap video toggles play/pause, double-tap right/left not used (swipe nav)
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
                    ReelsPage(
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
private fun ReelsPage(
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
    var isFollowing by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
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

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                if (streamInfo != null) {
                    if (isPlaying) { pm.pause(); isPlaying = false } else { pm.resume(); isPlaying = true }
                }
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

        // ---- right rail — Instagram Reels style (icons + counts, no labels) ----
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 10.dp).navigationBarsPadding().padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Profile: gradient ring + follow
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFF58529), Color(0xFFFF0000), Color(0xFF833AB4))
                            )
                        )
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(Color.Black)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.channelName.firstOrNull()?.uppercase() ?: "T", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(4.dp))
                // Follow button (red +, becomes check when following)
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (isFollowing) Color.Transparent else Color(0xFFFF0000))
                        .border(1.dp, if (isFollowing) Color.White.copy(alpha = 0.8f) else Color.Transparent, CircleShape)
                        .clickable { isFollowing = !isFollowing },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isFollowing) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = "Follow",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            ReelIcon(icon = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, count = formatCount(if (isLiked) likeCount + 1 else likeCount), tint = if (isLiked) Color(0xFFFF0000) else Color.White) {
                isLiked = !isLiked
                if (isLiked) isDisliked = false
            }
            ReelIcon(icon = Icons.Default.ChatBubbleOutline, count = formatCount(commentCount), tint = Color.White) { onShare(item) }
            ReelIcon(icon = Icons.Default.Share, count = "Share", tint = Color.White) { onShare(item) }
            ReelIcon(icon = Icons.Default.MoreVert, count = "", tint = Color.White) { onShare(item) }
        }

        // ---- bottom: username + caption + audio (Reels style) ----
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 76.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "original sound · ${item.channelName}",
                    color = Color.White,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReelIcon(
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
