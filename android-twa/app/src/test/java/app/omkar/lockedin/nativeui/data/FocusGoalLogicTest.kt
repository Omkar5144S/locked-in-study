package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FocusGoalLogicTest {

    @Test
    fun rangeValidation() {
        assertEquals(FocusGoalLogic.MIN_MINUTES, FocusGoalLogic.sanitizeTarget(60))
        assertEquals(FocusGoalLogic.MAX_MINUTES, FocusGoalLogic.sanitizeTarget(99 * 60))
        assertEquals(900, FocusGoalLogic.sanitizeTarget(900))
    }

    @Test
    fun scalingByExamProximity() {
        assertEquals(1080, FocusGoalLogic.effectiveTarget(900, 13))
        assertEquals(990, FocusGoalLogic.effectiveTarget(900, 14))
        assertEquals(990, FocusGoalLogic.effectiveTarget(900, 60))
        assertEquals(900, FocusGoalLogic.effectiveTarget(900, 61))
        assertEquals(900, FocusGoalLogic.effectiveTarget(900, null))
    }

    @Test
    fun progressMath() {
        assertEquals(80, FocusGoalLogic.progressPercent(720, 900))
        assertEquals(100, FocusGoalLogic.progressPercent(1000, 900))
        assertEquals(0, FocusGoalLogic.progressPercent(0, 900))
        assertEquals(0, FocusGoalLogic.progressPercent(100, 0))
    }

    @Test
    fun weeklyMinutesUsesIsoWeek() {
        val now = LocalDate.of(2026, 12, 16).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val map = mapOf(
            "2026-12-14" to 30, // Mon same week
            "2026-12-16" to 45, // Wed same week
            "2026-12-13" to 90, // Sun previous week
            "2026-12-21" to 60, // next week
            "bad-key" to 15
        )
        assertEquals(75, FocusGoalLogic.minutesThisWeek(map, now))
    }

    @Test
    fun formatsHours() {
        assertEquals("15h", FocusGoalLogic.formatHours(900))
        assertEquals("12h 30m", FocusGoalLogic.formatHours(750))
        assertTrue(FocusGoalLogic.formatHours(0) == "0h")
    }
}
