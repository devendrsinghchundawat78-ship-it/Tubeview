package com.tubeview.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tubeview.model.VideoCategory

data class ExploreTopic(val category: VideoCategory, val icon: ImageVector)

private val topics = listOf(
    ExploreTopic(VideoCategory.Gaming, Icons.Default.SportsEsports),
    ExploreTopic(VideoCategory.Music, Icons.Default.MusicNote),
    ExploreTopic(VideoCategory.Technology, Icons.Default.Computer),
    ExploreTopic(VideoCategory.Movies, Icons.Default.Movie),
    ExploreTopic(VideoCategory.Sports, Icons.Default.SportsSoccer),
    ExploreTopic(VideoCategory.News, Icons.Default.Newspaper),
    ExploreTopic(VideoCategory.Comedy, Icons.Default.TheaterComedy),
    ExploreTopic(VideoCategory.Education, Icons.Default.School),
    ExploreTopic(VideoCategory.Entertainment, Icons.Default.LiveTv),
    ExploreTopic(VideoCategory.Vlogs, Icons.Default.Videocam),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    onTopicClick: (VideoCategory) -> Unit,
    onVideoClick: (String) -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val selected by viewModel.selectedCategory.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Explore", color = Color.White) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            // Topic grid
            LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(topics) { topic ->
                    Card(
                        modifier = Modifier.fillMaxWidth().height(80.dp).clickable {
                            viewModel.selectCategory(topic.category)
                            onTopicClick(topic.category)
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(topic.icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(topic.category.displayName, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Divider(color = Color(0xFF222222))
            Text("Trending in ${selected.displayName}", color = Color.White, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.titleSmall)
            when {
                uiState.isLoading && uiState.videos.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                uiState.error != null && uiState.videos.isEmpty() -> Column(Modifier.padding(16.dp)) { Text(uiState.error!!, color = Color.White); Button(onClick = { viewModel.refresh() }) { Text("Retry") } }
                else -> {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(uiState.videos) { v ->
                            ListItem(
                                headlineContent = { Text(v.title, color = Color.White, maxLines = 2) },
                                supportingContent = { Text(v.channelName, color = Color.Gray) },
                                leadingContent = {
                                    // thumbnail placeholder uses Coil AsyncImage via VideoCard; keep simple here
                                },
                                modifier = Modifier.clickable { onVideoClick(v.videoId) }
                            )
                            Divider(color = Color(0xFF222222), thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }
}
