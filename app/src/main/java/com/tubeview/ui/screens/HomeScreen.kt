package com.tubeview.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tubeview.data.local.AppMode
import com.tubeview.model.VideoCategory
import com.tubeview.ui.components.TubeViewTopBarWithSwitcher
import com.tubeview.ui.components.VideoCard
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(),
    appMode: AppMode = AppMode.VIDEO,
    onModeChange: (AppMode) -> Unit = {},
    onVideoClick: (String) -> Unit,
    onSearchClick: () -> Unit,
    onChromeVisibilityChange: (Boolean) -> Unit = {} // false = hide top/bottom chrome
) {
    val uiState by viewModel.uiState.collectAsState()
    val selected by viewModel.selectedCategory.collectAsState()
    val listState = rememberLazyListState()

    // --- Full-screen feel: hide top bar + bottom bar while scrolling down ---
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
                // Only notify when the direction actually flips
                if (scrollingDown != chromeHidden) {
                    chromeHidden = scrollingDown
                    onChromeVisibilityChange(!chromeHidden)
                }
            }
    }

    // --- Infinite scroll: load more when near the bottom ---
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = listState.layoutInfo.totalItemsCount
            lastVisible >= total - 3 && uiState.continuation != null && !uiState.isLoading
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(Modifier.height(if (chromeHidden) 0.dp else 56.dp))
            Surface(color = MaterialTheme.colorScheme.background.copy(alpha = 0.92f), modifier = Modifier.fillMaxWidth()) {
                LazyRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoCategory.values()) { cat ->
                        FilterChip(
                            selected = selected == cat,
                            onClick = { viewModel.selectCategory(cat) },
                            label = { Text(cat.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color.White, selectedLabelColor = Color.Black,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant, labelColor = Color.White
                            )
                        )
                    }
                }
            }

            when {
                uiState.isLoading && uiState.videos.isEmpty() -> {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) { items(6) { Box(modifier = Modifier.fillMaxWidth().height(220.dp).padding(8.dp)) { CircularProgressIndicator(modifier = Modifier.size(32.dp)) } } }
                }
                uiState.error != null && uiState.videos.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                        Column {
                            Text("Failed to load: ${uiState.error}", color = Color.White)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { viewModel.refresh() }) { Text("Retry") }
                        }
                    }
                }
                uiState.videos.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No videos found", color = Color.Gray)
                    }
                }
                else -> {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(uiState.videos) { video ->
                            VideoCard(item = video, onClick = { onVideoClick(video.videoId) })
                            Divider(color = Color(0xFF222222), thickness = 0.5.dp)
                        }
                        item {
                            if (uiState.isLoading) {
                                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            } else if (uiState.error != null) {
                                Text(uiState.error!!, color = Color.Gray, modifier = Modifier.padding(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Transparent blur top bar with mode switcher — slides away when scrolling down
        AnimatedVisibility(
            visible = !chromeHidden,
            enter = slideInVertically { -it },
            exit = slideOutVertically { -it },
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().height(56.dp)
                    .background(Brush.verticalGradient(colors = listOf(MaterialTheme.colorScheme.background.copy(alpha = 0.88f), MaterialTheme.colorScheme.background.copy(alpha = 0.0f))))
            ) {
                Box(modifier = Modifier.matchParentSize().clip(RoundedCornerShape(0.dp)).background(Color.White.copy(alpha = 0.03f)).blur(16.dp))
                TubeViewTopBarWithSwitcher(currentMode = appMode, onModeChange = onModeChange, onSearchClick = onSearchClick)
            }
        }
    }
}
