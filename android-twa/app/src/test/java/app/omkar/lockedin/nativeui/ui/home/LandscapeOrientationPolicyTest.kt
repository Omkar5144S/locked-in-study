package app.omkar.lockedin.nativeui.ui.home

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM tests verifying landscape rotation works everywhere (even on narrow phones < 720dp
 * with Zen toggle off) and that Zen toggle never hard-locks portrait on exit.
 */
class LandscapeOrientationPolicyTest {

    @Test
    fun deviceRotationIntoLandscapeAlwaysShowsLandscapeDashboard() {
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape = true, widthDp = 360, zenLandscapeEnabled = false))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape = true, widthDp = 640, zenLandscapeEnabled = false))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape = true, widthDp = 680, zenLandscapeEnabled = false))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape = true, widthDp = 720, zenLandscapeEnabled = false))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape = true, widthDp = 960, zenLandscapeEnabled = false))
        assertTrue(ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape = true, widthDp = 640, zenLandscapeEnabled = true))
    }

    @Test
    fun portraitNeverShowsLandscapeDashboard() {
        assertFalse(ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape = false, widthDp = 360, zenLandscapeEnabled = false))
        assertFalse(ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape = false, widthDp = 412, zenLandscapeEnabled = true))
        assertFalse(ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape = false, widthDp = 840, zenLandscapeEnabled = true))
    }

    @Test
    fun zenToggleEntersSensorLandscapeAndExitsToUnspecified() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            ZenLandscapePolicy.requestedOrientationFor(true)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            ZenLandscapePolicy.requestedOrientationFor(false)
        )
        val on = ZenLandscapePolicy.toggle(false)
        val off = ZenLandscapePolicy.toggle(on)
        assertTrue(on)
        assertFalse(off)
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            ZenLandscapePolicy.requestedOrientationFor(off)
        )
    }

    @Test
    fun zenLandscapeHookLivesInNativeMainActivityNotFocusHomeScreen() {
        val activityFile = listOf(
            java.io.File("src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt"),
            java.io.File("app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt"),
            java.io.File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt")
        ).firstOrNull { it.exists() } ?: error("Could not locate NativeMainActivity.kt")
        val focusFile = listOf(
            java.io.File("src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt"),
            java.io.File("app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt"),
            java.io.File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt")
        ).firstOrNull { it.exists() } ?: error("Could not locate FocusHomeScreen.kt")

        val activityText = activityFile.readText()
        val focusText = focusFile.readText()
        assertTrue(
            "NativeMainActivity must own ZenLandscapePolicy.requestedOrientationFor",
            activityText.contains("ZenLandscapePolicy") && activityText.contains("requestedOrientationFor")
        )
        assertFalse(
            "FocusHomeScreen must not directly mutate activity?.requestedOrientation after G3 lift",
            focusText.contains("activity?.requestedOrientation")
        )
    }
}
