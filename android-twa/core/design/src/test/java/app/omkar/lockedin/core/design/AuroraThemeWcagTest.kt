package app.omkar.lockedin.core.design

import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraThemeWcagTest {

    @Test
    fun allV3AuroraPrismThemesMeetWcagAaForPrimaryAndSecondaryText() {
        val specs = listOf(
            "AuroraPrism" to AuroraThemeTokens.AuroraPrism,
            "PrismDaylight" to AuroraThemeTokens.PrismDaylight,
            "DeepNebula" to AuroraThemeTokens.DeepNebula
        )
        specs.forEach { (name, spec) ->
            val primaryRatio = WcagContrast.contrastRatio(spec.textPrimary, spec.surface0)
            val secondaryRatio = WcagContrast.contrastRatio(spec.textSecondary, spec.surface0)
            assertTrue(
                "$name textPrimary contrast $primaryRatio < 4.5",
                WcagContrast.meetsWcagAA(spec.textPrimary, spec.surface0)
            )
            assertTrue(
                "$name textSecondary contrast $secondaryRatio < 4.5",
                WcagContrast.meetsWcagAA(spec.textSecondary, spec.surface0)
            )
        }
    }
}
