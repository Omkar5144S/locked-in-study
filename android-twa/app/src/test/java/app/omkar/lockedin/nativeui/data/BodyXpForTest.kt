package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests all scoring boundaries and the 20 XP daily cap for [bodyXpFor].
 */
class BodyXpForTest {

    @Test
    fun sleepBoundaries() {
        // With water=0 (1) and exercise=0 (2), base = 3
        assertEquals(1 + 1 + 2, bodyXpFor(5.5f, 0, 0))
        assertEquals(3 + 1 + 2, bodyXpFor(6.0f, 0, 0))
        assertEquals(5 + 1 + 2, bodyXpFor(7.0f, 0, 0))
        assertEquals(5 + 1 + 2, bodyXpFor(7.5f, 0, 0))
    }

    @Test
    fun waterBoundaries() {
        // With sleep=0 (1) and exercise=0 (2), base = 3
        assertEquals(1 + 1 + 2, bodyXpFor(0f, 3, 0))
        assertEquals(1 + 3 + 2, bodyXpFor(0f, 4, 0))
        assertEquals(1 + 5 + 2, bodyXpFor(0f, 8, 0))
        assertEquals(1 + 5 + 2, bodyXpFor(0f, 9, 0))
    }

    @Test
    fun exerciseBoundaries() {
        // With sleep=0 (1) and water=0 (1), base = 2
        assertEquals(1 + 1 + 2, bodyXpFor(0f, 0, 14))
        assertEquals(1 + 1 + 6, bodyXpFor(0f, 0, 15))
        assertEquals(1 + 1 + 10, bodyXpFor(0f, 0, 30))
        assertEquals(1 + 1 + 10, bodyXpFor(0f, 0, 31))
    }

    @Test
    fun maxCapIs20() {
        assertEquals(20, bodyXpFor(9f, 12, 120))
        assertEquals(BodyLogic.MAX_DAILY_XP, bodyXpFor(7f, 8, 30))
    }
}
