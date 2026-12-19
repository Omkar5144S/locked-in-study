package app.omkar.lockedin.reliability

import app.omkar.lockedin.nativeui.data.RetentionLogic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

/**
 * Pure JVM tests for midnight rollover, timezone switches (IST -> UTC),
 * and DST shifts against RetentionLogic.computeStreakWithRecovery.
 */
class TimezoneAndRolloverTest {

    private lateinit var originalTz: TimeZone

    @Before
    fun saveTz() {
        originalTz = TimeZone.getDefault()
    }

    @After
    fun restoreTz() {
        TimeZone.setDefault(originalTz)
    }

    @Test
    fun midnightRolloverKeepsStreakContinuousAcrossConsecutiveDateKeys() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
        val dailyMap = mapOf(
            "2026-12-18" to 30,
            "2026-12-19" to 25
        )
        // At 23:55 IST on Dec 19
        assertEquals(2, RetentionLogic.computeStreakWithRecovery(dailyMap, emptySet(), today = "2026-12-19"))
        // At 00:05 IST on Dec 20 (before studying on Dec 20, yesterday keeps streak alive)
        assertEquals(2, RetentionLogic.computeStreakWithRecovery(dailyMap, emptySet(), today = "2026-12-20"))
    }

    @Test
    fun timezoneSwitchIstToUtcDoesNotBreakStreakCalculation() {
        val dailyMap = mapOf(
            "2026-12-16" to 40,
            "2026-12-17" to 45,
            "2026-12-18" to 20,
            "2026-12-19" to 35
        )
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
        val istStreak = RetentionLogic.computeStreakWithRecovery(dailyMap, emptySet(), today = "2026-12-19")

        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        val utcStreak = RetentionLogic.computeStreakWithRecovery(dailyMap, emptySet(), today = "2026-12-19")

        assertEquals(4, istStreak)
        assertEquals(istStreak, utcStreak)
    }

    @Test
    fun dstSpringForwardAndFallBackPreserveConsecutiveStreak() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        // March 8, 2026 is US spring-forward DST transition day.
        val springMap = mapOf(
            "2026-03-07" to 25,
            "2026-03-08" to 25,
            "2026-03-09" to 25
        )
        assertEquals(3, RetentionLogic.computeStreakWithRecovery(springMap, emptySet(), today = "2026-03-09"))

        // Nov 1, 2026 is US fall-back DST transition day.
        val fallMap = mapOf(
            "2026-10-31" to 25,
            "2026-11-01" to 25,
            "2026-11-02" to 25
        )
        assertEquals(3, RetentionLogic.computeStreakWithRecovery(fallMap, emptySet(), today = "2026-11-02"))
    }
}
