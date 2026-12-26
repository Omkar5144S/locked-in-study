package app.omkar.lockedin.nativeui.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Unified motion spec for LOCKED-IN Study (v3.3.0.8.1.4).
 *
 * New call sites should reference these named specs instead of inline duration or spring literals.
 * Existing pre-.8.1.4 animation call sites remain untouched until migrated incrementally.
 */
object Motion {
    const val FAST_MS: Int = 120
    const val STANDARD_MS: Int = 220
    const val EMPHASIZED_MS: Int = 320

    const val BREATH_MS: Int = 2400
    const val BLINK_MS: Int = 150
    const val SWAY_MS: Int = 6000
    const val HOP_MS: Int = 400

    const val SNAPPY_DAMPING: Float = 0.7f
    const val SNAPPY_STIFFNESS: Float = 500f
    const val GENTLE_DAMPING: Float = 0.85f
    const val GENTLE_STIFFNESS: Float = 300f
    const val BOUNCY_DAMPING: Float = 0.5f
    const val BOUNCY_STIFFNESS: Float = 400f

    const val pressScale: Float = 0.96f

    // Layout spacing scale (dp values referenced alongside motion polish)
    const val spaceHeaderBelowDp: Int = 8
    const val spaceCardGapDp: Int = 12
    const val spaceCardPaddingDp: Int = 16
    const val spaceSectionDp: Int = 24

    val SPACE_4: Dp = 4.dp
    val SPACE_8: Dp = 8.dp
    val SPACE_12: Dp = 12.dp
    val SPACE_16: Dp = 16.dp
    val SPACE_24: Dp = 24.dp
    val SPACE_32: Dp = 32.dp

    val fast: FiniteAnimationSpec<Float> = tween(
        durationMillis = FAST_MS,
        easing = FastOutSlowInEasing
    )
    val standard: FiniteAnimationSpec<Float> = tween(
        durationMillis = STANDARD_MS,
        easing = FastOutSlowInEasing
    )
    val emphasized: FiniteAnimationSpec<Float> = tween(
        durationMillis = EMPHASIZED_MS,
        easing = FastOutSlowInEasing
    )

    val springSnappy: FiniteAnimationSpec<Float> = spring(
        dampingRatio = SNAPPY_DAMPING,
        stiffness = SNAPPY_STIFFNESS
    )
    val springGentle: FiniteAnimationSpec<Float> = spring(
        dampingRatio = GENTLE_DAMPING,
        stiffness = GENTLE_STIFFNESS
    )
    val springBouncy: FiniteAnimationSpec<Float> = spring(
        dampingRatio = BOUNCY_DAMPING,
        stiffness = BOUNCY_STIFFNESS
    )

    val intOffsetStandard: FiniteAnimationSpec<IntOffset> = tween(
        durationMillis = STANDARD_MS,
        easing = FastOutSlowInEasing
    )

    fun sharedAxisX(forward: Boolean = true, reducedMotion: Boolean = false): ContentTransform {
        if (reducedMotion) return EnterTransition.None togetherWith ExitTransition.None
        val dir = if (forward) 1 else -1
        return (slideInHorizontally(animationSpec = intOffsetStandard) { fullWidth -> dir * (fullWidth / 4) } +
            fadeIn(animationSpec = standard)) togetherWith
            (slideOutHorizontally(animationSpec = tween(FAST_MS, easing = FastOutSlowInEasing)) { fullWidth -> -dir * (fullWidth / 5) } +
                fadeOut(animationSpec = fast))
    }

    fun sharedAxisY(forward: Boolean = true, reducedMotion: Boolean = false): ContentTransform {
        if (reducedMotion) return EnterTransition.None togetherWith ExitTransition.None
        val dir = if (forward) 1 else -1
        return (slideInVertically(animationSpec = intOffsetStandard) { fullHeight -> dir * (fullHeight / 5) } +
            fadeIn(animationSpec = standard)) togetherWith
            (slideOutVertically(animationSpec = tween(FAST_MS, easing = FastOutSlowInEasing)) { fullHeight -> -dir * (fullHeight / 6) } +
                fadeOut(animationSpec = fast))
    }

    fun fadeThrough(reducedMotion: Boolean = false): ContentTransform {
        if (reducedMotion) return EnterTransition.None togetherWith ExitTransition.None
        return (fadeIn(animationSpec = standard) +
            scaleIn(initialScale = 0.94f, animationSpec = standard)) togetherWith
            fadeOut(animationSpec = fast)
    }

    /** Convenience spring with no bounce for discrete state snaps where needed. */
    fun settleSpring(): FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = GENTLE_STIFFNESS
    )

    /** Returns [spec] normally or [settleSpring] when reduced motion is enabled. */
    fun respectReducedMotion(
        spec: FiniteAnimationSpec<Float>,
        reducedMotion: Boolean
    ): FiniteAnimationSpec<Float> = if (reducedMotion) settleSpring() else spec
}

/**
 * CompositionLocal indicating whether animations should be suppressed or snapped
 * based on system animator duration scale or accessibility preferences.
 */
val LocalReducedMotion = compositionLocalOf { false }
