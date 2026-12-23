package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/**
 * Tests consecutive-day wellness streak computation.
 */
class WellnessStreakTest {

    private val today = LocalDate.of(2026, 12, 23)

    @Test
    fun threeConsecutiveDaysReturnsThree() {
        val dates = setOf("2026-12-23", "2026-12-22", "2026-12-21")
        assertEquals(3, BodyLogic.computeWellnessStreakFromDates(dates, today))
    }

    @Test
    fun gapYesterdayReturnsOne() {
        val dates = setOf("2026-12-23", "2026-12-21", "2026-12-20")
        assertEquals(1, BodyLogic.computeWellnessStreakFromDates(dates, today))
    }

    @Test
    fun gapTwoDaysAgoOnlyStillCountsTodayAndYesterday() {
        val dates = setOf("2026-12-23", "2026-12-22", "2026-12-20")
        assertEquals(2, BodyLogic.computeWellnessStreakFromDates(dates, today))
    }

    @Test
    fun missingTodayReturnsZero() {
        val dates = setOf("2026-12-22", "2026-12-21")
        assertEquals(0, BodyLogic.computeWellnessStreakFromDates(dates, today))
    }
}
