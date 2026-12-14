package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

enum class AmbientFocusState {
    IDLE,
    FOCUSING,
    BREAK,
    STREAK_MILESTONE
}

internal const val AMBIENT_TRANSITION_MS = 2500

private val AmbientNeutralPrimary = Color(0xFF94A3B8)
private val AmbientNeutralSecondary = Color(0xFF64748B)
private val AmbientBluePrimary = Color(0xFF38BDF8)
private val AmbientBlueSecondary = Color(0xFF6366F1)
private val AmbientAmberPrimary = Color(0xFFF59E0B)
private val AmbientAmberSecondary = Color(0xFFFB923C)
private val AmbientVioletPrimary = Color(0xFFA855F7)
private val AmbientVioletSecondary = Color(0xFF818CF8)

internal fun resolveAmbientFocusState(
    isRunning: Boolean,
    isPowerBreak: Boolean,
    streakDays: Int,
    sessionJustCompleted: Boolean
): AmbientFocusState = when {
    isPowerBreak -> AmbientFocusState.BREAK
    isRunning -> AmbientFocusState.FOCUSING
    sessionJustCompleted && streakDays >= 3 -> AmbientFocusState.STREAK_MILESTONE
    streakDays >= 7 && streakDays % 7 == 0 -> AmbientFocusState.STREAK_MILESTONE
    else -> AmbientFocusState.IDLE
}

internal fun ambientGradientColors(
    state: AmbientFocusState,
    isLight: Boolean
): Pair<Color, Color> {
    val alphaPrimary = if (isLight) 0.06f else 0.08f
    val alphaSecondary = if (isLight) 0.06f else 0.06f
    return when (state) {
        AmbientFocusState.IDLE ->
            AmbientNeutralPrimary.copy(alpha = alphaPrimary * 0.75f) to
                AmbientNeutralSecondary.copy(alpha = alphaSecondary * 0.75f)
        AmbientFocusState.FOCUSING ->
            AmbientBluePrimary.copy(alpha = alphaPrimary) to
                AmbientBlueSecondary.copy(alpha = alphaSecondary)
        AmbientFocusState.BREAK ->
            AmbientAmberPrimary.copy(alpha = alphaPrimary) to
                AmbientAmberSecondary.copy(alpha = alphaSecondary)
        AmbientFocusState.STREAK_MILESTONE ->
            AmbientVioletPrimary.copy(alpha = 0.09f) to
                AmbientVioletSecondary.copy(alpha = 0.07f)
    }
}

/**
 * Subtle two-orb radial background behind app content.
 * Shifts colour over 2.5 s when [focusState] changes, costs zero frames when
 * static, and snaps immediately when reduce-motion is enabled.
 */
@Composable
fun AmbientBackground(
    focusState: AmbientFocusState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalLockedInPalette.current
    val motionScale = rememberMotionDurationScale()
    val durationMs = if (motionScale <= 0f) 0 else AMBIENT_TRANSITION_MS
    val (targetTop, targetBottom) = ambientGradientColors(focusState, palette.isLight)

    val topOrbColor by animateColorAsState(
        targetValue = targetTop,
        animationSpec = tween(durationMillis = durationMs),
        label = "ambient_top_orb"
    )
    val bottomOrbColor by animateColorAsState(
        targetValue = targetBottom,
        animationSpec = tween(durationMillis = durationMs),
        label = "ambient_bottom_orb"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.surface0)
            .drawBehind {
                val radiusPrimary = size.maxDimension * 0.65f
                val radiusSecondary = size.maxDimension * 0.55f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topOrbColor, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.14f),
                        radius = radiusPrimary
                    ),
                    radius = radiusPrimary,
                    center = Offset(size.width * 0.18f, size.height * 0.14f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(bottomOrbColor, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.86f),
                        radius = radiusSecondary
                    ),
                    radius = radiusSecondary,
                    center = Offset(size.width * 0.85f, size.height * 0.86f)
                )
            },
        content = content
    )
}
