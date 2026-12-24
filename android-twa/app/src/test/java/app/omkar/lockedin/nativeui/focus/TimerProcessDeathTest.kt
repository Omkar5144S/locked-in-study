package app.omkar.lockedin.nativeui.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerProcessDeathTest {

    @Test
    fun reopenAfterProcessDeath_restoresActiveStateAndExactElapsed() {
        val sharedStore = InMemoryTimerStore()
        var nowMs = 500_000L

        // First process instance starts timer
        val firstProcess = FocusTimerPersistence(sharedStore) { nowMs }
        firstProcess.start("sess-42", targetDurationMs = 1_500_000L, subjectTag = "Maths")

        // Process killed; 7m30s passes
        nowMs += 450_000L

        // New process instance restores from store
        val secondProcess = FocusTimerPersistence(sharedStore) { nowMs }
        val restored = secondProcess.restore()

        assertTrue(restored.active)
        assertEquals("sess-42", restored.sessionId)
        assertEquals("Maths", restored.subjectTag)
        assertEquals(450L, restored.elapsedSeconds(nowMs))
        assertEquals(1050L, restored.remainingSeconds(nowMs))
    }
}
