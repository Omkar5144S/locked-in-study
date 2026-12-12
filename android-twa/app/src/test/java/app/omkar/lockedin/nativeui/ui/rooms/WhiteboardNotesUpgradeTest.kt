package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhiteboardNotesUpgradeTest {

    @Test
    fun spatialGridQueriesViewportAndPointWithoutDuplicatesInZOrder() {
        val s1 = WhiteboardModel.newStroke(
            colorArgb = 0xFFFFFFFF,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.10f, 0.10f), NormalizedPoint(0.60f, 0.60f)),
            shape = "line"
        )
        val s2 = WhiteboardModel.newStroke(
            colorArgb = 0xFF00F5D4,
            thickness = 4f,
            points = listOf(NormalizedPoint(2.20f, 2.20f), NormalizedPoint(2.40f, 2.40f)),
            shape = "line",
            unrestricted = true
        )
        val s3 = WhiteboardModel.newStroke(
            colorArgb = 0xFFFACC15,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.20f, 0.20f), NormalizedPoint(0.35f, 0.35f)),
            shape = "line"
        )

        val grid = WhiteboardModel.StrokeSpatialGrid(listOf(s1, s2, s3), cellSize = 0.25f)

        val mainHits = grid.queryBounds(0f, 0f, 1f, 1f)
        assertEquals(listOf(s1.id, s3.id), mainHits.map { it.id })

        val infiniteHits = grid.queryPoint(NormalizedPoint(2.30f, 2.30f), radius = 0.20f)
        assertEquals(listOf(s2.id), infiniteHits.map { it.id })
    }

    @Test
    fun partialEraserDetectsSegmentsCrossingBetweenSparsePoints() {
        val sparseLine = SharedStroke(
            id = "sparse-1",
            colorArgb = 0xFFFFFFFF,
            thickness = 4f,
            points = listOf(
                NormalizedPoint(0.10f, 0.50f),
                NormalizedPoint(0.90f, 0.50f)
            ),
            shape = "freehand"
        )
        // Eraser at (0.50, 0.50) is far from both endpoints (0.10 and 0.90)
        // but intersects the segment between them; both endpoints remain outside,
        // so the stroke must split or not remain intact across the erased gap.
        val fourPointLine = SharedStroke(
            id = "sparse-4",
            colorArgb = 0xFFFFFFFF,
            thickness = 4f,
            points = listOf(
                NormalizedPoint(0.10f, 0.50f),
                NormalizedPoint(0.20f, 0.50f),
                NormalizedPoint(0.80f, 0.50f),
                NormalizedPoint(0.90f, 0.50f)
            ),
            shape = "freehand"
        )
        val result = WhiteboardModel.erasePartialStrokes(
            strokes = listOf(sparseLine, fourPointLine),
            eraserPt = NormalizedPoint(0.50f, 0.50f),
            hitRadius = 0.03f,
            zoomScale = 1f
        )
        // sparseLine has only 2 points across the gap so each side has <2 points and is removed;
        // fourPointLine splits cleanly into left [0.10, 0.20] and right [0.80, 0.90].
        assertEquals(2, result.size)
        assertEquals(listOf(NormalizedPoint(0.10f, 0.50f), NormalizedPoint(0.20f, 0.50f)), result[0].points)
        assertEquals(listOf(NormalizedPoint(0.80f, 0.50f), NormalizedPoint(0.90f, 0.50f)), result[1].points)
    }

    @Test
    fun lassoGroupResizeSupportsInfiniteCanvasAndZoomInvariantHandles() {
        val stroke = SharedStroke(
            id = "inf-1",
            colorArgb = 0xFFFFFFFF,
            thickness = 4f,
            points = listOf(NormalizedPoint(1.20f, -0.40f), NormalizedPoint(1.60f, -0.10f)),
            shape = "freehand"
        )
        val bounds = WhiteboardModel.unionBounds(listOf(stroke))!!
        // Handle hit at 4x zoom uses smaller normalized radius
        val hitAt4x = WhiteboardModel.hitTestSelectionHandle(
            pt = NormalizedPoint(1.608f, -0.095f),
            bounds = bounds,
            hitRadius = 0.045f,
            zoomScale = 4f
        )
        assertEquals(WhiteboardModel.SelectionHandle.BOTTOM_RIGHT, hitAt4x)

        val resized = WhiteboardModel.transformGroupStrokes(
            strokes = listOf(stroke),
            groupBounds = bounds,
            handle = WhiteboardModel.SelectionHandle.BOTTOM_RIGHT,
            deltaX = 0.40f,
            deltaY = 0.30f,
            unrestricted = true
        )
        assertEquals(2.00f, resized.first().points.last().x, 1e-4f)
        assertEquals(0.20f, resized.first().points.last().y, 1e-4f)
    }

    @Test
    fun gestureTransitionPolicyIsolatesStylusAndPreservesDeliberateFingerInk() {
        assertEquals(
            WhiteboardModel.GestureTransitionDecision.REJECT_PALM,
            WhiteboardModel.resolveSecondPointerTransition(
                activePointerIsStylus = true,
                incomingIsStylus = false,
                isDrawingInk = true,
                pointCount = 10,
                movedDistancePx = 80f
            )
        )
        assertEquals(
            WhiteboardModel.GestureTransitionDecision.ABORT_AND_START_STYLUS,
            WhiteboardModel.resolveSecondPointerTransition(
                activePointerIsStylus = false,
                incomingIsStylus = true,
                isDrawingInk = true,
                pointCount = 5,
                movedDistancePx = 25f
            )
        )
        assertEquals(
            WhiteboardModel.GestureTransitionDecision.COMMIT_AND_MULTI_TRANSFORM,
            WhiteboardModel.resolveSecondPointerTransition(
                activePointerIsStylus = false,
                incomingIsStylus = false,
                isDrawingInk = true,
                pointCount = 6,
                movedDistancePx = 40f
            )
        )
        assertEquals(
            WhiteboardModel.GestureTransitionDecision.ABORT_AND_MULTI_TRANSFORM,
            WhiteboardModel.resolveSecondPointerTransition(
                activePointerIsStylus = false,
                incomingIsStylus = false,
                isDrawingInk = true,
                pointCount = 1,
                movedDistancePx = 4f
            )
        )
    }

    @Test
    fun triangleAndEllipseToolsProduceValidSelectableShapes() {
        val tri = WhiteboardModel.newStroke(
            colorArgb = 0xFFFFFFFF,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.6f, 0.6f)),
            shape = "triangle"
        )
        assertEquals(3, tri.points.size)
        assertTrue(WhiteboardModel.isSelectableShapeOrItem(tri))

        val ellipse = WhiteboardModel.newStroke(
            colorArgb = 0xFFFFFFFF,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.7f, 0.5f)),
            shape = "ellipse"
        )
        assertEquals(2, ellipse.points.size)
        assertTrue(WhiteboardModel.isSelectableShapeOrItem(ellipse))
    }

    @Test
    fun equationSolverNormalizesOperatorsSuperscriptsRootsAndQuestionMarks() {
        assertEquals("6", WhiteboardModel.solveMathExpression("3x2=")?.answer)
        assertEquals("5", WhiteboardModel.solveMathExpression("12 − 7 = ?")?.answer)
        assertEquals("25", WhiteboardModel.solveMathExpression("5² =")?.answer)
        assertEquals("9", WhiteboardModel.solveMathExpression("27 ÷ 3 =")?.answer)
        assertEquals("12", WhiteboardModel.solveMathExpression("3 · 4 =")?.answer)
        assertEquals("5", WhiteboardModel.solveMathExpression("√(9+16)=")?.answer)
        assertNull(WhiteboardModel.solveMathExpression("x² = 9"))
    }

    @Test
    fun compactRawPointsRoundTripAndLazyPageHydrationPreserveNotebookData() {
        val raw = listOf(
            InkPoint(0.12345f, 0.67891f, pressure = 0.45f, tilt = 0.2f, timeMs = 0L),
            InkPoint(0.23456f, 0.78912f, pressure = 0.85f, tilt = 0.3f, timeMs = 16L)
        )
        val encoded = WhiteboardModel.encodeRawPointsCompact(raw)
        val decoded = WhiteboardModel.decodeRawPointsCompact(encoded)
        assertEquals(2, decoded.size)
        assertEquals(0.1235f, decoded[0].x, 1e-4f)
        assertEquals(0.6789f, decoded[0].y, 1e-4f)
        assertEquals(16L, decoded[1].timeMs)

        val sampleText = "{\"id\":\"p1\",\"raw\":\"$encoded\"}"
        val gz = NotesStorage.gzipCompress(sampleText)
        val decompressed = NotesStorage.gzipDecompress(gz)
        assertEquals(sampleText, decompressed)
    }

    @Test
    fun stylusDoubleTapPreferenceDefaultsIndependently() {
        val prefs = NotebookUserPreferences(
            barrelSecondaryAction = "Lasso",
            barrelDoubleTapAction = "Undo"
        )
        assertEquals("Lasso", prefs.barrelSecondaryAction)
        assertEquals("Undo", prefs.barrelDoubleTapAction)
    }

    @Test
    fun tapeStrokeRoundTripsAndHasTapTarget() {
        val tape = WhiteboardModel.newStroke(
            colorArgb = 0xFFFACC15,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.20f, 0.30f), NormalizedPoint(0.70f, 0.55f)),
            shape = "tape"
        )
        assertTrue(tape.isTape)
        val bounds = WhiteboardModel.tapeBounds(tape)
        assertNotNull(bounds)
        assertEquals(0.20f, bounds!!.left, 1e-5f)
        assertTrue(WhiteboardModel.isPointOnTape(NormalizedPoint(0.45f, 0.42f), tape))
        assertFalse(WhiteboardModel.isPointOnTape(NormalizedPoint(0.90f, 0.90f), tape))

        val decoded = WhiteboardModel.decodeNotebookStroke(WhiteboardModel.encodeNotebookStroke(tape))
        assertNotNull(decoded)
        assertTrue(decoded!!.isTape)
        assertEquals(tape.points, decoded.points)

        val eventDecoded = WhiteboardModel.decode(WhiteboardModel.encode(WhiteboardEvent.Stroke(tape)))
        assertTrue(eventDecoded is WhiteboardEvent.Stroke)
        assertTrue((eventDecoded as WhiteboardEvent.Stroke).value.isTape)

        val personal = WhiteboardModel.deserializePersonalStrokes(WhiteboardModel.serializePersonalStrokes(listOf(tape)))
        assertEquals(1, personal.size)
        assertTrue(personal.first().isTape)
    }

    @Test
    fun pixelEraserSplitsStrokeAndSlicesParallelStylusSamples() {
        val pts = listOf(
            NormalizedPoint(0.10f, 0.50f), NormalizedPoint(0.20f, 0.50f),
            NormalizedPoint(0.80f, 0.50f), NormalizedPoint(0.90f, 0.50f)
        )
        val raw = pts.mapIndexed { i, p -> InkPoint(p.x, p.y, pressure = 0.5f + i * 0.1f, timeMs = i * 16L) }
        val widths = listOf(2f, 3f, 4f, 5f)
        val stroke = SharedStroke(
            id = "split-me", colorArgb = 0xFFFFFFFF, thickness = 4f,
            points = pts, pointWidths = widths, rawPoints = raw, shape = "freehand"
        )
        val parts = WhiteboardModel.eraseStrokeAtPoint(
            stroke, NormalizedPoint(0.50f, 0.50f), hitRadius = 0.03f
        )
        assertEquals(2, parts.size)
        assertEquals("split-me", parts[0].id)
        assertEquals(listOf(pts[0], pts[1]), parts[0].points)
        assertEquals(listOf(widths[0], widths[1]), parts[0].pointWidths)
        assertEquals(listOf(raw[0], raw[1]), parts[0].rawPoints)
        assertEquals(listOf(pts[2], pts[3]), parts[1].points)
        assertEquals(listOf(widths[2], widths[3]), parts[1].pointWidths)
        assertEquals(listOf(raw[2], raw[3]), parts[1].rawPoints)
        assertTrue(parts[1].id != parts[0].id)
        // Erasing the whole stroke leaves no fragments.
        assertTrue(
            WhiteboardModel.eraseStrokeAtPoint(
                stroke, NormalizedPoint(0.50f, 0.50f), hitRadius = 0.50f
            ).isEmpty()
        )
    }
}
