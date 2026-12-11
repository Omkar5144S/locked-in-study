package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusSessionStoreTest {

    @Test
    fun anchorToMapThenMapToAnchorRoundTripsEveryField() {
        val anchor = FocusSessionStore.Anchor(
            mode = "DeepWork",
            totalDurationMs = 50 * 60 * 1000L,
            remainingMs = 12_345_678L,
            elapsedMs = 3_456_789L,
            isRunning = true,
            isPaused = false,
            isPowerBreak = false,
            subjectTag = "Physics",
            anchorElapsedRealtimeMs = 1_000_000L,
            anchorWallMs = 2_000_000L,
            sessionAccumulatedMs = 111L,
            phoneDownAccumulatedMs = 222L,
            powerBreakRemainingMs = 333_000L,
            powerBreakDurationMinutes = 10,
            lastCompletedSubjectTag = "Maths",
            powerBreakAnchorElapsedMs = 444L,
            questionLapAccumulatedMs = 555L,
            questionLapCuedForCurrentLap = true,
            sessionQuestionsSolved = 7,
            sessionMistakeNotes = listOf("[Concept] typo", "[Units] conversion"),
            strictLockActive = true,
            strictDeadlineElapsedMs = 888L,
            isLectureSession = true,
            lectureCheckpointsCount = 2,
            lastLectureCheckpointPrompt = "derive it"
        )

        val parsed = FocusSessionStore.mapToAnchor(FocusSessionStore.anchorToMap(anchor))
            ?: throw AssertionError("parse failed")

        assertEquals(anchor.mode, parsed.mode)
        assertEquals(anchor.totalDurationMs, parsed.totalDurationMs)
        assertEquals(anchor.remainingMs, parsed.remainingMs)
        assertEquals(anchor.elapsedMs, parsed.elapsedMs)
        assertEquals(anchor.isRunning, parsed.isRunning)
        assertEquals(anchor.isPaused, parsed.isPaused)
        assertEquals(anchor.isPowerBreak, parsed.isPowerBreak)
        assertEquals(anchor.subjectTag, parsed.subjectTag)
        assertEquals(anchor.anchorElapsedRealtimeMs, parsed.anchorElapsedRealtimeMs)
        assertEquals(anchor.anchorWallMs, parsed.anchorWallMs)
        assertEquals(anchor.sessionAccumulatedMs, parsed.sessionAccumulatedMs)
        assertEquals(anchor.phoneDownAccumulatedMs, parsed.phoneDownAccumulatedMs)
        assertEquals(anchor.powerBreakRemainingMs, parsed.powerBreakRemainingMs)
        assertEquals(anchor.powerBreakDurationMinutes, parsed.powerBreakDurationMinutes)
        assertEquals(anchor.lastCompletedSubjectTag, parsed.lastCompletedSubjectTag)
        assertEquals(anchor.powerBreakAnchorElapsedMs, parsed.powerBreakAnchorElapsedMs)
        assertEquals(anchor.questionLapAccumulatedMs, parsed.questionLapAccumulatedMs)
        assertEquals(anchor.questionLapCuedForCurrentLap, parsed.questionLapCuedForCurrentLap)
        assertEquals(anchor.sessionQuestionsSolved, parsed.sessionQuestionsSolved)
        assertEquals(anchor.sessionMistakeNotes, parsed.sessionMistakeNotes)
        assertEquals(anchor.strictLockActive, parsed.strictLockActive)
        assertEquals(anchor.strictDeadlineElapsedMs, parsed.strictDeadlineElapsedMs)
        assertEquals(anchor.isLectureSession, parsed.isLectureSession)
        assertEquals(anchor.lectureCheckpointsCount, parsed.lectureCheckpointsCount)
        assertEquals(anchor.lastLectureCheckpointPrompt, parsed.lastLectureCheckpointPrompt)
    }

    @Test
    fun mapToAnchorReturnsNullForEmptyInput() {
        assertNull(FocusSessionStore.mapToAnchor(emptyMap<String, Any?>()))
    }

    @Test
    fun mapToAnchorDefaultsMissingFields() {
        val parsed = FocusSessionStore.mapToAnchor(mapOf("mode" to "Stopwatch"))
            ?: throw AssertionError("parse failed")
        assertEquals("Stopwatch", parsed.mode)
        assertEquals(25 * 60 * 1000L, parsed.totalDurationMs)
        assertEquals(25 * 60 * 1000L, parsed.remainingMs)
        assertFalse(parsed.isRunning)
        assertFalse(parsed.isPaused)
        assertFalse(parsed.isPowerBreak)
        assertEquals("", parsed.subjectTag)
        assertEquals(0L, parsed.anchorElapsedRealtimeMs)
        assertEquals(0, parsed.sessionQuestionsSolved)
        assertTrue(parsed.sessionMistakeNotes.isEmpty())
    }

    @Test
    fun isResumableReflectsSessionState() {
        assertTrue(FocusSessionStore.Anchor(isRunning = true).isResumable)
        assertTrue(FocusSessionStore.Anchor(isPaused = true).isResumable)
        assertTrue(FocusSessionStore.Anchor(isPowerBreak = true).isResumable)
        assertFalse(FocusSessionStore.Anchor().isResumable)
    }
}
