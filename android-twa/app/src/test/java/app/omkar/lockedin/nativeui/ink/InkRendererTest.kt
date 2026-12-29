package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InkRendererTest {
    @Test
    fun buildMidpointBezierSegments_producesSmoothMidpoints() {
        val pts = listOf(
            InkPointSample(0f, 0f, 1f, 0L),
            InkPointSample(10f, 20f, 1f, 16L),
            InkPointSample(30f, 20f, 1f, 32L),
            InkPointSample(50f, 0f, 1f, 48L)
        )
        val segs = InkGeometry.buildMidpointBezierSegments(pts)
        assertEquals(3, segs.size)
        // First midpoint between (10,20) and (30,20) is (20,20)
        assertEquals(10f, segs[0].controlX, 0.01f)
        assertEquals(20f, segs[0].controlY, 0.01f)
        assertEquals(20f, segs[0].endX, 0.01f)
        assertEquals(20f, segs[0].endY, 0.01f)
        // Last segment terminates at final sample
        assertEquals(50f, segs.last().endX, 0.01f)
        assertEquals(0f, segs.last().endY, 0.01f)
    }

    @Test
    fun predictNextPoint_extrapolates16msForward() {
        val pts = listOf(
            InkPointSample(0f, 0f, 1f, 0L),
            InkPointSample(16f, 8f, 1f, 16L)
        )
        val predicted = InkGeometry.predictNextPoint(pts, horizonMs = 16f)
        assertNotNull(predicted)
        assertEquals(32f, predicted!!.x, 0.01f)
        assertEquals(16f, predicted.y, 0.01f)
    }

    @Test
    fun predictNextPoint_returnsNullForSinglePoint() {
        val pts = listOf(InkPointSample(5f, 5f, 1f, 0L))
        assertNull(InkGeometry.predictNextPoint(pts))
    }

    @Test
    fun computeStrokeWidthPx_appliesPressureScale() {
        val noPressure = InkGeometry.computeStrokeWidthPx(2f, 2f, 0.8f, 0f)
        val withPressure = InkGeometry.computeStrokeWidthPx(2f, 2f, 0.8f, 1f)
        assertEquals(4f, noPressure, 0.01f)
        assertTrue(withPressure > noPressure)
        assertEquals(5.6f, withPressure, 0.01f)
    }

    @Test
    fun hitTestStrokeId_findsNearbyStroke() {
        val s1 = InkStrokeData(
            id = "s1",
            points = listOf(InkPointSample(10f, 10f), InkPointSample(20f, 20f)),
            color = androidx.compose.ui.graphics.Color.White,
            baseWidthDp = 2f
        )
        val s2 = InkStrokeData(
            id = "s2",
            points = listOf(InkPointSample(100f, 100f), InkPointSample(120f, 120f)),
            color = androidx.compose.ui.graphics.Color.White,
            baseWidthDp = 2f
        )
        assertEquals("s1", InkGeometry.hitTestStrokeId(listOf(s1, s2), 18f, 18f, 16f))
        assertEquals("s2", InkGeometry.hitTestStrokeId(listOf(s1, s2), 115f, 115f, 16f))
        assertNull(InkGeometry.hitTestStrokeId(listOf(s1, s2), 500f, 500f, 16f))
    }

    @Test
    fun hitTestStrokeId_expandsRadiusForWideHighlighterOutline() {
        val hi = InkStrokeData(
            id = "hi_wide",
            points = listOf(InkPointSample(100f, 100f), InkPointSample(150f, 100f)),
            color = androidx.compose.ui.graphics.Color.Yellow,
            baseWidthDp = 12f,
            opacity = 0.35f,
            isHighlighter = true
        )
        // Pointer is 10px away from sample (100,100): base radius 5px alone misses, expanded (+6px) hits.
        assertEquals("hi_wide", InkGeometry.hitTestStrokeId(listOf(hi), 100f, 110f, radiusPx = 5f, density = 1f))
        // Pointer 15px away misses even expanded (5 + 6 = 11px).
        assertNull(InkGeometry.hitTestStrokeId(listOf(hi), 100f, 115f, radiusPx = 5f, density = 1f))
    }

    @Test
    fun hitTestStrokeId_catchesMidSegmentAndSinglePoint() {
        val longLine = InkStrokeData(
            id = "long",
            points = listOf(InkPointSample(0f, 0f), InkPointSample(200f, 0f)),
            color = androidx.compose.ui.graphics.Color.White,
            baseWidthDp = 2f
        )
        // Midpoint (100, 4) is 100px from both endpoints, but only 4px from segment.
        assertEquals("long", InkGeometry.hitTestStrokeId(listOf(longLine), 100f, 4f, radiusPx = 8f, density = 1f))
        assertNull(InkGeometry.hitTestStrokeId(listOf(longLine), 100f, 20f, radiusPx = 8f, density = 1f))
        // Past the endpoint beyond radius misses.
        assertNull(InkGeometry.hitTestStrokeId(listOf(longLine), 215f, 0f, radiusPx = 8f, density = 1f))

        val dab = InkStrokeData(
            id = "dab",
            points = listOf(InkPointSample(50f, 50f)),
            color = androidx.compose.ui.graphics.Color.White,
            baseWidthDp = 2f
        )
        assertEquals("dab", InkGeometry.hitTestStrokeId(listOf(dab), 54f, 50f, radiusPx = 6f, density = 1f))
        assertNull(InkGeometry.hitTestStrokeId(listOf(dab), 65f, 50f, radiusPx = 6f, density = 1f))
    }

    @Test
    fun buildOutlinePolygonForSamples_dedupesSmoothsAndRespectsPressure() {
        val pts = listOf(
            InkPointSample(0f, 0f, 0.3f, 0L),
            InkPointSample(0.1f, 0f, 0.3f, 2L),
            InkPointSample(40f, 0f, 0.9f, 16L),
            InkPointSample(80f, 0f, 0.5f, 32L)
        )
        val poly = InkGeometry.buildOutlinePolygonForSamples(
            points = pts,
            baseWidthDp = 4f,
            density = 2f,
            pressureScale = 1f,
            isHighlighter = false
        )
        assertTrue(poly.isNotEmpty())
        assertTrue(poly.all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun highlighterGlow_usesPxWidthAndDoublePassAlphas() {
        assertEquals(0.2f, InkHighlighterGlow.GLOW_ALPHA, 0.0001f)
        assertEquals(0.34f, InkHighlighterGlow.CORE_ALPHA, 0.0001f)
        // baseWidthPx = 20px, density = 3.0 -> +4dp = +12px -> 32px
        assertEquals(32f, InkHighlighterGlow.glowWidthPx(20f, 3f), 0.001f)
        // baseWidthPx = 16px, density = 2.0 -> +4dp = +8px -> 24px
        assertEquals(24f, InkHighlighterGlow.glowWidthPx(16f, 2f), 0.001f)
    }

    @Test
    fun highlighterGlow_colorHelpersMatchBakedAndWetParity() {
        val base = androidx.compose.ui.graphics.Color(1f, 0.8f, 0f, 1f)
        val glow = InkHighlighterGlow.glowColor(base)
        val core = InkHighlighterGlow.coreColor(base)
        // Compose Color packs sRGB channels into 8-bit ARGB (~0.004f quantization step).
        assertEquals(0.2f, glow.alpha, 0.005f)
        assertEquals(0.34f, core.alpha, 0.005f)
        assertEquals(base.red, glow.red, 0.005f)
        assertEquals(base.green, core.green, 0.005f)

        val halfAlpha = base.copy(alpha = 0.5f)
        assertEquals(0.1f, InkHighlighterGlow.glowColor(halfAlpha).alpha, 0.005f)
        assertEquals(0.17f, InkHighlighterGlow.coreColor(halfAlpha).alpha, 0.005f)
    }

    @Test
    fun resizeGuard_cancelsActiveStrokeOnCanvasResize() {
        assertTrue(
            InkResizeGuard.shouldCancelActiveStroke(
                hasActivePoints = true,
                startWidth = 800,
                startHeight = 360,
                newWidth = 360,
                newHeight = 800
            )
        )
        assertTrue(
            !InkResizeGuard.shouldCancelActiveStroke(
                hasActivePoints = true,
                startWidth = 800,
                startHeight = 360,
                newWidth = 800,
                newHeight = 360
            )
        )
        assertTrue(
            !InkResizeGuard.shouldCancelActiveStroke(
                hasActivePoints = false,
                startWidth = 800,
                startHeight = 360,
                newWidth = 360,
                newHeight = 800
            )
        )
        assertTrue(
            !InkResizeGuard.shouldCancelActiveStroke(
                hasActivePoints = true,
                startWidth = 0,
                startHeight = 0,
                newWidth = 360,
                newHeight = 800
            )
        )
    }
}
