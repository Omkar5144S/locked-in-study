package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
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
    val accent: Color
)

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

private fun LockedInPalette.toColorScheme(): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = TextPrimary,
    primaryContainer = primaryDim,
    onPrimaryContainer = primaryBright,
    secondary = secondary,
    onSecondary = bg,
    secondaryContainer = secondaryDim,
    onSecondaryContainer = secondary,
    tertiary = accent,
    onTertiary = bg,
    background = bg,
    onBackground = TextPrimary,
    surface = surface,
    onSurface = TextPrimary,
    surfaceVariant = elevated,
    onSurfaceVariant = TextSecondary,
    outline = border,
    error = CrimsonAlert,
    onError = TextPrimary
)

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
