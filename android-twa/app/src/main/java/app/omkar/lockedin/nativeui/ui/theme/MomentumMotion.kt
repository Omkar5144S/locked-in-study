package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

/** R2: puts the previously-unused shimmer/stagger tokens to work on a loading skeleton. */
fun momentumSkeletonDelay(index: Int): Long = (index.coerceAtLeast(0) * MomentumMotion.STAGGER_STEP_MS)

fun Modifier.momentumSkeleton(
    active: Boolean,
    reducedMotion: Boolean = false
): Modifier = composed {
    if (!active || reducedMotion) {
        this
    } else {
        val alpha by rememberInfiniteTransition(label = "momentum_skeleton_transition").animateFloat(
            initialValue = 0.32f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = (MomentumMotion.SHIMMER_DURATION_MS / 2).coerceAtLeast(1),
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "momentum_skeleton_alpha"
        )
        this.graphicsLayer { this.alpha = alpha }
    }
}

/** Static-or-shimmering skeleton bar; use while Today/Focus data is being recomputed. */
@Composable
fun MomentumSkeletonBar(
    width: Dp,
    height: Dp = 12.dp,
    index: Int = 0,
    active: Boolean = true,
    reducedMotion: Boolean = false
) {
    Box(
        modifier = Modifier
            .padding(vertical = 2.dp)
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .momentumSkeleton(active = active, reducedMotion = reducedMotion),
    )
}
