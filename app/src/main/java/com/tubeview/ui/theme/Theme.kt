package com.tubeview.ui.theme

import android.os.Build
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.tubeview.data.local.AppTheme

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFFF0000), onPrimary = Color.White, primaryContainer = Color(0xFF370000),
    secondary = Color(0xFF77A1FF), background = Color(0xFF0F0F0F), surface = Color(0xFF212121),
    surfaceVariant = Color(0xFF303030), onBackground = Color(0xFFF1F1F1), onSurface = Color.White
)
private val AmoledScheme = darkColorScheme(
    primary = Color(0xFFFF0000), onPrimary = Color.White, background = Color.Black, surface = Color(0xFF121212),
    surfaceVariant = Color(0xFF1E1E1E), onBackground = Color.White, onSurface = Color.White
)
private val RedScheme = darkColorScheme(
    primary = Color(0xFFE50914), onPrimary = Color.White, background = Color(0xFF1A0A0A), surface = Color(0xFF2A1212),
    surfaceVariant = Color(0xFF3A1A1A), onBackground = Color.White, onSurface = Color.White
)
private val BlueScheme = darkColorScheme(
    primary = Color(0xFF1E88E5), onPrimary = Color.White, background = Color(0xFF0A0F1A), surface = Color(0xFF121E2A),
    surfaceVariant = Color(0xFF1A2A3A), onBackground = Color.White, onSurface = Color.White
)
private val GreenScheme = darkColorScheme(
    primary = Color(0xFF43A047), onPrimary = Color.White, background = Color(0xFF0A1A0A), surface = Color(0xFF122A12),
    surfaceVariant = Color(0xFF1A3A1A), onBackground = Color.White, onSurface = Color.White
)
private val PurpleScheme = darkColorScheme(
    primary = Color(0xFF7B1FA2), onPrimary = Color.White, background = Color(0xFF120A1A), surface = Color(0xFF22122A),
    surfaceVariant = Color(0xFF321A3A), onBackground = Color.White, onSurface = Color.White
)

fun schemeForTheme(theme: AppTheme) = when (theme) {
    AppTheme.Dark -> DarkScheme
    AppTheme.Amoled -> AmoledScheme
    AppTheme.Red -> RedScheme
    AppTheme.Blue -> BlueScheme
    AppTheme.Green -> GreenScheme
    AppTheme.Purple -> PurpleScheme
}

@Composable
fun TubeViewTheme(
    appTheme: AppTheme = AppTheme.Dark,
    dynamicEnabled: Boolean = false,
    videoDominantColor: Color? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            // Material You dynamic
            dynamicDarkColorScheme(context)
        }
        videoDominantColor != null -> {
            // Video-based dynamic - tint primary with dominant color
            DarkScheme.copy(primary = videoDominantColor, primaryContainer = videoDominantColor.copy(alpha = 0.3f))
        }
        else -> schemeForTheme(appTheme)
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
