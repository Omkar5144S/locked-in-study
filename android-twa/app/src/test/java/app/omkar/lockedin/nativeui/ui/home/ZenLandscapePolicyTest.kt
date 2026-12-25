package app.omkar.lockedin.nativeui.ui.home

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM tests for ZenLandscapePolicy orientation mapping, toggle semantics,
 * and ambient glow phase transitions.
 */
class ZenLandscapePolicyTest {

    @Test
    fun requestedOrientationMapsCorrectly() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, ZenLandscapePolicy.requestedOrientationFor(true))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, ZenLandscapePolicy.requestedOrientationFor(false))
    }

    @Test
    fun toggleFlipsState() {
        assertTrue(ZenLandscapePolicy.toggle(false))
        assertFalse(ZenLandscapePolicy.toggle(true))
    }

    @Test
    fun glowPhaseFollowsTimerElapsedWindow() {
        assertEquals(
            ZenLandscapePolicy.GlowPhase.WARMING_UP,
            ZenLandscapePolicy.resolveGlowPhase(elapsedMs = 0L, isPowerBreak = false)
        )
        assertEquals(
            ZenLandscapePolicy.GlowPhase.WARMING_UP,
            ZenLandscapePolicy.resolveGlowPhase(elapsedMs = 4 * 60_000L + 59_000L, isPowerBreak = false)
        )
        assertEquals(
            ZenLandscapePolicy.GlowPhase.DEEP_FOCUS,
            ZenLandscapePolicy.resolveGlowPhase(elapsedMs = 5 * 60_000L, isPowerBreak = false)
        )
        assertEquals(
            ZenLandscapePolicy.GlowPhase.DEEP_FOCUS,
            ZenLandscapePolicy.resolveGlowPhase(elapsedMs = 19 * 60_000L, isPowerBreak = false)
        )
        assertEquals(
            ZenLandscapePolicy.GlowPhase.RECOVERY,
            ZenLandscapePolicy.resolveGlowPhase(elapsedMs = 20 * 60_000L, isPowerBreak = false)
        )
        assertEquals(
            ZenLandscapePolicy.GlowPhase.RECOVERY,
            ZenLandscapePolicy.resolveGlowPhase(elapsedMs = 1 * 60_000L, isPowerBreak = true)
        )
    }
}
