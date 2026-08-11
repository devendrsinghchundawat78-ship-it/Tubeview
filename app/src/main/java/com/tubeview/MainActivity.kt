package com.tubeview
import kotlinx.coroutines.launch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tubeview.data.auth.SessionManager
import com.tubeview.data.local.AccountStore
import com.tubeview.data.local.AppMode
import com.tubeview.data.local.AppModeStore
import com.tubeview.data.local.ThemeStore
import com.tubeview.ui.screens.*
import com.tubeview.ui.screens.music.MusicHomeScreen
import com.tubeview.ui.screens.music.MusicLibraryScreen
import com.tubeview.ui.screens.music.MusicPlayerScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val themeStore = remember { ThemeStore(applicationContext) }
            val modeStore = remember { AppModeStore(applicationContext) }
            val accountStore = remember { AccountStore(applicationContext) }
            val appTheme by themeStore.appTheme.collectAsState(initial = com.tubeview.data.local.AppTheme.Dark)
            val dynamicEnabled by themeStore.dynamicEnabled.collectAsState(initial = false)
            val appMode by modeStore.mode.collectAsState(initial = AppMode.VIDEO)
            com.tubeview.ui.theme.TubeViewTheme(appTheme = appTheme, dynamicEnabled = dynamicEnabled) {
                val prefs = remember { getSharedPreferences("tubeview_prefs", MODE_PRIVATE) }
                var showIntro by remember { mutableStateOf(!prefs.getBoolean("intro_seen", false)) }
                if (showIntro) {
                    IntroScreen(onFinish = { prefs.edit().putBoolean("intro_seen", true).apply(); showIntro = false })
                } else {
                    val nav = rememberNavController()
                val scope = rememberCoroutineScope()
                var selectedTab by remember { mutableStateOf(0) }
                val videoTabs = listOf("home", "shorts", "upload", "subscriptions", "you")
                val musicTabs = listOf("music_home", "search", "music_library", "settings")
                val tabs = if (appMode == AppMode.VIDEO) videoTabs else musicTabs
                var dragOffset by remember { mutableStateOf(0f) }
                var chromeVisible by remember { mutableStateOf(true) }

                // Tab navigation helper — also brings the bottom bar back after scrolling
                val goToTab: (Int, String, Boolean) -> Unit = { idx, route, toHome ->
                    chromeVisible = true
                    selectedTab = idx
                    nav.navigate(route) {
                        if (toHome) popUpTo("home") { inclusive = false }
                        launchSingleTop = true
                    }
                }

                // Restore signed-in YouTube session from persisted cookies (if any)
                LaunchedEffect(Unit) {
                    SessionManager.update(accountStore.loadCookies())
                }

                Scaffold(
                    containerColor = Color(0xFF0F0F0F),
                    bottomBar = {
                        AnimatedVisibility(
                            visible = chromeVisible,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).navigationBarsPadding(),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth().height(64.dp).shadow(12.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)),
                                color = Color(0xFF1C1C1E).copy(alpha = 0.92f), shape = RoundedCornerShape(24.dp), tonalElevation = 0.dp
                            ) {
                                Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.04f)).blur(12.dp))
                                Row(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceAround) {
                                    if (appMode == AppMode.VIDEO) {
                                        FloatingNavItem(selected = selectedTab == 0, icon = Icons.Default.Home, label = "Home", onClick = { goToTab(0, "home", true) })
                                        FloatingNavItem(selected = selectedTab == 1, icon = Icons.Default.PlayCircleOutline, label = "Shorts", onClick = { goToTab(1, "shorts", false) })
                                        CreateNavItem(selected = selectedTab == 2, onClick = { goToTab(2, "upload", false) })
                                        FloatingNavItem(selected = selectedTab == 3, icon = Icons.Default.Subscriptions, label = "Subscriptions", onClick = { goToTab(3, "subscriptions", false) })
                                        FloatingNavItem(selected = selectedTab == 4, icon = Icons.Default.AccountCircle, label = "You", onClick = { goToTab(4, "you", false) })
                                    } else {
                                        FloatingNavItem(selected = selectedTab == 0, icon = Icons.Default.Home, label = "Home", onClick = { goToTab(0, "music_home", false) })
                                        FloatingNavItem(selected = selectedTab == 1, icon = Icons.Default.Search, label = "Search", onClick = { goToTab(1, "search", false) })
                                        FloatingNavItem(selected = selectedTab == 2, icon = Icons.Default.MusicNote, label = "Library", onClick = { goToTab(2, "music_library", false) })
                                        FloatingNavItem(selected = selectedTab == 3, icon = Icons.Default.Settings, label = "Settings", onClick = { goToTab(3, "settings", false) })
                                    }
                                }
                            }
                        }
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.padding(padding).fillMaxSize().pointerInput(selectedTab, appMode) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                when {
                                    dragOffset < -80 && selectedTab < tabs.size - 1 -> { chromeVisible = true; selectedTab += 1; nav.navigate(tabs[selectedTab]) { launchSingleTop = true } }
                                    dragOffset > 80 && selectedTab > 0 -> { chromeVisible = true; selectedTab -= 1; nav.navigate(tabs[selectedTab]) { launchSingleTop = true } }
                                }
                                dragOffset = 0f
                            },
                            onHorizontalDrag = { _, dragAmount -> dragOffset += dragAmount }
                        )
                    }) {
                        NavHost(navController = nav, startDestination = "home") {
                            composable("home") {
                                HomeScreen(appMode = appMode, onModeChange = { newMode -> scope.launch { modeStore.setMode(newMode); selectedTab = 0; chromeVisible = true; nav.navigate(if (newMode == AppMode.VIDEO) "home" else "music_home") { launchSingleTop = true } } }, onVideoClick = { id -> nav.navigate("player/$id") }, onSearchClick = { nav.navigate("search") }, onChromeVisibilityChange = { chromeVisible = it })
                            }
                            composable("music_home") {
                                MusicHomeScreen(onSongClick = { id -> nav.navigate("music_player/$id") }, onSearchClick = { nav.navigate("search") })
                            }
                            composable("shorts") { ShortsScreen(onVideoClick = { id -> nav.navigate("player/$id") }, onChromeVisibilityChange = { chromeVisible = it }) }
                            composable("upload") { UploadScreen(onBack = { nav.popBackStack() }, onLoginClick = { nav.navigate("login") }) }
                            composable("explore") { ExploreScreen(onTopicClick = {}, onVideoClick = { id -> nav.navigate("player/$id") }) }
                            composable("search") { SearchScreen(onVideoClick = { id ->
                                if (appMode == AppMode.MUSIC) nav.navigate("music_player/$id") else nav.navigate("player/$id")
                            }, onBack = { nav.popBackStack() }) }
                            composable("you") { YouScreen(onHistory = { nav.navigate("library?tab=0") }, onFavorites = { nav.navigate("library?tab=1") }, onSubscriptions = { nav.navigate("subscriptions") }, onSettings = { nav.navigate("settings") }, onLogin = { nav.navigate("login") }) }
                            composable("library?tab={tab}", arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })) { bs ->
                                val tab = bs.arguments?.getInt("tab") ?: 0
                                LibraryScreen(onVideoClick = { id -> nav.navigate("player/$id") }, onSubscriptionsClick = { nav.navigate("subscriptions") }, initialTab = tab)
                            }
                            composable("music_library") { MusicLibraryScreen(onSongClick = { id -> nav.navigate("music_player/$id") }) }
                            composable("settings") { SettingsScreen(onLoginClick = { nav.navigate("login") }) }
                            composable("login") { LoginScreen(onBack = { nav.popBackStack() }, onLoggedIn = { nav.popBackStack() }) }
                            composable("subscriptions") { SubscriptionsScreen(onVideoClick = { id -> nav.navigate("player/$id") }, onBack = { nav.popBackStack() }, onLoginClick = { nav.navigate("login") }) }
                            composable("player/{videoId}", arguments = listOf(navArgument("videoId") { type = NavType.StringType })) { backStack ->
                                val vid = backStack.arguments?.getString("videoId") ?: return@composable
                                PlayerScreen(videoId = vid, onBack = { nav.popBackStack() })
                            }
                            composable("music_player/{videoId}", arguments = listOf(navArgument("videoId") { type = NavType.StringType })) { backStack ->
                                val vid = backStack.arguments?.getString("videoId") ?: return@composable
                                MusicPlayerScreen(videoId = vid, onBack = { nav.popBackStack() })
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun FloatingNavItem(selected: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (selected) Color.White.copy(alpha = 0.12f) else Color.Transparent).padding(horizontal = 12.dp, vertical = 6.dp)) {
        IconButton(onClick = onClick, modifier = Modifier.size(28.dp)) { Icon(icon, contentDescription = label, tint = if (selected) Color.White else Color(0xFF8E8E93), modifier = Modifier.size(22.dp)) }
        Text(label, color = if (selected) Color.White else Color(0xFF8E8E93), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** Middle "+" button — YouTube-style red circle. Opens the Upload screen. */
@Composable
private fun CreateNavItem(selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(0xFFFF0000))
                .clickableNoIndication(onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Add, contentDescription = "Create / Upload", tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Text("Create", color = if (selected) Color.White else Color(0xFF8E8E93), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

private fun Modifier.clickableNoIndication(onClick: () -> Unit): Modifier =
    this.then(androidx.compose.foundation.clickable(
        interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource(),
        indication = null,
        onClick = onClick
    ))
