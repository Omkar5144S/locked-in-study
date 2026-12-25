package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrowSnapTest {
    @Test
    fun detectsCleanSingleStrokeArrow() {
        // Shaft from (0,0) to (100,0), then barb back at ~30 deg length 25px.
        val pts = listOf(
            InkPointSample(0f, 0f),
            InkPointSample(25f, 0f),
            InkPointSample(50f, 0f),
            InkPointSample(75f, 0f),
            InkPointSample(100f, 0f),
            InkPointSample(80f, -12f)
        )
        val detected = ShapeSnapper.detectShape(pts, density = 1f)
        assertTrue("Expected DetectedShape.Arrow but got $detected", detected is DetectedShape.Arrow)
        val clean = ShapeSnapper.toCleanPoints(detected!!)
        assertEquals(5, clean.size)
    }

    @Test
    fun plainLineDoesNotFalseTriggerArrow() {
        val pts = List(10) { i -> InkPointSample(i * 12f, 0f) }
        val detected = ShapeSnapper.detectShape(pts, density = 1f)
        assertFalse("Plain line must not trigger arrow", detected is DetectedShape.Arrow)
        assertTrue(detected is DetectedShape.Line)
    }

    private fun assertEquals(expected: Int, actual: Int) {
        org.junit.Assert.assertEquals(expected, actual)
    }
}
