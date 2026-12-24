package app.omkar.lockedin.core.design

import androidx.compose.ui.graphics.Color

/**
 * Milestone C3 "Vivid" token overlay, extended in Milestone W (v3.3.0) with
 * 6 color-theory harmonized premium theme palettes.
 *
 * Dark-first palette layered on top of [AuroraThemeTokens] without modifying it.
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
    val textSecondary: Color,
    val accentSecondary: Color = warmingStreak,
    val glowAccent: Color = deepFocus.copy(alpha = 0.22f)
) {
    // W2 semantic aliases
    val baseBg: Color get() = background
    val border: Color get() = elevationBorder
    val accentPrimary: Color get() = deepFocus
    val warning: Color get() = warmingStreak
    val success: Color get() = recovery
}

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
        textSecondary = Color(0xFFCBD5E1),
        accentSecondary = Color(0xFFF59E0B),
        glowAccent = Color(0x382DD4BF)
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
        textSecondary = Color(0xFF334155),
        accentSecondary = Color(0xFF92400E),
        glowAccent = Color(0x280F766E)
    )

    // ── W2: 6 Color-Theory Harmonized Premium Themes (all WCAG AA calibrated) ──

    /** 1. Default dark: Obsidian base, teal primary (analogous cyan), warm amber secondary (complementary). */
    val ObsidianTeal = VividPaletteSpec(
        name = "Obsidian Teal",
        isLight = false,
        background = Color(0xFF0D1117),
        surface = Color(0xFF131922),
        elevation = Color(0xFF1A222E),
        elevationBorder = Color(0x24334155),
        borderWidthDp = 1f,
        deepFocus = Color(0xFF2DD4BF),       // Teal 400
        warmingStreak = Color(0xFFF59E0B),   // Amber 500
        recovery = Color(0xFF34D399),        // Emerald 400
        error = Color(0xFFF87171),           // Crimson/Red 400
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFCBD5E1),
        accentSecondary = Color(0xFFF59E0B),
        glowAccent = Color(0x382DD4BF)
    )

    /** 2. Dark warm: Deep espresso base, ember orange primary, gold secondary (analogous warm triad). */
    val WarmEmber = VividPaletteSpec(
        name = "Warm Ember",
        isLight = false,
        background = Color(0xFF1A1410),
        surface = Color(0xFF231B15),
        elevation = Color(0xFF2C221B),
        elevationBorder = Color(0x30574133),
        borderWidthDp = 1f,
        deepFocus = Color(0xFFF97316),       // Ember Orange 500
        warmingStreak = Color(0xFFFBBF24),   // Gold 400
        recovery = Color(0xFF4ADE80),        // Emerald 400
        error = Color(0xFFF87171),           // Crimson 400
        textPrimary = Color(0xFFFFF7ED),
        textSecondary = Color(0xFFE7D6C4),
        accentSecondary = Color(0xFFFBBF24),
        glowAccent = Color(0x38F97316)
    )

    /** 3. Dark cool: Slate blue base, sky blue primary, violet secondary (cool analogous). */
    val NordicSlate = VividPaletteSpec(
        name = "Nordic Slate",
        isLight = false,
        background = Color(0xFF0F172A),
        surface = Color(0xFF162036),
        elevation = Color(0xFF1E2B45),
        elevationBorder = Color(0x33475569),
        borderWidthDp = 1f,
        deepFocus = Color(0xFF38BDF8),       // Sky 400
        warmingStreak = Color(0xFFFBBF24),   // Amber 400
        recovery = Color(0xFF34D399),        // Emerald 400
        error = Color(0xFFF87171),           // Red 400
        textPrimary = Color(0xFFF1F5F9),
        textSecondary = Color(0xFFCBD5E1),
        accentSecondary = Color(0xFFA78BFA), // Violet 400
        glowAccent = Color(0x3838BDF8)
    )

    /** 4. Dark twilight: Deep plum base, violet primary, magenta secondary (analogous cool-warm). */
    val VioletFocus = VividPaletteSpec(
        name = "Violet Focus",
        isLight = false,
        background = Color(0xFF1A1428),
        surface = Color(0xFF231B35),
        elevation = Color(0xFF2C2242),
        elevationBorder = Color(0x38584182),
        borderWidthDp = 1f,
        deepFocus = Color(0xFFC084FC),       // Violet 400 (AA on #2C2242)
        warmingStreak = Color(0xFFFBBF24),   // Amber 400
        recovery = Color(0xFF34D399),        // Emerald 400
        error = Color(0xFFFB7185),           // Rose 400
        textPrimary = Color(0xFFFAF5FF),
        textSecondary = Color(0xFFE2D9F3),
        accentSecondary = Color(0xFFF472B6), // Magenta/Pink 400
        glowAccent = Color(0x38A855F7)
    )

    /** 5. Light warm: Warm ivory paper, indigo primary, forest green secondary (split-complementary). */
    val DaybreakPaper = VividPaletteSpec(
        name = "Daybreak Paper",
        isLight = true,
        background = Color(0xFFF8F5EE),
        surface = Color(0xFFFEFCF8),
        elevation = Color(0xFFECE6D8),
        elevationBorder = Color(0x3378716C),
        borderWidthDp = 1f,
        deepFocus = Color(0xFF4338CA),       // Indigo 700 (AA on ivory & elevation)
        warmingStreak = Color(0xFF92400E),   // Amber 800
        recovery = Color(0xFF166534),        // Forest Green 800
        error = Color(0xFFB91C1C),           // Red 700
        textPrimary = Color(0xFF1C1917),
        textSecondary = Color(0xFF44403C),
        accentSecondary = Color(0xFF166534),
        glowAccent = Color(0x284F46E5)
    )

    /**
     * 6. Light minimal: Crisp white base, royal blue primary, burnt orange secondary (complementary).
     * Tuned in v3.3.0.8.1.2 for >= 6.0:1 headroom on elevation (#EEF0F3).
     */
    val CleanSlate = VividPaletteSpec(
        name = "Clean Slate",
        isLight = true,
        background = Color(0xFFFAFAFA),
        surface = Color(0xFFFFFFFF),
        elevation = Color(0xFFEEF0F3),
        elevationBorder = Color(0x260F172A),
        borderWidthDp = 1f,
        deepFocus = Color(0xFF1D4ED8),       // Blue 700 (AA on white & elevation)
        warmingStreak = Color(0xFF9A3412),   // Orange 800
        recovery = Color(0xFF065F46),        // Emerald 800 (was 047857 @ 4.80:1 -> 6.5+:1)
        error = Color(0xFFB91C1C),           // Red 700
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF334155),
        accentSecondary = Color(0xFF9A3412), // Burnt Orange 800 (was C2410C @ 4.54:1 -> 6.4+:1)
        glowAccent = Color(0x282563EB)
    )

    /** Ordered list of the 6 curated Milestone W themes shown in Settings → Appearance. */
    val premiumThemes: List<VividPaletteSpec> = listOf(
        ObsidianTeal,
        WarmEmber,
        NordicSlate,
        VioletFocus,
        DaybreakPaper,
        CleanSlate
    )

    /** Active theme palette override updated by `LockedInTheme`. */
    @Volatile
    var current: VividPaletteSpec = ObsidianTeal

    fun forLight(isLight: Boolean): VividPaletteSpec = if (isLight) Light else Dark

    /** Returns true when every accent, text, and button-ink role passes WCAG AA (4.5:1). */
    fun passesWcagAA(spec: VividPaletteSpec): Boolean {
        val surfaces = listOf(spec.background, spec.surface, spec.elevation)
        val foregrounds = accentPairs(spec) + listOf(
            "textPrimary" to spec.textPrimary,
            "textSecondary" to spec.textSecondary,
            "accentSecondary" to spec.accentSecondary
        )
        val onSurfaceOk = foregrounds.all { (_, fg) ->
            surfaces.all { bg -> WcagContrast.meetsWcagAA(fg, bg) }
        }
        val onPrimaryInk = WcagContrast.bestOnColor(spec.deepFocus, darkInk = spec.background, lightInk = Color.White)
        val onErrorInk = WcagContrast.bestOnColor(spec.error, darkInk = spec.background, lightInk = Color.White)
        val buttonInkOk = WcagContrast.meetsWcagAA(onPrimaryInk, spec.deepFocus) &&
            WcagContrast.meetsWcagAA(onErrorInk, spec.error)
        return onSurfaceOk && buttonInkOk
    }

    /** Accent-on-base pairs for audit / tests. */
    fun accentPairs(spec: VividPaletteSpec): List<Pair<String, Color>> = listOf(
        "deepFocus" to spec.deepFocus,
        "warmingStreak" to spec.warmingStreak,
        "recovery" to spec.recovery,
        "error" to spec.error
    )
}
