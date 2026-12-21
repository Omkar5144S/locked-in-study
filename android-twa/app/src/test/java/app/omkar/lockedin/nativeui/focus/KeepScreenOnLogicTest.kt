package app.omkar.lockedin.nativeui.focus

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepScreenOnLogicTest {

    @Test
    fun acquiredWhenFocusingAndEnabled() {
        assertTrue(
            KeepScreenOnLogic.shouldKeepScreenOn(
                isFocusing = true,
                isPaused = false,
                settingEnabled = true,
                backgroundElapsedMs = 0L
            )
        )
    }

    @Test
    fun releasedWhenPaused() {
        assertFalse(
            KeepScreenOnLogic.shouldKeepScreenOn(
                isFocusing = true,
                isPaused = true,
                settingEnabled = true
            )
        )
    }

    @Test
    fun releasedWhenSessionEnded() {
        assertFalse(
            KeepScreenOnLogic.shouldKeepScreenOn(
                isFocusing = false,
                isPaused = false,
                settingEnabled = true
            )
        )
    }

    @Test
    fun releasedWhenSettingDisabled() {
        assertFalse(
            KeepScreenOnLogic.shouldKeepScreenOn(
                isFocusing = true,
                isPaused = false,
                settingEnabled = false
            )
        )
    }

    @Test
    fun releasedAfterBackgroundGracePeriod() {
        assertTrue(
            KeepScreenOnLogic.shouldKeepScreenOn(
                isFocusing = true,
                isPaused = false,
                settingEnabled = true,
                backgroundElapsedMs = KeepScreenOnLogic.BACKGROUND_GRACE_MS - 1L
            )
        )
        assertFalse(
            KeepScreenOnLogic.shouldKeepScreenOn(
                isFocusing = true,
                isPaused = false,
                settingEnabled = true,
                backgroundElapsedMs = KeepScreenOnLogic.BACKGROUND_GRACE_MS
            )
        )
    }
}
