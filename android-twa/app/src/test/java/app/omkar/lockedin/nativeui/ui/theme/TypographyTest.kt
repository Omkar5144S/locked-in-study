package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** Milestone C1 + v3.5.7 G1: Fraunces/Space Grotesk/Inter pairing, Hindi metrics, tabular timer override. */
class TypographyTest {

    @Test
    fun displayAndHeadlineUseFraunces_titleUsesSpaceGrotesk() {
        val fraunces = AuroraTypographyTokens.Fraunces
        val sg = AuroraTypographyTokens.SpaceGrotesk
        val displayAndHeadline = listOf(
            "displayLarge" to AuroraTypography.displayLarge,
            "displayMedium" to AuroraTypography.displayMedium,
            "displaySmall" to AuroraTypography.displaySmall,
            "headlineLarge" to AuroraTypography.headlineLarge,
            "headlineMedium" to AuroraTypography.headlineMedium,
            "headlineSmall" to AuroraTypography.headlineSmall,
            "noteSnippet" to AuroraTypographyTokens.NoteSnippetStyle
        )
        displayAndHeadline.forEach { (name, style) ->
            assertEquals("$name must use Fraunces", fraunces, style.fontFamily)
        }
        val titles = listOf(
            "titleLarge" to AuroraTypography.titleLarge,
            "titleMedium" to AuroraTypography.titleMedium,
            "titleSmall" to AuroraTypography.titleSmall
        )
        titles.forEach { (name, style) ->
            assertEquals("$name must use Space Grotesk", sg, style.fontFamily)
        }
        assertTrue(fraunces != FontFamily.SansSerif)
        assertTrue(fraunces != sg)
        assertTrue(sg != FontFamily.SansSerif)
    }

    @Test
    fun hindiLocaleExpandsLineHeightAndTightensTitleTracking() {
        val hi = auroraTypographyForLocale(Locale("hi"))
        val en = auroraTypographyForLocale(Locale.US)
        assertEquals(AuroraTypography, en)
        assertEquals(AuroraTypography.bodyLarge.lineHeight.value * 1.2f, hi.bodyLarge.lineHeight.value, 0.01f)
        assertEquals(AuroraTypography.bodyMedium.lineHeight.value * 1.2f, hi.bodyMedium.lineHeight.value, 0.01f)
        assertEquals(AuroraTypography.bodySmall.lineHeight.value * 1.2f, hi.bodySmall.lineHeight.value, 0.01f)
        assertEquals(AuroraTypography.titleLarge.lineHeight.value * 1.2f, hi.titleLarge.lineHeight.value, 0.01f)
        assertEquals(AuroraTypography.titleMedium.lineHeight.value * 1.2f, hi.titleMedium.lineHeight.value, 0.01f)
        assertEquals(AuroraTypography.titleSmall.lineHeight.value * 1.2f, hi.titleSmall.lineHeight.value, 0.01f)
        assertEquals(0.02.em, hi.titleLarge.letterSpacing)
        assertEquals(0.02.em, hi.titleMedium.letterSpacing)
        assertEquals(0.02.em, hi.titleSmall.letterSpacing)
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
        assertEquals(AuroraTypographyTokens.Fraunces, LockedInTypography.headlineMedium.fontFamily)
        assertEquals(AuroraTypographyTokens.Inter, LockedInTypography.bodyMedium.fontFamily)
        assertEquals(FontWeight.Bold, DisplayTimerStyle.fontWeight)
    }
}
