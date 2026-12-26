package app.omkar.lockedin.nativeui.ink

import androidx.compose.ui.graphics.Color
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class OutlineInkTest {

    @Test
    fun singlePoint_generates12SegmentCircleWithExpectedRadius() {
        val r = OutlineInk.strokeRadius(baseWidth = 3f, force = 0.5f, sensitivity = 0.5f)
        val poly = OutlineInk.buildOutlinePolygon(
            points = listOf(OutlineInk.Sample(100f, 100f, 0.5f)),
            radii = listOf(r)
        )
        assertEquals(12, poly.size)
        assertTrue(r > 1.5f)
        for (pt in poly) {
            assertEquals(r, hypot(pt.x - 100f, pt.y - 100f), 0.01f)
        }
    }

    @Test
    fun twoPoints_buildsRibbonRectangleWithSemicircularCaps() {
        val r = 5f
        val poly = OutlineInk.buildOutlinePolygon(
            points = listOf(OutlineInk.Sample(0f, 0f, 0.29f), OutlineInk.Sample(100f, 0f, 0.29f)),
            radii = listOf(r, r)
        )
        val minX = poly.minOf { it.x }
        val maxX = poly.maxOf { it.x }
        val minY = poly.minOf { it.y }
        val maxY = poly.maxOf { it.y }
        assertEquals(-r, minX, 0.05f)
        assertEquals(100f + r, maxX, 0.05f)
        assertEquals(-r, minY, 0.05f)
        assertEquals(r, maxY, 0.05f)
        assertTrue(poly.all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun strokeRadius_respectsNeutralPressureVariationClampsAndZeroSensitivity() {
        val base = 4f
        // Neutral pressure (0.29) => exact base / 2
        assertEquals(base / 2f, OutlineInk.strokeRadius(base, force = 0.29f, sensitivity = 0.5f), 0.001f)
        // Higher pressure => wider radius
        val rMid = OutlineInk.strokeRadius(base, force = 0.5f, sensitivity = 0.5f)
        assertTrue(rMid > base / 2f)
        // Minimum force stays within clamp floor [base * 0.09, base / 2)
        val rMin = OutlineInk.strokeRadius(base, force = 0.05f, sensitivity = 1.0f)
        assertTrue(rMin >= base * 0.09f)
        assertTrue(rMin < base / 2f)
        // Max force with full sensitivity clamps to base * 1.3
        val rMax = OutlineInk.strokeRadius(base, force = 1.0f, sensitivity = 1.0f)
        assertEquals(base * 1.3f, rMax, 0.001f)
        // Zero sensitivity (highlighter): always base / 2
        assertEquals(base / 2f, OutlineInk.strokeRadius(base, force = 0.05f, sensitivity = 0f), 0.001f)
        assertEquals(base / 2f, OutlineInk.strokeRadius(base, force = 1.0f, sensitivity = 0f), 0.001f)
    }

    @Test
    fun collinearThreePoints_matchesTwoPointBoundingBox() {
        val r = 3f
        val p2 = OutlineInk.buildOutlinePolygon(
            points = listOf(OutlineInk.Sample(0f, 0f), OutlineInk.Sample(100f, 0f)),
            radii = listOf(r, r)
        )
        val p3 = OutlineInk.buildOutlinePolygon(
            points = listOf(
                OutlineInk.Sample(0f, 0f),
                OutlineInk.Sample(50f, 0.01f),
                OutlineInk.Sample(100f, 0f)
            ),
            radii = listOf(r, r, r)
        )
        assertEquals(p2.minOf { it.x }, p3.minOf { it.x }, 0.1f)
        assertEquals(p2.maxOf { it.x }, p3.maxOf { it.x }, 0.1f)
        assertEquals(p2.minOf { it.y }, p3.minOf { it.y }, 0.1f)
        assertEquals(p2.maxOf { it.y }, p3.maxOf { it.y }, 0.1f)
    }

    @Test
    fun zeroLengthSegments_produceNoNaNsAndFallbackToPreviousTangent() {
        val poly = OutlineInk.buildOutlinePolygon(
            points = listOf(
                OutlineInk.Sample(0f, 0f),
                OutlineInk.Sample(40f, 0f),
                OutlineInk.Sample(40f, 0f),
                OutlineInk.Sample(80f, 0f)
            ),
            radii = listOf(2f, 2f, 2f, 2f)
        )
        assertTrue(poly.isNotEmpty())
        assertTrue(poly.all { it.x.isFinite() && it.y.isFinite() })

        // All coincident points degrade to a 12-segment circle.
        val allSame = OutlineInk.buildOutlinePolygon(
            points = listOf(OutlineInk.Sample(10f, 10f), OutlineInk.Sample(10f, 10f)),
            radii = listOf(4f, 4f)
        )
        assertEquals(12, allSame.size)
        assertTrue(allSame.all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun isOutlineApplicable_filtersPenAndHighlighterOnly() {
        val pts = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.5f, 0.5f))
        val pen = SharedStroke(id = "s1", colorArgb = 0xFFFFFFFFL, thickness = 3f, points = pts, shape = "freehand")
        val hi = pen.copy(id = "s2", alpha = 0.35f)
        val rect = pen.copy(id = "s3", shape = "rectangle")
        val eraser = pen.copy(id = "s4", isEraser = true)
        val tape = pen.copy(id = "s5", shape = "tape", isTape = true)

        assertTrue(OutlineInk.isOutlineApplicable(pen))
        assertTrue(OutlineInk.isOutlineApplicable(hi))
        assertFalse(OutlineInk.isOutlineApplicable(rect))
        assertFalse(OutlineInk.isOutlineApplicable(eraser))
        assertFalse(OutlineInk.isOutlineApplicable(tape))

        val inkPen = InkStrokeData(points = listOf(InkPointSample(0f, 0f), InkPointSample(10f, 0f)), color = Color.White, baseWidthDp = 3f)
        val inkSnapped = inkPen.copy(isSnappedShape = true)
        assertTrue(OutlineInk.isOutlineApplicable(inkPen))
        assertFalse(OutlineInk.isOutlineApplicable(inkSnapped))
    }

    @Test
    fun dedupeAndSmooth_orderMatchesInkflowLaw() {
        val raw = listOf(
            OutlineInk.Sample(0f, 0f, 0.5f),
            OutlineInk.Sample(0.2f, 0f, 0.5f), // below 1.0px threshold
            OutlineInk.Sample(10f, 0f, 0.5f),
            OutlineInk.Sample(20f, 10f, 1.0f)
        )
        val deduped = OutlineInk.dedupeSamples(raw, minDistPx = 1.0f)
        assertEquals(3, deduped.size)
        val smoothed = OutlineInk.smoothSamples(deduped, smoothing = 0.5f)
        // p1 = lerp(0, 10, 0.7) = 7.0
        assertEquals(7f, smoothed[1].x, 0.01f)
        assertEquals(0f, smoothed[1].y, 0.01f)
    }
}
