package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreakReinforcementTest {

    @Test
    fun streakVisibilityTest_returnsExpectedTextAt14And30Days() {
        assertNull(RetentionLogic.streakVisibilityLine(0))
        assertNull(RetentionLogic.streakVisibilityLine(13))
        assertEquals("14-day streak · lose it today?", RetentionLogic.streakVisibilityLine(14))
        assertEquals("29-day streak · lose it today?", RetentionLogic.streakVisibilityLine(29))
        assertEquals("30-day streak · on fire", RetentionLogic.streakVisibilityLine(30))
        assertEquals("45-day streak · on fire", RetentionLogic.streakVisibilityLine(45))
    }

    @Test
    fun reengagementCopyTest_onlyTwoTiersAt3And7DaysOff() {
        assertNull(RetentionLogic.reengagementCopy(0))
        assertNull(RetentionLogic.reengagementCopy(2))
        assertEquals(
            "Your streak is waiting — 1 session restores it",
            RetentionLogic.reengagementCopy(3)?.second
        )
        assertEquals(
            "Your streak is waiting — 1 session restores it",
            RetentionLogic.reengagementCopy(6)?.second
        )
        assertEquals(
            "We saved your streak. Start today →",
            RetentionLogic.reengagementCopy(7)?.second
        )
        assertEquals(
            "We saved your streak. Start today →",
            RetentionLogic.reengagementCopy(14)?.second
        )
    }
}
