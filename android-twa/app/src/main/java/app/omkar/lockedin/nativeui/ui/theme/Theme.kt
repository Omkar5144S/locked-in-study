package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ObsidianColorScheme = darkColorScheme(
    primary = IndigoPrimary,
    onPrimary = TextPrimary,
    primaryContainer = IndigoDim,
    onPrimaryContainer = IndigoBright,
    secondary = EmeraldFocus,
    onSecondary = ObsidianBg,
    secondaryContainer = EmeraldDim,
    onSecondaryContainer = EmeraldFocus,
    tertiary = AmberStreak,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder,
    error = CrimsonAlert,
    onError = TextPrimary
)

@Composable
fun LockedInTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ObsidianColorScheme,
        typography = LockedInTypography,
        content = content
    )
}
