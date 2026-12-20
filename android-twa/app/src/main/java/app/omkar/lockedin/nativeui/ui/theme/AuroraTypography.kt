package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.R

/**
 * Milestone C1 typography pairing.
 *
 * - Space Grotesk: display / headline / title roles (headings).
 * - Inter: body / label roles (reading & UI copy).
 * - JetBrains Mono: tabular timer + counter overrides (`tnum`).
 *
 * Font files are bundled as variable TTFs in `res/font/` so the app stays
 * fully offline-first (no downloadable Google Fonts provider dependency).
 */
object AuroraTypographyTokens {
    val SpaceGrotesk: FontFamily = FontFamily(
        Font(R.font.space_grotesk, weight = FontWeight.Normal),
        Font(R.font.space_grotesk, weight = FontWeight.Medium),
        Font(R.font.space_grotesk, weight = FontWeight.SemiBold),
        Font(R.font.space_grotesk, weight = FontWeight.Bold)
    )

    val Inter: FontFamily = FontFamily(
        Font(R.font.inter, weight = FontWeight.Normal),
        Font(R.font.inter, weight = FontWeight.Medium),
        Font(R.font.inter, weight = FontWeight.SemiBold),
        Font(R.font.inter, weight = FontWeight.Bold)
    )

    val JetBrainsMono: FontFamily = FontFamily(
        Font(R.font.jetbrains_mono, weight = FontWeight.Normal),
        Font(R.font.jetbrains_mono, weight = FontWeight.Medium),
        Font(R.font.jetbrains_mono, weight = FontWeight.Bold)
    )

    /** Timer / counter override style: 64sp JetBrains Mono + tabular numerals (H-D3). */
    val TimerStyle: TextStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 64.sp,
        lineHeight = 70.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum"
    )

    /** Overline style: 12sp Inter Medium uppercase tracking 1.2sp (H-D3 / WCAG floor). */
    val OverlineStyle: TextStyle = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.2.sp
    )
}

val AuroraTypography: Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = AuroraTypographyTokens.SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = AuroraTypographyTokens.SpaceGrotesk,
        fontWeight = FontWeight.SemiBold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontFamily = AuroraTypographyTokens.SpaceGrotesk,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = AuroraTypographyTokens.SpaceGrotesk,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = AuroraTypographyTokens.SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = AuroraTypographyTokens.SpaceGrotesk,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = AuroraTypographyTokens.SpaceGrotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = AuroraTypographyTokens.SpaceGrotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = AuroraTypographyTokens.SpaceGrotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = AuroraTypographyTokens.Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = AuroraTypographyTokens.Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontFamily = AuroraTypographyTokens.Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontFamily = AuroraTypographyTokens.Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = AuroraTypographyTokens.Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = AuroraTypographyTokens.Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    )
)
