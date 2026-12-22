package app.omkar.lockedin.nativeui.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * R4 motion language. One spec source for the whole app.
 *
 * Rules: nothing runs longer than [MAX_DURATION_MS], every duration respects
 * the system ANIMATOR_DURATION_SCALE, no animation bounces twice, and no
 * animation is attached to scroll.
 */
object LockedInMotion {
    const val MAX_DURATION_MS = 400

    const val SCREEN_ENTER_SLIDE_FRACTION = 0.14f
    const val SCREEN_ENTER_SCALE = 0.95f
    const val SCREEN_ENTER_DAMPING = 0.76f

    const val SHEET_SCALE = 0.95f
    const val SHEET_DAMPING = 0.80f

    const val BUTTON_PRESS_SCALE = 0.97f
    const val BUTTON_PRESS_MS = 90

    const val SUCCESS_PEAK_SCALE = 1.04f
    const val SUCCESS_DAMPING = 0.82f

    const val ERROR_SHAKE_CYCLES = 3
    const val ERROR_SHAKE_MS = 40

    const val LIST_RISE_DP = 8
    const val LIST_STAGGER_MS = 30
    const val LIST_APPEAR_MS = 180

    // Milestone W motion sweep tokens
    const val NAV_TRANSITION_MS = 300
    const val TAB_CHIP_FILL_MS = 200
    const val PROGRESS_BAR_FILL_MS = 400
    const val SHEET_EXIT_MS = 200
    const val CARD_STAGGER_DELAY_MS = 40
    const val CARD_STAGGER_MAX_ITEMS = 8
    const val CARD_STAGGER_DURATION_MS = 300

    /** Compute clamped stagger delay for card entry on scroll (max 8 items, 40ms step). */
    fun cardStaggerDelayMs(index: Int, scale: Float): Int =
        duration(CARD_STAGGER_DELAY_MS * index.coerceIn(0, CARD_STAGGER_MAX_ITEMS), scale)

    /** Scale a base duration with the system setting, capped at 400 ms. */
    fun duration(baseMs: Int, scale: Float): Int =
        (baseMs * scale.coerceIn(0f, 2f)).roundToInt().coerceAtMost(MAX_DURATION_MS)

    fun <T> screenSpring(scale: Float): SpringSpec<T> = spring(
        dampingRatio = (SCREEN_ENTER_DAMPING * scale.coerceIn(0.1f, 1f)).coerceIn(0.1f, 1f),
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> sheetSpring(scale: Float): SpringSpec<T> = spring(
        dampingRatio = (SHEET_DAMPING * scale.coerceIn(0.1f, 1f)).coerceIn(0.1f, 1f),
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> successSpring(scale: Float): SpringSpec<T> = spring(
        dampingRatio = (SUCCESS_DAMPING * scale.coerceIn(0.1f, 1f)).coerceIn(0.1f, 1f),
        stiffness = Spring.StiffnessMedium
    )

    fun <T> buttonPress(scale: Float): TweenSpec<T> = tween(durationMillis = duration(BUTTON_PRESS_MS, scale))

    fun <T> errorShake(scale: Float): TweenSpec<T> = tween(durationMillis = duration(ERROR_SHAKE_MS, scale))

    fun <T> listAppear(scale: Float, index: Int, easing: Easing = androidx.compose.animation.core.FastOutSlowInEasing): TweenSpec<T> =
        tween(
            durationMillis = duration(LIST_APPEAR_MS, scale),
            delayMillis = (duration(LIST_STAGGER_MS, scale) * index.coerceIn(0, 12)),
            easing = easing
        )
}

/** Current system animator duration scale. 0 means reduced motion. */
@Composable
fun rememberMotionDurationScale(): Float {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
    }
}

/** Animates a Float towards 1f with the one-sheet spring. */
@Composable
fun rememberSheetProgress(): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> =
    remember { Animatable(0f) }

/**
 * Milestone W staggered card fade-up (40ms delay, max 8 items, 300ms ease-out).
 * Deferred to GPU Draw/Layer phase via [graphicsLayer]; instant when reduced motion is enabled.
 */
@Composable
fun Modifier.staggeredFadeUp(index: Int): Modifier {
    val scale = rememberMotionDurationScale()
    if (scale <= 0f) return this
    val progress = remember { Animatable(0f) }
    val risePx = with(LocalDensity.current) { 12.dp.toPx() }
    LaunchedEffect(index, scale) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = LockedInMotion.duration(LockedInMotion.CARD_STAGGER_DURATION_MS, scale),
                delayMillis = LockedInMotion.cardStaggerDelayMs(index, scale),
                easing = androidx.compose.animation.core.FastOutSlowInEasing
            )
        )
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * risePx
    }
}
