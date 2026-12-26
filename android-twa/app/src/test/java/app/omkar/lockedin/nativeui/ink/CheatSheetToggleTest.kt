package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CheatSheetToggleTest {

    @Test
    fun toggleFlag_addsAndRemovesFromCheatSheetAndPersistsInJson() {
        val original = ExtraBlock.FormulaBlock(
            id = "f_toggle",
            latex = "PV = nRT",
            displayLatex = "PV = nRT",
            subject = "Chemistry",
            chapter = "Gaseous State",
            isOnRevisionSheet = false
        )
        val deckOff = NoteDeck(
            id = "d_g",
            folderName = "Chemistry",
            title = "Gaseous State",
            pages = listOf(NotePage(pageId = "p1", extraBlocks = listOf(original)))
        )
        assertTrue(CheatSheetLogic.collectCheatSheetEntries(listOf(deckOff)).isEmpty())

        val starred = original.copy(isOnRevisionSheet = true)
        val deckOn = deckOff.copy(pages = listOf(NotePage(pageId = "p1", extraBlocks = listOf(starred))))
        val entriesOn = CheatSheetLogic.collectCheatSheetEntries(listOf(deckOn))
        assertEquals(1, entriesOn.size)
        assertEquals("f_toggle", entriesOn.first().blockId)

        // JSON round-trip preserves true and defaults missing field to false
        val roundTripped = ExtraBlock.fromJson(ExtraBlock.toJson(starred)) as ExtraBlock.FormulaBlock
        assertTrue(roundTripped.isOnRevisionSheet)

        val legacyJson = JSONObject(ExtraBlock.toJson(original).toString()).apply { remove("isOnRevisionSheet") }
        val legacyParsed = ExtraBlock.fromJson(legacyJson) as ExtraBlock.FormulaBlock
        assertFalse(legacyParsed.isOnRevisionSheet)

        // Toggle off removes from sheet
        val unstarred = starred.copy(isOnRevisionSheet = false)
        val deckBackOff = deckOn.copy(pages = listOf(NotePage(pageId = "p1", extraBlocks = listOf(unstarred))))
        assertTrue(CheatSheetLogic.collectCheatSheetEntries(listOf(deckBackOff)).isEmpty())
    }
}
