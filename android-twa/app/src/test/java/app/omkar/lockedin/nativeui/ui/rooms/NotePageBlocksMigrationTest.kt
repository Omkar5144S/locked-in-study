package app.omkar.lockedin.nativeui.ui.rooms

import app.omkar.lockedin.nativeui.ink.ExtraBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotePageBlocksMigrationTest {

    @Test
    fun legacyPageWithoutExtraBlocksMigratesCleanly() {
        val strokes = (1..5).map { i ->
            SharedStroke(
                id = "s_$i",
                colorArgb = 0xFFFFFFFFL,
                thickness = 2.5f,
                points = listOf(NormalizedPoint(0.1f * i, 0.2f), NormalizedPoint(0.1f * i, 0.5f)),
                authorUid = "local",
                shape = "freehand"
            )
        }
        val deck = NoteDeck(
            id = "legacy_deck",
            folderName = "Physics",
            title = "Legacy",
            pages = listOf(NotePage(pageId = "p_old", template = "CORNELL", strokes = strokes))
        )
        val rawObj = NotesStorage.serializeDeck(deck)
        // Explicitly ensure extraBlocks is absent in serialized JSON for legacy pages.
        rawObj.getJSONArray("pages").getJSONObject(0).remove("extraBlocks")

        val restored = NotesStorage.deserializeDeck(rawObj.toString())
        assertNotNull(restored)
        val page = restored!!.pages[0]
        assertEquals("CORNELL", page.template)
        assertEquals(5, page.strokes.size)
        assertTrue(page.extraBlocks.isEmpty())
    }

    @Test
    fun pageWithTextAndFormulaBlocksRoundTrips() {
        val text = ExtraBlock.TextBlock(id = "tb1", content = "Key derivation", fontSizeSp = 17f)
        val formula = ExtraBlock.FormulaBlock(
            id = "fb1",
            latex = "v^2 = u^2 + 2as",
            displayLatex = "v^2 = u^2 + 2as",
            createdAtMs = 123456L,
            subject = "Physics",
            chapter = "Motion"
        )
        val deck = NoteDeck(
            id = "blocks_deck",
            folderName = "Physics",
            title = "Motion",
            pages = listOf(
                NotePage(
                    pageId = "p_new",
                    template = "CORNELL",
                    extraBlocks = listOf(text, formula)
                )
            )
        )
        val raw = NotesStorage.serializeDeck(deck).toString()
        val restored = NotesStorage.deserializeDeck(raw)
        assertNotNull(restored)
        val page = restored!!.pages[0]
        assertEquals(2, page.extraBlocks.size)
        assertEquals(text, page.extraBlocks[0])
        assertEquals(formula, page.extraBlocks[1])
    }
}
