package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PyqAttemptEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

class StudyJournalEngineTest {

    private fun ms(dateKey: String, hour: Int = 10): Long {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return fmt.parse("$dateKey %02d:00".format(hour))!!.time
    }

    @Test
    fun journalDaySummaryTest_aggregatesSessionsAttemptsAndWeakestChapter() {
        val today = "2026-12-20"
        val yesterday = "2026-12-19"
        val attempts = listOf(
            PyqAttemptEntity("a1", "q1", "Physics", "Kinematics", correct = false, timeMs = 3000, timestampMs = ms(today), errorClass = null, sourceScreen = "pyq"),
            PyqAttemptEntity("a2", "q2", "Physics", "Kinematics", correct = false, timeMs = 3000, timestampMs = ms(today), errorClass = null, sourceScreen = "pyq"),
            PyqAttemptEntity("a3", "q3", "Physics", "Optics", correct = true, timeMs = 2000, timestampMs = ms(today), errorClass = null, sourceScreen = "pyq"),
            PyqAttemptEntity("a4", "q4", "Chemistry", "Thermodynamics", correct = false, timeMs = 4000, timestampMs = ms(yesterday), errorClass = null, sourceScreen = "mock_test")
        )

        val entries = StudyJournalEngine.buildLastDays(
            dateKeysDesc = listOf(today, yesterday, "2026-12-18"),
            dailyMinutes = mapOf(today to 47, yesterday to 82),
            sessionCountsByDate = mapOf(today to 2, yesterday to 3),
            attempts = attempts,
            syllabusCompletionPct = 42.7f,
            streakDays = 12
        )

        assertEquals(3, entries.size)
        val t = entries[0]
        assertEquals("Today", t.label)
        assertEquals(47, t.minutesFocused)
        assertEquals(2, t.sessionsCount)
        assertEquals(3, t.questionsAttempted)
        assertEquals(1, t.questionsCorrect)
        assertEquals(2, t.questionsWrong)
        assertEquals("Kinematics", t.weakestChapter)
        assertEquals(42, t.syllabusCompletionPct)
        assertEquals(12, t.streakDays)
        assertEquals("Today: 47 min · 3 questions · 2 wrong · weak: Kinematics", t.oneLineSummary())

        val y = entries[1]
        assertEquals("Yesterday", y.label)
        assertEquals("Thermodynamics", y.weakestChapter)

        val older = entries[2]
        assertEquals("2026-12-18", older.label)
        assertEquals(0, older.minutesFocused)
        assertNull(older.weakestChapter)
        assertTrue(older.oneLineSummary().startsWith("2026-12-18: 0 min"))
    }
}
