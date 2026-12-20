package app.omkar.lockedin.core.design

import androidx.compose.ui.graphics.Color

/**
 * Milestone C3 "Vivid" token overlay.
 *
 * Dark-first palette layered on top of [AuroraThemeTokens] without modifying it.
 * Only Focus Home (timer glow, streak, session state) and Today Command Center
 * (prediction gauge, weak-chapter badge, mission card accents) consume these.
 */
data class VividPaletteSpec(
    val name: String,
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val elevation: Color,
    val elevationBorder: Color,
    val borderWidthDp: Float,
    val deepFocus: Color,
    val warmingStreak: Color,
    val recovery: Color,
    val error: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

object VividTokens {
    private val WhiteBorder8 = Color(0x14FFFFFF)
    private val InkBorder8 = Color(0x14000000)

    val Dark = VividPaletteSpec(
        name = "VividDark",
        isLight = false,
        background = Color(0xFF0D1117),
        surface = Color(0xFF11161D),
        elevation = Color(0xFF161D26),
        elevationBorder = WhiteBorder8,
        borderWidthDp = 1f,
        deepFocus = Color(0xFF2DD4BF),
        warmingStreak = Color(0xFFF59E0B),
        recovery = Color(0xFF10B981),
        error = Color(0xFFEF4444),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFCBD5E1)
    )

    val Light = VividPaletteSpec(
        name = "VividLight",
        isLight = true,
        background = Color(0xFFF6F8FB),
        surface = Color(0xFFFFFFFF),
        elevation = Color(0xFFEEF2F7),
        elevationBorder = InkBorder8,
        borderWidthDp = 1f,
        deepFocus = Color(0xFF0F766E),
        warmingStreak = Color(0xFF92400E),
        recovery = Color(0xFF047857),
        error = Color(0xFFB91C1C),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF334155)
    )

    fun forLight(isLight: Boolean): VividPaletteSpec = if (isLight) Light else Dark

    /** Returns true when every accent on both background and elevation passes WCAG AA (4.5:1). */
    fun passesWcagAA(spec: VividPaletteSpec): Boolean =
        accentPairs(spec).all { (_, fg) ->
            WcagContrast.meetsWcagAA(fg, spec.background) &&
                WcagContrast.meetsWcagAA(fg, spec.elevation)
        }

    /** Accent-on-base pairs for audit / tests. */
    fun accentPairs(spec: VividPaletteSpec): List<Pair<String, Color>> = listOf(
        "deepFocus" to spec.deepFocus,
        "warmingStreak" to spec.warmingStreak,
        "recovery" to spec.recovery,
        "error" to spec.error
    )
}
