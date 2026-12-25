package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Test

class RectSelectTest {

    private fun lineStroke(id: String, x1: Float, y1: Float, x2: Float, y2: Float) = SharedStroke(
        id = id,
        colorArgb = 0xFFFFFFFFL,
        thickness = 4f,
        points = listOf(NormalizedPoint(x1, y1), NormalizedPoint(x2, y2))
    )

    @Test
    fun rectangleSelect_selects2AndMovesBothTogether() {
        val s1 = lineStroke("s1", 0.1f, 0.1f, 0.2f, 0.2f)
        val s2 = lineStroke("s2", 0.25f, 0.15f, 0.35f, 0.25f)
        val s3 = lineStroke("s3", 0.75f, 0.75f, 0.85f, 0.85f)
        val all = listOf(s1, s2, s3)

        val cache = StrokeSkeletonCache()
        val selected = SelectionGeometry.selectStrokesByRectangle(all, 0.05f, 0.05f, 0.4f, 0.3f, cache)
        val ids = selected.map { it.id }.toSet()
        assertEquals(setOf("s1", "s2"), ids)

        val moved = SelectionGeometry.moveStrokes(all, ids, dx = 0.1f, dy = 0.2f)
        assertEquals(0.2f, moved.first { it.id == "s1" }.points.first().x, 1e-4f)
        assertEquals(0.3f, moved.first { it.id == "s1" }.points.first().y, 1e-4f)
        assertEquals(0.75f, moved.first { it.id == "s3" }.points.first().x, 1e-4f)
    }
}
