package com.tubeview.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tubeview.ui.components.GlassSearchBar
import com.tubeview.ui.components.SearchVideoCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel = viewModel(),
    onVideoClick: (String) -> Unit,
    onBack: () -> Unit
) {
    val query by viewModel.query.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()

    // Infinite scroll: when the user scrolls near the bottom and there is still a
    // continuation token, load more results automatically.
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

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    // iOS liquid-glass animated search bar, aligned to the end (right)
                    BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        GlassSearchBar(
                            query = query,
                            onQueryChange = { viewModel.onQueryChange(it) },
                            onSearch = { viewModel.search() },
                            maxExpandedWidth = maxWidth,
                            placeholder = "Search YouTube"
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                uiState.isLoading && uiState.results.isEmpty() -> Box(modifier=Modifier.fillMaxSize(), contentAlignment = Alignment.Center){ CircularProgressIndicator() }
                uiState.error != null && uiState.results.isEmpty() -> Column(modifier=Modifier.padding(16.dp)){ Text(uiState.error!!, color=Color.White); Button(onClick={viewModel.search()}){Text("Retry")} }
                uiState.results.isEmpty() && query.isNotBlank() && !uiState.isLoading -> Box(modifier=Modifier.fillMaxSize(), contentAlignment=Alignment.Center){ Text("No results for \"$query\"", color=Color.Gray) }
                uiState.results.isEmpty() -> Box(modifier=Modifier.fillMaxSize(), contentAlignment=Alignment.Center){ Text("Search for videos, e.g. \"minecraft\", \"iPhone review\"", color=Color.Gray, modifier=Modifier.padding(24.dp)) }
                else -> LazyColumn(state = listState, modifier=Modifier.fillMaxSize()){
                    items(uiState.results){ video ->
                        SearchVideoCard(item = video, onClick = { onVideoClick(video.videoId) })
                        Divider(color=MaterialTheme.colorScheme.surfaceVariant, thickness=0.5.dp)
                    }
                    item {
                        if (uiState.isLoading) {
                            Box(modifier=Modifier.fillMaxWidth().padding(16.dp), contentAlignment=Alignment.Center){ CircularProgressIndicator() }
                        }
                    }
                }
            }
        }
    }
}
