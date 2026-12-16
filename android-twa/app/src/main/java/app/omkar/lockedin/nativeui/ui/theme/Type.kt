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
val LockedInFontFamily: FontFamily = FontFamily.SansSerif

val LockedInTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    )
)

/** 56 sp tabular numeral timer style with tight tracking so digits never shift. */
val DisplayTimerStyle = TextStyle(
    fontFamily = LockedInFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 56.sp,
    lineHeight = 62.sp,
    letterSpacing = (-1.5).sp,
    fontFeatureSettings = "tnum"
)

/** Apply tabular numerals (`tnum`) to any typography slot used for timers or counters. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Landscape timer typography slot sized from [FocusTimerLogic.landscapeTimerFontSizeSp] with `tnum`. */
fun landscapeTimerTextStyle(formattedTime: String): TextStyle {
    val sizeSp = FocusTimerLogic.landscapeTimerFontSizeSp(formattedTime)
    return TextStyle(
        fontFamily = LockedInFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = sizeSp.sp,
        lineHeight = (sizeSp + 6f).sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    )
}

/** Compact 10 sp nav label style for 360dp compact screens. */
val NavLabelCompactStyle = TextStyle(
    fontFamily = LockedInFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 10.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.2.sp
)

/** Dynamic tabular timer style for the Bento FocusEngineTile ring. */
fun focusTileTimerTextStyle(digitSp: Float): TextStyle = LockedInTypography.displaySmall.copy(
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
