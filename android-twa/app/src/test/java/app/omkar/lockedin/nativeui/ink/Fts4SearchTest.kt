package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Fts4SearchTest {

    @Test
    fun search_matchesTextAndFormula_returnsEmptyForNonexistent() {
        NoteSearchIndex.clear()
        val page = NotePage(
            pageId = "p_rot",
            extraBlocks = listOf(
                ExtraBlock.TextBlock(id = "t1", content = "Derivation of rotational motion equations"),
                ExtraBlock.FormulaBlock(
                    id = "f1",
                    latex = "v^2 = u^2 + 2as",
                    displayLatex = "v² = u² + 2as"
                )
            ),
            recognizedText = "torque equals I alpha",
            updatedAtMs = 5000L
        )
        NoteSearchIndex.indexPage(deckId = "d1", title = "Physics Ch 7", pageIndex = 0, page = page)

        val rotResults = NoteSearchIndex.search("rotational")
        assertEquals(1, rotResults.size)
        assertEquals("p_rot", rotResults.first().pageId)

        val formulaResults = NoteSearchIndex.search("2as")
        assertEquals(1, formulaResults.size)
        assertEquals("p_rot", formulaResults.first().pageId)

        val ocrResults = NoteSearchIndex.search("torque")
        assertEquals(1, ocrResults.size)

        val emptyResults = NoteSearchIndex.search("nonexistent")
        assertTrue(emptyResults.isEmpty())

        NoteSearchIndex.clear()
    }
}
