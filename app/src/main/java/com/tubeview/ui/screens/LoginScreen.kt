package com.tubeview.ui.screens

import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.tubeview.data.auth.SessionManager
import com.tubeview.data.local.AccountStore
import com.tubeview.data.local.CookieEntry
import kotlinx.coroutines.delay

/**
 * YouTube account sign-in via WebView (Google OAuth page).
 *
 * How it works:
 * 1. A WebView opens the Google "ServiceLogin" flow (continue → youtube.com).
 * 2. The user signs in normally (email + password / 2FA / passkey).
 * 3. We poll the CookieManager for the SAPISID auth cookie — it is only set after a
 *    successful sign-in.
 * 4. On success we capture all youtube/google cookies, persist them via [AccountStore]
 *    and push them into [SessionManager] so all future InnerTube/NewPipe requests are
 *    signed in.
 *
 * No API keys / Firebase required.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onLoggedIn: () -> Unit
) {
    val context = LocalContext.current
    val accountStore = remember { AccountStore(context.applicationContext) }
    var status by remember { mutableStateOf("Sign in to continue…") }
    var finished by remember { mutableStateOf(false) }

    // Poll for the auth cookie; when present -> capture session and finish.
    LaunchedEffect(Unit) {
        var attempts = 0
        while (!finished && attempts < 600) { // max ~10 minutes
            delay(1200)
            val yt = CookieManager.getInstance().getCookie("https://www.youtube.com") ?: ""
            val google = CookieManager.getInstance().getCookie("https://accounts.google.com") ?: ""
            val raw = "$yt;$google"
            if (raw.contains("SAPISID=") || raw.contains("__Secure-1PAPISID=")) {
                val entries = raw.split(";")
                    .mapNotNull { part ->
                        val t = part.trim()
                        val idx = t.indexOf('=')
                        if (idx > 0) CookieEntry(t.substring(0, idx), t.substring(idx + 1), ".youtube.com") else null
                    }
                    .distinctBy { it.name }
                if (entries.isNotEmpty()) {
                    SessionManager.update(entries)
                    accountStore.saveCookies(entries)
                    status = "Signed in successfully ✓"
                    finished = true
                    delay(600)
                    onLoggedIn()
                    return@LaunchedEffect
                }
            }
            attempts++
        }
        if (!finished) status = "Timed out. Go back and try again."
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) } },
                title = { Text("Sign in to YouTube", color = Color.White) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    status,
                    color = Color.White,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(
                "Login unlocks: Subscriptions feed • age-restricted videos • personalized feed",
                color = Color.Gray,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.setSupportMultipleWindows(false)
                        webViewClient = WebViewClient() // keep navigation inside this WebView
                        webChromeClient = WebChromeClient()
                        // Fresh start for the sign-in flow
                        CookieManager.getInstance().removeAllCookies(null)
                        CookieManager.getInstance().flush()
                        loadUrl(
                            "https://accounts.google.com/ServiceLogin?service=youtube&passive=true" +
                                "&continue=https%3A%2F%2Fwww.youtube.com%2F&hl=en"
                        )
                    }
                }
            )
        }
    }
}
