package app.omkar.lockedin.core.design

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * v3.3.0.8.1.2 G3e: ensures default theme uses Obsidian Teal primary (not legacy indigo purple)
 * and luminance-aware ink selection prevents white-on-bright-accent failures.
 */
class ColorTokensTest {

    private val legacyIndigoPurple = Color(0xFF6366F1)

    @Test
    fun defaultTheme_isNotLegacyIndigoPurple() {
        assertNotEquals(legacyIndigoPurple, VividTokens.ObsidianTeal.deepFocus)
        assertEquals(Color(0xFF2DD4BF), VividTokens.ObsidianTeal.deepFocus)
    }

    @Test
    fun bestOnColor_picksDarkInkForBrightDarkThemePrimaries() {
        listOf(
            VividTokens.ObsidianTeal,
            VividTokens.WarmEmber,
            VividTokens.NordicSlate,
            VividTokens.VioletFocus
        ).forEach { spec ->
            val picked = WcagContrast.bestOnColor(
                background = spec.deepFocus,
                darkInk = spec.background,
                lightInk = Color.White
            )
            assertEquals("${spec.name} should pick dark ink on bright primary", spec.background, picked)
        }
    }

    @Test
    fun bestOnColor_picksWhiteInkForDeepLightThemePrimaries() {
        listOf(
            VividTokens.DaybreakPaper,
            VividTokens.CleanSlate
        ).forEach { spec ->
            val picked = WcagContrast.bestOnColor(
                background = spec.deepFocus,
                darkInk = spec.textPrimary,
                lightInk = Color.White
            )
            assertEquals("${spec.name} should pick white ink on deep primary", Color.White, picked)
        }
    }
}
