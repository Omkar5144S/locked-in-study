package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.notebook.buildUnistrokeUndoCommands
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

class UnistrokeRecognizerTest {
    private val density = 1f

    private fun densify(pts: List<InkPointSample>, stepsPerSeg: Int = 3): List<InkPointSample> = buildList {
        for (i in 0 until pts.lastIndex) {
            val a = pts[i]
            val b = pts[i + 1]
            for (s in 0 until stepsPerSeg) {
                val t = s.toFloat() / stepsPerSeg
                add(InkPointSample(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
            }
        }
        add(pts.last())
    }

    @Test
    fun recognizesAllSixTemplatesBelowThreshold() {
        val check = densify(listOf(InkPointSample(10f, 55f), InkPointSample(42f, 92f), InkPointSample(110f, 8f)))
        val checkMatch = UnistrokeRecognizer.recognize(check, density)
        assertEquals(UnistrokeSymbol.CHECK, checkMatch?.symbol)
        assertTrue(checkMatch!!.distance < UnistrokeRecognizer.MATCH_THRESHOLD)

        val x = densify(listOf(InkPointSample(0f, 0f), InkPointSample(90f, 92f), InkPointSample(92f, 4f), InkPointSample(2f, 94f)))
        val xMatch = UnistrokeRecognizer.recognize(x, density)
        assertEquals(UnistrokeSymbol.X, xMatch?.symbol)

        val plus = densify(listOf(
            InkPointSample(0f, 50f), InkPointSample(100f, 50f),
            InkPointSample(50f, 50f), InkPointSample(50f, 0f), InkPointSample(50f, 100f)
        ))
        val plusMatch = UnistrokeRecognizer.recognize(plus, density)
        assertEquals(UnistrokeSymbol.PLUS, plusMatch?.symbol)

        val minus = densify(listOf(InkPointSample(0f, 40f), InkPointSample(80f, 42f)), stepsPerSeg = 5)
        val minusMatch = UnistrokeRecognizer.recognize(minus, density)
        assertEquals(UnistrokeSymbol.MINUS, minusMatch?.symbol)

        val circle = (0..18).map { i ->
            val a = 2.0 * PI * i / 18.0 + 1.2 // shifted start angle
            InkPointSample(50f + (35f * cos(a)).toFloat(), 50f + (35f * sin(a)).toFloat())
        }
        val circleMatch = UnistrokeRecognizer.recognize(circle, density)
        assertEquals(UnistrokeSymbol.CIRCLE, circleMatch?.symbol)

        val question = densify(listOf(
            InkPointSample(18f, 26f), InkPointSample(32f, 6f), InkPointSample(66f, 6f),
            InkPointSample(86f, 23f), InkPointSample(81f, 43f), InkPointSample(50f, 58f),
            InkPointSample(50f, 86f)
        ), stepsPerSeg = 2)
        val questionMatch = UnistrokeRecognizer.recognize(question, density)
        assertEquals(UnistrokeSymbol.QUESTION, questionMatch?.symbol)
    }

    @Test
    fun rejectsRandomScribblesAndTooShortStrokes() {
        val scribble1 = listOf(
            InkPointSample(0f, 0f), InkPointSample(80f, 12f), InkPointSample(10f, 40f),
            InkPointSample(95f, 52f), InkPointSample(5f, 88f), InkPointSample(72f, 25f),
            InkPointSample(33f, 95f), InkPointSample(90f, 70f), InkPointSample(20f, 10f)
        )
        assertNull(UnistrokeRecognizer.recognize(scribble1, density))

        val scribble2 = listOf(
            InkPointSample(10f, 80f), InkPointSample(20f, 10f), InkPointSample(35f, 90f),
            InkPointSample(50f, 5f), InkPointSample(65f, 85f), InkPointSample(80f, 15f),
            InkPointSample(95f, 75f), InkPointSample(110f, 20f)
        )
        assertNull(UnistrokeRecognizer.recognize(scribble2, density))

        // 2-3 point strokes are skipped.
        assertNull(UnistrokeRecognizer.recognize(listOf(InkPointSample(0f, 0f), InkPointSample(20f, 20f)), density))
        assertNull(UnistrokeRecognizer.recognize(listOf(InkPointSample(0f, 0f), InkPointSample(10f, 10f), InkPointSample(20f, 0f)), density))
    }

    @Test
    fun undoRestoresOriginalInkWithSameStrokeId() {
        val id = UUID.randomUUID().toString()
        val original = SharedStroke(
            id = id,
            colorArgb = 0xFFFFFFFFL,
            thickness = 3f,
            points = listOf(
                NormalizedPoint(0.20f, 0.25f),
                NormalizedPoint(0.23f, 0.29f),
                NormalizedPoint(0.26f, 0.26f),
                NormalizedPoint(0.30f, 0.21f)
            ),
            shape = "freehand"
        )
        val match = UnistrokeMatch(UnistrokeSymbol.CHECK, 0.08f)
        val converted = UnistrokeRecognizer.toSharedStroke(original, match, 1000f, 1000f)
        assertEquals(id, converted.id)
        assertEquals("text", converted.shape)
        assertEquals("✓", converted.text)

        val before = NoteCommandState(strokes = listOf(original), blocks = emptyList())
        val cmd = NoteCommand.BulkStrokeCommand(before.strokes, listOf(converted))
        val after = cmd.apply(before)
        assertNotNull(after.strokes.singleOrNull())
        assertEquals("✓", after.strokes.single().text)
        assertEquals(before, cmd.reverse(after))
        assertEquals(id, cmd.reverse(after).strokes.single().id)
    }

    @Test
    fun commitUnistrokeMatchUndoParityRestoresRawThenDeletes() {
        val rawId = UUID.randomUUID().toString()
        val rawCheck = SharedStroke(
            id = rawId,
            colorArgb = 0xFFFFFFFFL,
            thickness = 3f,
            points = listOf(
                NormalizedPoint(0.20f, 0.25f),
                NormalizedPoint(0.23f, 0.29f),
                NormalizedPoint(0.26f, 0.26f),
                NormalizedPoint(0.30f, 0.21f)
            ),
            shape = "freehand"
        )
        val match = UnistrokeMatch(UnistrokeSymbol.CHECK, 0.08f)
        val symbolStroke = UnistrokeRecognizer.toSharedStroke(rawCheck, match, 1000f, 1000f)

        val (addRawCmd, convertCmd) = buildUnistrokeUndoCommands(
            existingStrokes = emptyList(),
            rawStroke = rawCheck,
            symbolStroke = symbolStroke
        )
        val committed = NoteCommandState(strokes = convertCmd.newStrokes, blocks = emptyList())
        assertEquals("text", committed.strokes.single().shape)
        assertEquals("✓", committed.strokes.single().text)
        assertEquals(rawId, committed.strokes.single().id)

        // Undo #1 restores exact raw ink stroke (not deleted).
        val afterUndo1 = convertCmd.reverse(committed)
        assertEquals(1, afterUndo1.strokes.size)
        assertEquals("freehand", afterUndo1.strokes.single().shape)
        assertEquals(rawCheck, afterUndo1.strokes.single())

        // Undo #2 deletes the stroke completely.
        val afterUndo2 = addRawCmd.reverse(afterUndo1)
        assertTrue(afterUndo2.strokes.isEmpty())

        // Redo restores raw ink then symbol.
        val afterRedo1 = addRawCmd.apply(afterUndo2)
        assertEquals(rawCheck, afterRedo1.strokes.single())
        val afterRedo2 = convertCmd.apply(afterRedo1)
        assertEquals("✓", afterRedo2.strokes.single().text)
    }
}
