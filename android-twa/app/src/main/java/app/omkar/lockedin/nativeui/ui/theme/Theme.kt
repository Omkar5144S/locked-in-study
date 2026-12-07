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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.AppThemeId

@Immutable
data class LockedInPalette(
    val id: AppThemeId,
    val bg: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val primary: Color,
    val primaryBright: Color,
    val primaryDim: Color,
    val secondary: Color,
    val secondaryDim: Color,
    val accent: Color,
    val textPrimary: Color = TextPrimary,
    val textSecondary: Color = TextSecondary,
    val textMuted: Color = TextMuted,
    val isLight: Boolean = false
)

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

val LocalLockedInPalette = staticCompositionLocalOf {
    paletteForTheme(AppThemeId.MIDNIGHT_OBSIDIAN)
}

fun Modifier.luminousStudySurface(corner: androidx.compose.ui.unit.Dp = 18.dp): Modifier = this
    .background(Brush.linearGradient(listOf(Color(0xFF171716), Color(0xFF0B0B0D))), RoundedCornerShape(corner))
    .border(1.dp, AmberStreak.copy(alpha = 0.18f), RoundedCornerShape(corner))

fun paletteForTheme(themeId: AppThemeId): LockedInPalette = when (themeId) {
    AppThemeId.MIDNIGHT_OBSIDIAN -> LockedInPalette(
        id = AppThemeId.MIDNIGHT_OBSIDIAN,
        bg = ObsidianBg,
        surface = SlateSurface,
        elevated = SlateElevated,
        border = SlateBorder,
        primary = IndigoPrimary,
        primaryBright = IndigoBright,
        primaryDim = IndigoDim,
        secondary = EmeraldFocus,
        secondaryDim = EmeraldDim,
        accent = AmberStreak
    )
    AppThemeId.OBSIDIAN_TACTICAL -> LockedInPalette(
        id = AppThemeId.OBSIDIAN_TACTICAL,
        bg = ObsidianTacticalBg,
        surface = Color(0xFF10131C),
        elevated = Color(0xFF171B28),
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
        bg = EInkPaperBg,
        surface = Color(0xFFEDE9DF),
        elevated = Color(0xFFE3DEC8),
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
    AppThemeId.NORDIC_SLATE -> LockedInPalette(
        id = AppThemeId.NORDIC_SLATE,
        bg = NordicSlateBg,
        surface = Color(0xFF131E2E),
        elevated = Color(0xFF1B293D),
        border = Color(0xFF2A3D58),
        primary = Color(0xFF38BDF8),
        primaryBright = Color(0xFF7DD3FC),
        primaryDim = Color(0xFF0C4A6E),
        secondary = Color(0xFF34D399),
        secondaryDim = Color(0xFF064E3B),
        accent = Color(0xFFFBBF24),
        textPrimary = Color(0xFFF1F5F9),
        textSecondary = Color(0xFFCBD5E1),
        textMuted = Color(0xFF94A3B8)
    )
    AppThemeId.AMBER_TERMINAL -> LockedInPalette(
        id = AppThemeId.AMBER_TERMINAL,
        bg = AmberTerminalBg,
        surface = Color(0xFF15100C),
        elevated = Color(0xFF201811),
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
    AppThemeId.CYBER_OBSIDIAN -> LockedInPalette(
        id = AppThemeId.CYBER_OBSIDIAN,
        bg = Color(0xFF07090F),
        surface = Color(0xFF0E121B),
        elevated = Color(0xFF151B28),
        border = Color(0xFF1F2A3D),
        primary = CyberObsidianAccent,
        primaryBright = Color(0xFF5EEAD4),
        primaryDim = Color(0xFF0F3D38),
        secondary = Color(0xFF00E5FF),
        secondaryDim = Color(0xFF0B3A4A),
        accent = MidnightGoldAccent
    )
    AppThemeId.MIDNIGHT_GOLD -> LockedInPalette(
        id = AppThemeId.MIDNIGHT_GOLD,
        bg = Color(0xFF08080C),
        surface = Color(0xFF121219),
        elevated = Color(0xFF1A1A24),
        border = Color(0xFF2B281E),
        primary = MidnightGoldAccent,
        primaryBright = Color(0xFFFDE047),
        primaryDim = Color(0xFF42340A),
        secondary = Color(0xFFF59E0B),
        secondaryDim = Color(0xFF452707),
        accent = Color(0xFF38BDF8)
    )
    AppThemeId.EMERALD_STEALTH -> LockedInPalette(
        id = AppThemeId.EMERALD_STEALTH,
        bg = Color(0xFF060B09),
        surface = Color(0xFF0D1612),
        elevated = Color(0xFF14221C),
        border = Color(0xFF1E352B),
        primary = EmeraldStealthAccent,
        primaryBright = Color(0xFF34D399),
        primaryDim = Color(0xFF064E3B),
        secondary = Color(0xFF059669),
        secondaryDim = Color(0xFF063B2C),
        accent = CyberObsidianAccent
    )
    AppThemeId.AMOLED_BLACK -> LockedInPalette(
        id = AppThemeId.AMOLED_BLACK,
        bg = Color(0xFF000000),
        surface = Color(0xFF08090D),
        elevated = Color(0xFF11131C),
        border = Color(0xFF1E2233),
        primary = IndigoPrimary,
        primaryBright = IndigoBright,
        primaryDim = IndigoDim,
        secondary = EmeraldFocus,
        secondaryDim = EmeraldDim,
        accent = AmberStreak
    )
    AppThemeId.CYBER_EMERALD -> LockedInPalette(
        id = AppThemeId.CYBER_EMERALD,
        bg = Color(0xFF050D0B),
        surface = Color(0xFF0B1915),
        elevated = Color(0xFF112620),
        border = Color(0xFF1C3E34),
        primary = Color(0xFF10B981),
        primaryBright = Color(0xFF34D399),
        primaryDim = Color(0xFF064E3B),
        secondary = Color(0xFF22D3EE),
        secondaryDim = Color(0xFF0E7490),
        accent = Color(0xFFF59E0B)
    )
    AppThemeId.SOLAR_AMBER -> LockedInPalette(
        id = AppThemeId.SOLAR_AMBER,
        bg = Color(0xFF0F0B05),
        surface = Color(0xFF1A140B),
        elevated = Color(0xFF261D10),
        border = Color(0xFF3D2E18),
        primary = Color(0xFFF59E0B),
        primaryBright = Color(0xFFFBBF24),
        primaryDim = Color(0xFF78350F),
        secondary = Color(0xFF10B981),
        secondaryDim = Color(0xFF064E3B),
        accent = Color(0xFFFB923C)
    )
    AppThemeId.SAKURA_DUSK -> LockedInPalette(
        id = AppThemeId.SAKURA_DUSK,
        bg = Color(0xFF100912),
        surface = Color(0xFF1C1020),
        elevated = Color(0xFF28182E),
        border = Color(0xFF3F2547),
        primary = Color(0xFFEC4899),
        primaryBright = Color(0xFFF472B6),
        primaryDim = Color(0xFF831843),
        secondary = Color(0xFFA855F7),
        secondaryDim = Color(0xFF581C87),
        accent = Color(0xFFFBBF24)
    )
}

private fun LockedInPalette.toColorScheme(): ColorScheme = if (isLight) {
    lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryDim,
        onPrimaryContainer = primary,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryDim,
        onSecondaryContainer = secondary,
        tertiary = accent,
        onTertiary = Color.White,
        background = bg,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = elevated,
        onSurfaceVariant = textSecondary,
        outline = border,
        error = CrimsonAlert,
        onError = Color.White
    )
} else {
    darkColorScheme(
        primary = primary,
        onPrimary = textPrimary,
        primaryContainer = primaryDim,
        onPrimaryContainer = primaryBright,
        secondary = secondary,
        onSecondary = bg,
        secondaryContainer = secondaryDim,
        onSecondaryContainer = secondary,
        tertiary = accent,
        onTertiary = bg,
        background = bg,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = elevated,
        onSurfaceVariant = textSecondary,
        outline = border,
        error = CrimsonAlert,
        onError = textPrimary
    )
}

@Composable
fun LockedInTheme(
    activeTheme: AppThemeId = AppThemeId.MIDNIGHT_OBSIDIAN,
    content: @Composable () -> Unit
) {
    val palette = paletteForTheme(activeTheme)
    CompositionLocalProvider(LocalLockedInPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = LockedInTypography,
            content = content
        )
    }
}
