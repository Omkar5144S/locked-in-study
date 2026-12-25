package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkeletonCacheTest {

    @Test
    fun lassoHitTest_skipsOutOfBoundsStrokesUsingBboxFirst() {
        val densePoints = (0 until 50).map { i ->
            NormalizedPoint(0.7f + (i / 500f), 0.7f + (i / 500f))
        }
        val strokes = (0 until 10).map { idx ->
            SharedStroke(
                id = "far_$idx",
                colorArgb = 0xFFFFFFFFL,
                thickness = 3f,
                points = densePoints
            )
        } + SharedStroke(
            id = "near",
            colorArgb = 0xFFFFFFFFL,
            thickness = 3f,
            points = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.15f, 0.15f))
        )

        val cache = StrokeSkeletonCache()
        val poly = listOf(
            NormalizedPoint(0.05f, 0.05f),
            NormalizedPoint(0.25f, 0.05f),
            NormalizedPoint(0.25f, 0.25f),
            NormalizedPoint(0.05f, 0.25f)
        )
        val hit = SelectionGeometry.selectStrokesByLassoCached(strokes, poly, cache)
        assertEquals(listOf("near"), hit.map { it.id })
        assertEquals(10, cache.lastStrokesSkippedByBbox)
        assertTrue("Expected far fewer points tested than naive 502", cache.lastPointsTested <= 4)
    }
}
