package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class DwellShapeConverterTest {
    private val density = 1f

    private fun sampleEdge(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        steps: Int = 8
    ): List<InkPointSample> = (0 until steps).map { i ->
        val t = i.toFloat() / steps.toFloat()
        InkPointSample(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t)
    }

    @Test
    fun classifiesSquareAndRectangleWithOiiXItemBinding() {
        val sqId = UUID.randomUUID()
        val squarePts = buildList {
            addAll(sampleEdge(0f, 0f, 100f, 0f))
            addAll(sampleEdge(100f, 0f, 100f, 100f))
            addAll(sampleEdge(100f, 100f, 0f, 100f))
            addAll(sampleEdge(0f, 100f, 0f, 0f))
            add(InkPointSample(2f, 2f))
        }
        val sq = DwellShapeConverter.classify(squarePts, density, sqId)
        assertTrue("Expected square, got $sq", sq is DwellShape.Rectangle && sq.isSquare)
        assertEquals(listOf(sqId), sq!!.items)
        assertEquals("square", sq.shapeKey)

        val rectId = UUID.randomUUID()
        val rectPts = buildList {
            addAll(sampleEdge(0f, 0f, 180f, 0f))
            addAll(sampleEdge(180f, 0f, 180f, 80f))
            addAll(sampleEdge(180f, 80f, 0f, 80f))
            addAll(sampleEdge(0f, 80f, 0f, 0f))
            add(InkPointSample(2f, 1f))
        }
        val rect = DwellShapeConverter.classify(rectPts, density, rectId)
        assertTrue("Expected rectangle, got $rect", rect is DwellShape.Rectangle && !rect.isSquare)
        assertEquals("rectangle", rect!!.shapeKey)
    }

    @Test
    fun classifiesTriangle() {
        val id = UUID.randomUUID()
        val pts = buildList {
            addAll(sampleEdge(100f, 0f, 200f, 160f))
            addAll(sampleEdge(200f, 160f, 0f, 160f))
            addAll(sampleEdge(0f, 160f, 100f, 0f))
            add(InkPointSample(102f, 3f))
        }
        val shape = DwellShapeConverter.classify(pts, density, id)
        assertTrue("Expected triangle, got $shape", shape is DwellShape.Triangle)
        assertEquals(listOf(id), shape!!.items)
    }

    @Test
    fun classifiesCircleAndEllipse() {
        val cPts = (0..32).map { i ->
            val a = 2.0 * PI * i / 32.0
            InkPointSample(120f + (60f * cos(a)).toFloat(), 120f + (60f * sin(a)).toFloat())
        }
        val circle = DwellShapeConverter.classify(cPts, density)
        assertTrue("Expected circle, got $circle", circle is DwellShape.Ellipse && circle.isCircle)
        assertEquals("circle", circle!!.shapeKey)

        val ePts = (0..32).map { i ->
            val a = 2.0 * PI * i / 32.0
            InkPointSample(150f + (100f * cos(a)).toFloat(), 100f + (55f * sin(a)).toFloat())
        }
        val ellipse = DwellShapeConverter.classify(ePts, density)
        assertTrue("Expected ellipse, got $ellipse", ellipse is DwellShape.Ellipse && !ellipse.isCircle)
        assertEquals("ellipse", ellipse!!.shapeKey)
    }

    @Test
    fun classifiesLineAndArrows() {
        val linePts = (0..10).map { i -> InkPointSample(i * 15f, i * 2f) }
        val line = DwellShapeConverter.classify(linePts, density)
        assertTrue("Expected line, got $line", line is DwellShape.Line && line.endDecoration == null && line.startDecoration == null)

        // End arrowhead (shaft 0..160, barb near x=160 offset laterally 12px and back 18px).
        val arrowEndPts = buildList {
            for (i in 0..10) add(InkPointSample(i * 16f, 0f))
            add(InkPointSample(144f, -12f))
            add(InkPointSample(160f, 0f))
            add(InkPointSample(144f, 12f))
        }
        val arrowEnd = DwellShapeConverter.classify(arrowEndPts, density)
        assertTrue("Expected end arrow, got $arrowEnd", arrowEnd is DwellShape.Line && arrowEnd.endDecoration == DwellShape.DECORATION_ARROW_HEAD)
        assertEquals("arrow", arrowEnd!!.shapeKey)

        // Start arrowhead (barb near x=0, shaft continues to x=160).
        val arrowStartPts = buildList {
            add(InkPointSample(16f, -12f))
            add(InkPointSample(0f, 0f))
            add(InkPointSample(16f, 12f))
            add(InkPointSample(0f, 0f))
            for (i in 1..10) add(InkPointSample(i * 16f, 0f))
        }
        val arrowStart = DwellShapeConverter.classify(arrowStartPts, density)
        assertTrue("Expected start arrow, got $arrowStart", arrowStart is DwellShape.Line && arrowStart.startDecoration == DwellShape.DECORATION_ARROW_HEAD)
    }

    @Test
    fun classifiesOpenPolylineWithTwoCornersAndRejectsZigzag() {
        val polyPts = buildList {
            addAll(sampleEdge(0f, 0f, 80f, 0f))
            addAll(sampleEdge(80f, 0f, 80f, 80f))
            addAll(sampleEdge(80f, 80f, 160f, 80f))
            add(InkPointSample(160f, 80f))
        }
        val poly = DwellShapeConverter.classify(polyPts, density)
        assertTrue("Expected polyline, got $poly", poly is DwellShape.Polyline)
        assertEquals(4, (poly as DwellShape.Polyline).vertices.size)

        val zigzag = listOf(
            InkPointSample(0f, 0f),
            InkPointSample(20f, 80f),
            InkPointSample(40f, 0f),
            InkPointSample(60f, 80f),
            InkPointSample(80f, 0f),
            InkPointSample(100f, 80f),
            InkPointSample(120f, 0f)
        )
        assertNull(DwellShapeConverter.classify(zigzag, density))
    }

    @Test
    fun handlesEdgeCasesSingleTwoThreePointAndCollinear() {
        assertNull(DwellShapeConverter.classify(emptyList(), density))
        assertNull(DwellShapeConverter.classify(listOf(InkPointSample(10f, 10f)), density))
        // Tiny 2-point tap below min size.
        assertNull(DwellShapeConverter.classify(listOf(InkPointSample(0f, 0f), InkPointSample(2f, 2f)), density))
        // Valid 2-point line segment.
        val twoPt = DwellShapeConverter.classify(listOf(InkPointSample(0f, 0f), InkPointSample(100f, 0f)), density)
        assertTrue("Expected Line for 2-pt segment, got $twoPt", twoPt is DwellShape.Line)
        // Collinear 3-point stroke.
        val threePt = DwellShapeConverter.classify(
            listOf(InkPointSample(0f, 0f), InkPointSample(50f, 25f), InkPointSample(100f, 50f)),
            density
        )
        assertTrue("Expected Line for collinear 3-pt stroke, got $threePt", threePt is DwellShape.Line)
    }

    @Test
    fun undoRestoresExactOriginalInkAndStrokeIdInOneStep() {
        val originalId = UUID.randomUUID().toString()
        val original = SharedStroke(
            id = originalId,
            colorArgb = 0xFF00E5FFL,
            thickness = 4f,
            points = listOf(
                NormalizedPoint(0.1f, 0.1f),
                NormalizedPoint(0.3f, 0.1f),
                NormalizedPoint(0.3f, 0.3f),
                NormalizedPoint(0.1f, 0.3f),
                NormalizedPoint(0.1f, 0.1f)
            ),
            shape = "freehand"
        )
        val pxPts = original.points.map { InkPointSample(it.x * 1000f, it.y * 1000f) }
        val shape = DwellShapeConverter.classify(pxPts, density, OiiXBinding.toUUID(originalId))
        assertNotNull(shape)
        val converted = DwellShapeConverter.toSharedStroke(original, shape!!, 1000f, 1000f)
        assertEquals(originalId, converted.id)

        val before = NoteCommandState(strokes = listOf(original), blocks = emptyList())
        val afterList = DwellShapeConverter.replaceStrokeAtomically(before.strokes, originalId, converted)
        val stack = NoteCommandStack()
        val cmd = NoteCommand.BulkStrokeCommand(before.strokes, afterList)
        stack.push(cmd)
        val after = cmd.apply(before)
        assertEquals("rectangle", after.strokes.single().shape)
        assertEquals(originalId, after.strokes.single().id)

        val popped = stack.undo()!!
        val undone = popped.reverse(after)
        assertEquals(before, undone)
        assertEquals(originalId, undone.strokes.single().id)
        assertEquals("freehand", undone.strokes.single().shape)
        assertEquals(original.points, undone.strokes.single().points)
        assertEquals(0, stack.undoSize)
    }
}
