package app.omkar.lockedin.nativeui.motion

import org.junit.Assert.assertTrue
import org.junit.Test

class MotionSpecTest {

    @Test
    fun durationsAndSpacingAreNonZero() {
        assertTrue(Motion.FAST_MS > 0)
        assertTrue(Motion.STANDARD_MS > Motion.FAST_MS)
        assertTrue(Motion.EMPHASIZED_MS > Motion.STANDARD_MS)
        assertTrue(Motion.BREATH_MS > 0)
        assertTrue(Motion.BLINK_MS > 0)
        assertTrue(Motion.SWAY_MS > 0)
        assertTrue(Motion.HOP_MS > 0)
        assertTrue(Motion.pressScale in 0.9f..0.99f)
        assertTrue(Motion.spaceHeaderBelowDp == 8)
        assertTrue(Motion.spaceCardGapDp == 12)
        assertTrue(Motion.spaceCardPaddingDp == 16)
        assertTrue(Motion.spaceSectionDp == 24)
    }

    @Test
    fun springDampingRatiosAreInRecommendedRange() {
        val dampings = listOf(
            Motion.SNAPPY_DAMPING,
            Motion.GENTLE_DAMPING,
            Motion.BOUNCY_DAMPING
        )
        dampings.forEach { d ->
            assertTrue("Expected damping $d in (0.4, 0.9)", d > 0.4f && d < 0.9f)
        }
        assertTrue(Motion.SNAPPY_STIFFNESS > 0f)
        assertTrue(Motion.GENTLE_STIFFNESS > 0f)
        assertTrue(Motion.BOUNCY_STIFFNESS > 0f)
    }
}
