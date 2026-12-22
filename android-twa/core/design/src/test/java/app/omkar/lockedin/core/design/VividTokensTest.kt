package app.omkar.lockedin.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Milestone C3: Vivid token overlay + WCAG AA contrast audit. */
class VividTokensTest {

    @Test
    fun darkFirstTokensMatchSpec() {
        val dark = VividTokens.Dark
        assertEquals(0xFF0D1117, dark.background.toArgb())
        assertEquals(0xFF11161D, dark.surface.toArgb())
        assertEquals(0xFF161D26, dark.elevation.toArgb())
        assertEquals(8, kotlin.math.round(dark.elevationBorder.alpha * 100f).toInt())
        assertEquals(0xFF2DD4BF, dark.deepFocus.toArgb())
        assertEquals(0xFFF59E0B, dark.warmingStreak.toArgb())
        assertEquals(0xFF10B981, dark.recovery.toArgb())
        assertEquals(0xFFEF4444, dark.error.toArgb())
        assertEquals(1f, dark.borderWidthDp)
    }

    @Test
    fun lightVariantExistsAndDiffersFromDark() {
        val light = VividTokens.forLight(true)
        val dark = VividTokens.forLight(false)
        assertTrue(light.isLight)
        assertTrue(!dark.isLight)
        assertTrue(light.background != dark.background)
        assertTrue(light.deepFocus != dark.deepFocus)
    }

    @Test
    fun accentOnBasePairsReportContrast() {
        val failures = mutableListOf<String>()
        listOf(VividTokens.Dark, VividTokens.Light).forEach { spec ->
            VividTokens.accentPairs(spec).forEach { (name, fg) ->
                val ratio = WcagContrast.contrastRatio(fg, spec.background)
                if (!WcagContrast.meetsWcagAA(fg, spec.background)) {
                    failures += "${spec.name}.$name=%.2f".format(ratio)
                }
            }
        }
        assertTrue("WCAG AA failures: $failures", failures.isEmpty())
    }

    @Test
    fun allSixPremiumThemesPassWcagAAOnAllSurfaces() {
        assertEquals(6, VividTokens.premiumThemes.size)
        assertEquals(VividTokens.ObsidianTeal, VividTokens.current)
        val failures = mutableListOf<String>()
        VividTokens.premiumThemes.forEach { spec ->
            val surfaces = listOf(
                "bg" to spec.background,
                "surface" to spec.surface,
                "elev" to spec.elevation
            )
            val foregrounds = VividTokens.accentPairs(spec) + listOf(
                "textPrimary" to spec.textPrimary,
                "textSecondary" to spec.textSecondary,
                "accentSecondary" to spec.accentSecondary
            )
            foregrounds.forEach { (fgName, fg) ->
                surfaces.forEach { (bgName, bg) ->
                    val ratio = WcagContrast.contrastRatio(fg, bg)
                    if (!WcagContrast.meetsWcagAA(fg, bg)) {
                        failures += "${spec.name}.$fgName on $bgName=%.2f".format(ratio)
                    }
                }
            }
            assertTrue("${spec.name} passesWcagAA() returned false", VividTokens.passesWcagAA(spec))
        }
        assertTrue("WCAG AA failures: $failures", failures.isEmpty())
    }

    private fun androidx.compose.ui.graphics.Color.toArgb(): Long {
        val r = (red * 255f + 0.5f).toLong()
        val g = (green * 255f + 0.5f).toLong()
        val b = (blue * 255f + 0.5f).toLong()
        return 0xFF000000L or (r shl 16) or (g shl 8) or b
    }
}
