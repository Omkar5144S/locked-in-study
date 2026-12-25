package app.omkar.lockedin.nativeui.ui.home

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenLandscapeFixTest {

    @Test
    fun shouldShowLandscapeDashboard_respectsSplitViewAndZenOverride() {
        assertFalse(ZenLandscapePolicy.shouldShowLandscapeDashboard(false, 840, false))
        assertFalse(ZenLandscapePolicy.shouldShowLandscapeDashboard(false, 840, true))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(true, 680, false))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(true, 680, true))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(true, 720, false))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(true, 720, true))
    }

    @Test
    fun toggleAndOrientationTransition_roundTripCleanly() {
        var enabled = false
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            ZenLandscapePolicy.requestedOrientationFor(enabled)
        )
        enabled = ZenLandscapePolicy.toggle(enabled)
        assertTrue(enabled)
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            ZenLandscapePolicy.requestedOrientationFor(enabled)
        )
        enabled = ZenLandscapePolicy.toggle(enabled)
        assertFalse(enabled)
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            ZenLandscapePolicy.requestedOrientationFor(enabled)
        )
    }
}
