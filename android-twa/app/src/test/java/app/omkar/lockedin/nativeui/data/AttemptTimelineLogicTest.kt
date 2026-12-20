package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PyqAttemptEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttemptTimelineLogicTest {

    private val day = 24L * 60L * 60L * 1000L

    private fun attempt(id: String, qid: String, ts: Long, ms: Long, ok: Boolean) = PyqAttemptEntity(
        id = id,
        questionId = qid,
        subject = "Physics",
        chapter = "Optics",
        correct = ok,
        timeMs = ms,
        timestampMs = ts,
        errorClass = if (ok) null else "Concept",
        sourceScreen = "Practice"
    )

    @Test
    fun sortsNewestFirstAndGeneratesHeadlineOverTwoAttempts() {
        val now = 100L * day
        val attempts = listOf(
            attempt("1", "q1", now - 21 * day, 30_000L, true),
            attempt("2", "q1", now - 10 * day, 90_000L, false),
            attempt("3", "q1", now - 2 * day, 150_000L, false)
        )
        val summary = AttemptTimelineLogic.build("q1", attempts, nowMs = now)
        assertEquals(3, summary.totalAttempts)
        assertEquals(2, summary.wrongCount)
        assertEquals(AttemptTimelineLogic.SpeedBand.SLOW, summary.rows.first().speedBand)
        assertEquals(AttemptTimelineLogic.SpeedBand.FAST, summary.rows.last().speedBand)
        assertTrue(summary.headline!!.contains("beaten you 2 times"))
        assertTrue(summary.headline!!.contains("3 weeks ago"))
    }

    @Test
    fun noHeadlineForTwoOrFewerAttempts() {
        val now = 100L * day
        val summary = AttemptTimelineLogic.build("q1", listOf(attempt("1", "q1", now, 20_000L, false)), now)
        assertNull(summary.headline)
    }
}
