package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.nativeui.ui.home.FocusTimerLogic

/**
 * Brand font family. Plus Jakarta Sans source files live in
 * `public/assets/fonts/` (e.g. `119-PlusJakartaSans-latin-400.woff2`).
 *
 * Android Compose needs those files copied into `android-twa/app/src/main/res/font/`
 * as `.ttf`/`.otf` and referenced via a `res/font/plus_jakarta_sans.xml` before they
 * can be wired here. Until then we fall back to SansSerif so the build stays green.
 */
val LockedInFontFamily: FontFamily = AuroraTypographyTokens.SpaceGrotesk

/** C1: brand typography now pairs Space Grotesk headings with Inter body/labels. */
val LockedInTypography: Typography = AuroraTypography

/** 56 sp tabular numeral timer style in JetBrains Mono so digits never shift. */
val DisplayTimerStyle: TextStyle = AuroraTypographyTokens.TimerStyle

/** Apply tabular numerals (`tnum`) to any typography slot used for timers or counters. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Landscape timer typography slot sized from [FocusTimerLogic.landscapeTimerFontSizeSp] with `tnum`. */
fun landscapeTimerTextStyle(formattedTime: String): TextStyle {
    val sizeSp = FocusTimerLogic.landscapeTimerFontSizeSp(formattedTime)
    return TextStyle(
        fontFamily = AuroraTypographyTokens.JetBrainsMono,
        fontWeight = FontWeight.Normal,
        fontSize = sizeSp.sp,
        lineHeight = (sizeSp + 6f).sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    )
}

/** Compact 10 sp nav label style for 360dp compact screens. */
val NavLabelCompactStyle = TextStyle(
    fontFamily = AuroraTypographyTokens.Inter,
    fontWeight = FontWeight.Medium,
    fontSize = 10.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.2.sp
)

/** Dynamic tabular timer style for the Bento FocusEngineTile ring. */
fun focusTileTimerTextStyle(digitSp: Float): TextStyle = LockedInTypography.displaySmall.copy(
    fontFamily = AuroraTypographyTokens.JetBrainsMono,
    fontSize = digitSp.sp,
    fontFeatureSettings = "tnum"
)

/** Dynamic serif style for rendered math/chemical formulas on FormulaCanvas. */
fun formulaTextStyle(fontSizePx: Float, density: Float, italic: Boolean = false): TextStyle = TextStyle(
    fontSize = (fontSizePx / density).sp,
    fontFamily = FontFamily.Serif,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal
)

/** Dynamic big-operator style (e.g. summation/integral) on FormulaCanvas. */
fun formulaBigOpTextStyle(fontSizePx: Float, density: Float): TextStyle = TextStyle(
    fontSize = (fontSizePx * 1.35f / density).sp,
    fontWeight = FontWeight.Normal
)
