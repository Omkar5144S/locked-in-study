package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.notebook.BlockAuraLogic
import app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState
import app.omkar.lockedin.nativeui.ui.notebook.FlashcardLiftLogic
import app.omkar.lockedin.nativeui.ui.notebook.LoopSealLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Patch 5e (v3.5.29) unit tests:
 * - G1: Real caller `computeBlockAuraStates` covering NONE/LINKED/DUE/MASTERED/orphaned
 *   and multi-block page mixed states.
 * - G2: Flashcard lift arc math (start, mid-flight peak shadow, arrival scale 0.8f).
 */
class Patch5eTest {

    private fun card(
        id: String,
        sourceBlockId: String?,
        dueAtMs: Long,
        reps: Int
    ): FlashcardItem = FlashcardItem(
        id = id,
        deckId = "deck_1",
        subject = "Physics",
        front = "Q",
        back = "A",
        dueAtMs = dueAtMs,
        reps = reps,
        sourceBlockId = sourceBlockId
    )

    private fun errBlock(id: String): ExtraBlock.ErrorTagBlock = ExtraBlock.ErrorTagBlock(
        id = id, x = 0f, y = 0f, width = 0.5f, height = 0.1f, label = id, errorTagId = "e_$id"
    )

    @Test
    fun computeBlockAuraStatesHandlesAllSingleAndMissingCases() {
        val now = 10_000L
        val bNone = errBlock("b_none")
        val bLinked = errBlock("b_linked")
        val bDue = errBlock("b_due")
        val bMastered = errBlock("b_mastered")
        val bOrphan = errBlock("b_orphan")

        val cards = listOf(
            card("c1", "b_linked", dueAtMs = now + 100_000L, reps = 1),
            card("c2", "b_due", dueAtMs = now - 1L, reps = 1),
            card("c3", "b_mastered", dueAtMs = now - 1L, reps = LoopSealLogic.MASTERY_MIN_REPS),
            card("c4", "deleted_block", dueAtMs = now, reps = 0)
        )

        val map = BlockAuraLogic.computeBlockAuraStates(
            blocks = listOf(bNone, bLinked, bDue, bMastered, bOrphan),
            matchedCards = cards,
            nowMs = now
        )

        assertNull(map["b_none"])
        assertNull(map["b_orphan"])
        assertEquals(BlockAuraState.LINKED, map["b_linked"])
        assertEquals(BlockAuraState.DUE, map["b_due"])
        assertEquals(BlockAuraState.MASTERED, map["b_mastered"])
    }

    @Test
    fun computeBlockAuraStatesEmptyWhenNoCards() {
        val map = BlockAuraLogic.computeBlockAuraStates(
            blocks = listOf(errBlock("b1")),
            matchedCards = emptyList(),
            nowMs = 10_000L
        )
        assertTrue(map.isEmpty())
    }

    @Test
    fun flashcardLiftArcSamplesStartMidAndArrival() {
        val start = FlashcardLiftLogic.sampleArc(0f)
        assertEquals(1.0f, start.scale, 0.01f)
        assertEquals(1.0f, start.alpha, 0.01f)

        val mid = FlashcardLiftLogic.sampleArc(0.5f)
        assertEquals(0.9f, mid.scale, 0.01f)
        assertEquals(24f, mid.shadowElevationDp, 0.1f)
        assertTrue("arc should curve upward at midpoint", mid.yFraction < (start.yFraction + 0.90f) / 2f)

        val end = FlashcardLiftLogic.sampleArc(1f)
        assertEquals(0.8f, end.scale, 0.01f)
        assertEquals(0f, end.alpha, 0.01f)
    }

    @Test
    fun shouldTriggerLiftFiresOnlyWhenCreatedCountIncreasesAfterRefresh() {
        org.junit.Assert.assertFalse(
            FlashcardLiftLogic.shouldTriggerLift(previousCreatedCount = null, currentCreatedCount = 3, refreshTick = 0)
        )
        org.junit.Assert.assertFalse(
            FlashcardLiftLogic.shouldTriggerLift(previousCreatedCount = null, currentCreatedCount = 3, refreshTick = 1)
        )
        org.junit.Assert.assertFalse(
            FlashcardLiftLogic.shouldTriggerLift(previousCreatedCount = 3, currentCreatedCount = 3, refreshTick = 1)
        )
        org.junit.Assert.assertFalse(
            FlashcardLiftLogic.shouldTriggerLift(previousCreatedCount = 3, currentCreatedCount = 2, refreshTick = 2)
        )
        org.junit.Assert.assertFalse(
            FlashcardLiftLogic.shouldTriggerLift(previousCreatedCount = 2, currentCreatedCount = 3, refreshTick = 0)
        )
        assertTrue(
            FlashcardLiftLogic.shouldTriggerLift(previousCreatedCount = 2, currentCreatedCount = 3, refreshTick = 1)
        )
    }

    @Test
    fun resolveBlockOriginAndCustomArcStartMatchBlockCenter() {
        val fallback = FlashcardLiftLogic.resolveBlockOrigin(null)
        assertEquals(FlashcardLiftLogic.DEFAULT_START_X_FRACTION, fallback.first, 0.001f)
        assertEquals(FlashcardLiftLogic.DEFAULT_START_Y_FRACTION, fallback.second, 0.001f)

        val block = ExtraBlock.ErrorTagBlock(
            id = "b_origin",
            x = 0.20f,
            y = 0.10f,
            width = 0.40f,
            height = 0.20f,
            label = "b_origin",
            errorTagId = "e_origin"
        )
        val origin = FlashcardLiftLogic.resolveBlockOrigin(block)
        assertEquals(0.40f, origin.first, 0.001f)
        assertEquals(0.20f, origin.second, 0.001f)

        val start = FlashcardLiftLogic.sampleArc(0f, origin.first, origin.second)
        assertEquals(0.40f, start.xFraction, 0.001f)
        assertEquals(0.20f, start.yFraction, 0.001f)

        val end = FlashcardLiftLogic.sampleArc(1f, origin.first, origin.second)
        assertEquals(FlashcardLiftLogic.TARGET_X_FRACTION, end.xFraction, 0.001f)
        assertEquals(FlashcardLiftLogic.TARGET_Y_FRACTION, end.yFraction, 0.001f)
    }
}
