package app.omkar.lockedin.nativeui.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerBackgroundCompletionTest {

    @Test
    fun checkAndCompleteIfElapsed_firesOnceAndClearsState() {
        var nowMs = 10_000L
        val persistence = FocusTimerPersistence(InMemoryTimerStore()) { nowMs }
        persistence.start("bg-1", targetDurationMs = 120_000L, subjectTag = "Chemistry")

        var completedCount = 0
        var lastId = ""

        nowMs += 119_000L
        assertFalse(persistence.checkAndCompleteIfElapsed({ completedCount++; lastId = it.sessionId }))
        assertEquals(0, completedCount)

        nowMs += 1_000L
        assertTrue(persistence.checkAndCompleteIfElapsed({ completedCount++; lastId = it.sessionId }))
        assertEquals(1, completedCount)
        assertEquals("bg-1", lastId)
        assertFalse(persistence.restore().active)

        // Subsequent checks do not double-fire
        assertFalse(persistence.checkAndCompleteIfElapsed({ completedCount++ }))
        assertEquals(1, completedCount)
    }
}
