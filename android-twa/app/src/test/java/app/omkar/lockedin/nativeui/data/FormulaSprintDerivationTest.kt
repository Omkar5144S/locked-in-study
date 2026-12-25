package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.FormulaBankEntryEntity
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormulaSprintDerivationTest {

    @Test
    fun noteFormulaAppearsInSprintWithFromNoteBadge() {
        val fb = ExtraBlock.FormulaBlock(
            id = "fb_1",
            latex = "v^2 = u^2 + 2as",
            displayLatex = "v^2 = u^2 + 2as",
            createdAtMs = 1000L,
            subject = "Physics",
            chapter = "Kinematics"
        )
        val deck = NoteDeck(
            id = "d1",
            folderName = "Physics",
            title = "Kinematics",
            pages = listOf(NotePage(pageId = "p1", extraBlocks = listOf(fb)))
        )

        val collected = FormulaSprintLogic.collectFormulaBlocks(listOf(deck))
        val cards = FormulaSprintLogic.buildSprintCards(
            formulaEntries = emptyList(),
            noteFormulas = collected
        )
        assertEquals(1, cards.size)
        assertTrue(cards[0].fromNote)
        assertEquals("Physics", cards[0].subject)
        assertEquals("Kinematics", cards[0].chapter)
        assertEquals("v^2 = ?", cards[0].prompt)
        assertEquals("v^2 = u^2 + 2as", cards[0].answer)
    }

    @Test
    fun dedupesNoteFormulaAgainstExistingBankByDisplayLatex() {
        val bankEntry = FormulaBankEntryEntity(
            id = "bank_1",
            subject = "Physics",
            chapter = "NLM",
            formulaText = "F = ma",
            sourceId = "deck_1",
            createdAt = 500L
        )
        val duplicateNote = ExtraBlock.FormulaBlock(
            id = "fb_dup",
            latex = "F = ma",
            displayLatex = "F = ma",
            createdAtMs = 2000L,
            subject = "Physics",
            chapter = "NLM"
        )
        val uniqueNote = ExtraBlock.FormulaBlock(
            id = "fb_unique",
            latex = "\\frac{1}{2}mv^2",
            displayLatex = "1/2mv^2",
            createdAtMs = 2500L,
            subject = "Physics",
            chapter = "WPE"
        )

        val cards = FormulaSprintLogic.buildSprintCards(
            formulaEntries = listOf(bankEntry),
            noteFormulas = listOf(duplicateNote, uniqueNote)
        )
        assertEquals(2, cards.size)
        assertFalse(cards[0].fromNote)
        assertEquals("bank_1", cards[0].id)
        assertTrue(cards[1].fromNote)
        assertEquals("fb_unique", cards[1].id)
    }
}
