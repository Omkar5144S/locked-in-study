package app.omkar.lockedin.nativeui.haptics

import android.view.HapticFeedbackConstants
import org.junit.Assert.assertEquals
import org.junit.Test

class HapticsTest {

    @Test
    fun celebrateFallsBackToClockTickOnApi26To29() {
        for (api in 26..29) {
            assertEquals(HapticFeedbackConstants.CLOCK_TICK, Haptics.celebrateConstantForApi(api))
            assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, Haptics.confirmConstantForApi(api))
            assertEquals(HapticFeedbackConstants.LONG_PRESS, Haptics.warnConstantForApi(api))
        }
    }

    @Test
    fun celebrateUsesVirtualKeyReleaseOnApi30Plus() {
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY_RELEASE, Haptics.celebrateConstantForApi(30))
        assertEquals(HapticFeedbackConstants.CONFIRM, Haptics.confirmConstantForApi(30))
        assertEquals(HapticFeedbackConstants.REJECT, Haptics.warnConstantForApi(30))
    }
}
