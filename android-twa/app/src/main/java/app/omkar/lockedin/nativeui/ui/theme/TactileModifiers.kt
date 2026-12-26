package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * R4 motion language, applied through modifiers. Every spec comes from
 * [LockedInMotion] and every duration respects ANIMATOR_DURATION_SCALE.
 */

/**
 * Button press: scale 0.97 over 90 ms, spring release. Never consumes the pointer.
 */
fun Modifier.tactilePressResistance(pressedScale: Float = LockedInMotion.BUTTON_PRESS_SCALE): Modifier = composed {
    val scale = rememberMotionDurationScale()
    var isPressed by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = if (isPressed) {
            LockedInMotion.buttonPress(scale)
        } else {
            LockedInMotion.screenSpring(scale)
        },
        label = "tactile_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scaleState.value
            scaleY = scaleState.value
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
 * Sheet open: slide up with spring damping 0.8 (scale eases 0.95 -> 1).
 */
fun Modifier.tactileSheetEntrance(): Modifier = composed {
    val scale = rememberMotionDurationScale()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (scale == 0f) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = LockedInMotion.sheetSpring(scale)
            )
        }
    }
    this.graphicsLayer {
        val p = progress.value
        val s = LockedInMotion.SHEET_SCALE + (1f - LockedInMotion.SHEET_SCALE) * p
        scaleX = s
        scaleY = s
        translationY = (1f - p) * 28f
        alpha = p.coerceIn(0f, 1f)
    }
}

/**
 * List item appear: fade + 8 dp rise, staggered 30 ms.
 */
fun Modifier.tactileStaggeredEntrance(index: Int): Modifier = composed {
    val scale = rememberMotionDurationScale()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (scale == 0f) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        val delayMs = LockedInMotion.duration(
            LockedInMotion.LIST_STAGGER_MS,
            scale
        ) * index.coerceIn(0, 12)
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = LockedInMotion.duration(LockedInMotion.LIST_APPEAR_MS, scale),
                easing = FastOutSlowInEasing
            )
        )
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    this.graphicsLayer {
        val p = progress.value
        translationY = (1f - p) * LockedInMotion.LIST_RISE_DP * density.density
        alpha = p.coerceIn(0f, 1f)
    }
}

/**
 * Success: scale 1.04 -> 1.0 with the success spring. Drive [trigger] from the
 * event counter so repeated successes replay.
 */
fun Modifier.tactileSuccessPulse(trigger: Int): Modifier = composed {
    val scale = rememberMotionDurationScale()
    val anim = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger <= 0 || scale == 0f) return@LaunchedEffect
        anim.snapTo(LockedInMotion.SUCCESS_PEAK_SCALE)
        anim.animateTo(1f, animationSpec = LockedInMotion.successSpring(scale))
    }
    this.graphicsLayer {
        scaleX = anim.value
        scaleY = anim.value
    }
}

/**
 * Error: horizontal shake, 3 cycles of 40 ms. Drive [trigger] from the event
 * counter so repeated errors replay.
 */
fun Modifier.tactileErrorShake(trigger: Int): Modifier = composed {
    val scale = rememberMotionDurationScale()
    val anim = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger <= 0 || scale == 0f) return@LaunchedEffect
        val step = LockedInMotion.errorShake<Float>(scale)
        repeat(LockedInMotion.ERROR_SHAKE_CYCLES) { cycle ->
            val amplitude = 10f - cycle * 2.5f
            anim.animateTo(amplitude, step)
            anim.animateTo(-amplitude, step)
        }
        anim.animateTo(0f, tween<Float>(durationMillis = LockedInMotion.duration(40, scale)))
    }
    this.graphicsLayer { translationX = anim.value }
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
        isFocused -> app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
        isHovered -> app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.45f)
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
