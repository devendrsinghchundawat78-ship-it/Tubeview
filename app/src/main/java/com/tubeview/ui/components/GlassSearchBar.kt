package com.tubeview.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * iOS Liquid-Glass animated search bar — ported from the HTML/CSS the user provided:
 *  - Collapsed: a 48dp glass circle with just a search icon (tap to open)
 *  - Expanded: animates to full width with cubic-bezier(.22,1,.36,1) 520ms
 *  - Glass sweep shimmer plays once across the bar when expanding
 *  - Search icon slides right → left, brightens and scales 1→1.02
 *  - Input fades/slides in (opacity 250ms delayed 180ms, slide 400ms)
 *  - Clear button appears with scale(0.4→1) + rotate(-45°→0) when text exists
 *  - Collapses again when focus is lost and the text is empty
 */
@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    maxExpandedWidth: Dp = 430.dp,
    placeholder: String = "Search"
) {
    val glassEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    var expanded by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    // width: 48dp circle → full width (capped at 430dp / available space)
    val barWidth by animateDpAsState(
        targetValue = if (expanded) maxExpandedWidth.coerceAtMost(430.dp) else 48.dp,
        animationSpec = tween(durationMillis = 520, easing = glassEasing),
        label = "searchBarWidth"
    )
    // background / border brighten on expand
    val bgAlpha by animateFloatAsState(if (expanded) 0.11f else 0.09f, tween(300), label = "bgAlpha")
    val borderAlpha by animateFloatAsState(if (expanded) 0.22f else 0.14f, tween(300), label = "borderAlpha")
    // icon: color 0.72→1, scale 1→1.02, offset 15dp→13dp (right→left feel)
    val iconAlpha by animateFloatAsState(if (expanded) 1f else 0.72f, tween(250), label = "iconAlpha")
    val iconScale by animateFloatAsState(if (expanded) 1.02f else 1f, tween(520, easing = glassEasing), label = "iconScale")
    val iconOffsetX by animateDpAsState(if (expanded) 13.dp else 15.dp, tween(520, easing = glassEasing), label = "iconX")

    // Glass sweep — plays once when the bar expands (HTML @keyframes glassSweep)
    val sweep = remember { Animatable(-0.8f) }
    LaunchedEffect(expanded) {
        if (expanded) {
            sweep.snapTo(-0.8f)
            sweep.animateTo(1.4f, tween(750, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)))
        }
    }

    // Focus the input after the width animation starts (HTML setTimeout 300ms)
    LaunchedEffect(expanded) {
        if (expanded) {
            delay(300)
            focusRequester.requestFocus()
        }
    }

    val hasText = query.isNotBlank()
    // Clear button: scale(0.4→1) + rotate(-45°→0)
    val clearScale by animateFloatAsState(if (hasText) 1f else 0.4f, tween(350, easing = glassEasing), label = "clearScale")
    val clearRot by animateFloatAsState(if (hasText) 0f else -45f, tween(350, easing = glassEasing), label = "clearRot")

    val barShape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .width(barWidth)
            .height(46.dp)
            .shadow(25.dp, barShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.3f))
            .clip(barShape)
            .background(Color.White.copy(alpha = bgAlpha))
            .border(1.dp, Color.White.copy(alpha = borderAlpha), barShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !expanded
            ) { expanded = true }
    ) {
        // inset top highlight (glass reflection)
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)))
        )

        // moving glass sweep (only while expanded)
        if (expanded) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.55f)
                    .graphicsLayer { translationX = sweep.value * size.width }
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
                            start = androidx.compose.ui.geometry.Offset(0f, 0f),
                            end = androidx.compose.ui.geometry.Offset(1000f, 0f)
                        )
                    )
            )
        }

        // search icon (always visible — sits right in collapsed circle, left when expanded)
        Icon(
            Icons.Default.Search,
            contentDescription = "Search",
            tint = Color.White.copy(alpha = iconAlpha),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = iconOffsetX)
                .size(21.dp)
                .graphicsLayer { scaleX = iconScale; scaleY = iconScale }
        )

        // input — fades + slides in when expanded
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(250, delayMillis = 180)) +
                slideInHorizontally(tween(400, easing = glassEasing, delayMillis = 100)) { it / 4 },
            exit = fadeOut(tween(150))
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.White),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    onSearch()
                }),
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 42.dp, end = 42.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged { if (!it.isFocused && query.isEmpty()) expanded = false },
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                placeholder,
                                color = Color.White.copy(alpha = 0.48f),
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        inner()
                    }
                }
            )
        }

        // clear button — appears with scale + rotate when there is text
        AnimatedVisibility(
            visible = expanded && hasText,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.4f, animationSpec = tween(350, easing = glassEasing)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.4f, animationSpec = tween(220))
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .size(25.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color.White.copy(alpha = 0.15f))
                    .graphicsLayer { scaleX = clearScale; scaleY = clearScale; rotationZ = clearRot }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onQueryChange("")
                        focusRequester.requestFocus()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(13.dp))
            }
        }
    }
}
