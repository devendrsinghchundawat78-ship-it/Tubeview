package com.tubeview.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun IntroScreen(onFinish: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(targetValue = if (visible) 1f else 0f, animationSpec = tween(1200), label = "alpha")
    val scale by animateFloatAsState(targetValue = if (visible) 1f else 0.85f, animationSpec = spring(dampingRatio = 0.6f), label = "scale")
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulse by infiniteTransition.animateFloat(initialValue = 1f, targetValue = 1.08f, animationSpec = infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")

    LaunchedEffect(Unit) {
        visible = true
        delay(2800)
        onFinish()
    }

    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(colors = listOf(MaterialTheme.colorScheme.background, Color(0xFF1A0A0A), MaterialTheme.colorScheme.background))
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(alpha).scale(scale).padding(24.dp)) {
            // Logo with pulse
            Box(
                modifier = Modifier.size(96.dp).scale(pulse).clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(colors = listOf(MaterialTheme.colorScheme.primary, Color(0xFFCC0000)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text("TubeView", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, letterSpacing = 1.sp)
            Text("PREMIUM", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 4.sp)
            Spacer(Modifier.height(8.dp))
            Text("Videos • Music • Everything", color = Color.Gray, fontSize = 13.sp)
            Spacer(Modifier.height(36.dp))
            // Developer
            Surface(color = Color.White.copy(alpha = 0.08f), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Text("D", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Developed by", color = Color.Gray, fontSize = 10.sp)
                        Text("DEVRAJ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp)
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(12.dp))
            Text("Loading premium experience...", color = Color.Gray, fontSize = 11.sp)
        }
        // Bottom branding
        Text("© 2026 TubeView Premium", color = Color(0xFF555555), fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }
}
