package app.omkar.lockedin.nativeui.ink

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PenStyleTest {
    @Test
    fun allSixPenTypesExistWithDistinctPresets() {
        val presets = PenStyle.allTypes.map { PenStyle.presetFor(it, Color.White) }
        assertEquals(6, presets.size)
        val signatures = presets.map { Triple(it.baseWidthDp, it.opacity, it.pressureScale) }.toSet()
        assertEquals(6, signatures.size)
    }

    @Test
    fun fountainPenModulatesWidthByVelocityAndTapersEnds() {
        val fountain = PenStyle.fountain()
        val slow = fountain.computeFountainWidth(fountain.baseWidthDp, 0.1f)
        val fast = fountain.computeFountainWidth(fountain.baseWidthDp, 5.0f)
        assertTrue("slow=$slow should be wider than fast=$fast", slow > fast)

        val startTaper = fountain.applyFountainTaper(10f, index = 0, totalCount = 20)
        val midWidth = fountain.applyFountainTaper(10f, index = 10, totalCount = 20)
        val endTaper = fountain.applyFountainTaper(10f, index = 19, totalCount = 20)
        assertEquals(6f, startTaper, 0.01f)
        assertEquals(10f, midWidth, 0.01f)
        assertEquals(6f, endTaper, 0.01f)
    }

    @Test
    fun pencilAppliesJitter() {
        val pencil = PenStyle.pencil()
        assertTrue(pencil.jitterPx > 0f)
        val raw = InkPointSample(10f, 10f)
        val jittered = pencil.applyJitter(raw, Random(42))
        assertNotEquals(raw.x, jittered.x)
    }

    @Test
    fun predictionDisabledForEraserAndHighlighter() {
        assertFalse(PenType.ERASER.supportsPrediction)
        assertFalse(PenType.HIGHLIGHTER.supportsPrediction)
        assertTrue(PenType.BALLPOINT.supportsPrediction)
        assertTrue(PenType.FOUNTAIN.supportsPrediction)
        assertTrue(PenType.PENCIL.supportsPrediction)
        assertTrue(PenType.MARKER.supportsPrediction)
    }
}
