package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Test

class LassoTest {

    private fun lineStroke(id: String, x1: Float, y1: Float, x2: Float, y2: Float) = SharedStroke(
        id = id,
        colorArgb = 0xFFFFFFFFL,
        thickness = 4f,
        points = listOf(NormalizedPoint(x1, y1), NormalizedPoint(x2, y2))
    )

    @Test
    fun lassoSelectAndDelete_removes2Leaves1_andUndoesInOneStep() {
        val s1 = lineStroke("s1", 0.1f, 0.1f, 0.2f, 0.2f)
        val s2 = lineStroke("s2", 0.2f, 0.1f, 0.3f, 0.2f)
        val s3 = lineStroke("s3", 0.8f, 0.8f, 0.9f, 0.9f)
        val all = listOf(s1, s2, s3)

        val polygon = listOf(
            NormalizedPoint(0.05f, 0.05f),
            NormalizedPoint(0.35f, 0.05f),
            NormalizedPoint(0.35f, 0.35f),
            NormalizedPoint(0.05f, 0.35f)
        )
        val cache = StrokeSkeletonCache()
        val selected = SelectionGeometry.selectStrokesByLassoCached(all, polygon, cache)
        assertEquals(setOf("s1", "s2"), selected.map { it.id }.toSet())

        val afterDelete = SelectionGeometry.deleteStrokes(all, selected.map { it.id }.toSet())
        assertEquals(listOf("s3"), afterDelete.map { it.id })

        val stack = NoteCommandStack()
        val cmd = NoteCommand.BulkStrokeCommand(all, afterDelete)
        stack.push(cmd)
        val reverted = stack.undo()!!.reverse(NoteCommandState(afterDelete, emptyList()))
        assertEquals(listOf("s1", "s2", "s3"), reverted.strokes.map { it.id })
    }
}
