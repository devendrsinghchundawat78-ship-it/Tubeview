package com.tubeview.ui.screens.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.tubeview.ui.screens.PlayerViewModel
import com.tubeview.ui.screens.PlayerViewModelFactory

@Composable
fun MusicPlayerScreen(
    videoId: String,
    onBack: () -> Unit,
    viewModel: PlayerViewModel = viewModel(factory = PlayerViewModelFactory(videoId))
) {
    val uiState by viewModel.uiState.collectAsState()
    val pm = viewModel.playerManager
    val isPlaying by pm.isPlaying.collectAsState()
    val pos by pm.currentPosition.collectAsState()
    val dur by pm.duration.collectAsState()

    var sliderPos by remember { mutableStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isLiked by remember { mutableStateOf(false) }
    LaunchedEffect(pos, dur) { if (!isDragging && dur > 0) sliderPos = pos.toFloat() / dur }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
        // Top bar — YouTube Music style: down-chevron, "Now Playing", like + queue + more
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White) }
            Spacer(Modifier.weight(1f))
            Text("Now Playing", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { isLiked = !isLiked }) {
                Icon(
                    if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else Color.White
                )
            }
            IconButton(onClick = {}) { Icon(Icons.Default.QueueMusic, contentDescription = "Queue", tint = Color.White) }
            IconButton(onClick = {}) { Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Color.White) }
        }
        Spacer(Modifier.height(24.dp))
        // Artwork - YouTube Music style large square
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.streamInfo != null) {
                AsyncImage(model = "https://img.youtube.com/vi/$videoId/maxresdefault.jpg", contentDescription = null, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Default.MusicNote, null, tint = Color.Gray, modifier = Modifier.size(80.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(uiState.streamInfo?.title ?: "Loading...", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 2)
        Text(uiState.streamInfo?.author ?: "", color = Color.Gray, fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))
        // Slider
        Column {
            Slider(
                value = sliderPos,
                onValueChange = { isDragging = true; sliderPos = it },
                onValueChangeFinished = { pm.seekTo((sliderPos * dur).toLong()); isDragging = false },
                colors = SliderDefaults.colors(activeTrackColor = Color.White, inactiveTrackColor = Color(0xFF555555), thumbColor = Color.White)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(if (isDragging) (sliderPos * dur).toLong() else pos), color = Color.Gray, fontSize = 11.sp)
                Text(formatMs(dur), color = Color.Gray, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        // Controls - YouTube Music style
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceAround) {
            IconButton(onClick = {}) { Icon(Icons.Default.Shuffle, null, tint = Color.Gray) }
            IconButton(onClick = { pm.seekBack(10000) }) { Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
            IconButton(onClick = { if (isPlaying) pm.pause() else pm.resume() }, modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White)) {
                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = { pm.seekForward(10000) }) { Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
            IconButton(onClick = {}) { Icon(Icons.Default.Repeat, null, tint = Color.Gray) }
        }
        Spacer(Modifier.height(16.dp))
        // BG play indicator
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp)) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Headset, null, tint = Color(0xFF1DB954), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Background play enabled", color = Color.Gray, fontSize = 11.sp)
                Spacer(Modifier.width(6.dp))
                Text("• Premium", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = (ms / 1000) % 60
    val m = (ms / 1000 / 60) % 60
    val h = ms / 1000 / 3600
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}
