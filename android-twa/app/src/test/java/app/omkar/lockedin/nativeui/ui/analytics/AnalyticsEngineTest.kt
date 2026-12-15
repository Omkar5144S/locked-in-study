package app.omkar.lockedin.nativeui.ui.analytics

import app.omkar.lockedin.nativeui.data.StudySessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsEngineTest {

    private fun record(
        dateKey: String,
        minutes: Int,
        subject: String = "Physics",
        mode: String = "Focus",
        timestampMs: Long = 0L
    ) = StudySessionRecord(
        id = "$dateKey-${subject}-$minutes",
        dateKey = dateKey,
        minutes = minutes,
        subject = subject,
        mode = mode,
        timestampMs = timestampMs
    )

    @Test
    fun emptyHistoryReportsNoDataWithoutDividingByZero() {
        val report = AnalyticsEngine.buildReport(
            dailyMinutes = emptyMap(),
            sessionsByDate = emptyMap(),
            window = AnalyticsEngine.TrendWindow.WEEK,
            todayKey = "2026-12-15"
        )

        assertEquals(0, report.totals.todayMinutes)
        assertEquals(0, report.totals.allTimeMinutes)
        assertEquals(0, report.totals.activeDays)
        assertEquals(0, report.totals.averagePerActiveDayMinutes)
        assertEquals(0, report.totals.lastSevenDaysMinutes)
        assertEquals(null, report.totals.bestDay)
        assertEquals(0, report.streaks.currentDays)
        assertEquals(0, report.streaks.longestDays)
        assertTrue(report.subjects.isEmpty())
        assertTrue(report.modes.isEmpty())
        assertFalse(report.hasData)
        assertEquals(7, report.trend.size)
        assertTrue(report.trend.all { it.minutes == 0 })
    }

    @Test
    fun unifiedMinutesUseMaxOfDailyBucketAndSessions() {
        val unified = AnalyticsEngine.unifiedDailyMinutes(
            dailyMinutes = mapOf("2026-12-14" to 90, "2026-12-15" to 10),
            sessionsByDate = mapOf(
                "2026-12-14" to listOf(record("2026-12-14", 40)),
                "2026-12-15" to listOf(record("2026-12-15", 25), record("2026-12-15", 15))
            )
        )

        assertEquals(90, unified["2026-12-14"])
        assertEquals(40, unified["2026-12-15"])
    }

    @Test
    fun totalsRespectRollingWindowsAndMidnightBoundaries() {
        val report = AnalyticsEngine.buildReport(
            dailyMinutes = mapOf(
                "2026-12-15" to 60, // today
                "2026-12-14" to 30, // yesterday
                "2026-12-09" to 20, // day 7 of the 7-day window
                "2026-12-08" to 15, // first day outside the 7-day window
                "2026-11-01" to 45
            ),
            sessionsByDate = emptyMap(),
            window = AnalyticsEngine.TrendWindow.WEEK,
            todayKey = "2026-12-15"
        )

        assertEquals(60, report.totals.todayMinutes)
        assertEquals(110, report.totals.lastSevenDaysMinutes)
        assertEquals(170, report.totals.allTimeMinutes)
        assertEquals(5, report.totals.activeDays)
        assertEquals(34, report.totals.averagePerActiveDayMinutes)
        assertEquals("2026-12-15", report.totals.bestDay?.dateKey)
        assertEquals(60, report.totals.bestDay?.minutes)
    }

    @Test
    fun trendIsAscendingAndEndsOnTodayForBothWindows() {
        val week = AnalyticsEngine.windowKeysEndingAt("2026-03-02", 7)
        assertEquals(7, week.size)
        assertEquals("2026-02-24", week.first())
        assertEquals("2026-03-02", week.last())
        assertEquals(week.sorted(), week)
        assertTrue(week.toSet().size == week.size)

        // Month boundary + leap-year-safe day arithmetic.
        val month = AnalyticsEngine.windowKeysEndingAt("2024-03-01", 30)
        assertEquals(30, month.size)
        assertEquals("2024-02-01", month.first())
        assertEquals("2024-03-01", month.last())
        assertTrue(month.contains("2024-02-29"))
    }

    @Test
    fun currentStreakCountsThroughToday() {
        val today = "2026-12-15"
        val streak = AnalyticsEngine.computeCurrentStreak(
            activeDates = setOf("2026-12-13", "2026-12-14", today),
            todayKey = today
        )
        assertEquals(3, streak)
    }

    @Test
    fun todayWithoutStudyIsAGraceDayNotABreak() {
        val today = "2026-12-15"
        val streak = AnalyticsEngine.computeCurrentStreak(
            activeDates = setOf("2026-12-13", "2026-12-14"),
            todayKey = today
        )
        assertEquals(2, streak)
    }

    @Test
    fun twoSilentDaysBreakTheCurrentStreak() {
        val today = "2026-12-15"
        assertEquals(
            0,
            AnalyticsEngine.computeCurrentStreak(
                activeDates = setOf("2026-12-12", "2026-12-13"),
                todayKey = today
            )
        )
    }

    @Test
    fun recoveredDatesBridgeGapsButOnlyUpToToday() {
        val today = "2026-12-15"
        assertEquals(
            3,
            AnalyticsEngine.computeCurrentStreak(
                activeDates = setOf("2026-12-13", today),
                recoveredDates = setOf("2026-12-14"),
                todayKey = today
            )
        )
        assertEquals(
            1,
            AnalyticsEngine.computeCurrentStreak(
                activeDates = setOf(today),
                recoveredDates = setOf("2026-12-20"),
                todayKey = today
            )
        )
    }

    @Test
    fun longestStreakSkipsGapsAndHandlesSingleDayHistory() {
        assertEquals(
            4,
            AnalyticsEngine.computeLongestStreak(
                setOf(
                    "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
                    "2026-12-08", "2026-12-09"
                )
            )
        )
        assertEquals(1, AnalyticsEngine.computeLongestStreak(setOf("2026-12-09")))
        assertEquals(0, AnalyticsEngine.computeLongestStreak(emptySet()))
    }

    @Test
    fun streakSummaryUsesUnifiedMinutesAndSkipsFutureDates() {
        val summary = AnalyticsEngine.analyzeStreaks(
            dailyMinutes = mapOf(
                "2026-12-13" to 25,
                "2026-12-14" to 25,
                "2026-12-15" to 0,
                "2026-12-20" to 500 // future bucket must not count
            ),
            todayKey = "2026-12-15"
        )

        assertEquals(2, summary.currentDays)
        assertEquals(2, summary.longestDays)
        assertEquals("2026-12-14", summary.lastStudyDateKey)
        assertFalse(summary.studiedToday)
    }

    @Test
    fun subjectAndModeBreakdownsSumToTheirTotals() {
        val sessions = listOf(
            record("2026-12-15", 60, subject = "Physics", mode = "Deep Work"),
            record("2026-12-15", 30, subject = "Physics", mode = "Focus"),
            record("2026-12-14", 10, subject = "Chemistry", mode = "Focus")
        )
        val report = AnalyticsEngine.buildReport(
            dailyMinutes = emptyMap(),
            sessionsByDate = sessions.groupBy { it.dateKey },
            window = AnalyticsEngine.TrendWindow.WEEK,
            todayKey = "2026-12-15"
        )

        assertEquals(listOf("Physics", "Chemistry"), report.subjects.map { it.label })
        assertEquals(90, report.subjects.first().minutes)
        assertEquals(2, report.subjects.first().sessionCount)
        assertEquals(1f, report.subjects.sumOf { it.fraction.toDouble() }.toFloat(), 0.0001f)
        assertEquals(100, report.subjects.sumOf { it.minutes })

        assertEquals(listOf("Deep Work", "Focus"), report.modes.map { it.label })
        assertEquals(40, report.modes.last().minutes)
        assertTrue(report.hasData)
    }

    @Test
    fun futureSessionsAreExcludedFromBreakdowns() {
        val report = AnalyticsEngine.buildReport(
            dailyMinutes = mapOf("2026-12-15" to 20),
            sessionsByDate = mapOf(
                "2026-12-15" to listOf(record("2026-12-15", 20, subject = "Maths")),
                "2026-12-18" to listOf(record("2026-12-18", 99, subject = "Physics"))
            ),
            window = AnalyticsEngine.TrendWindow.MONTH,
            todayKey = "2026-12-15"
        )

        assertEquals(listOf("Maths"), report.subjects.map { it.label })
        assertEquals(20, report.totals.allTimeMinutes)
    }

    @Test
    fun dailyAverageUsesActiveDaysOnly() {
        val report = AnalyticsEngine.buildReport(
            dailyMinutes = mapOf(
                "2026-12-15" to 120,
                "2026-12-14" to 60,
                "2026-12-13" to 60
            ),
            sessionsByDate = emptyMap(),
            window = AnalyticsEngine.TrendWindow.MONTH,
            todayKey = "2026-12-15"
        )

        // 240 minutes over 3 active days, not over the 30 calendar days in the window.
        assertEquals(80, report.totals.averagePerActiveDayMinutes)
    }

    @Test
    fun invalidDateKeysAreIgnoredInsteadOfCrashing() {
        val unified = AnalyticsEngine.unifiedDailyMinutes(
            dailyMinutes = mapOf("not-a-date" to 30, "2026-12-15" to 20),
            sessionsByDate = mapOf("also-bad" to listOf(record("also-bad", 10)))
        )

        assertEquals(mapOf("2026-12-15" to 20), unified)
        assertEquals(null, AnalyticsEngine.shiftDateKey("nonsense", -1))
        assertEquals(1, AnalyticsEngine.intensityForMinutes(30))
        assertEquals(4, AnalyticsEngine.intensityForMinutes(400))
        assertNotNull(AnalyticsEngine.parseDate("2026-12-15"))
    }
}
