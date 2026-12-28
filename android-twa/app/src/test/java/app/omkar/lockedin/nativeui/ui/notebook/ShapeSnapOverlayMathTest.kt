package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeSnapOverlayMathTest {

    @Test
    fun computeCentroid_emptyFallsBackToCenter() {
        assertEquals(0.5f to 0.5f, ShapeSnapOverlayMath.computeCentroid(emptyList()))
    }

    @Test
    fun computeCentroid_singlePointClampsPivotToUnitSquare() {
        assertEquals(0.3f to 0.7f, ShapeSnapOverlayMath.computeCentroid(listOf(NormalizedPoint(0.3f, 0.7f))))
        assertEquals(0f to 1f, ShapeSnapOverlayMath.computeCentroid(listOf(NormalizedPoint(-0.4f, 1.8f))))
        assertEquals(1f to 0f, ShapeSnapOverlayMath.computeCentroid(listOf(NormalizedPoint(2.5f, -0.1f))))
    }

    @Test
    fun computeCentroid_multiplePointsReturnsClampedBoundsCenter() {
        val pts = listOf(
            NormalizedPoint(0.2f, 0.4f),
            NormalizedPoint(0.6f, 0.8f),
            NormalizedPoint(0.3f, 0.5f)
        )
        val (cx, cy) = ShapeSnapOverlayMath.computeCentroid(pts)
        assertEquals(0.4f, cx, 0.0001f)
        assertEquals(0.6f, cy, 0.0001f)
    }

    @Test
    fun shouldTriggerDwell_coalescesRapidTriggersWithin200ms() {
        assertTrue(ShapeSnapOverlayMath.shouldTriggerDwell(lastTriggerMs = 0L, nowMs = 50L))
        assertFalse(ShapeSnapOverlayMath.shouldTriggerDwell(lastTriggerMs = 1000L, nowMs = 1050L))
        assertFalse(ShapeSnapOverlayMath.shouldTriggerDwell(lastTriggerMs = 1000L, nowMs = 1199L))
        assertTrue(ShapeSnapOverlayMath.shouldTriggerDwell(lastTriggerMs = 1000L, nowMs = 1200L))
        assertTrue(ShapeSnapOverlayMath.shouldTriggerDwell(lastTriggerMs = 1000L, nowMs = 1500L))
    }
}
