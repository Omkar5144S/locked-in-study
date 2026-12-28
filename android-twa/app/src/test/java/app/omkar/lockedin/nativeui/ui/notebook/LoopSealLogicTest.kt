package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoopSealLogicTest {

    private fun sampleStroke(id: String = "s1"): SharedStroke = SharedStroke(
        id = id,
        colorArgb = 0xFF1E293BL,
        thickness = 3f,
        points = listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.4f, 0.3f))
    )

    private fun sampleCard(
        id: String,
        dueAtMs: Long = 10_000L,
        reps: Int = 0,
        lastReviewedAtMs: Long = 0L,
        sourcePageId: String? = "page-1",
        sourceBlockId: String? = null,
        sourceStrokeIds: List<String>? = null
    ): FlashcardItem = FlashcardItem(
        id = id,
        deckId = "notebook_physics",
        subject = "Physics",
        front = "Q $id",
        back = "A $id",
        dueAtMs = dueAtMs,
        reps = reps,
        lastReviewedAtMs = lastReviewedAtMs,
        sourcePageId = sourcePageId,
        sourceBlockId = sourceBlockId,
        sourceStrokeIds = sourceStrokeIds
    )

    @Test
    fun pageWithZeroCardsFillsOnlyNoteSegmentAndHidesCenterLabel() {
        val state = LoopSealLogic.computeLoopSealState(
            allCards = emptyList(),
            pageId = "page-1",
            strokes = listOf(sampleStroke("s1")),
            blocks = emptyList(),
            notebookId = "deck-1",
            pageIndex = 0,
            nowMs = 5_000L
        )
        assertTrue(state.hasNote)
        assertFalse(state.hasCard)
        assertFalse(state.hasReview)
        assertFalse(state.hasMastery)
        assertEquals(0, state.createdCount)
        assertNull(state.centerLabel)
        assertNull(state.reviewDeck)
        assertEquals(0, state.masteryPercent)
    }

    @Test
    fun pageWithThreeCardsOneDueOneMasteredFillsAllFourSegments() {
        val now = 5_000L
        val cards = listOf(
            sampleCard("c1", dueAtMs = 4_000L, reps = 1), // due
            sampleCard("c2", dueAtMs = 9_000L, reps = 3), // mastered
            sampleCard("c3", dueAtMs = 9_000L, reps = 1), // neither due nor mastered
            sampleCard("other", sourcePageId = "page-2")
        )
        val state = LoopSealLogic.computeLoopSealState(
            allCards = cards,
            pageId = "page-1",
            strokes = listOf(sampleStroke("s1")),
            blocks = emptyList(),
            notebookId = "deck-1",
            pageIndex = 0,
            nowMs = now
        )
        assertTrue(state.hasNote)
        assertTrue(state.hasCard)
        assertTrue(state.hasReview)
        assertTrue(state.hasMastery)
        assertEquals(3, state.createdCount)
        assertEquals(1, state.dueCount)
        assertEquals(1, state.masteredCount)
        assertEquals(33, state.masteryPercent)
        assertEquals("3", state.centerLabel)
        assertNotNull(state.reviewDeck)
    }

    @Test
    fun pageWithThreeCardsNoneDueNoneMasteredFillsOnlyNoteAndCard() {
        val now = 5_000L
        val cards = listOf(
            sampleCard("c1", dueAtMs = 8_000L, reps = 1),
            sampleCard("c2", dueAtMs = 8_000L, reps = 2),
            sampleCard("c3", dueAtMs = 8_000L, reps = 0)
        )
        val state = LoopSealLogic.computeLoopSealState(
            allCards = cards,
            pageId = "page-1",
            strokes = emptyList(),
            blocks = listOf(ExtraBlock.TextBlock(id = "b1", content = "Note")),
            notebookId = "deck-1",
            pageIndex = 0,
            nowMs = now
        )
        assertTrue(state.hasNote)
        assertTrue(state.hasCard)
        assertFalse(state.hasReview)
        assertFalse(state.hasMastery)
        assertEquals("3", state.centerLabel)
        assertEquals(0, state.masteryPercent)
    }

    @Test
    fun legacyPrefixAndStrokeIdCardsAreMatchedAndCounted() {
        val stroke = sampleStroke("stroke-abc")
        val cards = listOf(
            sampleCard("note_deck-9_p2_card1", sourcePageId = null),
            sampleCard("nb_stroke-abc", sourcePageId = null),
            sampleCard("note_deck-9_p0_wrongpage", sourcePageId = null)
        )
        val state = LoopSealLogic.computeLoopSealState(
            allCards = cards,
            pageId = "page-2",
            strokes = listOf(stroke),
            blocks = emptyList(),
            notebookId = "deck-9",
            pageIndex = 2,
            nowMs = 5_000L
        )
        assertEquals(2, state.createdCount)
        assertEquals(2, state.legacyMatchedCount)
    }

    @Test
    fun stampAnchorPlacesRightAndClampsNearEdges() {
        // Normal block in middle
        val normal = LoopSealLogic.computeStampAnchorPx(
            sourceLeftPx = 100f, sourceTopPx = 120f,
            sourceRightPx = 300f, sourceBottomPx = 200f,
            containerWidthPx = 600f, containerHeightPx = 800f,
            gapPx = 8f, topOffsetPx = 4f,
            stampWidthPx = 24f, stampHeightPx = 22f
        )
        assertEquals(308f, normal.x, 0.01f)
        assertEquals(124f, normal.y, 0.01f)

        // Block near right edge falls back cleanly inside bounds
        val nearRight = LoopSealLogic.computeStampAnchorPx(
            sourceLeftPx = 420f, sourceTopPx = 2f,
            sourceRightPx = 590f, sourceBottomPx = 100f,
            containerWidthPx = 600f, containerHeightPx = 800f,
            gapPx = 8f, topOffsetPx = 4f,
            stampWidthPx = 24f, stampHeightPx = 22f
        )
        assertEquals(388f, nearRight.x, 0.01f)
        assertEquals(6f, nearRight.y, 0.01f)

        // Block filling entire width near top clamps safely to maxX and edgeMargin
        val fullWidth = LoopSealLogic.computeStampAnchorPx(
            sourceLeftPx = 0f, sourceTopPx = -10f,
            sourceRightPx = 600f, sourceBottomPx = 100f,
            containerWidthPx = 600f, containerHeightPx = 800f,
            gapPx = 8f, topOffsetPx = 4f,
            stampWidthPx = 24f, stampHeightPx = 22f
        )
        assertEquals(572f, fullWidth.x, 0.01f)
        assertEquals(4f, fullWidth.y, 0.01f)
    }

    @Test
    fun nextOpenPulseAndSourceStampKindsWorkCorrectly() {
        val textBlock = ExtraBlock.TextBlock(id = "tb1", x = 0.1f, y = 0.1f, width = 0.5f, height = 0.14f, content = "F = ma")
        val clozeBlock = ExtraBlock.TextBlock(
            id = "tb2", x = 0.1f, y = 0.3f, width = 0.5f, height = 0.14f,
            content = "Velocity is rate of change",
            masks = listOf(ExtraBlock.MaskRange(0, 8))
        )
        val errBlock = ExtraBlock.ErrorTagBlock(id = "eb1", x = 0.1f, y = 0.5f, errorTagId = "e1", label = "Sign slip")
        val retroBlock = ExtraBlock.RetroBlock(id = "rb1", x = 0.1f, y = 0.7f, retroId = "r1", label = "Good drill")
        val linkedStroke = sampleStroke("stk-1")
        val standaloneStroke = sampleStroke("stk-2")

        val cards = listOf(
            sampleCard("c1", sourceBlockId = "tb1", lastReviewedAtMs = 2_000L, reps = 3),
            sampleCard("c2", sourceBlockId = "tb1", lastReviewedAtMs = 500L, reps = 1),
            sampleCard("c3", sourceStrokeIds = listOf("stk-1"), lastReviewedAtMs = 500L, reps = 1)
        )

        val stamps = LoopSealLogic.computeSourceStamps(
            matchedCards = cards,
            blocks = listOf(textBlock, clozeBlock, errBlock, retroBlock),
            strokes = listOf(linkedStroke, standaloneStroke),
            lastOpenMs = 1_000L
        )
        assertEquals(5, stamps.size)

        val tb1Stamp = stamps.first { it.sourceBlockId == "tb1" }
        assertEquals(LoopSealLogic.SourceStampKind.CARD, tb1Stamp.kind)
        assertEquals(2, tb1Stamp.cardCount)
        assertTrue(tb1Stamp.shouldPulse)
        assertEquals("→ M", tb1Stamp.masteryDeltaBadge)

        assertEquals(LoopSealLogic.SourceStampKind.CLOZE, stamps.first { it.sourceBlockId == "tb2" }.kind)
        assertEquals(LoopSealLogic.SourceStampKind.ERROR_TAG, stamps.first { it.sourceBlockId == "eb1" }.kind)
        assertEquals(LoopSealLogic.SourceStampKind.RETRO, stamps.first { it.sourceBlockId == "rb1" }.kind)

        val strokeStamp = stamps.first { it.sourceBlockId == null }
        assertEquals(listOf("stk-1"), strokeStamp.strokeIds)
        assertEquals(1, strokeStamp.cardCount)
        assertFalse(strokeStamp.shouldPulse)
        assertNull(strokeStamp.masteryDeltaBadge)
    }

    @Test
    fun loopSealStateIsDeterministicFromInputs() {
        val cards = listOf(
            sampleCard("c1", dueAtMs = 2_000L, reps = 1, lastReviewedAtMs = 1_500L),
            sampleCard("c2", dueAtMs = 9_000L, reps = 3, lastReviewedAtMs = 500L)
        )
        val first = LoopSealLogic.computeLoopSealState(
            allCards = cards, pageId = "page-1", strokes = listOf(sampleStroke()),
            blocks = emptyList(), notebookId = "d1", pageIndex = 0, nowMs = 3_000L, lastOpenMs = 1_000L
        )
        val second = LoopSealLogic.computeLoopSealState(
            allCards = cards, pageId = "page-1", strokes = listOf(sampleStroke()),
            blocks = emptyList(), notebookId = "d1", pageIndex = 0, nowMs = 3_000L, lastOpenMs = 1_000L
        )
        assertEquals(first, second)
        assertEquals(1, first.reviewedSinceLastOpenCount)
    }
}
