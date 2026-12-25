package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextBlockEditTest {

    @Test
    fun textBlockAddEditDeleteUndoChain() {
        val undoStack = ArrayDeque<List<ExtraBlock>>()
        var blocks: List<ExtraBlock> = emptyList()

        // Add
        undoStack.addLast(blocks)
        val created = ExtraBlock.TextBlock(id = "t1", content = "", fontSizeSp = 16f, colorHex = 0xFFE5E7EBL)
        blocks = blocks + created
        assertEquals(1, blocks.size)

        // Edit
        undoStack.addLast(blocks)
        val edited = created.copy(content = "F = ma", fontSizeSp = 22f, colorHex = 0xFFEF4444L)
        blocks = blocks.map { if (it.id == edited.id) edited else it }
        assertEquals("F = ma", (blocks[0] as ExtraBlock.TextBlock).content)
        assertEquals(22f, (blocks[0] as ExtraBlock.TextBlock).fontSizeSp, 0.001f)

        // Delete
        undoStack.addLast(blocks)
        blocks = blocks.filterNot { it.id == edited.id }
        assertTrue(blocks.isEmpty())

        // Undo delete -> edited present
        blocks = undoStack.removeLast()
        assertEquals(1, blocks.size)
        assertEquals("F = ma", (blocks[0] as ExtraBlock.TextBlock).content)

        // Undo edit -> original empty text present
        blocks = undoStack.removeLast()
        assertEquals("", (blocks[0] as ExtraBlock.TextBlock).content)

        // Undo add -> empty page
        blocks = undoStack.removeLast()
        assertTrue(blocks.isEmpty())
    }
}
