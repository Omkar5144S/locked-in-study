package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandStackTest {

    private fun stroke(id: String, color: Long = 0xFFFFFFFFL) = SharedStroke(
        id = id,
        colorArgb = color,
        thickness = 4f,
        points = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.3f, 0.3f))
    )

    @Test
    fun pushUndoRedo_appliesAndReversesCommandsCorrectly() {
        val stack = NoteCommandStack()
        var state = NoteCommandState(emptyList(), emptyList())

        val c1 = NoteCommand.AddStroke(stroke("s1"))
        val c2 = NoteCommand.AddStroke(stroke("s2"))
        val c3 = NoteCommand.AddBlock(ExtraBlock.TextBlock(id = "b1", content = "Note"))

        listOf(c1, c2, c3).forEach { cmd ->
            state = cmd.apply(state)
            stack.push(cmd)
        }
        assertEquals(2, state.strokes.size)
        assertEquals(1, state.blocks.size)

        // Undo 2 (b1, s2)
        state = stack.undo()!!.reverse(state)
        state = stack.undo()!!.reverse(state)
        assertEquals(listOf("s1"), state.strokes.map { it.id })
        assertTrue(state.blocks.isEmpty())
        assertTrue(stack.canRedo())

        // Redo 1 (s2)
        state = stack.redo()!!.apply(state)
        assertEquals(listOf("s1", "s2"), state.strokes.map { it.id })
        assertTrue(state.blocks.isEmpty())
        assertTrue(stack.canRedo())
    }

    @Test
    fun markSaved_preservesRedo_andUndoToLastSaveRestoresSavePoint() {
        val stack = NoteCommandStack()
        var state = NoteCommandState(emptyList(), emptyList())

        val c1 = NoteCommand.AddStroke(stroke("s1"))
        state = c1.apply(state); stack.push(c1)
        val c2 = NoteCommand.AddStroke(stroke("s2"))
        state = c2.apply(state); stack.push(c2)

        // Undo c2 so redo stack is non-empty, then markSaved.
        state = stack.undo()!!.reverse(state)
        stack.markSaved()
        assertTrue("Saving must NOT clear redo stack", stack.canRedo())

        // Push 2 new unsaved edits (c3, c4)
        val c3 = NoteCommand.AddStroke(stroke("s3"))
        state = c3.apply(state); stack.push(c3)
        val c4 = NoteCommand.AddBlock(ExtraBlock.TextBlock(id = "b1", content = "Temp"))
        state = c4.apply(state); stack.push(c4)

        val undone = stack.undoToLastSave()
        assertEquals(2, undone.size)
        undone.forEach { state = it.reverse(state) }
        assertEquals(listOf("s1"), state.strokes.map { it.id })
        assertTrue(state.blocks.isEmpty())
        assertFalse(stack.hasChangesSinceSave())
        assertTrue(stack.canRedo())
    }

    @Test
    fun bulkStrokeAndRestoreSnapshotCommands_areSingleUndoSteps() {
        val stack = NoteCommandStack()
        val s1 = stroke("s1", 0xFFFFFFFFL)
        val s2 = stroke("s2", 0xFF0000FFL)
        var state = NoteCommandState(listOf(s1), emptyList())

        val bulk = NoteCommand.BulkStrokeCommand(oldStrokes = listOf(s1), newStrokes = listOf(s1, s2))
        state = bulk.apply(state); stack.push(bulk)
        assertEquals(2, state.strokes.size)

        state = stack.undo()!!.reverse(state)
        assertEquals(listOf("s1"), state.strokes.map { it.id })

        val snap = NoteCommandState(emptyList(), listOf(ExtraBlock.TextBlock(id = "b9", content = "Restored")))
        val restore = NoteCommand.RestoreSnapshotCommand(oldState = state, newState = snap)
        state = restore.apply(state); stack.push(restore)
        assertTrue(state.strokes.isEmpty())
        assertEquals("b9", state.blocks.single().id)

        state = stack.undo()!!.reverse(state)
        assertEquals(listOf("s1"), state.strokes.map { it.id })
        assertTrue(state.blocks.isEmpty())
    }
}
