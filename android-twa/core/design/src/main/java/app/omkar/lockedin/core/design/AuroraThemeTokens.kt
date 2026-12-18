package app.omkar.lockedin.core.design

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * v3.0.0 Ascendant "Aurora / Prism" visual identity tokens.
 * All text/surface pairs are calibrated for WCAG AA (>= 4.5:1) contrast.
 */
data class AuroraPaletteSpec(
    val surface0: Color,
    val border: Color,
    val primary: Color,
    val primaryBright: Color,
    val primaryDim: Color,
    val secondary: Color,
    val secondaryDim: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val isLight: Boolean
)

object AuroraThemeTokens {
    val AuroraPrism = AuroraPaletteSpec(
        surface0 = Color(0xFF070B14),
        border = Color(0xFF1E2B45),
        primary = Color(0xFF38BDF8),
        primaryBright = Color(0xFF7DD3FC),
        primaryDim = Color(0xFF0C4A6E),
        secondary = Color(0xFF2DD4BF),
        secondaryDim = Color(0xFF115E59),
        accent = Color(0xFFA78BFA),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFCBD5E1),
        textMuted = Color(0xFF94A3B8),
        isLight = false
    )

    val PrismDaylight = AuroraPaletteSpec(
        surface0 = Color(0xFFF4F7FB),
        border = Color(0xFFC7D2E5),
        primary = Color(0xFF1D4ED8),
        primaryBright = Color(0xFF2563EB),
        primaryDim = Color(0xFFDBEAFE),
        secondary = Color(0xFF0F766E),
        secondaryDim = Color(0xFFCCFBF1),
        accent = Color(0xFF7C3AED),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF334155),
        textMuted = Color(0xFF475569),
        isLight = true
    )

    val DeepNebula = AuroraPaletteSpec(
        surface0 = Color(0xFF090612),
        border = Color(0xFF2D1E4A),
        primary = Color(0xFFA855F7),
        primaryBright = Color(0xFFC084FC),
        primaryDim = Color(0xFF3B0764),
        secondary = Color(0xFF38BDF8),
        secondaryDim = Color(0xFF0C4A6E),
        accent = Color(0xFFF472B6),
        textPrimary = Color(0xFFFAF5FF),
        textSecondary = Color(0xFFE2D9F3),
        textMuted = Color(0xFFB8A9D9),
        isLight = false
    )
}

object V3TypographyTokens {
    val HeroDisplay = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.75).sp
    )

    val SectionEyebrow = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.1.sp
    )

    val MetricReadout = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    )
}

object V3MotionTokens {
    const val COPILOT_SHEET_DAMPING = 0.84f
    const val AURORA_SPRING_STIFFNESS = 360f

    fun <T> auroraSpring(scale: Float): SpringSpec<T> = spring(
        dampingRatio = (COPILOT_SHEET_DAMPING * scale.coerceIn(0.1f, 1f)).coerceIn(0.2f, 1f),
        stiffness = if (scale <= 0f) Spring.StiffnessHigh else AURORA_SPRING_STIFFNESS
    )
}
