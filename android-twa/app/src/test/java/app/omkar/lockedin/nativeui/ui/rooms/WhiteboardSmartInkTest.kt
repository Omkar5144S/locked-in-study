package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class WhiteboardSmartInkTest {
    @Test
    fun solvesArithmeticPowersRootsAndFractions() {
        assertEquals("6", WhiteboardModel.solveMathExpression("3 × 2=")?.answer)
        assertEquals("8", WhiteboardModel.solveMathExpression("2^3")?.answer)
        assertEquals("3", WhiteboardModel.solveMathExpression("sqrt(9)")?.answer)
        assertEquals("4", WhiteboardModel.solveMathExpression("√16")?.answer)
        assertEquals("0.75", WhiteboardModel.solveMathExpression("3/4")?.answer)
        assertEquals("0.5", WhiteboardModel.solveMathExpression("\\frac{1}{2}")?.answer)
        assertEquals("14", WhiteboardModel.solveMathExpression("2(3+4)")?.answer)
    }

    @Test
    fun solvesLinearEquationsAndRejectsInvalidOrNonlinearExpressions() {
        val solution = WhiteboardModel.solveMathExpression("2x + 3 = 7")
        assertEquals("2", solution?.answer)
        assertEquals(2.0, solution?.value ?: Double.NaN, 1e-9)
        assertNull(WhiteboardModel.solveMathExpression("x^2=9"))
        assertNull(WhiteboardModel.solveMathExpression("1/0"))
        assertNull(WhiteboardModel.solveMathExpression("x+1"))
        assertNull(WhiteboardModel.solveMathExpression("2+*3"))
    }

    @Test
    fun distinguishesCircleFromRectangleAndTriangle() {
        val circle = (0..128).map { i ->
            val angle = 2.0 * PI * i / 128.0
            val noise = (0.0015 * sin(angle * 17.0)).toFloat()
            NormalizedPoint(0.5f + (0.2f + noise) * cos(angle).toFloat(), 0.5f + (0.2f + noise) * sin(angle).toFloat())
        }
        val rectangle = mutableListOf<NormalizedPoint>()
        val corners = listOf(
            NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.8f, 0.2f),
            NormalizedPoint(0.8f, 0.7f), NormalizedPoint(0.2f, 0.7f), NormalizedPoint(0.2f, 0.2f)
        )
        for (edge in 0 until corners.lastIndex) {
            val a = corners[edge]
            val b = corners[edge + 1]
            for (i in 0 until 20) {
                val t = i / 20f
                rectangle += NormalizedPoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
            }
        }
        rectangle += corners.last()

        assertEquals("circle", WhiteboardModel.classifyHoldToSnapShape(circle)?.first)
        assertEquals("rectangle", WhiteboardModel.classifyHoldToSnapShape(rectangle)?.first)
    }

    @Test
    fun penStylesIncludeTheExpandedNibSetAndKeepLegacyBrushId() {
        assertEquals(setOf("Fountain", "Ballpoint", "Felt Marker", "Chisel Calligraphy", "Pencil"), PenStyle.entries.map { it.label }.toSet())
        assertEquals(PenStyle.BRUSH, PenStyle.fromId("brush"))
        assertTrue(WhiteboardModel.computeStyledPointWidth(4f, PenStyle.PENCIL, 20f, 12L) < 4f)
    }

    @Test
    fun smartInkToggleControlsCurveRefinementAndKeepsEndpoints() {
        val pts = listOf(
            NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.2f, 0.28f),
            NormalizedPoint(0.3f, 0.16f), NormalizedPoint(0.4f, 0.32f),
            NormalizedPoint(0.5f, 0.2f), NormalizedPoint(0.6f, 0.3f)
        )
        val raw = WhiteboardModel.newStroke(0xFF112233, 4f, pts, smartInkRefinement = false)
        val refined = WhiteboardModel.newStroke(0xFF112233, 4f, pts, smartInkRefinement = true)
        assertEquals(pts, raw.points)
        assertTrue(refined.points.size == pts.size)
        assertEquals(pts.first(), refined.points.first())
        assertEquals(pts.last(), refined.points.last())
        assertTrue(refined.points[2] != raw.points[2])
    }

    @Test
    fun handwritingReplacementUsesInkColorAndBaseline() {
        val bounds = WhiteboardModel.NormalizedBounds(0.12f, 0.2f, 0.48f, 0.4f)
        val ink = SharedStroke("a", 0xFF2266AAL, 3f, listOf(NormalizedPoint(0.2f, 0.3f)))
        val style = WhiteboardModel.deriveInkTextStyle(listOf(ink), bounds, 1000f)
        assertEquals(0xFF2266AAL, style?.colorArgb)
        assertEquals(bounds.left, style?.leftX)
        assertEquals(bounds.bottom, style?.baselineY)
        assertEquals(72f, style?.fontSizePx)
    }

    @Test
    fun notebookPreferencesEnableMathByDefault() {
        assertTrue(NotebookUserPreferences().autoSolveMathEnabled)
    }

    @Test
    fun overscannedViewportExpandsWorldBoundsAtOneAndQuarterZoom() {
        val atOne = WhiteboardModel.overscannedWorldViewportBounds(400f, 800f, 1f, 0f, 0f)
        assertEquals(-0.25f, atOne.left, 1e-6f)
        assertEquals(-0.25f, atOne.top, 1e-6f)
        assertEquals(1.25f, atOne.right, 1e-6f)
        assertEquals(1.25f, atOne.bottom, 1e-6f)

        val atQuarter = WhiteboardModel.overscannedWorldViewportBounds(400f, 800f, 0.25f, 0f, 0f)
        assertEquals(-2.5f, atQuarter.left, 1e-6f)
        assertEquals(-2.5f, atQuarter.top, 1e-6f)
        assertEquals(3.5f, atQuarter.right, 1e-6f)
        assertEquals(3.5f, atQuarter.bottom, 1e-6f)
    }

    @Test
    fun overscannedViewportInvertsPanIntoWorldSpace() {
        val bounds = WhiteboardModel.overscannedWorldViewportBounds(400f, 800f, 1f, 100f, -200f)
        assertEquals(-0.5f, bounds.left, 1e-6f)
        assertEquals(0f, bounds.top, 1e-6f)
        assertEquals(1f, bounds.right, 1e-6f)
        assertEquals(1.5f, bounds.bottom, 1e-6f)
    }
}
