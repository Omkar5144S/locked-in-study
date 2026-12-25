package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterStageToggleTest {

    @Test
    fun cycleAdvancesThroughAllThreeStates() {
        assertEquals(ChapterStage.LECTURES_DONE_PRACTICE_LEFT, ChapterStage.NOT_STARTED.next())
        assertEquals(ChapterStage.REVISED, ChapterStage.LECTURES_DONE_PRACTICE_LEFT.next())
        assertEquals(ChapterStage.NOT_STARTED, ChapterStage.REVISED.next())
    }

    @Test
    fun lecturesDoneCreditsProgressAndSkipsLectureOneNudge() {
        val stage = ChapterStage.LECTURES_DONE_PRACTICE_LEFT
        assertEquals(0.5f, stage.progressCredit, 0.0001f)
        assertTrue(stage.shouldSkipLectureOneNudge())
        assertEquals(ChapterNudgeKind.PRACTICE_PYQ_ERROR_BANK, stage.recommendedNudgeKind())
        assertFalse(ChapterStage.NOT_STARTED.shouldSkipLectureOneNudge())
        assertEquals(ChapterNudgeKind.WATCH_LECTURE_1, ChapterStage.NOT_STARTED.recommendedNudgeKind())
    }

    @Test
    fun weightedProgressReflectsNonZeroLecturesDone() {
        val progress = ChapterStageLogic.computeWeightedProgress(
            listOf(
                ChapterStage.NOT_STARTED,
                ChapterStage.LECTURES_DONE_PRACTICE_LEFT,
                ChapterStage.REVISED
            )
        )
        assertEquals(0.5f, progress, 0.0001f)
        assertEquals(0f, ChapterStageLogic.computeWeightedProgress(emptyList()), 0.0001f)
    }

    @Test
    fun serializeDeserializeAndMergeIntoStudentContext() {
        val input = mapOf(
            "ch_rot" to ChapterStage.LECTURES_DONE_PRACTICE_LEFT,
            "ch_nlm" to ChapterStage.REVISED,
            "ch_empty" to ChapterStage.NOT_STARTED
        )
        val raw = ChapterStageLogic.serializeMap(input)
        val decoded = ChapterStageLogic.deserializeMap(raw)
        assertEquals(ChapterStage.LECTURES_DONE_PRACTICE_LEFT, decoded["ch_rot"])
        assertEquals(ChapterStage.REVISED, decoded["ch_nlm"])
        assertEquals(null, decoded["ch_empty"])

        val merged = ChapterStageLogic.mergeIntoStudentContextJson("""{"streak":{"current":4}}""", input)
        assertTrue(merged.contains("chapterStages"))
        assertTrue(merged.contains("LECTURES_DONE_PRACTICE_LEFT"))
    }
}
