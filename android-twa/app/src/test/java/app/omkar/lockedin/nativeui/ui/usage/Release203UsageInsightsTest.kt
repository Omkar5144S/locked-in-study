package app.omkar.lockedin.nativeui.ui.usage

import app.omkar.lockedin.nativeui.data.LectureCheckpoint
import app.omkar.lockedin.nativeui.data.StudySessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class Release203UsageInsightsTest {

    private fun msAt(dateKey: String, hour: Int, minute: Int = 0): Long {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply {
            time = fmt.parse(dateKey)!!
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    @Test
    fun heatmapCovers53x7GridAnd365DaysWithIntensityAndStreak() {
        val today = "2026-12-15"
        val daily = mapOf(
            "2026-12-15" to 135,
            "2026-12-14" to 75,
            "2026-12-13" to 45,
            "2026-12-11" to 15
        )
        val sessions = mapOf(
            "2026-12-15" to listOf(
                StudySessionRecord("1", "2026-12-15", 90, "Physics", "Pomodoro", msAt("2026-12-15", 8)),
                StudySessionRecord("2", "2026-12-15", 45, "Maths", "Pomodoro", msAt("2026-12-15", 10))
            )
        )

        val heatmap = UsageInsightsCalculator.buildHeatmapGrid(daily, sessions, emptySet(), today)

        assertEquals(53, heatmap.columns.size)
        assertTrue(heatmap.columns.all { it.size == 7 })

        val inRange = heatmap.columns.flatten().filter { it.isInRange }
        assertEquals(365, inRange.size)
        assertEquals(4, heatmap.totalDaysActive)
        assertEquals(3, heatmap.currentStreak)

        val byDate = inRange.associateBy { it.dateKey }
        assertEquals(4, byDate["2026-12-15"]?.intensity)
        assertEquals(3, byDate["2026-12-14"]?.intensity)
        assertEquals(2, byDate["2026-12-13"]?.intensity)
        assertEquals(1, byDate["2026-12-11"]?.intensity)
        assertEquals(0, byDate["2026-12-12"]?.intensity)

        assertTrue(byDate["2026-12-15"]?.inCurrentStreak == true)
        assertTrue(byDate["2026-12-14"]?.inCurrentStreak == true)
        assertTrue(byDate["2026-12-13"]?.inCurrentStreak == true)
        assertFalse(byDate["2026-12-11"]?.inCurrentStreak == true)

        assertEquals(90, byDate["2026-12-15"]?.subjects?.get("Physics"))
        assertEquals(45, byDate["2026-12-15"]?.subjects?.get("Maths"))
    }

    @Test
    fun bestTimeComputesPeakWindowAndRespectsRangeToggle() {
        val today = "2026-12-15"
        // Session ends at 07:30 for 60m -> starts at 06:30 (hour 6)
        // Session ends at 08:30 for 60m -> starts at 07:30 (hour 7)
        // Older session 20 days ago at 22:00 -> included in THIS_MONTH / ALL_TIME, excluded in THIS_WEEK
        val sessions = mapOf(
            "2026-12-15" to listOf(
                StudySessionRecord("1", "2026-12-15", 60, "Physics", "Focus", msAt("2026-12-15", 7, 30)),
                StudySessionRecord("2", "2026-12-15", 60, "Chemistry", "Focus", msAt("2026-12-15", 8, 30))
            ),
            "2026-11-25" to listOf(
                StudySessionRecord("3", "2026-11-25", 180, "Maths", "Focus", msAt("2026-11-25", 23, 0))
            )
        )

        val week = UsageInsightsCalculator.computeBestTime(sessions, BestTimeRange.THIS_WEEK, today)
        assertTrue(week.hasData)
        assertEquals(24, week.hourlyAverageMinutes.size)
        assertEquals(6, week.peakStartHour)
        assertEquals(8, week.peakEndHour)
        assertEquals("You focus best at 06:00–08:00", week.peakLabel)

        val month = UsageInsightsCalculator.computeBestTime(sessions, BestTimeRange.THIS_MONTH, today)
        assertTrue(month.hasData)
        assertEquals(19, month.peakStartHour) // 23:00 - 180m = 20:00 -> hours 19..21 window
    }

    @Test
    fun subjectBalanceFlagsSubjectUnderTenPercentForTwoWeeks() {
        val today = "2026-12-15"
        val sessions = mapOf(
            // Current week (2026-12-09..2026-12-15)
            "2026-12-14" to listOf(
                StudySessionRecord("1", "2026-12-14", 180, "Physics", "Focus", msAt("2026-12-14", 9)),
                StudySessionRecord("2", "2026-12-14", 10, "Chemistry", "Focus", msAt("2026-12-14", 12))
            ),
            // Previous week (2026-12-02..2026-12-08)
            "2026-12-05" to listOf(
                StudySessionRecord("3", "2026-12-05", 200, "Physics", "Focus", msAt("2026-12-05", 9)),
                StudySessionRecord("4", "2026-12-05", 15, "Chemistry", "Focus", msAt("2026-12-05", 12))
            )
        )
        val checkpoints = mapOf(
            "2026-12-14" to listOf(
                LectureCheckpoint("c1", "2026-12-14", "Physics", "25:00", "Rotational motion", msAt("2026-12-14", 9))
            )
        )

        val balance = UsageInsightsCalculator.computeSubjectBalance(sessions, checkpoints, today)
        assertEquals(4, balance.weeks.size)
        assertTrue("Chemistry should be flagged (<10% for 2 weeks)", "Chemistry" in balance.neglectedSubjects)
        assertFalse("Physics should not be flagged", "Physics" in balance.neglectedSubjects)

        val thisWeek = balance.weeks.last()
        val physicsSeg = thisWeek.segments.first { it.subject == "Physics" }
        assertEquals(1, physicsSeg.chaptersCount)
        assertEquals(0xFF6366F1L, physicsSeg.colorHex)
    }

    @Test
    fun distractionScoreAppliesFormulaVerdictAndIgnoresOutsideWindowEvents() {
        val today = "2026-12-15"
        // Session 1: 10:00..11:00 (60m) -> 2 distracting opens inside window
        // Session 2: 14:00..14:30 (30m) -> clean session (0 opens)
        // Session 3: 16:00..16:08 (8m) -> abandoned before 50% (<13m)
        val sessions = mapOf(
            today to listOf(
                StudySessionRecord("1", today, 60, "Physics", "Pomodoro", msAt(today, 11, 0)),
                StudySessionRecord("2", today, 30, "Maths", "Pomodoro", msAt(today, 14, 30)),
                StudySessionRecord("3", today, 8, "Chemistry", "Pomodoro", msAt(today, 16, 8))
            )
        )
        val events = listOf(
            DistractionEvent("com.instagram.android", "Instagram", msAt(today, 10, 15)),
            DistractionEvent("com.instagram.android", "Instagram", msAt(today, 10, 40)),
            // Outside any session window -> ignored
            DistractionEvent("com.google.android.youtube", "YouTube", msAt(today, 12, 30))
        )

        val report = UsageInsightsCalculator.computeDistractionScore(sessions, events, today)

        // 100 - (2 * 8) - (1 * 10) + (1 * 3) = 77
        assertEquals(77, report.score)
        assertEquals("Mostly focused", report.verdict)
        assertEquals(7, report.sevenDayScores.size)
        assertEquals(2, report.distractingOpensCount)
        assertEquals(1, report.earlyStoppedCount)
        assertEquals(1, report.cleanSessionsCount)
        assertEquals(1, report.appBreakdown.size)
        assertEquals("Instagram", report.appBreakdown.first().appName)
        assertEquals(2, report.appBreakdown.first().openCount)
    }

    @Test
    fun csvExportProducesHeaderAnd30RowsWithEscaping() {
        val today = "2026-12-15"
        val daily = mapOf("2026-12-15" to 60)
        val sessions = mapOf(
            "2026-12-15" to listOf(
                StudySessionRecord("1", "2026-12-15", 60, "Physics, Mechanics", "Focus", msAt(today, 10), questionsSolved = 12)
            )
        )

        val csv = UsageInsightsCalculator.buildLast30DaysCsv(daily, sessions, today)
        val lines = csv.trim().lines()

        assertEquals(31, lines.size)
        assertEquals("date,total_minutes,sessions_count,subjects,questions_solved", lines.first())
        assertEquals("2026-12-15,60,1,\"Physics, Mechanics\",12", lines.last())
    }

    @Test
    fun screenTimeBreakdownReconcilesTotalWithNeutralOther() {
        val breakdown = UsageInsightsCalculator.computeScreenTimeBreakdown(
            totalMinutes = 150,
            productiveMinutes = 70,
            distractingMinutes = 35
        )
        assertEquals(70, breakdown.productiveMinutes)
        assertEquals(35, breakdown.distractingMinutes)
        assertEquals(45, breakdown.neutralOtherMinutes)
        assertEquals(150, breakdown.totalMinutes)
    }

    @Test
    fun distractionScoreZeroOrLowSessionDataShowsInsufficientDataNeverEasilyDistracted() {
        val empty = UsageInsightsCalculator.computeDistractionScore(
            sessionsByDate = emptyMap(),
            distractionEvents = emptyList(),
            todayKey = "2026-12-15"
        )
        assertFalse(empty.hasSufficientData)
        assertEquals("Not enough data", empty.verdict)

        val low = UsageInsightsCalculator.computeDistractionScore(
            sessionsByDate = mapOf(
                "2026-12-15" to listOf(
                    StudySessionRecord("1", "2026-12-15", 5, "Physics", "Pomodoro", msAt("2026-12-15", 9))
                )
            ),
            distractionEvents = emptyList(),
            todayKey = "2026-12-15"
        )
        assertFalse(low.hasSufficientData)
        assertEquals("Not enough data", low.verdict)
    }

    @Test
    fun shortWeekdayLabelFormatsMonToSun() {
        assertEquals("Tue", UsageInsightsCalculator.shortWeekdayLabel("2026-12-15"))
        assertEquals("Thu", UsageInsightsCalculator.shortWeekdayLabel("2026-12-17"))
    }
}
