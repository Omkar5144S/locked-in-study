package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteToQuestionLogicTest {

    @Test
    fun selectionBecomesTextNoteCard() {
        val card = NoteToQuestionLogic.buildCard(
            noteId = "deck1_p2",
            subject = "Physics",
            selectedText = "  F = ma  ",
            backText = " Newton's second law ",
            strokeIds = listOf("s2", "s1")
        )
        assertEquals("F = ma", card.front)
        assertEquals("Newton's second law", card.back)
        assertEquals(NoteToQuestionLogic.SOURCE_TYPE_NOTE_TEXT, card.sourceType)
        assertEquals("Physics", card.subject)
        assertTrue(card.sourceId!!.startsWith("note_deck1_p2_"))
    }

    @Test
    fun sameSelectionDedups() {
        val a = NoteToQuestionLogic.buildCard("n1", "Maths", "x^2", "", listOf("a", "b"))
        val b = NoteToQuestionLogic.buildCard("n1", "Maths", "x^2", "answer", listOf("b", "a"))
        assertEquals(a.sourceId, b.sourceId)
    }

    @Test
    fun differentSelectionGetsNewId() {
        val a = NoteToQuestionLogic.buildCard("n1", "Maths", "x^2", "", listOf("a"))
        val b = NoteToQuestionLogic.buildCard("n1", "Maths", "x^3", "", listOf("a"))
        assertNotEquals(a.sourceId, b.sourceId)
    }

    @Test
    fun differentNoteGetsNewId() {
        val a = NoteToQuestionLogic.buildCard("n1", "Maths", "x^2", "", listOf("a"))
        val b = NoteToQuestionLogic.buildCard("n2", "Maths", "x^2", "", listOf("a"))
        assertNotEquals(a.sourceId, b.sourceId)
    }
}
