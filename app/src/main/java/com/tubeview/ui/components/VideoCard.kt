package com.tubeview.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tubeview.model.VideoItem

@Composable
fun VideoCard(item: VideoItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clickable(onClick = onClick).padding(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f/9f).clip(RoundedCornerShape(12.dp))) {
            AsyncImage(model = item.thumbnailUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            item.durationText?.let {
                Surface(color = Color.Black.copy(0.75f), shape = RoundedCornerShape(4.dp), modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)) {
                    Text(it, color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, color = Color.White)
        Spacer(Modifier.height(2.dp))
        Text(item.channelName, maxLines = 1, style = MaterialTheme.typography.bodySmall, color = Color(0xFFAAAAAA))
        Row(verticalAlignment = Alignment.CenterVertically) {
            item.viewCountText?.let { Text(it, fontSize = 12.sp, color = Color(0xFFAAAAAA)) }
            if (item.publishedText != null && item.viewCountText != null) Text(" • ", color = Color(0xFFAAAAAA), fontSize = 12.sp)
            item.publishedText?.let { Text(it, fontSize = 12.sp, color = Color(0xFFAAAAAA)) }
        }
    }
}

@Composable
fun SearchVideoCard(item: VideoItem, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(8.dp)) {
        Box(modifier = Modifier.width(168.dp).aspectRatio(16f/9f).clip(RoundedCornerShape(10.dp))) {
            AsyncImage(model = item.thumbnailUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            item.durationText?.let {
                Surface(color = Color.Black.copy(0.75f), shape = RoundedCornerShape(4.dp), modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
                    Text(it, color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                }
            }
        }
        Column(modifier = Modifier.padding(start = 10.dp).weight(1f)) {
            Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Text(item.channelName, fontSize = 12.sp, color = Color(0xFFAAAAAA))
            Row { item.viewCountText?.let { Text(it, fontSize = 12.sp, color = Color(0xFFAAAAAA)) }
                if (item.viewCountText != null && item.publishedText != null) Text(" • ", fontSize=12.sp, color=Color(0xFFAAAAAA))
                item.publishedText?.let { Text(it, fontSize=12.sp, color=Color(0xFFAAAAAA)) }
            }
        }
    }
}

@Composable
fun SkeletonCard() {
    Column(modifier = Modifier.padding(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f/9f).clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth(0.8f).height(14.dp).clip(RoundedCornerShape(4.dp)))
    }
}
