package app.omkar.lockedin.nativeui.haptics

import android.view.HapticFeedbackConstants
import org.junit.Assert.assertArrayEquals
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

    @Test
    fun tactileWaveformsMatchSpecTimingsAndAmplitudes() {
        assertArrayEquals(longArrayOf(0L, 50L, 100L, 50L, 100L), TactileWaveforms.CELEBRATE.timings)
        assertArrayEquals(intArrayOf(0, 255, 0, 128, 0), TactileWaveforms.CELEBRATE.amplitudes)
        assertArrayEquals(longArrayOf(0L, 40L, 80L), TactileWaveforms.STAMP.timings)
        assertArrayEquals(intArrayOf(0, 255, 100), TactileWaveforms.STAMP.amplitudes)
        assertArrayEquals(longArrayOf(0L, 20L), TactileWaveforms.SETTLE.timings)
        assertArrayEquals(intArrayOf(0, 50), TactileWaveforms.SETTLE.amplitudes)
        assertArrayEquals(longArrayOf(0L, 20L, 40L, 20L, 40L), TactileWaveforms.SNAP.timings)
        assertArrayEquals(intArrayOf(0, 180, 0, 180, 0), TactileWaveforms.SNAP.amplitudes)
        assertArrayEquals(longArrayOf(0L, 15L), TactileWaveforms.MASTER.timings)
        assertArrayEquals(intArrayOf(0, 100), TactileWaveforms.MASTER.amplitudes)
    }
}
