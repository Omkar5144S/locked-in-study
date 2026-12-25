package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ShapeSnapperTest {
    @Test
    fun detectsStraightLine() {
        val pts = (0..10).map { i -> InkPointSample(i * 10f, i * 2f) }
        val shape = ShapeSnapper.detectShape(pts, density = 1f)
        assertTrue("Expected Line but got $shape", shape is DetectedShape.Line)
    }

    @Test
    fun detectsCircleWithinRadiusTolerance() {
        val count = 32
        val radius = 50f
        val pts = (0..count).map { i ->
            val angle = (2.0 * PI * i) / count
            InkPointSample(
                x = 100f + (radius * cos(angle)).toFloat(),
                y = 100f + (radius * sin(angle)).toFloat()
            )
        }
        val shape = ShapeSnapper.detectShape(pts, density = 1f)
        assertTrue("Expected Circle but got $shape", shape is DetectedShape.Circle)
    }

    @Test
    fun detectsRectangle() {
        val pts = mutableListOf<InkPointSample>()
        // Top edge (0,0) -> (100,0)
        for (i in 0..9) pts.add(InkPointSample(i * 10f, 0f))
        // Right edge (100,0) -> (100,80)
        for (i in 0..7) pts.add(InkPointSample(100f, i * 10f))
        // Bottom edge (100,80) -> (0,80)
        for (i in 0..9) pts.add(InkPointSample(100f - i * 10f, 80f))
        // Left edge (0,80) -> (0,0)
        for (i in 0..8) pts.add(InkPointSample(0f, 80f - i * 10f))
        val shape = ShapeSnapper.detectShape(pts, density = 1f)
        assertTrue("Expected Rectangle but got $shape", shape is DetectedShape.Rectangle)
    }

    @Test
    fun nonShapeScribbleReturnsNull() {
        val pts = listOf(
            InkPointSample(0f, 0f),
            InkPointSample(20f, 45f),
            InkPointSample(40f, -30f),
            InkPointSample(70f, 60f),
            InkPointSample(90f, 10f)
        )
        assertNull(ShapeSnapper.detectShape(pts, density = 1f))
    }

    @Test
    fun rejectsDistortedEllipseOutsideRadiusTolerance() {
        val count = 32
        val pts = (0..count).map { i ->
            val angle = (2.0 * PI * i) / count
            InkPointSample(
                x = 100f + (90f * cos(angle)).toFloat(),
                y = 100f + (25f * sin(angle)).toFloat()
            )
        }
        assertNull(ShapeSnapper.detectShape(pts, density = 1f))
    }
}
