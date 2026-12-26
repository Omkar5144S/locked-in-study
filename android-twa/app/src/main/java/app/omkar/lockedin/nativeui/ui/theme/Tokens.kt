package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.core.design.WcagContrast
import app.omkar.lockedin.nativeui.motion.Motion

/**
 * Unified design tokens for LOCKED-IN Study (v3.4.1.8 G1).
 *
 * All spacing, radius, elevation, motion, and semantic color roles live here
 * and are exposed through [LockedInTheme] CompositionLocals.
 */

@Immutable
data class SpacingTokens(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val s: Dp = 8.dp,
    val m: Dp = 12.dp,
    val l: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 48.dp
) {
    companion object {
        val Default = SpacingTokens()
    }
}

@Immutable
data class RadiusTokens(
    val xs: Dp = 4.dp,
    val s: Dp = 8.dp,
    val m: Dp = 12.dp,
    val l: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val pill: Dp = 999.dp
) {
    companion object {
        val Default = RadiusTokens()
    }
}

enum class ElevationLevel {
    /** Flat surface: no shadow, no tint, no border. */
    L0,
    /** Standard card: 1dp shadow, 2% surfaceTint, 1dp outlineVariant border. */
    L1,
    /** Raised card / sheet / bottom nav / FAB: 4dp shadow, 4% tint, 1dp border. */
    L2,
    /** Dialog / modal / WelcomeBackSheet: 8dp shadow, 6% tint, 1dp border. */
    L3,
    /** Celebration overlay / achievement toast only: 16dp shadow, 10% tint, 1dp border. */
    L4
}

@Immutable
data class ElevationSpec(
    val level: ElevationLevel,
    val shadowDp: Dp,
    val tintAlpha: Float,
    val borderWidth: Dp
)

@Immutable
data class ElevationTokens(
    val l0: ElevationSpec = ElevationSpec(ElevationLevel.L0, 0.dp, 0f, 0.dp),
    val l1: ElevationSpec = ElevationSpec(ElevationLevel.L1, 1.dp, 0.02f, 1.dp),
    val l2: ElevationSpec = ElevationSpec(ElevationLevel.L2, 4.dp, 0.04f, 1.dp),
    val l3: ElevationSpec = ElevationSpec(ElevationLevel.L3, 8.dp, 0.06f, 1.dp),
    val l4: ElevationSpec = ElevationSpec(ElevationLevel.L4, 16.dp, 0.10f, 1.dp)
) {
    fun specFor(level: ElevationLevel): ElevationSpec = when (level) {
        ElevationLevel.L0 -> l0
        ElevationLevel.L1 -> l1
        ElevationLevel.L2 -> l2
        ElevationLevel.L3 -> l3
        ElevationLevel.L4 -> l4
    }

    companion object {
        val Default = ElevationTokens()
    }
}

/**
 * Motion token aliases backed directly by [Motion] so durations and springs
 * are defined in one place without duplication.
 */
@Immutable
data class MotionSpecs(
    val shortMs: Int = Motion.FAST_MS,
    val mediumMs: Int = Motion.STANDARD_MS,
    val longMs: Int = Motion.EMPHASIZED_MS,
    val short: FiniteAnimationSpec<Float> = Motion.fast,
    val medium: FiniteAnimationSpec<Float> = Motion.standard,
    val long: FiniteAnimationSpec<Float> = Motion.emphasized,
    val springSnappy: FiniteAnimationSpec<Float> = Motion.springSnappy,
    val springGentle: FiniteAnimationSpec<Float> = Motion.springGentle,
    val springBouncy: FiniteAnimationSpec<Float> = Motion.springBouncy,
    val settle: FiniteAnimationSpec<Float> = Motion.settleSpring()
) {
    companion object {
        val Default = MotionSpecs()
    }
}

/**
 * Semantic color roles derived strictly from the active [LockedInPalette]
 * (Obsidian Teal, Warm Ember, Nordic Slate, Violet Focus, Daybreak Paper, Clean Slate, etc.).
 * No new hardcoded colors are introduced here.
 */
@Immutable
data class ColorRoles(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceRaised: Color,
    val outline: Color,
    val outlineVariant: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val onSurfaceMuted: Color,
    val primary: Color,
    val primaryBright: Color,
    val primaryDim: Color,
    val onPrimary: Color,
    val secondary: Color,
    val secondaryDim: Color,
    val onSecondary: Color,
    val accent: Color,
    val accentDim: Color,
    val onAccent: Color,
    val surfaceTint: Color,
    val success: Color,
    val error: Color,
    val onError: Color,
    val isLight: Boolean
)

fun colorRolesFromPalette(palette: LockedInPalette): ColorRoles {
    val lightInk = if (palette.isLight) Color.White else palette.textPrimary
    val darkInk = if (palette.isLight) palette.textPrimary else palette.surface0
    return ColorRoles(
        background = palette.surface0,
        surface = palette.surface1,
        surfaceVariant = palette.surface2,
        surfaceRaised = palette.surface3,
        outline = palette.border,
        outlineVariant = if (palette.isLight) {
            palette.border.copy(alpha = 0.65f)
        } else {
            Color.White.copy(alpha = 0.08f)
        },
        onSurface = palette.textPrimary,
        onSurfaceVariant = palette.textSecondary,
        onSurfaceMuted = palette.textMuted,
        primary = palette.primary,
        primaryBright = palette.primaryBright,
        primaryDim = palette.primaryDim,
        onPrimary = WcagContrast.bestOnColor(palette.primary, darkInk = darkInk, lightInk = lightInk),
        secondary = palette.secondary,
        secondaryDim = palette.secondaryDim,
        onSecondary = WcagContrast.bestOnColor(palette.secondary, darkInk = darkInk, lightInk = lightInk),
        accent = palette.accent,
        accentDim = palette.accent.copy(alpha = if (palette.isLight) 0.14f else 0.22f),
        onAccent = WcagContrast.bestOnColor(palette.accent, darkInk = darkInk, lightInk = lightInk),
        surfaceTint = palette.primary,
        success = palette.success,
        error = palette.error,
        onError = WcagContrast.bestOnColor(palette.error, darkInk = darkInk, lightInk = lightInk),
        isLight = palette.isLight
    )
}

val LocalSpacing = staticCompositionLocalOf { SpacingTokens.Default }
val LocalRadius = staticCompositionLocalOf { RadiusTokens.Default }
val LocalElevation = staticCompositionLocalOf { ElevationTokens.Default }
val LocalMotionSpecs = staticCompositionLocalOf { MotionSpecs.Default }
val LocalColorRoles = staticCompositionLocalOf {
    colorRolesFromPalette(paletteForTheme(app.omkar.lockedin.nativeui.data.AppThemeId.OBSIDIAN_TEAL))
}

object LockedInTokens {
    val spacing: SpacingTokens
        @Composable @ReadOnlyComposable get() = LocalSpacing.current
    val radius: RadiusTokens
        @Composable @ReadOnlyComposable get() = LocalRadius.current
    val elevation: ElevationTokens
        @Composable @ReadOnlyComposable get() = LocalElevation.current
    val motion: MotionSpecs
        @Composable @ReadOnlyComposable get() = LocalMotionSpecs.current
    val colors: ColorRoles
        @Composable @ReadOnlyComposable get() = LocalColorRoles.current
}
