package app.omkar.lockedin.nativeui.ui.ai.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCompanionLogicTest {

    @Test
    fun `Pillar 1 mascot returns Hinglish cues and pose angles`() {
        val paused = CompanionMascotLogic.pickCue(CompanionMood.PAUSED, 0)
        assertTrue(paused.contains("Achha", ignoreCase = true))

        val celebrate = CompanionMascotLogic.armAngles("celebrate", 0.4f)
        assertTrue(celebrate.leftShoulderDeg > 100f)
        assertTrue(celebrate.rightShoulderDeg < -100f)
    }

    @Test
    fun `Pillar 2 Socratic gate blocks advance until valid answer or 1-attempt escape hatch`() {
        val deck = SocraticWhiteboardEngine.buildDeck("Rotational Motion", "Physics")
        val gate = deck.steps.first().gate

        var state = SocraticStepState()
        assertFalse(state.unlocked)
        assertFalse(state.escapeHatchReady)

        // Cannot unlock hint or reveal before 1 attempt
        assertFalse(SocraticWhiteboardEngine.unlockHint(state).hintShown)
        assertFalse(SocraticWhiteboardEngine.revealAndUnlock(state).unlocked)

        // First weak attempt enables Hint + Reveal escape hatch
        val (afterAttempt, result) = SocraticWhiteboardEngine.submitAttempt(state, gate, "idk")
        state = afterAttempt
        assertFalse(result.passed)
        assertTrue(state.escapeHatchReady)
        assertTrue(SocraticWhiteboardEngine.unlockHint(state).hintShown)

        val revealed = SocraticWhiteboardEngine.revealAndUnlock(state)
        assertTrue(revealed.revealed)
        assertTrue(revealed.unlocked)

        // Valid conceptual 1-liner passes directly
        val (_, passResult) = SocraticWhiteboardEngine.submitAttempt(
            SocraticStepState(),
            gate,
            "The contact point has zero instantaneous velocity so friction does no work"
        )
        assertTrue(passResult.passed)
    }

    @Test
    fun `Pillar 3 roadmap slices long lecture into video and active recall blocks`() {
        assertEquals("1:18:00", VideoRoadmapPlanner.formatTimestamp(4680))
        assertEquals("24:15", VideoRoadmapPlanner.formatTimestamp(1455))

        val roadmap = VideoRoadmapPlanner.buildRoadmap(
            videoId = "bhiW5wR6n7E",
            title = "Rotational Motion",
            subject = "Physics",
            durationSec = 4680
        )
        assertEquals(8, roadmap.blocks.size)
        assertEquals(RoadmapBlockType.VIDEO_CHUNK, roadmap.blocks[0].type)
        assertEquals(RoadmapBlockType.ACTIVE_RECALL, roadmap.blocks[1].type)
        assertEquals(0, roadmap.blocks[0].startSec)

        val summary = VideoRoadmapPlanner.summarizeProgress(
            roadmap,
            setOf("bhiW5wR6n7E_part_1", "bhiW5wR6n7E_recall_1")
        )
        assertEquals(2, summary.doneCount)
        assertEquals(8, summary.totalCount)
        assertEquals(25, summary.percent)
        assertEquals("bhiW5wR6n7E_part_2", summary.nextBlock?.id)
    }
}
