package app.omkar.lockedin.nativeui.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies W4 motion tokens and reduced-motion (scale == 0f) compliance.
 */
class LockedInMotionTest {

    @Test
    fun reducedMotionReturnsZeroMsForAllW4Helpers() {
        val scale = 0f
        assertEquals(0, LockedInMotion.duration(LockedInMotion.NAV_TRANSITION_MS, scale))
        assertEquals(0, LockedInMotion.duration(LockedInMotion.TAB_CHIP_FILL_MS, scale))
        assertEquals(0, LockedInMotion.duration(LockedInMotion.PROGRESS_BAR_FILL_MS, scale))
        assertEquals(0, LockedInMotion.duration(LockedInMotion.SHEET_EXIT_MS, scale))
        assertEquals(0, LockedInMotion.duration(LockedInMotion.CARD_STAGGER_DELAY_MS, scale))
        assertEquals(0, LockedInMotion.duration(LockedInMotion.CARD_STAGGER_DURATION_MS, scale))
        for (i in 0..12) {
            assertEquals(0, LockedInMotion.cardStaggerDelayMs(i, scale))
        }
    }

    @Test
    fun normalScaleCapsAtMaxDurationAndMaxStaggerItems() {
        assertEquals(LockedInMotion.NAV_TRANSITION_MS, LockedInMotion.duration(LockedInMotion.NAV_TRANSITION_MS, 1f))
        assertEquals(LockedInMotion.TAB_CHIP_FILL_MS, LockedInMotion.duration(LockedInMotion.TAB_CHIP_FILL_MS, 1f))
        assertEquals(LockedInMotion.PROGRESS_BAR_FILL_MS, LockedInMotion.duration(LockedInMotion.PROGRESS_BAR_FILL_MS, 1f))
        assertEquals(LockedInMotion.SHEET_EXIT_MS, LockedInMotion.duration(LockedInMotion.SHEET_EXIT_MS, 1f))
        assertEquals(LockedInMotion.MAX_DURATION_MS, LockedInMotion.duration(600, 1f))
        assertEquals(LockedInMotion.MAX_DURATION_MS, LockedInMotion.duration(300, 2f))

        val maxDelay = LockedInMotion.cardStaggerDelayMs(LockedInMotion.CARD_STAGGER_MAX_ITEMS, 1f)
        assertEquals(maxDelay, LockedInMotion.cardStaggerDelayMs(20, 1f))
        assertTrue(maxDelay <= LockedInMotion.MAX_DURATION_MS)
        assertEquals(0, LockedInMotion.cardStaggerDelayMs(-3, 1f))
    }
}
