package app.omkar.lockedin.core.design

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.3.0.8.1.2 G3e: enforces WCAG AA (4.5:1) across all 6 Vivid themes,
 * including primary/error button foreground inks selected by [WcagContrast.bestOnColor].
 */
class ThemeHarmonyTest {

    @Test
    fun allSixThemes_passWcagAAOnSurfacesAndButtonInks() {
        VividTokens.premiumThemes.forEach { spec ->
            assertTrue(
                "${spec.name} failed VividTokens.passesWcagAA",
                VividTokens.passesWcagAA(spec)
            )
            val onPrimary = WcagContrast.bestOnColor(
                background = spec.deepFocus,
                darkInk = if (spec.isLight) spec.textPrimary else spec.background,
                lightInk = Color.White
            )
            val ratio = WcagContrast.contrastRatio(onPrimary, spec.deepFocus)
            assertTrue(
                "${spec.name} onPrimary ratio $ratio < 4.5",
                ratio >= 4.5
            )
        }
    }
}
