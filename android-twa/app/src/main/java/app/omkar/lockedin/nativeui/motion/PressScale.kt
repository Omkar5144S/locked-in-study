package app.omkar.lockedin.nativeui.motion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * GPU-phase press scale feedback (v3.3.0.8.2 G4).
 *
 * Uses [Motion.pressScale] (0.96f) and [Motion.springSnappy].
 * Snaps instantly without animation when [LocalReducedMotion] is true.
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource? = null,
    targetScale: Float = Motion.pressScale
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val resolvedSource = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by resolvedSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = if (reducedMotion) snap() else Motion.springSnappy,
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
