package com.tubeview.ui.screens.music

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeview.data.local.LibraryStore
import com.tubeview.ui.components.VideoCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicLibraryScreen(onSongClick: (String) -> Unit) {
    val context = LocalContext.current
    val store = remember { LibraryStore(context) }
    val history by store.historyFlow().collectAsState(initial = emptyList())
    val fav by store.favoritesFlow().collectAsState(initial = emptyList())
    var tab by remember { mutableStateOf(0) }

    Column(Modifier.fillMaxSize().padding(4.dp)) {
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background, contentColor = Color.White) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Playlists") }, icon = { Icon(Icons.Default.MusicNote, null, modifier = Modifier.size(16.dp)) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Downloads") }, icon = { Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp)) })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Fav") }, icon = { Icon(Icons.Default.Favorite, null, modifier = Modifier.size(16.dp)) })
        }
        when (tab) {
            0 -> {
                // Playlists - from history grouped
                if (history.isEmpty()) Box(Modifier.fillMaxSize().padding(24.dp)) { Text("No playlists yet. Create from songs.", color = Color.Gray) }
                else LazyColumn {
                    item { ListItem(headlineContent = { Text("Liked Songs", color = Color.White, fontWeight = FontWeight.Bold) }, supportingContent = { Text("${fav.size} songs", color = Color.Gray) }, leadingContent = { Icon(Icons.Default.Favorite, null, tint = MaterialTheme.colorScheme.primary) }) ; Divider(color = Color(0xFF222222)) }
                    items(history.take(20)) { VideoCard(item = it, onClick = { onSongClick(it.videoId) }) }
                }
            }
            1 -> {
                // Downloads - show files in Downloads/TubeView
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Text("Downloads stored in Downloads/TubeView", color = Color.Gray, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    if (history.isEmpty()) Text("No downloads yet. Use Download button in player.", color = Color.Gray)
                    else LazyColumn { items(history) { VideoCard(item = it, onClick = { onSongClick(it.videoId) }) } }
                }
            }
            2 -> {
                if (fav.isEmpty()) Box(Modifier.fillMaxSize().padding(24.dp)) { Text("No favorites. Tap heart on songs.", color = Color.Gray) }
                else LazyColumn { items(fav) { VideoCard(item = it, onClick = { onSongClick(it.videoId) }) } }
            }
        }
    }
}
