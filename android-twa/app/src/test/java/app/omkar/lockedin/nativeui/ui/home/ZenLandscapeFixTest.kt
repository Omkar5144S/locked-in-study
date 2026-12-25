package app.omkar.lockedin.nativeui.ui.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock

class ZenLandscapeFixTest {

    @Test
    fun shouldShowLandscapeDashboard_respectsSplitViewAndZenOverride() {
        assertFalse(ZenLandscapePolicy.shouldShowLandscapeDashboard(false, 840, false))
        assertFalse(ZenLandscapePolicy.shouldShowLandscapeDashboard(false, 840, true))
        assertFalse(ZenLandscapePolicy.shouldShowLandscapeDashboard(true, 680, false))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(true, 680, true))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(true, 720, false))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(true, 720, true))
    }

    @Test
    fun findActivity_unwrapsNestedContextWrappers() {
        val activity = mock(Activity::class.java)
        val inner = ContextWrapper(activity)
        val outer = ContextWrapper(inner)
        assertSame(activity, ZenLandscapePolicy.findActivity(outer))
        assertNull(ZenLandscapePolicy.findActivity(mock(Context::class.java)))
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
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            ZenLandscapePolicy.requestedOrientationFor(enabled)
        )
        enabled = ZenLandscapePolicy.toggle(enabled)
        assertFalse(enabled)
    }
}
