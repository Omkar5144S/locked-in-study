package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusFreezeTest {

    @Test
    fun focusRunningAndIdleOverThreshold_freezesWetLayer() {
        val t0 = 100_000L
        assertFalse(InkPowerPolicy.shouldFreezeWetLayer(isFocusRunning = true, nowMs = t0 + 29_999L, lastTouchMs = t0))
        assertTrue(InkPowerPolicy.shouldFreezeWetLayer(isFocusRunning = true, nowMs = t0 + 30_000L, lastTouchMs = t0))
        assertTrue(InkPowerPolicy.shouldFreezeWetLayer(isFocusRunning = true, nowMs = t0 + 60_000L, lastTouchMs = t0))
    }

    @Test
    fun touchResetsIdleAndFocusStoppedNeverFreezes() {
        val t0 = 100_000L
        // Touch at t0 + 55s resumes immediately
        assertFalse(InkPowerPolicy.shouldFreezeWetLayer(isFocusRunning = true, nowMs = t0 + 56_000L, lastTouchMs = t0 + 55_000L))
        // When focus timer not running, never freeze
        assertFalse(InkPowerPolicy.shouldFreezeWetLayer(isFocusRunning = false, nowMs = t0 + 90_000L, lastTouchMs = t0))
    }
}
