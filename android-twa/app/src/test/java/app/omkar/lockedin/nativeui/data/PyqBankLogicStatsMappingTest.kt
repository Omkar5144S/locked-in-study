package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.ChapterStatsEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PyqBankLogicStatsMappingTest {
    private fun question(id: String, subject: String, chapter: String) = PyqQuestion(
        id = id,
        subject = subject,
        chapter = chapter,
        exam = "JEE Main",
        difficulty = "medium",
        q = "Q$id",
        opts = listOf("A", "B", "C", "D"),
        ans = 0,
        solution = "S",
        trap = "T",
        tags = listOf("tag"),
        source = "original"
    )

    @Test
    fun chapterAccuracyFromStatsComputesPercentAndSortsLowestFirst() {
        val rows = listOf(
            ChapterStatsEntity("Physics", "Kinematics", correctCount = 1, totalCount = 2, lastUpdatedMs = 1L),
            ChapterStatsEntity("Maths", "Integration", correctCount = 3, totalCount = 3, lastUpdatedMs = 2L),
            ChapterStatsEntity("Chemistry", "Kinetics", correctCount = 0, totalCount = 4, lastUpdatedMs = 3L)
        )
        val accuracies = PyqBankLogic.chapterAccuracyFromStats(rows, emptyList())

        assertEquals(3, accuracies.size)
        assertEquals(listOf("Kinetics", "Kinematics", "Integration"), accuracies.map { it.chapter })
        assertEquals(listOf(0, 50, 100), accuracies.map { it.accuracyPercent })
        assertEquals(50, accuracies[1].accuracyPercent)
        assertEquals(2, accuracies[1].attempted)
        assertEquals(1, accuracies[1].correct)
    }

    @Test
    fun chapterAccuracyFromStatsFiltersToKnownQuestionChapters() {
        val rows = listOf(
            ChapterStatsEntity("Physics", "Kinematics", correctCount = 1, totalCount = 1, lastUpdatedMs = 1L),
            ChapterStatsEntity("Physics", "Removed Chapter", correctCount = 0, totalCount = 1, lastUpdatedMs = 2L)
        )
        val questions = listOf(question("q1", "Physics", "Kinematics"))
        val accuracies = PyqBankLogic.chapterAccuracyFromStats(rows, questions)

        assertEquals(1, accuracies.size)
        assertEquals("Kinematics", accuracies.single().chapter)
    }

    @Test
    fun chapterAccuracyFromStatsReturnsEmptyForEmptyRows() {
        assertTrue(PyqBankLogic.chapterAccuracyFromStats(emptyList(), emptyList()).isEmpty())
    }
}
