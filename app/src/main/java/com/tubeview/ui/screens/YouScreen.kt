package com.tubeview.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeview.data.auth.SessionManager
import com.tubeview.data.local.AccountStore
import kotlinx.coroutines.launch

/**
 * "You" tab — account profile. Sign in / sign out + quick access to History,
 * Favorites, Subscriptions and Settings. Everything here is wired to real actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouScreen(
    onHistory: () -> Unit,
    onFavorites: () -> Unit,
    onSubscriptions: () -> Unit,
    onSettings: () -> Unit,
    onLogin: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accountStore = remember { AccountStore(context) }
    val isLoggedIn by accountStore.isLoggedInFlow().collectAsState(initial = false)

    Scaffold(
        topBar = { TopAppBar(title = { Text("You", color = Color.White) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profile header
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(if (isLoggedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (isLoggedIn) "Signed in to YouTube" else "Not signed in",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            if (isLoggedIn) "Subscriptions & uploads unlocked" else "Sign in to unlock subscriptions, uploads & age-restricted videos",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Sign in / out action
            Button(
                onClick = {
                    if (isLoggedIn) {
                        scope.launch {
                            accountStore.clear()
                            SessionManager.clear()
                        }
                    } else {
                        onLogin()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLoggedIn) MaterialTheme.colorScheme.surfaceVariant else Color.White,
                    contentColor = if (isLoggedIn) Color.White else Color.Black
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text(if (isLoggedIn) "Sign out" else "Sign in", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(4.dp))

            // Quick access
            Text("Library", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(4.dp)) {
                    YouRow(icon = Icons.Default.History, label = "History", onClick = onHistory)
                    YouRow(icon = Icons.Default.Favorite, label = "Favorites", onClick = onFavorites)
                    YouRow(icon = Icons.Default.Subscriptions, label = "Subscriptions", onClick = onSubscriptions)
                }
            }

            Text("Other", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(4.dp)) {
                    YouRow(icon = Icons.Default.Settings, label = "Settings", onClick = onSettings)
                }
            }
        }
    }
}

@Composable
private fun YouRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp))
    }
}
