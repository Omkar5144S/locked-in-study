package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelEraserDragTest {

    private fun horizontalStroke(id: String = "s1"): SharedStroke {
        val pts = (0..10).map { i -> NormalizedPoint(i * 0.1f, 0.5f) }
        return SharedStroke(
            id = id,
            colorArgb = 0xFFFFFFFFL,
            thickness = 3f,
            points = pts,
            authorUid = "local",
            shape = "freehand"
        )
    }

    @Test
    fun pixelModeDragSplitsStrokeInMiddle() {
        val stroke = horizontalStroke()
        val result = erasePartialStrokesWithInkGeometry(
            strokes = listOf(stroke),
            eraserPt = NormalizedPoint(0.5f, 0.5f),
            hitRadius = 0.08f,
            zoomScale = 1f
        )
        assertEquals(2, result.size)
        assertTrue(result[0].points.all { it.x < 0.5f })
        assertTrue(result[1].points.all { it.x > 0.5f })
    }

    @Test
    fun pixelModeMissLeavesStrokeUntouched() {
        val stroke = horizontalStroke()
        val result = erasePartialStrokesWithInkGeometry(
            strokes = listOf(stroke),
            eraserPt = NormalizedPoint(0.5f, 0.1f),
            hitRadius = 0.05f,
            zoomScale = 1f
        )
        assertEquals(1, result.size)
        assertEquals(stroke.points.size, result[0].points.size)
    }

    @Test
    fun strokeModeStillRemovesWholeStroke() {
        val stroke = horizontalStroke()
        val result = WhiteboardModel.eraseWholeStrokes(
            strokes = listOf(stroke),
            eraserPt = NormalizedPoint(0.5f, 0.5f),
            hitRadius = 0.08f,
            zoomScale = 1f
        )
        assertTrue(result.isEmpty())
    }
}
