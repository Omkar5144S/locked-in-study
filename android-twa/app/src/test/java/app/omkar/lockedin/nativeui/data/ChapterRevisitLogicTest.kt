package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PyqAttemptEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterRevisitLogicTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val now = 1_800_000_000_000L

    private fun attempt(
        chapter: String,
        subject: String = "Physics",
        daysAgo: Int
    ) = PyqAttemptEntity(
        id = "${subject}_${chapter}_$daysAgo",
        questionId = "q",
        subject = subject,
        chapter = chapter,
        correct = true,
        timeMs = 60_000L,
        timestampMs = now - daysAgo * dayMs,
        errorClass = null,
        sourceScreen = "practice"
    )

    @Test
    fun sevenDayThresholdInclusive() {
        val result = ChapterRevisitLogic.computeRevisitSuggestions(
            listOf(attempt("Kinematics", daysAgo = 7)),
            now
        )
        assertEquals(1, result.size)
        assertEquals(7, result.first().daysAgo)
    }

    @Test
    fun freshChapterExcluded() {
        val result = ChapterRevisitLogic.computeRevisitSuggestions(
            listOf(attempt("Kinematics", daysAgo = 6)),
            now
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun usesLatestAttemptPerChapter() {
        val result = ChapterRevisitLogic.computeRevisitSuggestions(
            listOf(
                attempt("Kinematics", daysAgo = 20),
                attempt("Kinematics", daysAgo = 2)
            ),
            now
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun orderedByOldestFirstAndCapped() {
        val result = ChapterRevisitLogic.computeRevisitSuggestions(
            listOf(
                attempt("A", daysAgo = 8),
                attempt("B", daysAgo = 30),
                attempt("C", daysAgo = 15),
                attempt("D", daysAgo = 9)
            ),
            now
        )
        assertEquals(listOf("B", "C", "D"), result.map { it.chapter })
    }

    @Test
    fun omrRowsIgnored() {
        val result = ChapterRevisitLogic.computeRevisitSuggestions(
            listOf(attempt("External / OMR", daysAgo = 40)),
            now
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun emptyAttemptsGiveEmpty() {
        assertTrue(ChapterRevisitLogic.computeRevisitSuggestions(emptyList(), now).isEmpty())
    }
}
