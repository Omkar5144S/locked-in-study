package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.StudySessionRecord
import app.omkar.lockedin.nativeui.ui.analytics.AnalyticsEngine
import app.omkar.lockedin.nativeui.ui.insights.InsightsSubTab
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import app.omkar.lockedin.nativeui.ui.usage.DistractionEvent
import app.omkar.lockedin.nativeui.ui.usage.UsageInsightsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class SprintANavAndInsightsTest {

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
    fun primaryDestinationsConsolidatedToFiveAndInsightsHasThreeSubTabs() {
        assertEquals(
            listOf("focus", "study", "notes", "rooms", "insights"),
            LockedInDestination.entries.map { it.route }
        )
        assertTrue(LockedInDestination.entries.size <= 5)
        assertEquals(
            listOf("overview", "calendar", "usage", "constellation"),
            InsightsSubTab.entries.map { it.key }
        )
    }

    @Test
    fun excludesAllSubjectsFromNeglectedAlertsAndAssignsDistinctColors() {
        val today = "2026-12-15"
        val sessions = mapOf(
            "2026-12-14" to listOf(
                StudySessionRecord("1", "2026-12-14", 180, "Physics", "Pomodoro", msAt("2026-12-14", 9)),
                StudySessionRecord("2", "2026-12-14", 10, "All Subjects", "Pomodoro", msAt("2026-12-14", 12))
            ),
            "2026-12-05" to listOf(
                StudySessionRecord("3", "2026-12-05", 200, "Physics", "Pomodoro", msAt("2026-12-05", 9)),
                StudySessionRecord("4", "2026-12-05", 10, "All Subjects", "Pomodoro", msAt("2026-12-05", 12))
            )
        )
        val balance = UsageInsightsCalculator.computeSubjectBalance(sessions, emptyMap(), today)
        assertFalse("All Subjects must never appear in neglected alerts", "All Subjects" in balance.neglectedSubjects)

        val colors = listOf("Physics", "Chemistry", "Maths", "Biology", "Informatics Practices", "English")
            .map { StudyHistoryStore.subjectVisualToken(it).colorHex }
        assertEquals(6, colors.distinct().size)
        assertNotEquals(
            AnalyticsEngine.colorForLabel("Physics"),
            AnalyticsEngine.colorForLabel("Informatics Practices")
        )
    }

    @Test
    fun filtersAccidentalShortStopwatchSessionsAndProtectsHighFocusRatioVerdict() {
        val today = "2026-12-15"
        val sessions = mapOf(
            today to listOf(
                // 1-minute accidental stopwatch tap should be ignored everywhere
                StudySessionRecord("noise", today, 1, "Physics", "Stopwatch", msAt(today, 8, 0)),
                // High-focus clean sessions + brief distracting app opens during one session
                StudySessionRecord("s1", today, 90, "Physics", "Deep Work", msAt(today, 10, 0)),
                StudySessionRecord("s2", today, 60, "Maths", "Deep Work", msAt(today, 12, 0)),
                StudySessionRecord("s3", today, 50, "Chemistry", "Deep Work", msAt(today, 14, 0)),
                StudySessionRecord("s4", today, 20, "Physics", "Deep Work", msAt(today, 16, 0))
            )
        )
        val report = AnalyticsEngine.buildReport(emptyMap(), sessions, AnalyticsEngine.TrendWindow.WEEK, today)
        assertEquals(220, report.totals.todayMinutes)
        assertFalse(report.modes.any { it.label == "Stopwatch" })

        val events = (1..7).map { i ->
            DistractionEvent("com.instagram.android", "Instagram", msAt(today, 15, 40 + i))
        }
        val distReport = UsageInsightsCalculator.computeDistractionScore(sessions, events, today)
        assertNotEquals("Easily distracted", distReport.verdict)
        assertTrue(distReport.score >= 50)
    }
}
