package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.R
import java.util.Locale

/**
 * Tactile Focus typography pairing (v3.5.7 G1).
 *
 * - Fraunces (OFL 1.1, capped at Regular + SemiBold): display / headline / note-snippet roles.
 * - Space Grotesk: title roles (preserved from C1).
 * - Inter (OFL 1.1, already bundled in res/font/): body / label / overline roles.
 * - JetBrains Mono: tabular timer + counter overrides (`tnum`).
 *
 * Font files are bundled as variable TTFs in `res/font/` so the app stays
 * fully offline-first (no downloadable Google Fonts provider dependency).
 * OFL license texts live in `assets/licenses/`.
 */
object AuroraTypographyTokens {
    val Fraunces: FontFamily = FontFamily(
        Font(
            resId = R.font.fraunces,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(FontWeight.Normal.weight)
            )
        ),
        Font(
            resId = R.font.fraunces,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(FontWeight.SemiBold.weight)
            )
        )
    )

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

    /** Note-snippet style: editorial Fraunces Regular for quoted/previewed note copy. */
    val NoteSnippetStyle: TextStyle = TextStyle(
        fontFamily = Fraunces,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp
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
        fontFamily = AuroraTypographyTokens.Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = AuroraTypographyTokens.Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontFamily = AuroraTypographyTokens.Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = AuroraTypographyTokens.Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = AuroraTypographyTokens.Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = AuroraTypographyTokens.Fraunces,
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

/**
 * Returns locale-adjusted [Typography] (v3.5.7 G1).
 *
 * For Devanagari (`Locale("hi")`), expands body/title lineHeight by 1.2x via
 * `(lineHeight.value * 1.2f).sp` (avoiding `TextUnit * Float`, which does not compile)
 * and sets title letterSpacing to `0.02.em` so matras never clip or sprawl.
 * All non-Hindi locales return [AuroraTypography] unchanged.
 */
fun auroraTypographyForLocale(locale: Locale = Locale.getDefault()): Typography {
    if (!locale.language.equals("hi", ignoreCase = true)) return AuroraTypography
    return AuroraTypography.copy(
        titleLarge = AuroraTypography.titleLarge.copy(
            lineHeight = (AuroraTypography.titleLarge.lineHeight.value * 1.2f).sp,
            letterSpacing = 0.02.em
        ),
        titleMedium = AuroraTypography.titleMedium.copy(
            lineHeight = (AuroraTypography.titleMedium.lineHeight.value * 1.2f).sp,
            letterSpacing = 0.02.em
        ),
        titleSmall = AuroraTypography.titleSmall.copy(
            lineHeight = (AuroraTypography.titleSmall.lineHeight.value * 1.2f).sp,
            letterSpacing = 0.02.em
        ),
        bodyLarge = AuroraTypography.bodyLarge.copy(
            lineHeight = (AuroraTypography.bodyLarge.lineHeight.value * 1.2f).sp
        ),
        bodyMedium = AuroraTypography.bodyMedium.copy(
            lineHeight = (AuroraTypography.bodyMedium.lineHeight.value * 1.2f).sp
        ),
        bodySmall = AuroraTypography.bodySmall.copy(
            lineHeight = (AuroraTypography.bodySmall.lineHeight.value * 1.2f).sp
        )
    )
}
