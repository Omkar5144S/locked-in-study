package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PyqAttemptEntity
import app.omkar.lockedin.data.db.SessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionReplayLogicTest {
    @Test
    fun buildsTimelineWithFocusQuestionMistakeAndParked() {
        val session = SessionEntity(
            id = "s1",
            dateKey = "2026-12-20",
            minutes = 30,
            subject = "Physics",
            mode = "Pomodoro",
            timestampMs = 1_800_000L,
            questionsSolved = 0,
            mistakeNotes = emptyList()
        )
        val attempts = listOf(
            PyqAttemptEntity("a1", "q1", "Physics", "Kinematics", true, 30_000L, 600_000L, null, "practice"),
            PyqAttemptEntity("a2", "q2", "Physics", "Optics", false, 45_000L, 1_200_000L, "CONCEPT", "practice")
        )
        val replay = SessionReplayLogic.buildReplay(session, attempts, listOf("Check sign convention"))
        assertEquals("s1", replay.sessionId)
        assertTrue(replay.segments.any { it.type == SessionReplayLogic.SegmentType.FOCUS })
        assertTrue(replay.segments.any { it.type == SessionReplayLogic.SegmentType.QUESTION })
        assertTrue(replay.segments.any { it.type == SessionReplayLogic.SegmentType.MISTAKE })
        assertTrue(replay.segments.any { it.type == SessionReplayLogic.SegmentType.PARKED })
    }
}
