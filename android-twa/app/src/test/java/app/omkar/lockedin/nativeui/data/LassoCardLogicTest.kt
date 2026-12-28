package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LassoCardLogicTest {

    @Test
    fun lassoCardCreationTest_setsNoteLassoSourceTypeAndIdempotentId() {
        val card1 = LassoCardLogic.buildDraftCard(
            noteId = "deck1_p0",
            subject = "Physics",
            extractedText = "  F = ma  ",
            backText = "",
            strokeIds = listOf("s2", "s1"),
            noteTitle = "Mechanics"
        )
        val card2 = LassoCardLogic.buildDraftCard(
            noteId = "deck1_p0",
            subject = "Physics",
            extractedText = "F = ma",
            backText = "Newton's second law",
            strokeIds = listOf("s1", "s2"),
            noteTitle = "Mechanics"
        )

        assertEquals(LassoCardLogic.SOURCE_TYPE_NOTE_LASSO, card1.sourceType)
        assertEquals(card1.sourceId, card2.sourceId)
        assertEquals("F = ma", card1.front)
        assertEquals("", card1.back)
        assertEquals("Newton's second law", card2.back)
        assertEquals(LassoCardLogic.LASSO_DECK_ID, card1.deckId)
    }

    @Test
    fun lassoCardCreationTest_fallsBackWhenOcrEmpty() {
        val card = LassoCardLogic.buildDraftCard(
            noteId = "deck1_p1",
            subject = "",
            extractedText = "   ",
            backText = "",
            strokeIds = listOf("a", "b", "c")
        )
        assertTrue(card.front.contains("3 strokes"))
        assertEquals("General", card.subject)
    }

    @Test
    fun lassoCardCreationTest_populatesSourceLinkageWithoutChangingSourceIdHash() {
        val base = LassoCardLogic.buildDraftCard(
            noteId = "deck1_p0",
            subject = "Physics",
            extractedText = "p = mv",
            strokeIds = listOf("s1", "s2", "s1")
        )
        val linked = LassoCardLogic.buildDraftCard(
            noteId = "deck1_p0",
            subject = "Physics",
            extractedText = "p = mv",
            strokeIds = listOf("s1", "s2", "s1"),
            sourceNoteId = "deck1",
            sourcePageId = "page-uuid-123"
        )
        assertEquals(base.sourceId, linked.sourceId)
        assertEquals("deck1", linked.sourceNoteId)
        assertEquals("page-uuid-123", linked.sourcePageId)
        assertNull(linked.sourceBlockId)
        assertEquals(listOf("s1", "s2"), linked.sourceStrokeIds)
    }
}
