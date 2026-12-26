package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.NoteCommand
import app.omkar.lockedin.nativeui.ink.NoteCommandState
import app.omkar.lockedin.nativeui.ink.OiiXBinding
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RecognizeInkToTextBlockTest {
    @Test
    fun buildRecognizedTextBlock_carriesCanonicalStrokeIdsAndKeepsRawStrokes() {
        val id1 = UUID.randomUUID().toString()
        val id2 = "legacy-stroke-2"
        val s1 = SharedStroke(
            id = id1,
            colorArgb = 0xFF33AAFFL,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.3f, 0.25f))
        )
        val s2 = SharedStroke(
            id = id2,
            colorArgb = 0xFF33AAFFL,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.32f, 0.2f), NormalizedPoint(0.5f, 0.28f))
        )
        val bounds = WhiteboardModel.NormalizedBounds(0.1f, 0.2f, 0.5f, 0.28f)
        val block = buildRecognizedTextBlock(
            recognized = "F = ma",
            sourceInk = listOf(s1, s2),
            bounds = bounds,
            canvasHeightPx = 1000f,
            fallbackColorArgb = 0xFFFFFFFFL,
            fallbackThickness = 18f
        )

        assertEquals("F = ma", block.content)
        assertEquals(listOf(OiiXBinding.toUUID(id1), OiiXBinding.toUUID(id2)), block.strokeIds)
        assertEquals(0.1f, block.x, 0.001f)
        assertEquals(0.2f, block.y, 0.001f)
        assertEquals(0.4f, block.width, 0.001f)
        assertEquals(0.10f, block.height, 0.001f)
        assertEquals(0xFF33AAFFL, block.colorHex)

        // Adding the TextBlock via NoteCommand.AddBlock preserves original strokes on apply and undo.
        val before = NoteCommandState(strokes = listOf(s1, s2), blocks = emptyList())
        val cmd = NoteCommand.AddBlock(block)
        val after = cmd.apply(before)
        assertEquals(listOf(s1, s2), after.strokes)
        assertEquals(1, after.blocks.size)
        assertTrue(after.blocks.first() is ExtraBlock.TextBlock)
        assertEquals(listOf(s1, s2), OiiXBinding.resolveStrokes(after.blocks.first().strokeIds, after.strokes))

        val undone = cmd.reverse(after)
        assertEquals(before, undone)
    }
}
