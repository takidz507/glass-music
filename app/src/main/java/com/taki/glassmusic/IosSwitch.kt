package com.taki.glassmusic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// v1.2 — MeeTube-style switch (built from scratch in Compose, from the
// video frames the user sent — clean-room, nothing copied from MeeTube).
// Pill track, ~2:1 width:height. ON = coral red #FF3B30, white thumb on
// the RIGHT; OFF = dark grey (light grey in the light theme), white thumb
// on the LEFT. The thumb SLIDES on a spring with a slight overshoot while
// the track colour cross-fades red <-> grey. Tappable AND draggable.
// NOT the Material Switch and NOT a green iOS switch — red is the
// MeeTube look the user asked for.
// ---------------------------------------------------------------------------

@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // MeeTube proportions from the video frames: ~2:1 track, thumb inset 2 dp.
    val trackWidth = 56.dp
    val trackHeight = 28.dp
    val thumbSize = 24.dp
    val density = LocalDensity.current
    val travelPx = with(density) { (trackWidth - thumbSize - 4.dp).toPx() }
    val palette = LocalGlassPalette.current

    val checkedState = rememberUpdatedState(checked)
    var dragFraction by remember { mutableFloatStateOf(-1f) }
    var dragAccumPx by remember { mutableFloatStateOf(0f) }
    val target = if (checked) 1f else 0f
    val animated by animateFloatAsState(
        targetValue = if (dragFraction >= 0f) dragFraction else target,
        // Slight overshoot + settle, like the video (thumb overshoots the
        // end and bounces back; track cross-fades at the same time).
        animationSpec = spring(stiffness = 450f, dampingRatio = 0.62f),
        label = "meetubeSwitch",
    )
    val onColor = Color(0xFFFF3B30) // MeeTube coral red
    val offColor = if (palette.isDark) Color(0xFF3A3A3C) else Color(0xFFE9E9EA)
    val trackColor = lerp(offColor, onColor, animated)

    Box(
        modifier = modifier
            .width(trackWidth)
            .height(trackHeight)
            .then(if (!enabled) Modifier.graphicsLayer { alpha = 0.5f } else Modifier)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable(enabled = enabled) { onCheckedChange(!checkedState.value) }
            .draggable(
                orientation = Orientation.Horizontal,
                enabled = enabled,
                state = rememberDraggableState { delta ->
                    dragAccumPx = (dragAccumPx + delta).coerceIn(0f, travelPx)
                    dragFraction = if (travelPx > 0f) dragAccumPx / travelPx else 0f
                },
                onDragStarted = {
                    dragAccumPx = (if (checkedState.value) 1f else 0f) * travelPx
                    dragFraction = if (checkedState.value) 1f else 0f
                },
                onDragStopped = { velocity ->
                    val next = when {
                        velocity > 400f -> true
                        velocity < -400f -> false
                        else -> dragFraction > 0.5f
                    }
                    dragFraction = -1f
                    if (next != checkedState.value) onCheckedChange(next)
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((2.dp.toPx() + animated * travelPx).roundToInt(), 0) }
                .size(thumbSize)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}
