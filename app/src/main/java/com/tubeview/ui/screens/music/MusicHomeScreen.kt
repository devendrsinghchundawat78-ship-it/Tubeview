package com.tubeview.ui.screens.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.tubeview.ui.screens.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicHomeScreen(
    viewModel: HomeViewModel = viewModel(),
    onSongClick: (String) -> Unit,
    onSearchClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedMood by remember { mutableStateOf("All") }
    val moods = listOf("All", "Workout", "Relax", "Party", "Romance", "Sleep", "Arijit", "Trending")

    LaunchedEffect(selectedMood) {
        // Reuse HomeViewModel but search with music queries
        val q = when (selectedMood) {
            "Arijit" -> "arijit singh"
            "All" -> "trending music"
            else -> "$selectedMood music"
        }
        // Trigger search via viewModel
        viewModel.selectMusicMood(q)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Quick chips like YouTube Music
        LazyRow(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(moods) { mood ->
                FilterChip(
                    selected = selectedMood == mood,
                    onClick = { selectedMood = mood },
                    label = { Text(mood) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color.White, selectedLabelColor = Color.Black,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant, labelColor = Color.White
                    )
                )
            }
        }

        when {
            uiState.isLoading && uiState.videos.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Color.White) }
            uiState.error != null && uiState.videos.isEmpty() -> Column(Modifier.padding(16.dp)) { Text(uiState.error!!, color = Color.White); Button(onClick = { viewModel.refresh() }) { Text("Retry") } }
            else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                item {
                    Text("YouTube Library — Songs for you", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(vertical = 8.dp))
                }
                items(uiState.videos) { video ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onSongClick(video.videoId) }.padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(6.dp))) {
                            AsyncImage(model = video.thumbnailUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(video.title, color = Color.White, fontSize = 13.sp, maxLines = 1)
                            Text(video.channelName + " • ${video.viewCountText ?: ""}", color = Color.Gray, fontSize = 11.sp, maxLines = 1)
                        }
                        IconButton(onClick = {}) { Icon(Icons.Default.MoreVert, null, tint = Color.Gray, modifier = Modifier.size(18.dp)) }
                        IconButton(onClick = { onSongClick(video.videoId) }) { Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
        }
    }
}
