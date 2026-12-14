package app.omkar.lockedin.nativeui.ui.theme

import android.os.Build
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.nativeui.data.AppThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Release200DesignTest {

    @Test
    fun allThemesExposeFourOrderedSurfaceLevelsAndAliases() {
        AppThemeId.entries.forEach { id ->
            val p = paletteForTheme(id)
            assertEquals(p.surface0, p.bg)
            assertEquals(p.surface1, p.surface)
            assertEquals(p.surface2, p.elevated)
            assertEquals(p.primary.copy(alpha = 0.6f), p.activeBorder)

            if (!p.isLight) {
                val l0 = hslLightness(p.surface0)
                val l1 = hslLightness(p.surface1)
                val l2 = hslLightness(p.surface2)
                val l3 = hslLightness(p.surface3)
                assertTrue("${id.name} surface0 lightness $l0 >= 0.20", l0 < MAX_DARK_SURFACE0_LIGHTNESS)
                assertTrue("${id.name} surface1 ($l1) must be lighter than surface0 ($l0)", l1 > l0)
                assertTrue("${id.name} surface2 ($l2) must be lighter than surface1 ($l1)", l2 > l1)
                assertTrue("${id.name} surface3 ($l3) must be lighter than surface2 ($l2)", l3 > l2)
            }
        }
    }

    @Test
    fun glassBlurClampsTo12Through24Dp() {
        assertEquals(12f, clampGlassBlurDp(4f), 0.001f)
        assertEquals(16f, clampGlassBlurDp(16f), 0.001f)
        assertEquals(24f, clampGlassBlurDp(40f), 0.001f)
    }

    @Test
    fun glassFallbackTriggersOnLowRamReduceMotionOldSdkOrLayerCap() {
        assertFalse(shouldUseGlassFallback(isLowRam = false, animatorScale = 1f, sdkInt = Build.VERSION_CODES.S, activeGlassLayers = 0))
        assertFalse(shouldUseGlassFallback(isLowRam = false, animatorScale = 1f, sdkInt = Build.VERSION_CODES.S, activeGlassLayers = 1))
        assertTrue(shouldUseGlassFallback(isLowRam = true, animatorScale = 1f, sdkInt = Build.VERSION_CODES.S, activeGlassLayers = 0))
        assertTrue(shouldUseGlassFallback(isLowRam = false, animatorScale = 0f, sdkInt = Build.VERSION_CODES.S, activeGlassLayers = 0))
        assertTrue(shouldUseGlassFallback(isLowRam = false, animatorScale = 1f, sdkInt = Build.VERSION_CODES.R, activeGlassLayers = 0))
        assertTrue(shouldUseGlassFallback(isLowRam = false, animatorScale = 1f, sdkInt = Build.VERSION_CODES.S, activeGlassLayers = 2))
    }

    @Test
    fun displayTimerAndLandscapeTimerUseTabularNumerals() {
        assertEquals(56.sp, DisplayTimerStyle.fontSize)
        assertEquals("tnum", DisplayTimerStyle.fontFeatureSettings)
        assertEquals("tnum", landscapeTimerTextStyle("25:00").fontFeatureSettings)
        assertEquals("tnum", landscapeTimerTextStyle("01:25:00").fontFeatureSettings)
    }

    @Test
    fun ambientFocusStateMapsCorrectlyAndStaysSubtle() {
        assertEquals(
            AmbientFocusState.IDLE,
            resolveAmbientFocusState(isRunning = false, isPowerBreak = false, streakDays = 2, sessionJustCompleted = false)
        )
        assertEquals(
            AmbientFocusState.FOCUSING,
            resolveAmbientFocusState(isRunning = true, isPowerBreak = false, streakDays = 2, sessionJustCompleted = false)
        )
        assertEquals(
            AmbientFocusState.BREAK,
            resolveAmbientFocusState(isRunning = false, isPowerBreak = true, streakDays = 2, sessionJustCompleted = false)
        )
        assertEquals(
            AmbientFocusState.STREAK_MILESTONE,
            resolveAmbientFocusState(isRunning = false, isPowerBreak = false, streakDays = 3, sessionJustCompleted = true)
        )
        assertEquals(
            AmbientFocusState.STREAK_MILESTONE,
            resolveAmbientFocusState(isRunning = false, isPowerBreak = false, streakDays = 7, sessionJustCompleted = false)
        )

        AmbientFocusState.entries.forEach { state ->
            val (c1, c2) = ambientGradientColors(state, isLight = false)
            assertTrue(c1.alpha in 0.03f..0.10f)
            assertTrue(c2.alpha in 0.03f..0.10f)
        }
    }
}
