package com.tubeview.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * iOS-style Liquid Glass bottom navigation bar.
 * Ported from the HTML/CSS design the user provided:
 *  - floating pill with semi-transparent blurred glass background
 *  - top glass reflection (::before)
 *  - a MOVING glass slider pill that slides behind the active item
 *    with the exact CSS cubic-bezier(.22,1,.36,1) 430ms easing
 *  - outline icons, active = white + scale(1.06), inactive = white 62%
 *  - press = scale(0.80)
 *  - active white dot with glow
 */
data class GlassNavItem(
    val icon: ImageVector,
    val isCreate: Boolean = false
)

@Composable
fun GlassBottomBar(
    selectedIndex: Int,
    items: List<GlassNavItem>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
    ) {
        val barWidth = maxWidth
        val pad = 5.dp
        val itemCount = items.size
        val cellWidth = (barWidth - pad * 2) / itemCount

        // Moving glass slider position — same easing as the CSS (cubic-bezier(.22,1,.36,1))
        val targetX = pad.value + cellWidth.value * selectedIndex
        val animatedX by animateFloatAsState(
            targetValue = targetX,
            animationSpec = tween(durationMillis = 430, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
            label = "glassSliderX"
        )

        val barShape = RoundedCornerShape(30.dp)
        val sliderShape = RoundedCornerShape(25.dp)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    20.dp, barShape, clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.55f)
                )
                .clip(barShape)
                .background(Color(0x731E1E20)) // rgba(30,30,32,0.45)
                .border(1.dp, Color.White.copy(alpha = 0.17f), barShape)
        ) {
            // --- top glass reflection (::before) ---
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.45f)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)
                        )
                    )
            )

            // --- inset highlights (top light / bottom dark) ---
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)))
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f))))
            )

            // --- MOVING GLASS SLIDER ---
            Box(
                modifier = Modifier
                    .offset(x = animatedX.dp, y = pad)
                    .width(cellWidth)
                    .height(48.dp)
                    .clip(sliderShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.07f)),
                            start = androidx.compose.ui.geometry.Offset(0f, 0f),
                            end = androidx.compose.ui.geometry.Offset(1000f, 1000f)
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.18f), sliderShape)
            ) {
                // slider shine (glass-slider::before)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.45f)
                        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.23f), Color.Transparent)))
                )
            }

            // --- NAV ITEMS ---
            Row(Modifier.fillMaxSize().padding(horizontal = pad)) {
                items.forEachIndexed { index, item ->
                    GlassNavButton(
                        item = item,
                        selected = index == selectedIndex,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onSelect(index) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassNavButton(
    item: GlassNavItem,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    // press scale 0.80 (HTML .nav-item:active)
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.80f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 900f),
        label = "pressScale"
    )
    // active icon scale 1.06 (HTML .nav-item.active .nav-icon)
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = tween(200),
        label = "iconScale"
    )
    val tint = if (selected) Color.White else Color.White.copy(alpha = 0.62f)

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (item.isCreate) {
            // Middle "+" — red circle with white plus (YouTube style)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create / Upload", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        } else {
            Icon(
                item.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(23.dp)
                    .graphicsLayer { scaleX = iconScale; scaleY = iconScale }
            )
        }

        // active white dot (HTML .nav-item.active::after)
        if (selected && !item.isCreate) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .size(3.dp)
                    .shadow(7.dp, CircleShape, ambientColor = Color.White.copy(alpha = 0.9f), spotColor = Color.White.copy(alpha = 0.9f))
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}
