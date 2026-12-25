package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.FormulaBlockChangeBus
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormulaSprintReactivityTest {

    @Test
    fun addingAndDeletingFormulaBlock_updatesSprintDeckOnBusEvent() = runBlocking {
        val eventsSeen = async {
            FormulaBlockChangeBus.events.take(2).toList()
        }
        yield()

        val emptyDeck = NoteDeck(
            deckId = "d1",
            title = "Kinematics",
            folderName = "Physics",
            pages = listOf(NotePage(pageId = "p1", extraBlocks = emptyList()))
        )
        val initialCards = FormulaSprintLogic.buildSprintCards(
            formulaEntries = emptyList(),
            noteFormulas = FormulaSprintLogic.collectFormulaBlocks(listOf(emptyDeck))
        )
        assertTrue(initialCards.isEmpty())

        // Simulate addFormulaBlock
        val f1 = ExtraBlock.FormulaBlock(
            id = "f1",
            latex = "v = u + at",
            subject = "Physics",
            chapter = "Kinematics",
            createdAtMs = 100L
        )
        val addedDeck = emptyDeck.copy(pages = listOf(NotePage(pageId = "p1", extraBlocks = listOf(f1))))
        FormulaBlockChangeBus.notifyChanged()
        val afterAdd = FormulaSprintLogic.buildSprintCards(
            formulaEntries = emptyList(),
            noteFormulas = FormulaSprintLogic.collectFormulaBlocks(listOf(addedDeck))
        )
        assertEquals(1, afterAdd.size)
        assertTrue(afterAdd.first().answer.contains("v = u + at"))

        // Simulate deleteBlock
        FormulaBlockChangeBus.notifyChanged()
        val afterDelete = FormulaSprintLogic.buildSprintCards(
            formulaEntries = emptyList(),
            noteFormulas = FormulaSprintLogic.collectFormulaBlocks(listOf(emptyDeck))
        )
        assertTrue(afterDelete.isEmpty())
        assertEquals(2, eventsSeen.await().size)
    }
}
