package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.notebook.applyInkGestureToState
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class InkGestureDetectorTest {
    private val density = 1f

    @Test
    fun detectsScratchAndUndoRestoresOriginalStrokeWithId() {
        val targetId = UUID.randomUUID().toString()
        val target = ElementRect(id = targetId, isBlock = false, left = 100f, top = 100f, right = 220f, bottom = 140f)
        val scratchPts = listOf(
            InkPointSample(90f, 110f),
            InkPointSample(230f, 115f),
            InkPointSample(90f, 125f),
            InkPointSample(230f, 130f),
            InkPointSample(90f, 138f),
            InkPointSample(230f, 140f)
        )
        val gesture = InkGestureDetector.detect(scratchPts, listOf(target), density)
        assertTrue("Expected Scratch, got $gesture", gesture is InkGesture.Scratch)
        assertEquals(listOf(targetId), (gesture as InkGesture.Scratch).targetStrokeIds)

        val stroke = SharedStroke(
            id = targetId,
            colorArgb = 0xFFFFFFFFL,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.22f, 0.14f))
        )
        val before = NoteCommandState(strokes = listOf(stroke), blocks = emptyList())
        val after = applyInkGestureToState(before, gesture, 0xFFFFFFFFL, 4f, 1000f, 1000f)!!
        assertTrue(after.strokes.isEmpty())
        val cmd = NoteCommand.BulkStrokeCommand(before.strokes, after.strokes)
        val undone = cmd.reverse(after)
        assertEquals(targetId, undone.strokes.single().id)
    }

    @Test
    fun detectsSurroundLassoAroundTarget() {
        val s1 = ElementRect(id = "s1", isBlock = false, left = 160f, top = 160f, right = 200f, bottom = 200f)
        // Closed rough rectangle > 35mm perimeter (~220px at density 1) with 4 sharp corners.
        val loop = listOf(
            InkPointSample(100f, 100f),
            InkPointSample(260f, 100f),
            InkPointSample(260f, 260f),
            InkPointSample(100f, 260f),
            InkPointSample(105f, 105f)
        )
        val gesture = InkGestureDetector.detect(loop, listOf(s1), density)
        assertTrue("Expected Surround, got $gesture", gesture is InkGesture.Surround)
        assertEquals(listOf("s1"), (gesture as InkGesture.Surround).targetStrokeIds)
    }

    @Test
    fun detectsUnderlineAndStrikeThroughWithAtomicUndo() {
        val blockId = "b1"
        val block = ExtraBlock.TextBlock(id = blockId, x = 0.1f, y = 0.2f, width = 0.3f, height = 0.08f, content = "Gauss Law")
        val target = ElementRect(id = blockId, isBlock = true, left = 100f, top = 200f, right = 400f, bottom = 280f)

        // Underline below bbox (rel > 0.72).
        val underPts = (0..6).map { i -> InkPointSample(110f + i * 45f, 290f) }
        val underline = InkGestureDetector.detect(underPts, listOf(target), density)
        assertTrue("Expected Underline, got $underline", underline is InkGesture.Underline)
        val before = NoteCommandState(strokes = emptyList(), blocks = listOf(block))
        val afterUnder = applyInkGestureToState(before, underline!!, 0xFFFFFFFFL, 4f, 1000f, 1000f)!!
        assertTrue((afterUnder.blocks.single() as ExtraBlock.TextBlock).isUnderlined)
        val cmdUnder = NoteCommand.RestoreSnapshotCommand(before, afterUnder)
        assertFalse((cmdUnder.reverse(afterUnder).blocks.single() as ExtraBlock.TextBlock).isUnderlined)

        // Strike-through through middle (rel ~ 0.5).
        val strikePts = (0..6).map { i -> InkPointSample(110f + i * 45f, 240f) }
        val strike = InkGestureDetector.detect(strikePts, listOf(target), density)
        assertTrue("Expected StrikeThrough, got $strike", strike is InkGesture.StrikeThrough)
        val afterStrike = applyInkGestureToState(before, strike!!, 0xFFFFFFFFL, 4f, 1000f, 1000f)!!
        assertTrue((afterStrike.blocks.single() as ExtraBlock.TextBlock).isStruckThrough)
        val cmdStrike = NoteCommand.RestoreSnapshotCommand(before, afterStrike)
        assertFalse((cmdStrike.reverse(afterStrike).blocks.single() as ExtraBlock.TextBlock).isStruckThrough)
    }

    @Test
    fun enforcesTriggerOrderUnistrokeThenGestureThenDwell() {
        val blockTarget = ElementRect(id = "b1", isBlock = true, left = 100f, top = 200f, right = 400f, bottom = 280f)

        // 1. Short checkmark wins immediately via $1 even near a block.
        val check = listOf(
            InkPointSample(120f, 230f), InkPointSample(135f, 250f),
            InkPointSample(150f, 232f), InkPointSample(170f, 208f)
        )
        val d1 = InkGestureDetector.evaluatePenUp(check, listOf(blockTarget), density, autoConvertShapes = true)
        assertTrue("Expected UnistrokeMatched, got $d1", d1 is PenUpDecision.UnistrokeMatched)

        // 2. Horizontal line under a block triggers Underline gesture instead of $1 MINUS.
        val underLine = (0..6).map { i -> InkPointSample(110f + i * 40f, 292f) }
        val d2 = InkGestureDetector.evaluatePenUp(underLine, listOf(blockTarget), density, autoConvertShapes = true)
        assertTrue("Expected Underline gesture, got $d2", d2 is PenUpDecision.GestureMatched && d2.gesture is InkGesture.Underline)

        // 3. Long shape in empty space falls through to dwell timer.
        val longLine = (0..25).map { i -> InkPointSample(500f + i * 20f, 600f) }
        val d3 = InkGestureDetector.evaluatePenUp(longLine, listOf(blockTarget), density, autoConvertShapes = true)
        assertEquals(PenUpDecision.KeepInkAndScheduleDwell, d3)

        // 4. Standalone short horizontal stroke (no target nearby) still matches $1 MINUS.
        val standaloneMinus = (0..5).map { i -> InkPointSample(600f + i * 16f, 700f) }
        val d4 = InkGestureDetector.evaluatePenUp(standaloneMinus, listOf(blockTarget), density, autoConvertShapes = true)
        assertTrue("Expected MINUS unistroke, got $d4", d4 is PenUpDecision.UnistrokeMatched && d4.match.symbol == UnistrokeSymbol.MINUS)
    }

    @Test
    fun autoConvertShapesOffPreventsAllUnistrokeConversions() {
        val check = listOf(
            InkPointSample(120f, 230f), InkPointSample(135f, 250f),
            InkPointSample(150f, 232f), InkPointSample(170f, 208f)
        )
        val line = (0..5).map { i -> InkPointSample(600f + i * 16f, 700f) }
        val circle = (0..18).map { i ->
            val a = 2.0 * kotlin.math.PI * i / 18.0
            InkPointSample(300f + (35f * kotlin.math.cos(a)).toFloat(), 300f + (35f * kotlin.math.sin(a)).toFloat())
        }
        assertEquals(PenUpDecision.KeepInkAndScheduleDwell, InkGestureDetector.evaluatePenUp(check, emptyList(), density, autoConvertShapes = false))
        assertEquals(PenUpDecision.KeepInkAndScheduleDwell, InkGestureDetector.evaluatePenUp(line, emptyList(), density, autoConvertShapes = false))
        assertEquals(PenUpDecision.KeepInkAndScheduleDwell, InkGestureDetector.evaluatePenUp(circle, emptyList(), density, autoConvertShapes = false))
        // Default parameter is OFF.
        assertEquals(PenUpDecision.KeepInkAndScheduleDwell, InkGestureDetector.evaluatePenUp(check, emptyList(), density))
        assertEquals(650L, DwellShapeConverter.DWELL_DELAY_MS)
        assertEquals(0.28f, UnistrokeRecognizer.MATCH_THRESHOLD, 1e-4f)
    }

    @Test
    fun zeroFalsePositivesOnSyntheticNormalWriting() {
        val existing = ElementRect(id = "e1", isBlock = false, left = 40f, top = 40f, right = 180f, bottom = 90f)
        val normalStrokes = List(25) { idx ->
            val ox = 250f + (idx % 5) * 80f
            val oy = 180f + (idx / 5) * 90f
            // Small curved letter-like arcs away from existing content.
            listOf(
                InkPointSample(ox, oy + 20f),
                InkPointSample(ox + 10f, oy),
                InkPointSample(ox + 25f, oy + 12f),
                InkPointSample(ox + 18f, oy + 35f),
                InkPointSample(ox + 36f, oy + 22f)
            )
        }
        val falsePositives = normalStrokes.count { InkGestureDetector.detect(it, listOf(existing), density) != null }
        assertEquals("Expected 0 false positives on normal writing", 0, falsePositives)
        assertNull(InkGestureDetector.detect(emptyList(), listOf(existing), density))
    }
}
