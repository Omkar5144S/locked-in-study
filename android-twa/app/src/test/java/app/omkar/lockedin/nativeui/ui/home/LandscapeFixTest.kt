package app.omkar.lockedin.nativeui.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.3.0.8.1.2 G1c: verifies adaptive landscape split-view and reduced-effect policies.
 */
class LandscapeFixTest {

    @Test
    fun splitViewBreakpoint_matches720dpRule() {
        assertFalse(ZenLandscapePolicy.shouldUseSplitView(widthDp = 360))
        assertFalse(ZenLandscapePolicy.shouldUseSplitView(widthDp = 719))
        assertTrue(ZenLandscapePolicy.shouldUseSplitView(widthDp = 720))
        assertTrue(ZenLandscapePolicy.shouldUseSplitView(widthDp = 840))
    }

    @Test
    fun reduceEffectsInLandscape_tracksOrientation() {
        assertFalse(ZenLandscapePolicy.shouldReduceEffectsInLandscape(isLandscape = false))
        assertTrue(ZenLandscapePolicy.shouldReduceEffectsInLandscape(isLandscape = true))
    }

    @Test
    fun forceReducedPerformance_enabledOnlyInLandscape() {
        assertFalse(ZenLandscapePolicy.shouldForceReducedPerformance(isLandscape = false))
        assertTrue(ZenLandscapePolicy.shouldForceReducedPerformance(isLandscape = true))
    }
}
