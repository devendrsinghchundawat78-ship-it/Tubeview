package com.tubeview.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeview.data.local.AccountStore
import com.tubeview.data.local.LibraryStore
import com.tubeview.model.VideoItem
import com.tubeview.ui.components.VideoCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onVideoClick: (String) -> Unit,
    onSubscriptionsClick: () -> Unit = {},
    initialTab: Int = 0
) {
    val context = LocalContext.current
    val store = remember { LibraryStore(context) }
    val accountStore = remember { AccountStore(context) }
    val scope = rememberCoroutineScope()
    val history by store.historyFlow().collectAsState(initial = emptyList())
    val favorites by store.favoritesFlow().collectAsState(initial = emptyList())
    val isLoggedIn by accountStore.isLoggedInFlow().collectAsState(initial = false)
    var tab by remember { mutableStateOf(initialTab) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Library", color = Color.White) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            // Subscriptions shortcut (only when signed in)
            if (isLoggedIn) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clickable { onSubscriptionsClick() }
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Subscriptions, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Subscriptions", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), fontSize = 14.sp)
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                    }
                }
            }
            TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.surface, contentColor = Color.White) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("History") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Favorites") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Continue") })
            }
            val list = when (tab) {
                0 -> history
                1 -> favorites
                else -> history.filter { true } // continue watching = history with position; simplified
            }
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    Text(
                        when (tab) {
                            0 -> "No watch history yet. Videos you watch appear here. Stream URLs are never stored."
                            1 -> "No favorites yet. Tap heart on videos to save."
                            else -> "No continue watching items."
                        }, color = Color.Gray
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list) { item ->
                        VideoCard(item = item, onClick = { onVideoClick(item.videoId) })
                        Divider(color = Color(0xFF222222), thickness = 0.5.dp)
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { scope.launch { if (tab == 0) store.clearHistory() else store.clearFavorites() } }) { Text("Clear") }
                        }
                    }
                }
            }
        }
    }
}
