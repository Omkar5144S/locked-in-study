package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import java.util.Locale
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import app.omkar.lockedin.core.design.AuroraThemeTokens
import app.omkar.lockedin.core.design.VividPaletteSpec
import app.omkar.lockedin.core.design.VividTokens
import app.omkar.lockedin.nativeui.data.AppThemeId
import kotlin.math.max
import kotlin.math.min

/** Fixed HSL lightness step between surface0 -> surface1 -> surface2 -> surface3 on dark themes. */
internal const val DARK_SURFACE_LIGHTNESS_STEP = 0.035f
internal const val MAX_DARK_SURFACE0_LIGHTNESS = 0.20f

internal fun hslLightness(color: Color): Float {
    val r = color.red
    val g = color.green
    val b = color.blue
    return (max(r, max(g, b)) + min(r, min(g, b))) / 2f
}

internal fun stepDarkSurface(base: Color, level: Int): Color {
    if (level <= 0) return base
    val r = base.red
    val g = base.green
    val b = base.blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val l = (maxC + minC) / 2f
    val d = maxC - minC
    val s = if (d == 0f) 0f else d / (1f - kotlin.math.abs(2f * l - 1f))
    val h = when {
        d == 0f -> 0f
        maxC == r -> ((g - b) / d + (if (g < b) 6f else 0f)) / 6f
        maxC == g -> ((b - r) / d + 2f) / 6f
        else -> ((r - g) / d + 4f) / 6f
    }
    val newL = (l + level * DARK_SURFACE_LIGHTNESS_STEP).coerceIn(0f, 0.35f)
    val c = (1f - kotlin.math.abs(2f * newL - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h * 6f) % 2f - 1f))
    val m = newL - c / 2f
    val (rp, gp, bp) = when ((h * 6f).toInt().coerceIn(0, 5)) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (rp + m).coerceIn(0f, 1f),
        green = (gp + m).coerceIn(0f, 1f),
        blue = (bp + m).coerceIn(0f, 1f),
        alpha = base.alpha
    )
}

@Immutable
data class LockedInPalette(
    val id: AppThemeId,
    val surface0: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val border: Color,
    val primary: Color,
    val primaryBright: Color,
    val primaryDim: Color,
    val secondary: Color,
    val secondaryDim: Color,
    val accent: Color,
    val error: Color = CrimsonAlert,
    val success: Color = EmeraldFocus,
    val textPrimary: Color = TextPrimary,
    val textSecondary: Color = TextSecondary,
    val textMuted: Color = TextMuted,
    val isLight: Boolean = false
) {
    // Migration aliases kept for one release (v2.0.0) before removal.
    val bg: Color get() = surface0
    val surface: Color get() = surface1
    val elevated: Color get() = surface2

    // Chromatic accent discipline helpers.
    val activeBorder: Color get() = primary.copy(alpha = 0.6f)
    val focusRing: Color get() = primaryBright
    val progressBrush: Brush get() = Brush.horizontalGradient(listOf(primary, accent))
}

enum class WindowWidthTier {
    COMPACT_360,
    STANDARD_412,
    STUDY_DECK_720
}

fun windowWidthTier(screenWidthDp: Int): WindowWidthTier = when {
    screenWidthDp >= 720 -> WindowWidthTier.STUDY_DECK_720
    screenWidthDp >= 412 -> WindowWidthTier.STANDARD_412
    else -> WindowWidthTier.COMPACT_360
}

/**
 * Responsive Material 3 width classes for phones (<600dp), Medium tablets (600-840dp),
 * and Expanded ARM/Snapdragon laptops (>840dp).
 */
enum class AdaptiveWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

data class AdaptiveLayoutMetrics(
    val widthClass: AdaptiveWidthClass,
    val horizontalPaddingDp: Int,
    val gutterDp: Int,
    val maxContentWidthDp: Int,
    val gridColumns: Int
)

fun adaptiveLayoutMetrics(screenWidthDp: Int): AdaptiveLayoutMetrics = when {
    screenWidthDp > 840 -> AdaptiveLayoutMetrics(
        widthClass = AdaptiveWidthClass.EXPANDED,
        horizontalPaddingDp = 28,
        gutterDp = 20,
        maxContentWidthDp = 960,
        gridColumns = 4
    )
    screenWidthDp >= 600 -> AdaptiveLayoutMetrics(
        widthClass = AdaptiveWidthClass.MEDIUM,
        horizontalPaddingDp = 20,
        gutterDp = 16,
        maxContentWidthDp = 760,
        gridColumns = 3
    )
    else -> AdaptiveLayoutMetrics(
        widthClass = AdaptiveWidthClass.COMPACT,
        horizontalPaddingDp = 16,
        gutterDp = 12,
        maxContentWidthDp = 600,
        gridColumns = 2
    )
}

val LocalLockedInPalette = staticCompositionLocalOf {
    paletteForTheme(AppThemeId.OBSIDIAN_TEAL)
}

@Composable
fun Modifier.luminousStudySurface(corner: androidx.compose.ui.unit.Dp = 18.dp): Modifier {
    val palette = LocalLockedInPalette.current
    val borderColor = if (palette.isLight) palette.border else Color.White.copy(alpha = 0.08f)
    return this
        .background(palette.surface1, RoundedCornerShape(corner))
        .border(1.dp, borderColor, RoundedCornerShape(corner))
}

private fun darkPalette(
    id: AppThemeId,
    surface0: Color,
    border: Color,
    primary: Color,
    primaryBright: Color,
    primaryDim: Color,
    secondary: Color,
    secondaryDim: Color,
    accent: Color,
    textPrimary: Color = TextPrimary,
    textSecondary: Color = TextSecondary,
    textMuted: Color = TextMuted
): LockedInPalette = LockedInPalette(
    id = id,
    surface0 = surface0,
    surface1 = stepDarkSurface(surface0, 1),
    surface2 = stepDarkSurface(surface0, 2),
    surface3 = stepDarkSurface(surface0, 3),
    border = border,
    primary = primary,
    primaryBright = primaryBright,
    primaryDim = primaryDim,
    secondary = secondary,
    secondaryDim = secondaryDim,
    accent = accent,
    textPrimary = textPrimary,
    textSecondary = textSecondary,
    textMuted = textMuted,
    isLight = false
)

fun vividSpecForTheme(themeId: AppThemeId): VividPaletteSpec = when (themeId) {
    AppThemeId.OBSIDIAN_TEAL -> VividTokens.ObsidianTeal
    AppThemeId.WARM_EMBER -> VividTokens.WarmEmber
    AppThemeId.NORDIC_SLATE -> VividTokens.NordicSlate
    AppThemeId.VIOLET_FOCUS -> VividTokens.VioletFocus
    AppThemeId.DAYBREAK_PAPER -> VividTokens.DaybreakPaper
    AppThemeId.CLEAN_SLATE -> VividTokens.CleanSlate
    AppThemeId.E_INK_PAPER, AppThemeId.PRISM_DAYLIGHT -> VividTokens.DaybreakPaper
    else -> VividTokens.ObsidianTeal
}

private fun VividPaletteSpec.toLockedInPalette(id: AppThemeId): LockedInPalette = LockedInPalette(
    id = id,
    surface0 = background,
    surface1 = surface,
    surface2 = elevation,
    surface3 = if (isLight) Color.White else stepDarkSurface(elevation, 1),
    border = elevationBorder,
    primary = deepFocus,
    primaryBright = deepFocus,
    primaryDim = deepFocus.copy(alpha = if (isLight) 0.14f else 0.22f),
    secondary = recovery,
    secondaryDim = recovery.copy(alpha = if (isLight) 0.14f else 0.22f),
    accent = accentSecondary,
    error = error,
    success = recovery,
    textPrimary = textPrimary,
    textSecondary = textSecondary,
    textMuted = textSecondary.copy(alpha = 0.78f),
    isLight = isLight
)

fun paletteForTheme(themeId: AppThemeId): LockedInPalette = when (themeId) {
    AppThemeId.OBSIDIAN_TEAL -> VividTokens.ObsidianTeal.toLockedInPalette(themeId)
    AppThemeId.WARM_EMBER -> VividTokens.WarmEmber.toLockedInPalette(themeId)
    AppThemeId.VIOLET_FOCUS -> VividTokens.VioletFocus.toLockedInPalette(themeId)
    AppThemeId.DAYBREAK_PAPER -> VividTokens.DaybreakPaper.toLockedInPalette(themeId)
    AppThemeId.CLEAN_SLATE -> VividTokens.CleanSlate.toLockedInPalette(themeId)
    AppThemeId.MIDNIGHT_OBSIDIAN -> darkPalette(
        id = AppThemeId.MIDNIGHT_OBSIDIAN,
        surface0 = ObsidianBg,
        border = SlateBorder,
        primary = IndigoPrimary,
        primaryBright = IndigoBright,
        primaryDim = IndigoDim,
        secondary = EmeraldFocus,
        secondaryDim = EmeraldDim,
        accent = AmberStreak
    )
    AppThemeId.OBSIDIAN_TACTICAL -> darkPalette(
        id = AppThemeId.OBSIDIAN_TACTICAL,
        surface0 = ObsidianTacticalBg,
        border = Color(0xFF262D42),
        primary = IndigoPrimary,
        primaryBright = IndigoBright,
        primaryDim = IndigoDim,
        secondary = EmeraldFocus,
        secondaryDim = EmeraldDim,
        accent = AmberStreak
    )
    AppThemeId.E_INK_PAPER -> LockedInPalette(
        id = AppThemeId.E_INK_PAPER,
        surface0 = EInkPaperBg,
        surface1 = Color(0xFFEDE9DF),
        surface2 = Color(0xFFE3DEC8),
        surface3 = Color(0xFFFAF8F4),
        border = Color(0xFFC8C1AE),
        primary = Color(0xFF3730A3),
        primaryBright = Color(0xFF4338CA),
        primaryDim = Color(0xFFE0E7FF),
        secondary = Color(0xFF047857),
        secondaryDim = Color(0xFFD1FAE5),
        accent = Color(0xFFB45309),
        textPrimary = Color(0xFF111827),
        textSecondary = Color(0xFF374151),
        textMuted = Color(0xFF4B5563),
        isLight = true
    )
    AppThemeId.NORDIC_SLATE -> VividTokens.NordicSlate.toLockedInPalette(AppThemeId.NORDIC_SLATE)
    AppThemeId.AMBER_TERMINAL -> darkPalette(
        id = AppThemeId.AMBER_TERMINAL,
        surface0 = AmberTerminalBg,
        border = Color(0xFF38291C),
        primary = AmberTerminalAccent,
        primaryBright = Color(0xFFFFCC80),
        primaryDim = Color(0xFF4A2E08),
        secondary = Color(0xFFFF8A65),
        secondaryDim = Color(0xFF4E2315),
        accent = Color(0xFFFFD54F),
        textPrimary = Color(0xFFFFF3E0),
        textSecondary = Color(0xFFFFCC80),
        textMuted = Color(0xFFBC9A6C)
    )
    AppThemeId.CYBER_OBSIDIAN -> darkPalette(
        id = AppThemeId.CYBER_OBSIDIAN,
        surface0 = Color(0xFF07090F),
        border = Color(0xFF1F2A3D),
        primary = CyberObsidianAccent,
        primaryBright = Color(0xFF5EEAD4),
        primaryDim = Color(0xFF0F3D38),
        secondary = Color(0xFF00E5FF),
        secondaryDim = Color(0xFF0B3A4A),
        accent = MidnightGoldAccent
    )
    AppThemeId.MIDNIGHT_GOLD -> darkPalette(
        id = AppThemeId.MIDNIGHT_GOLD,
        surface0 = Color(0xFF08080C),
        border = Color(0xFF2B281E),
        primary = MidnightGoldAccent,
        primaryBright = Color(0xFFFDE047),
        primaryDim = Color(0xFF42340A),
        secondary = Color(0xFFF59E0B),
        secondaryDim = Color(0xFF452707),
        accent = Color(0xFF38BDF8)
    )
    AppThemeId.EMERALD_STEALTH -> darkPalette(
        id = AppThemeId.EMERALD_STEALTH,
        surface0 = Color(0xFF060B09),
        border = Color(0xFF1E352B),
        primary = EmeraldStealthAccent,
        primaryBright = Color(0xFF34D399),
        primaryDim = Color(0xFF064E3B),
        secondary = Color(0xFF059669),
        secondaryDim = Color(0xFF063B2C),
        accent = CyberObsidianAccent
    )
    AppThemeId.AMOLED_BLACK -> darkPalette(
        id = AppThemeId.AMOLED_BLACK,
        surface0 = Color(0xFF000000),
        border = Color(0xFF1E2233),
        primary = IndigoPrimary,
        primaryBright = IndigoBright,
        primaryDim = IndigoDim,
        secondary = EmeraldFocus,
        secondaryDim = EmeraldDim,
        accent = AmberStreak
    )
    AppThemeId.CYBER_EMERALD -> darkPalette(
        id = AppThemeId.CYBER_EMERALD,
        surface0 = Color(0xFF050D0B),
        border = Color(0xFF1C3E34),
        primary = Color(0xFF10B981),
        primaryBright = Color(0xFF34D399),
        primaryDim = Color(0xFF064E3B),
        secondary = Color(0xFF22D3EE),
        secondaryDim = Color(0xFF0E7490),
        accent = Color(0xFFF59E0B),
        textMuted = TextSecondary
    )
    AppThemeId.SOLAR_AMBER -> darkPalette(
        id = AppThemeId.SOLAR_AMBER,
        surface0 = Color(0xFF0F0B05),
        border = Color(0xFF3D2E18),
        primary = Color(0xFFF59E0B),
        primaryBright = Color(0xFFFBBF24),
        primaryDim = Color(0xFF78350F),
        secondary = Color(0xFF10B981),
        secondaryDim = Color(0xFF064E3B),
        accent = Color(0xFFFB923C),
        textMuted = TextSecondary
    )
    AppThemeId.SAKURA_DUSK -> darkPalette(
        id = AppThemeId.SAKURA_DUSK,
        surface0 = Color(0xFF100912),
        border = Color(0xFF3F2547),
        primary = Color(0xFFEC4899),
        primaryBright = Color(0xFFF472B6),
        primaryDim = Color(0xFF831843),
        secondary = Color(0xFFA855F7),
        secondaryDim = Color(0xFF581C87),
        accent = Color(0xFFFBBF24)
    )
    AppThemeId.AURORA_PRISM -> AuroraThemeTokens.AuroraPrism.let { spec ->
        darkPalette(
            id = AppThemeId.AURORA_PRISM,
            surface0 = spec.surface0,
            border = spec.border,
            primary = spec.primary,
            primaryBright = spec.primaryBright,
            primaryDim = spec.primaryDim,
            secondary = spec.secondary,
            secondaryDim = spec.secondaryDim,
            accent = spec.accent,
            textPrimary = spec.textPrimary,
            textSecondary = spec.textSecondary,
            textMuted = spec.textMuted
        )
    }
    AppThemeId.PRISM_DAYLIGHT -> AuroraThemeTokens.PrismDaylight.let { spec ->
        LockedInPalette(
            id = AppThemeId.PRISM_DAYLIGHT,
            surface0 = spec.surface0,
            surface1 = Color(0xFFEDF2F8),
            surface2 = Color(0xFFE2E9F3),
            surface3 = Color(0xFFFFFFFF),
            border = spec.border,
            primary = spec.primary,
            primaryBright = spec.primaryBright,
            primaryDim = spec.primaryDim,
            secondary = spec.secondary,
            secondaryDim = spec.secondaryDim,
            accent = spec.accent,
            textPrimary = spec.textPrimary,
            textSecondary = spec.textSecondary,
            textMuted = spec.textMuted,
            isLight = true
        )
    }
    AppThemeId.DEEP_NEBULA -> AuroraThemeTokens.DeepNebula.let { spec ->
        darkPalette(
            id = AppThemeId.DEEP_NEBULA,
            surface0 = spec.surface0,
            border = spec.border,
            primary = spec.primary,
            primaryBright = spec.primaryBright,
            primaryDim = spec.primaryDim,
            secondary = spec.secondary,
            secondaryDim = spec.secondaryDim,
            accent = spec.accent,
            textPrimary = spec.textPrimary,
            textSecondary = spec.textSecondary,
            textMuted = spec.textMuted
        )
    }
}

private fun LockedInPalette.toColorScheme(): ColorScheme = if (isLight) {
    lightColorScheme(
        primary = primary,
        onPrimary = app.omkar.lockedin.core.design.WcagContrast.bestOnColor(primary, darkInk = textPrimary, lightInk = Color.White),
        primaryContainer = primaryDim,
        onPrimaryContainer = primary,
        secondary = secondary,
        onSecondary = app.omkar.lockedin.core.design.WcagContrast.bestOnColor(secondary, darkInk = textPrimary, lightInk = Color.White),
        secondaryContainer = secondaryDim,
        onSecondaryContainer = secondary,
        tertiary = accent,
        onTertiary = app.omkar.lockedin.core.design.WcagContrast.bestOnColor(accent, darkInk = textPrimary, lightInk = Color.White),
        background = surface0,
        onBackground = textPrimary,
        surface = surface1,
        surfaceContainer = surface1,
        onSurface = textPrimary,
        surfaceVariant = surface2,
        onSurfaceVariant = textSecondary,
        outline = border,
        error = error,
        onError = app.omkar.lockedin.core.design.WcagContrast.bestOnColor(error, darkInk = textPrimary, lightInk = Color.White)
    )
} else {
    darkColorScheme(
        primary = primary,
        onPrimary = app.omkar.lockedin.core.design.WcagContrast.bestOnColor(primary, darkInk = surface0, lightInk = textPrimary),
        primaryContainer = primaryDim,
        onPrimaryContainer = primaryBright,
        secondary = secondary,
        onSecondary = app.omkar.lockedin.core.design.WcagContrast.bestOnColor(secondary, darkInk = surface0, lightInk = textPrimary),
        secondaryContainer = secondaryDim,
        onSecondaryContainer = secondary,
        tertiary = accent,
        onTertiary = app.omkar.lockedin.core.design.WcagContrast.bestOnColor(accent, darkInk = surface0, lightInk = textPrimary),
        background = surface0,
        onBackground = textPrimary,
        surface = surface1,
        surfaceContainer = surface1,
        onSurface = textPrimary,
        surfaceVariant = surface2,
        onSurfaceVariant = textSecondary,
        outline = border,
        error = error,
        onError = app.omkar.lockedin.core.design.WcagContrast.bestOnColor(error, darkInk = surface0, lightInk = textPrimary)
    )
}

@Composable
fun LockedInTheme(
    activeTheme: AppThemeId = AppThemeId.OBSIDIAN_TEAL,
    content: @Composable () -> Unit
) {
    val target = paletteForTheme(activeTheme)
    val vividSpec = vividSpecForTheme(activeTheme)
    VividTokens.current = vividSpec

    val scale = rememberMotionDurationScale()
    val animMs = if (scale <= 0f) 0 else 200
    val animSpec = tween<Color>(durationMillis = animMs)

    val animatedPalette = if (animMs == 0) {
        target
    } else {
        target.copy(
            surface0 = animateColorAsState(target.surface0, animSpec, label = "t_s0").value,
            surface1 = animateColorAsState(target.surface1, animSpec, label = "t_s1").value,
            surface2 = animateColorAsState(target.surface2, animSpec, label = "t_s2").value,
            surface3 = animateColorAsState(target.surface3, animSpec, label = "t_s3").value,
            border = animateColorAsState(target.border, animSpec, label = "t_border").value,
            primary = animateColorAsState(target.primary, animSpec, label = "t_primary").value,
            primaryBright = animateColorAsState(target.primaryBright, animSpec, label = "t_primaryB").value,
            primaryDim = animateColorAsState(target.primaryDim, animSpec, label = "t_primaryD").value,
            secondary = animateColorAsState(target.secondary, animSpec, label = "t_secondary").value,
            secondaryDim = animateColorAsState(target.secondaryDim, animSpec, label = "t_secondaryD").value,
            accent = animateColorAsState(target.accent, animSpec, label = "t_accent").value,
            textPrimary = animateColorAsState(target.textPrimary, animSpec, label = "t_tp").value,
            textSecondary = animateColorAsState(target.textSecondary, animSpec, label = "t_ts").value
        )
    }

    val colorRoles = colorRolesFromPalette(animatedPalette)
    CompositionLocalProvider(
        LocalLockedInPalette provides animatedPalette,
        LocalSpacing provides SpacingTokens.Default,
        LocalRadius provides RadiusTokens.Default,
        LocalElevation provides ElevationTokens.Default,
        LocalMotionSpecs provides MotionSpecs.Default,
        LocalColorRoles provides colorRoles
    ) {
        val configLocales = LocalConfiguration.current.locales
        val activeLocale = if (!configLocales.isEmpty) configLocales.get(0) else Locale.getDefault()
        MaterialTheme(
            colorScheme = animatedPalette.toColorScheme(),
            typography = auroraTypographyForLocale(activeLocale),
            content = content
        )
    }
}
