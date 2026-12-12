package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/** R2 Step 1a: stroke prediction contract (render-only extrapolation). */
class WhiteboardStrokePredictionTest {

    @Test
    fun extrapolatesFromLastVelocity() {
        val pts = listOf(
            NormalizedPoint(0.100f, 0.100f),
            NormalizedPoint(0.105f, 0.105f),
            NormalizedPoint(0.110f, 0.110f)
        )
        val predicted = WhiteboardModel.predictStrokePoints(pts, unrestricted = false)
        assertEquals(3, predicted.size)
        assertEquals(pts.last(), predicted.first())
        assertEquals(0.115f, predicted[1].x, 0.0001f)
        assertEquals(0.120f, predicted[2].y, 0.0001f)
    }

    @Test
    fun clampsFastFlickExtension() {
        val pts = listOf(
            NormalizedPoint(0.10f, 0.50f),
            NormalizedPoint(0.20f, 0.50f),
            NormalizedPoint(0.30f, 0.50f)
        )
        val predicted = WhiteboardModel.predictStrokePoints(pts, unrestricted = true)
        val extension = hypot(
            (predicted.last().x - pts.last().x).toDouble(),
            (predicted.last().y - pts.last().y).toDouble()
        )
        assertTrue("extension $extension must be <= 0.02", extension <= 0.0201)
    }

    @Test
    fun clampsToPageUnlessUnrestricted() {
        val pts = listOf(
            NormalizedPoint(0.90f, 0.50f),
            NormalizedPoint(0.95f, 0.50f),
            NormalizedPoint(0.99f, 0.50f)
        )
        val clamped = WhiteboardModel.predictStrokePoints(pts, unrestricted = false)
        assertTrue(clamped.all { it.x in 0f..1f && it.y in 0f..1f })
        val free = WhiteboardModel.predictStrokePoints(pts, unrestricted = true)
        assertTrue(free.last().x > 1f)
    }

    @Test
    fun noPredictionForShortOrStationaryStrokes() {
        assertTrue(WhiteboardModel.predictStrokePoints(emptyList(), false).isEmpty())
        assertTrue(
            WhiteboardModel.predictStrokePoints(
                listOf(NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0.5f, 0.5f)),
                unrestricted = false
            ).isEmpty()
        )
        assertTrue(
            WhiteboardModel.predictStrokePoints(
                listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.2f, 0.2f)),
                unrestricted = false
            ).isEmpty()
        )
    }
}
