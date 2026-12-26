package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PalmRejectionPolicyTest {

    @Test
    fun rejectsFingerWithin2500msAfterStylus_andAllowsAfterWindow() {
        val lastPen = 10_000_000_000L
        assertTrue(
            PalmRejectionPolicy.shouldRejectFingerTouch(
                isStylus = false,
                isMouse = false,
                isPanOrZoomTool = false,
                nowNs = lastPen + 2_499_999_999L,
                lastPenEventNs = lastPen
            )
        )
        assertFalse(
            PalmRejectionPolicy.shouldRejectFingerTouch(
                isStylus = false,
                isMouse = false,
                isPanOrZoomTool = false,
                nowNs = lastPen + 2_500_000_000L,
                lastPenEventNs = lastPen
            )
        )
    }

    @Test
    fun allowsPanZoomStylusMouseAndNoPriorStylus() {
        val lastPen = 5_000_000_000L
        val within = lastPen + 100_000_000L
        assertFalse(PalmRejectionPolicy.shouldRejectFingerTouch(false, false, true, within, lastPen))
        assertFalse(PalmRejectionPolicy.shouldRejectFingerTouch(true, false, false, within, lastPen))
        assertFalse(PalmRejectionPolicy.shouldRejectFingerTouch(false, true, false, within, lastPen))
        assertFalse(PalmRejectionPolicy.shouldRejectFingerTouch(false, false, false, within, 0L))
    }
}
