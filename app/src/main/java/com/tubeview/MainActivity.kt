package com.tubeview
import kotlinx.coroutines.launch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tubeview.data.auth.SessionManager
import com.tubeview.data.local.AccountStore
import com.tubeview.data.local.AppMode
import com.tubeview.data.local.AppModeStore
import com.tubeview.data.local.ThemeStore
import com.tubeview.data.ota.UpdateManager
import com.tubeview.data.ota.UpdateInfo
import com.tubeview.player.GlobalPlayer
import com.tubeview.ui.components.ForceUpdateOverlay
import com.tubeview.ui.components.GlassBottomBar
import com.tubeview.ui.components.GlassNavItem
import com.tubeview.ui.components.MiniPlayerOverlay
import com.tubeview.ui.components.UpdateState
import com.tubeview.ui.screens.*
import com.tubeview.ui.screens.music.MusicHomeScreen
import com.tubeview.ui.screens.music.MusicLibraryScreen
import com.tubeview.ui.screens.music.MusicPlayerScreen

class MainActivity : ComponentActivity() {

    // System Picture-in-Picture: when the user leaves the app (Home button) while
    // a video is playing, TubeView keeps playing in a floating PIP window.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (GlobalPlayer.isActive) {
            try {
                val params = android.app.PictureInPictureParams.Builder()
                    .setAspectRatio(android.util.Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: Exception) {}
        }
    }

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
                val scope = rememberCoroutineScope()

                // ---- OTA auto-update state (checked on launch) ----
                val updateManager = remember { UpdateManager(applicationContext) }
                var updateState by remember { mutableStateOf<UpdateState>(UpdateState.None) }
                var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }

                val startAutoUpdate: (UpdateInfo) -> Unit = { info ->
                    updateInfo = info
                    updateState = UpdateState.Downloading(0, info.forceUpdate)
                    scope.launch {
                        val res = updateManager.downloadApk(info.apkUrl) { p ->
                            updateState = UpdateState.Downloading(p, info.forceUpdate)
                        }
                        res.onSuccess {
                            updateState = UpdateState.Ready(info.forceUpdate)
                            // Non-forced updates install automatically without asking.
                            if (!info.forceUpdate) {
                                if (updateManager.canInstallUnknownApps()) {
                                    updateManager.installApk()
                                    updateState = UpdateState.None
                                } else {
                                    updateManager.requestInstallPermission()
                                }
                            }
                        }.onFailure { e ->
                            updateState = UpdateState.Error(e.message ?: "Update failed", info.forceUpdate)
                        }
                    }
                }

                // Check for updates once on launch (silent; only force updates block the UI)
                LaunchedEffect(Unit) {
                    // Restore signed-in YouTube session
                    SessionManager.update(accountStore.loadCookies())
                    val res = updateManager.checkForUpdate(BuildConfig.VERSION_CODE)
                    res.onSuccess { info ->
                        if (info != null) startAutoUpdate(info)
                    }.onFailure { /* no internet / not hosted yet — silently skip */ }
                }

                if (showIntro) {
                    IntroScreen(onFinish = { prefs.edit().putBoolean("intro_seen", true).apply(); showIntro = false })
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                var selectedTab by remember { mutableStateOf(0) }
                val videoTabs = listOf("home", "shorts", "upload", "subscriptions", "you")
                val musicTabs = listOf("music_home", "search", "music_library", "settings")
                val tabs = if (appMode == AppMode.VIDEO) videoTabs else musicTabs
                var dragOffset by remember { mutableStateOf(0f) }
                var chromeVisible by remember { mutableStateOf(true) }

                // Liquid-glass nav items (outline icons, middle one is Create/+)
                val videoNavItems = listOf(
                    GlassNavItem(Icons.Outlined.Home),
                    GlassNavItem(Icons.Outlined.PlayCircle),
                    GlassNavItem(Icons.Default.Add, isCreate = true),
                    GlassNavItem(Icons.Outlined.Subscriptions),
                    GlassNavItem(Icons.Outlined.AccountCircle)
                )
                val musicNavItems = listOf(
                    GlassNavItem(Icons.Outlined.Home),
                    GlassNavItem(Icons.Outlined.Search),
                    GlassNavItem(Icons.Outlined.MusicNote),
                    GlassNavItem(Icons.Outlined.Settings)
                )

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
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        AnimatedVisibility(
                            visible = chromeVisible,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            GlassBottomBar(
                                selectedIndex = selectedTab,
                                items = if (appMode == AppMode.VIDEO) videoNavItems else musicNavItems,
                                onSelect = { idx ->
                                    chromeVisible = true
                                    selectedTab = idx
                                    val route = tabs[idx]
                                    nav.navigate(route) {
                                        if (route == "home" || route == "music_home") popUpTo("home") { inclusive = false }
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .navigationBarsPadding()
                            )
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
                            composable("shorts") { ShortsScreen(onVideoClick = { id -> nav.navigate("shorts_player/$id") }, onChromeVisibilityChange = { chromeVisible = it }) }
                            composable("shorts_player/{videoId}", arguments = listOf(navArgument("videoId") { type = NavType.StringType })) { bs ->
                                val vid = bs.arguments?.getString("videoId") ?: return@composable
                                ShortsPlayerScreen(videoId = vid, onBack = { nav.popBackStack() })
                            }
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

                        // ---- Mini player: shows above the bottom bar when a video keeps
                        // playing after leaving the player (YouTube style) ----
                        val backStackEntry by nav.currentBackStackEntryAsState()
                        val currentRoute = backStackEntry?.destination?.route
                        val playerRoutes = setOf("player/{videoId}", "shorts_player/{videoId}", "music_player/{videoId}")
                        val miniItem = GlobalPlayer.currentItem
                        if (miniItem != null && currentRoute !in playerRoutes) {
                            MiniPlayerOverlay(
                                item = miniItem,
                                onRestore = {
                                    chromeVisible = true
                                    nav.navigate("player/${miniItem.videoId}") { launchSingleTop = true }
                                },
                                onClose = { GlobalPlayer.stop() },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
                // Full-screen blocking overlay for forced updates
                ForceUpdateOverlay(
                    state = updateState,
                    updateInfo = updateInfo,
                    onInstall = {
                        if (updateManager.canInstallUnknownApps()) {
                            updateManager.installApk()
                            updateState = UpdateState.Ready(true)
                        } else {
                            updateManager.requestInstallPermission()
                        }
                    },
                    onRetry = { updateInfo?.let { startAutoUpdate(it) } }
                )
                }
            }
        }
    }
}


}
