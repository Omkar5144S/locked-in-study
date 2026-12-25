package app.omkar.lockedin.nativeui.ui.rooms

import app.omkar.lockedin.nativeui.ink.ExtraBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotePageSerializationTest {

    private fun sampleStroke(id: String = "s1"): SharedStroke = SharedStroke(
        id = id,
        colorArgb = 0xFF00FF00L,
        thickness = 3f,
        points = listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.5f, 0.6f)),
        authorUid = "u1",
        shape = "freehand"
    )

    @Test
    fun blankTemplateAndEmptyStrokesRoundTrip() {
        val deck = NoteDeck(
            id = "d_blank",
            folderName = "Physics",
            title = "Blank Test",
            pages = listOf(NotePage(pageId = "p1", template = "BLANK", strokes = emptyList()))
        )
        val raw = NotesStorage.serializeDeck(deck).toString()
        val parsed = NotesStorage.deserializeDeck(raw)
        assertNotNull(parsed)
        assertEquals("BLANK", parsed!!.pages[0].template)
        assertTrue(parsed.pages[0].strokes.isEmpty())
        assertTrue(parsed.pages[0].extraBlocks.isEmpty())
    }

    @Test
    fun cornellTemplateStrokesAndExtraBlocksRoundTrip() {
        val stroke = sampleStroke("s_cornell")
        val blocks = listOf(
            ExtraBlock.TextBlock(id = "tb1", content = "Summary", fontSizeSp = 15f),
            ExtraBlock.FormulaBlock(id = "fb1", latex = "F = ma", displayLatex = "F = ma", createdAtMs = 1L, subject = "Physics", chapter = "NLM")
        )
        val deck = NoteDeck(
            id = "d_cornell",
            folderName = "Maths",
            title = "Cornell Test",
            pages = listOf(
                NotePage(
                    pageId = "p2",
                    template = "CORNELL",
                    strokes = listOf(stroke),
                    extraBlocks = blocks
                )
            )
        )
        val raw = NotesStorage.serializeDeck(deck).toString()
        val parsed = NotesStorage.deserializeDeck(raw)
        assertNotNull(parsed)
        val page = parsed!!.pages[0]
        assertEquals("CORNELL", page.template)
        assertEquals(1, page.strokes.size)
        assertEquals(stroke.id, page.strokes[0].id)
        assertEquals(stroke.points.size, page.strokes[0].points.size)
        assertEquals(blocks, page.extraBlocks)
    }
}
