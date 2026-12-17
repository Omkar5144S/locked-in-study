package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput

/** R1 momentum tokens. Reduced motion turns every new motion effect into a no-op. */
object MomentumMotion {
    const val PRESS_SCALE = 0.96f
    const val SHIMMER_DURATION_MS = 1200
    const val STAGGER_STEP_MS = 45L

    val pageSpring = spring<Float>(dampingRatio = 0.8f, stiffness = 320f)
    val pressSpring = spring<Float>(dampingRatio = 0.5f, stiffness = 420f)
}

fun Modifier.momentumPress(
    enabled: Boolean = true,
    reducedMotion: Boolean = false
): Modifier = composed {
    if (!enabled || reducedMotion) {
        this
    } else {
        var pressed by remember { mutableStateOf(false) }
        val scale by animateFloatAsState(
            targetValue = if (pressed) MomentumMotion.PRESS_SCALE else 1f,
            animationSpec = MomentumMotion.pressSpring,
            label = "momentum_press_scale"
        )
        this
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false }
                )
            }
            .graphicsLayer { scaleX = scale; scaleY = scale }
    }
}
