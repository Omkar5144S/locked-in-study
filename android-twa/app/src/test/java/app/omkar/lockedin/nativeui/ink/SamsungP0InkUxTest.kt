package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.InkPoint
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class SamsungP0InkUxTest {

    private fun penStroke(id: String, y: Float, x0: Float = 0.1f, x1: Float = 0.9f, steps: Int = 9): SharedStroke {
        val pts = (0 until steps).map { i ->
            val t = i.toFloat() / (steps - 1).toFloat()
            NormalizedPoint(x0 + (x1 - x0) * t, y)
        }
        val raw = pts.mapIndexed { i, p -> InkPoint(p.x, p.y, pressure = 0.4f + i * 0.05f, timeMs = i * 8L) }
        return SharedStroke(id = id, colorArgb = 0xFFFFFFFFL, thickness = 3f, points = pts, penStyle = "fountain", rawPoints = raw)
    }

    private fun highlighterStroke(id: String, y: Float): SharedStroke =
        penStroke(id, y).copy(penStyle = "highlighter", alpha = 0.35f, thickness = 10f)

    private fun tapeStroke(id: String, y: Float): SharedStroke =
        penStroke(id, y).copy(shape = "tape", isTape = true)

    private fun shapeRectStroke(id: String): SharedStroke = SharedStroke(
        id = id,
        colorArgb = 0xFF6366F1L,
        thickness = 3f,
        points = listOf(NormalizedPoint(0.4f, 0.4f), NormalizedPoint(0.6f, 0.6f)),
        shape = "rectangle"
    )

    // ── G1: Eraser Semantics ──────────────────────────────────────────────────

    @Test
    fun eraserObjectFilterLeavesNonTargetedInkUntouched() {
        val pen = penStroke("p1", 0.3f)
        val hi = highlighterStroke("h1", 0.3f)
        val tape = tapeStroke("t1", 0.3f)
        val shape = shapeRectStroke("s1")
        val all = listOf(pen, hi, tape, shape)

        val result = StrokeEraserEngine.eraseWholeStrokesFiltered(
            strokes = all,
            point = NormalizedPoint(0.5f, 0.3f),
            hitRadius = 0.06f,
            filter = setOf(EraseObjectFilter.HIGHLIGHT)
        )
        assertEquals(3, result.size)
        assertTrue(result.any { it.id == "p1" })
        assertTrue(result.any { it.id == "t1" })
        assertTrue(result.any { it.id == "s1" })
        assertFalse(result.any { it.id == "h1" })
    }

    @Test
    fun areaEraseCircleSplitsFreehandPreservingRawForceAndSingleUndo() {
        val pen = penStroke("p1", 0.5f, x0 = 0.1f, x1 = 0.9f, steps = 9)
        val hi = highlighterStroke("h1", 0.5f)
        val initial = listOf(pen, hi)

        val after = StrokeEraserEngine.eraseAreaCircle(
            strokes = initial,
            center = NormalizedPoint(0.5f, 0.5f),
            radius = 0.08f,
            zoomScale = 1f,
            filter = setOf(EraseObjectFilter.PEN)
        )
        // Pen split into left & right segments; highlighter completely untouched.
        assertEquals(3, after.size)
        assertTrue(after.any { it.id == "h1" })
        val segments = after.filter { it.id.startsWith("p1") }
        assertEquals(2, segments.size)
        assertTrue(segments.all { it.points.size == it.rawPoints.size && it.points.size >= 2 })

        // Single BulkStrokeCommand restores exact original state in one undo.
        val stack = NoteCommandStack()
        val cmd = NoteCommand.BulkStrokeCommand(initial, after)
        stack.push(cmd)
        val undone = stack.undo()!!.reverse(NoteCommandState(after, emptyList()))
        assertEquals(initial, undone.strokes)
    }

    @Test
    fun areaEraseLassoRemovesOnlyTargetedInsidePolygonAndNoOpsOutside() {
        val pen = penStroke("p1", 0.5f, x0 = 0.2f, x1 = 0.8f, steps = 7)
        val outsideLasso = listOf(
            NormalizedPoint(0.01f, 0.01f),
            NormalizedPoint(0.08f, 0.01f),
            NormalizedPoint(0.08f, 0.08f),
            NormalizedPoint(0.01f, 0.08f)
        )
        val unchanged = StrokeEraserEngine.eraseAreaLasso(listOf(pen), outsideLasso)
        assertSame(unchanged.first(), pen)

        val centerLasso = listOf(
            NormalizedPoint(0.42f, 0.4f),
            NormalizedPoint(0.58f, 0.4f),
            NormalizedPoint(0.58f, 0.6f),
            NormalizedPoint(0.42f, 0.6f)
        )
        val after = StrokeEraserEngine.eraseAreaLasso(listOf(pen), centerLasso)
        assertEquals(2, after.size)
    }

    // ── G2: Writing Assist ────────────────────────────────────────────────────

    @Test
    fun dwellToStraightenWindowAndAngleSnapThresholds() {
        assertFalse(DwellShapeConverter.isDwellStraightenWindow(300L))
        assertTrue(DwellShapeConverter.isDwellStraightenWindow(350L))
        assertTrue(DwellShapeConverter.isDwellStraightenWindow(385L))
        assertTrue(DwellShapeConverter.isDwellStraightenWindow(420L))
        assertFalse(DwellShapeConverter.isDwellStraightenWindow(460L))

        // Within 0.13 rad of pi/4 snaps to exact pi/4.
        val nearDiag = (PI / 4.0) + 0.10
        assertEquals(PI / 4.0, DwellShapeConverter.snapLineAngleRad(nearDiag), 1e-6)

        // Outside 0.13 rad remains untouched.
        val farDiag = (PI / 4.0) + 0.20
        assertEquals(farDiag, DwellShapeConverter.snapLineAngleRad(farDiag), 1e-6)

        // Almost-horizontal line straightens & snaps to 0 rad.
        val linePts = (0..10).map { i -> InkPointSample(i * 15f, i * 1.2f) }
        val straightened = DwellShapeConverter.straightenLineIfEligible(linePts, density = 1f)
        assertNotNull(straightened)
        assertEquals(straightened!!.start.y, straightened.end.y, 0.01f)

        // Deliberate curve MUST NOT straighten.
        val curvePts = (0..20).map { i ->
            val t = i / 20f
            InkPointSample(t * 160f, sin(t * PI).toFloat() * 65f)
        }
        assertNull(DwellShapeConverter.straightenLineIfEligible(curvePts, density = 1f))
    }

    @Test
    fun smartShapeSnappingAndRawPointUndoPreservation() {
        val circlePts = (0..32).map { i ->
            val a = 2.0 * PI * i / 32.0
            InkPointSample(120f + (60f * cos(a)).toFloat(), 120f + (60f * sin(a)).toFloat())
        }
        val snapped = DwellShapeConverter.snapClosedLoopToShape(circlePts, density = 1f)
        assertTrue(snapped is DwellShape.Ellipse && snapped.isCircle)

        val rawStroke = penStroke("raw1", 0.5f)
        val convertedStroke = rawStroke.copy(
            shape = "line",
            points = listOf(NormalizedPoint(0.1f, 0.5f), NormalizedPoint(0.9f, 0.5f)),
            rawPoints = emptyList()
        )
        val cmd = NoteCommand.SnapShapeCommand(rawStroke, convertedStroke)
        val applied = cmd.apply(NoteCommandState(listOf(rawStroke), emptyList()))
        assertEquals("line", applied.strokes.single().shape)

        val reversed = cmd.reverse(applied)
        assertEquals(rawStroke.points, reversed.strokes.single().points)
        assertEquals(rawStroke.rawPoints, reversed.strokes.single().rawPoints)
    }

    // ── G3: Drag-to-Insert-Room & Zoom Writing Pad ────────────────────────────

    @Test
    fun insertRoomShiftsStrokesAndBlocksBelowAnchorAndPreservesOrder() {
        val sAbove = penStroke("above", 0.20f)
        val sBelow1 = penStroke("below1", 0.50f)
        val sBelow2 = penStroke("below2", 0.70f)
        val bAbove = ExtraBlock.TextBlock(id = "b_above", x = 0.2f, y = 0.25f, content = "Top")
        val bBelow1 = ExtraBlock.TextBlock(id = "b_below1", x = 0.2f, y = 0.55f, content = "Mid")
        val bBelow2 = ExtraBlock.TextBlock(id = "b_below2", x = 0.2f, y = 0.75f, content = "Bot")

        // Below threshold -> no-op.
        val noOp = InsertRoomEngine.shiftContentBelow(
            strokes = listOf(sAbove, sBelow1),
            blocks = listOf(bAbove, bBelow1),
            anchorYNorm = 0.40f,
            deltaYNorm = 0.01f
        )
        assertFalse(noOp.changed)

        // Above threshold -> shifts below only, preserves order.
        val res = InsertRoomEngine.shiftContentBelow(
            strokes = listOf(sAbove, sBelow1, sBelow2),
            blocks = listOf(bAbove, bBelow1, bBelow2),
            anchorYNorm = 0.40f,
            deltaYNorm = 0.12f
        )
        assertTrue(res.changed)
        assertEquals(2, res.shiftedStrokeCount)
        assertEquals(2, res.shiftedBlockCount)
        assertEquals(0.20f, res.strokes[0].points.first().y, 1e-4f)
        assertEquals(0.62f, res.strokes[1].points.first().y, 1e-4f)
        assertEquals(0.82f, res.strokes[2].points.first().y, 1e-4f)
        assertEquals(listOf("b_above", "b_below1", "b_below2"), res.blocks.map { it.id })
        assertEquals(0.25f, res.blocks[0].y, 1e-4f)
        assertEquals(0.67f, res.blocks[1].y, 1e-4f)
        assertEquals(0.87f, res.blocks[2].y, 1e-4f)
    }

    @Test
    fun zoomWritingPadMapsScaledCoordsAndAdvancesWindow() {
        val mid = ZoomWritingPadMath.padToPage(
            padX = 100f,
            padY = 50f,
            padWidth = 200f,
            padHeight = 100f,
            windowLeftNorm = 0.2f,
            windowTopNorm = 0.3f,
            scale = 2.5f
        )
        // Window width at 2.5x is 0.4, so u=0.5 maps to 0.2 + 0.2 = 0.4.
        assertEquals(0.4f, mid.x, 0.001f)
        assertEquals(0.37f, mid.y, 0.001f)

        val advanced = ZoomWritingPadMath.advanceWindowLeft(0f, scale = 2.5f)
        assertTrue(advanced > 0.25f && advanced <= 0.6f)
        val retreated = ZoomWritingPadMath.retreatWindowLeft(advanced, scale = 2.5f)
        assertEquals(0f, retreated, 0.001f)
    }

    // ── G4: InkFlow Pressure Law, Force Resampling & Palm Rejection ───────────

    @Test
    fun inkFlowPressureLawMatchesFormulaAndClamps() {
        val base = 10f
        // At neutral force 0.29 -> width == base.
        assertEquals(base, OutlineInk.inkFlowWidth(base, force = 0.29f, sensitivity = 1f), 0.01f)
        // At low force 0.05 -> 10 * (1 + 2.43 * (0.05 - 0.29)) = 4.168f (above floor 1.8f).
        val lowWidth = OutlineInk.inkFlowWidth(base, force = 0.05f, sensitivity = 1f)
        assertEquals(base * (1f + 2.43f * (0.05f - 0.29f)), lowWidth, 0.01f)
        assertTrue(lowWidth >= base * 0.18f)
        // At max force -> raw = base * (1 + 2.43 * 0.71) = 27.25 -> clamped to base * 2.6.
        assertEquals(base * 2.6f, OutlineInk.inkFlowWidth(base, force = 1f, sensitivity = 1f), 0.01f)
        // Half-width == radius.
        assertEquals(
            OutlineInk.strokeRadius(base, 0.75f, 1f) * 2f,
            OutlineInk.inkFlowWidth(base, 0.75f, 1f),
            1e-5f
        )
        // Zero NaN check on InkGeometry wrapper.
        assertTrue(InkGeometry.computeInkFlowWidthPx(3f, 2f, Float.NaN, 1f).isFinite())
    }

    @Test
    fun resampleWithForcePreservesTriplesAndEliminatesNaNs() {
        val raw = listOf(
            OutlineInk.Sample(0f, 0f, 0.2f),
            OutlineInk.Sample(50f, 0f, Float.NaN),
            OutlineInk.Sample(100f, 0f, 0.9f)
        )
        val resampled = OutlineInk.resampleWithForce(raw, targetStepPx = 10f)
        assertTrue(resampled.size >= 9)
        assertTrue(resampled.all { it.x.isFinite() && it.y.isFinite() && it.force.isFinite() })
        assertTrue(abs(resampled.first().force - 0.2f) < 0.01f)
        assertTrue(abs(resampled.last().force - 0.9f) < 0.01f)
    }

    @Test
    fun palmRejectionEnforces2500msWindowAndPanBypass() {
        val penMs = 10_000L
        assertTrue(
            PalmRejectionPolicy.shouldRejectFingerTouchMs(
                isStylus = false,
                isMouse = false,
                isPanToolActive = false,
                nowMs = penMs + 2_499L,
                lastPenEventMs = penMs
            )
        )
        assertFalse(
            PalmRejectionPolicy.shouldRejectFingerTouchMs(
                isStylus = false,
                isMouse = false,
                isPanToolActive = false,
                nowMs = penMs + 2_500L,
                lastPenEventMs = penMs
            )
        )
        assertFalse(
            PalmRejectionPolicy.shouldRejectFingerTouchMs(
                isStylus = false,
                isMouse = false,
                isPanToolActive = true,
                nowMs = penMs + 100L,
                lastPenEventMs = penMs
            )
        )
    }

    @Test
    fun zoomWritingPadOverlayEnforcesPhaseIsolationAndNoBlur() {
        val file = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/ZoomWritingPadOverlay.kt"),
            File("app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/ZoomWritingPadOverlay.kt")
        ).firstOrNull { it.exists() }
        assertNotNull("ZoomWritingPadOverlay.kt missing", file)
        val codeOnly = file!!.readText()
            .replace(Regex("/\\*[\\s\\S]*?\\*/"), "")
            .replace(Regex("//.*"), "")
        assertFalse(codeOnly.contains("createBlurEffect"))
        assertTrue(codeOnly.contains("drawWithCache"))
        assertTrue(codeOnly.contains("graphicsLayer"))
        assertTrue(codeOnly.contains("offset {"))
    }
}
