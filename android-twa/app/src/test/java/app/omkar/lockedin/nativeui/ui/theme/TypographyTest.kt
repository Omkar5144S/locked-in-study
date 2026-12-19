package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Milestone C1: typography pairing roles and tabular timer override. */
class TypographyTest {

    @Test
    fun displayHeadlineTitleUseSpaceGrotesk() {
        val sg = AuroraTypographyTokens.SpaceGrotesk
        val roles = listOf(
            "displayLarge" to AuroraTypography.displayLarge,
            "displayMedium" to AuroraTypography.displayMedium,
            "displaySmall" to AuroraTypography.displaySmall,
            "headlineLarge" to AuroraTypography.headlineLarge,
            "headlineMedium" to AuroraTypography.headlineMedium,
            "headlineSmall" to AuroraTypography.headlineSmall,
            "titleLarge" to AuroraTypography.titleLarge,
            "titleMedium" to AuroraTypography.titleMedium,
            "titleSmall" to AuroraTypography.titleSmall
        )
        roles.forEach { (name, style) ->
            assertEquals("$name must use Space Grotesk", sg, style.fontFamily)
        }
        assertTrue(sg != FontFamily.SansSerif)
    }

    @Test
    fun bodyAndLabelUseInter() {
        val inter = AuroraTypographyTokens.Inter
        val roles = listOf(
            "bodyLarge" to AuroraTypography.bodyLarge,
            "bodyMedium" to AuroraTypography.bodyMedium,
            "bodySmall" to AuroraTypography.bodySmall,
            "labelLarge" to AuroraTypography.labelLarge,
            "labelMedium" to AuroraTypography.labelMedium,
            "labelSmall" to AuroraTypography.labelSmall
        )
        roles.forEach { (name, style) ->
            assertEquals("$name must use Inter", inter, style.fontFamily)
        }
        assertTrue(inter != AuroraTypographyTokens.SpaceGrotesk)
    }

    @Test
    fun timerOverrideUsesJetBrainsMonoWithTabularNums() {
        val jb = AuroraTypographyTokens.JetBrainsMono
        assertEquals(jb, AuroraTypographyTokens.TimerStyle.fontFamily)
        assertEquals("tnum", AuroraTypographyTokens.TimerStyle.fontFeatureSettings)
        assertEquals(jb, DisplayTimerStyle.fontFamily)
        assertEquals("tnum", DisplayTimerStyle.fontFeatureSettings)
        assertEquals(jb, landscapeTimerTextStyle("25:00").fontFamily)
        assertEquals("tnum", landscapeTimerTextStyle("25:00").fontFeatureSettings)
        assertEquals(jb, focusTileTimerTextStyle(32f).fontFamily)
    }

    @Test
    fun materialThemeWrapperReceivesAuroraTypography() {
        assertEquals(AuroraTypography, LockedInTypography)
        assertEquals(AuroraTypographyTokens.SpaceGrotesk, LockedInTypography.headlineMedium.fontFamily)
        assertEquals(AuroraTypographyTokens.Inter, LockedInTypography.bodyMedium.fontFamily)
        assertEquals(FontWeight.Bold, DisplayTimerStyle.fontWeight)
    }
}
