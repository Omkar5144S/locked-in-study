package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay

/**
 * Adds subtle press-resistance scale feedback (0.97f on press, spring(dampingRatio = 0.64f) release)
 * without consuming pointer events, deferring scale reads to the GPU Draw phase via graphicsLayer.
 */
fun Modifier.tactilePressResistance(pressedScale: Float = 0.97f): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.64f),
        label = "tactile_press_scale"
    )
    this
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        if (event.changes.none { it.pressed }) break
                    }
                } finally {
                    isPressed = false
                }
            }
        }
}

/**
 * GPU-deferred spring scale (0.95f -> 1.0f) + vertical lift entrance for modals and sheets.
 */
fun Modifier.tactileSheetEntrance(): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.74f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    this.graphicsLayer {
        val p = progress.value
        val s = 0.95f + 0.05f * p
        scaleX = s
        scaleY = s
        translationY = (1f - p) * 28f
        alpha = p.coerceIn(0f, 1f)
    }
}

/**
 * Visible hover and hardware keyboard focus ring for desktop/tablet ergonomics.
 */
fun Modifier.ergonomicFocusAndHoverRing(
    shape: Shape = RoundedCornerShape(Dimens.radiusSm)
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val ringColor = when {
        isFocused -> IndigoBright
        isHovered -> IndigoBright.copy(alpha = 0.45f)
        else -> Color.Transparent
    }
    this
        .hoverable(interactionSource)
        .focusable(interactionSource = interactionSource)
        .then(
            if (isFocused || isHovered) {
                Modifier.border(1.5.dp, ringColor, shape)
            } else {
                Modifier
            }
        )
}

/**
 * GPU-deferred staggered spring entrance for study cards and room tiles.
 */
fun Modifier.tactileStaggeredEntrance(index: Int): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val delayMs = (index.coerceIn(0, 8) * 32L)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.76f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    this.graphicsLayer {
        val p = progress.value
        val s = 0.96f + 0.04f * p
        scaleX = s
        scaleY = s
        translationY = (1f - p) * 18f
        alpha = p.coerceIn(0f, 1f)
    }
}
