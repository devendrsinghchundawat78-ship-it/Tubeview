package com.tubeview.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tubeview.data.local.ShortsFeedCache
import com.tubeview.data.repository.YouTubeRepository
import com.tubeview.model.VideoItem
import kotlinx.coroutines.flow.distinctUntilChanged

data class ShortsUiState(
    val videos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

/**
 * Shorts tab — loads real Shorts from the Shorts search feed and shows them
 * as vertical 9:16 cards. Tapping a Short opens the player.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsScreen(
    onVideoClick: (String) -> Unit,
    onChromeVisibilityChange: (Boolean) -> Unit = {}
) {
    val repo = remember { YouTubeRepository() }
    var state by remember { mutableStateOf(ShortsUiState()) }
    val listState = rememberLazyListState()

    // Full-screen feel: hide top/bottom chrome while scrolling down
    var lastIndex by remember { mutableStateOf(0) }
    var lastOffset by remember { mutableStateOf(0) }
    var chromeHidden by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            info?.index to info?.offset
        }
            .distinctUntilChanged()
            .collect { (index, offset) ->
                val i = index ?: 0
                val o = offset ?: 0
                val scrollingDown = i > lastIndex || (i == lastIndex && o > lastOffset)
                lastIndex = i
                lastOffset = o
                if (scrollingDown != chromeHidden) {
                    chromeHidden = scrollingDown
                    onChromeVisibilityChange(!chromeHidden)
                }
            }
    }

    LaunchedEffect(Unit) {
        val res = repo.getShortsFeed()
        res.onSuccess { videos ->
            ShortsFeedCache.videos = videos
            state = ShortsUiState(videos = videos, isLoading = false)
        }
            .onFailure { e -> state = ShortsUiState(isLoading = false, error = e.message ?: "Failed to load Shorts") }
    }

    Scaffold(
        topBar = {
            AnimatedVisibility(
                visible = !chromeHidden,
                enter = slideInVertically { -it },
                exit = slideOutVertically { -it }
            ) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Shorts", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Icon(androidx.compose.material.icons.Icons.Default.PlayCircleOutline, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.isLoading && state.videos.isEmpty() ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

                state.error != null && state.videos.isEmpty() ->
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Couldn't load Shorts", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(state.error ?: "", color = Color.Gray, fontSize = 12.sp)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { state = ShortsUiState(isLoading = true) }) { Text("Retry") }
                    }

                state.videos.isEmpty() ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No Shorts found", color = Color.Gray)
                    }

                else ->
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                        items(state.videos) { video ->
                            ShortCard(item = video, onClick = { onVideoClick(video.videoId) })
                            Spacer(Modifier.height(12.dp))
                        }
                    }
            }
        }
    }
}

@Composable
private fun ShortCard(item: VideoItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF161616))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .background(Color.Black)
        ) {
            AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            item.durationText?.let {
                Surface(
                    color = Color.Black.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                ) {
                    Text(it, color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                }
            }
            Icon(
                androidx.compose.material.icons.Icons.Default.PlayArrow,
                contentDescription = "Play Short",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.align(Alignment.Center).size(44.dp)
            )
        }
        Column(Modifier.padding(10.dp)) {
            Text(
                item.title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(item.channelName, color = Color.Gray, fontSize = 12.sp, maxLines = 1)
            if (item.viewCountText != null) {
                Text("${item.viewCountText} views", color = Color.Gray, fontSize = 11.sp)
            }
        }
    }
}
