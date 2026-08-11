package com.tubeview.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeview.data.local.AccountStore
import com.tubeview.data.repository.YouTubeRepository
import com.tubeview.model.VideoItem
import com.tubeview.ui.components.VideoCard

data class SubsUiState(
    val videos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

/**
 * Signed-in subscriptions feed (browseId FEsubscriptions).
 * Shows a sign-in prompt when no account is signed in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    onVideoClick: (String) -> Unit,
    onBack: () -> Unit,
    onLoginClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val accountStore = remember { AccountStore(context) }
    val isLoggedIn by accountStore.isLoggedInFlow().collectAsState(initial = false)
    val repo = remember { YouTubeRepository() }
    var state by remember { mutableStateOf(SubsUiState()) }

    LaunchedEffect(Unit) {
        if (!isLoggedIn) {
            state = SubsUiState(isLoading = false, error = "Sign in required")
            return@LaunchedEffect
        }
        val res = repo.getSubscriptions()
        res.onSuccess { videos -> state = SubsUiState(videos = videos, isLoading = false) }
            .onFailure { e -> state = SubsUiState(isLoading = false, error = e.message ?: "Failed to load subscriptions") }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) } },
                title = { Text("Subscriptions", color = Color.White) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.isLoading && state.videos.isEmpty() ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

                !isLoggedIn ->
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(androidx.compose.material.icons.Icons.Default.Subscriptions, null, tint = Color.Gray, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Sign in to see your subscriptions", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Your subscribed channels' latest videos will appear here.", color = Color.Gray, fontSize = 12.sp)
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = onLoginClick,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            shape = RoundedCornerShape(24.dp)
                        ) { Text("Sign in") }
                    }

                state.error != null && state.videos.isEmpty() ->
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Couldn't load subscriptions", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("${state.error}\n\nTry again or check your connection.", color = Color.Gray, fontSize = 12.sp)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { onBack() }) { Text("Back") }
                    }

                state.videos.isEmpty() ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No videos from your subscriptions yet.", color = Color.Gray)
                    }

                else ->
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(state.videos) { video ->
                            VideoCard(item = video, onClick = { onVideoClick(video.videoId) })
                            Divider(color = Color(0xFF222222), thickness = 0.5.dp)
                        }
                    }
            }
        }
    }
}
