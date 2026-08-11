package com.tubeview.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import com.tubeview.data.local.AppMode

@Composable
fun TubeViewTopBarWithSwitcher(
    currentMode: AppMode,
    onModeChange: (AppMode) -> Unit,
    onSearchClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Title + dropdown arrow
        Row(
            modifier = Modifier.clip(RoundedCornerShape(20.dp))
                .clickable { expanded = true }
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (currentMode == AppMode.VIDEO) "TubeView" else "TubeMusic",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.KeyboardArrowDown,
                contentDescription = "Switch mode",
                tint = Color.White, modifier = Modifier.size(20.dp)
            )
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
            ) {
                // Premium small popup
                Column(Modifier.padding(8.dp)) {
                    Text("Switch to", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.OndemandVideo, null, tint = if (currentMode == AppMode.VIDEO) MaterialTheme.colorScheme.primary else Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("TubeView", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("Videos • Gaming, Vlogs, Tech", color = Color.Gray, fontSize = 11.sp)
                                }
                                if (currentMode == AppMode.VIDEO) { Spacer(Modifier.width(16.dp)); Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
                            }
                        },
                        onClick = { onModeChange(AppMode.VIDEO); expanded = false },
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (currentMode == AppMode.VIDEO) Color.White.copy(0.08f) else Color.Transparent)
                    )
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MusicNote, null, tint = if (currentMode == AppMode.MUSIC) MaterialTheme.colorScheme.primary else Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("TubeMusic", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Spacer(Modifier.width(6.dp))
                                        Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(4.dp)) { Text("PREMIUM", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)) }
                                    }
                                    Text("Music • Songs, Playlists, Library", color = Color.Gray, fontSize = 11.sp)
                                }
                                if (currentMode == AppMode.MUSIC) { Spacer(Modifier.width(16.dp)); Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
                            }
                        },
                        onClick = { onModeChange(AppMode.MUSIC); expanded = false },
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (currentMode == AppMode.MUSIC) Color.White.copy(0.08f) else Color.Transparent)
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearchClick) { Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White) }
        IconButton(onClick = {}) { Icon(Icons.Default.NotificationsNone, null, tint = Color.White) }
        IconButton(onClick = {}) { Icon(Icons.Default.AccountCircle, null, tint = Color.White) }
    }
}
