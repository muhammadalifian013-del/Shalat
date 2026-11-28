package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

object MotionSpec {
    // Equivalent to CSS cubic-bezier(0.22, 1, 0.36, 1)
    val EaseOutExpo = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    const val TAB_ENTER_MS = 280
    const val TAB_EXIT_MS = 250
    const val CONTENT_FADE_MS = 260
    const val DATE_SLIDE_MS = 270
}

@Composable
fun rememberPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.975f,
    label: String = "pressScale"
): State<Float> {
    val isPressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium
        ),
        label = label
    )
}

/**
 * GPU-accelerated real-time horizontal swipe gesture with spring bounce-back.
 * Uses graphicsLayer (translationX + alpha + CompositingStrategy.Offscreen) so
 * layout/measure passes are never triggered during finger tracking.
 */
fun Modifier.swipeHorizontalResponsive(
    threshold: Dp = 72.dp,
    maxDrag: Dp = 128.dp,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit
): Modifier = composed {
    val density = LocalDensity.current
    val thresholdPx = with(density) { threshold.toPx() }
    val maxDragPx = with(density) { maxDrag.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    this
        .pointerInput(onSwipeNext, onSwipePrevious) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    val current = offsetX.value
                    scope.launch {
                        when {
                            current <= -thresholdPx -> onSwipeNext()
                            current >= thresholdPx -> onSwipePrevious()
                        }
                        offsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                },
                onDragCancel = {
                    scope.launch {
                        offsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    scope.launch {
                        val next = (offsetX.value + dragAmount * 0.75f)
                            .coerceIn(-maxDragPx, maxDragPx)
                        offsetX.snapTo(next)
                    }
                }
            )
        }
        .graphicsLayer {
            translationX = offsetX.value
            val fraction = (abs(offsetX.value) / maxDragPx).coerceIn(0f, 1f)
            alpha = 1f - fraction * 0.25f
            compositingStrategy = CompositingStrategy.Offscreen
        }
}
