package app.omkar.lockedin.nativeui.ink

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelEraserTest {
    private val lineStroke = InkStrokeData(
        id = "s1",
        points = List(11) { i -> InkPointSample(x = i * 10f, y = 0f) }, // x = 0..100
        color = Color.White,
        baseWidthDp = 2f
    )

    @Test
    fun erasingMiddleSplitsStrokeIntoTwo() {
        val result = InkGeometry.erasePointsInRadius(lineStroke, px = 50f, py = 0f, radiusPx = 12f)
        assertEquals(2, result.size)
        assertTrue(result[0].points.last().x < 50f)
        assertTrue(result[1].points.first().x > 50f)
    }

    @Test
    fun erasingEndShortensStroke() {
        val result = InkGeometry.erasePointsInRadius(lineStroke, px = 100f, py = 0f, radiusPx = 15f)
        assertEquals(1, result.size)
        assertTrue(result[0].points.size < lineStroke.points.size)
        assertTrue(result[0].points.last().x < 90f)
    }

    @Test
    fun erasingEntireStrokeRemovesIt() {
        val result = InkGeometry.erasePointsInRadius(lineStroke, px = 50f, py = 0f, radiusPx = 60f)
        assertTrue(result.isEmpty())
    }

    @Test
    fun strokeModeHitTestStillWorksAndEraserModeToggles() {
        assertEquals("s1", InkGeometry.hitTestStrokeId(listOf(lineStroke), 50f, 2f, 10f))
        assertEquals(InkEraserMode.PIXEL, InkEraserMode.STROKE.toggle())
        assertEquals(InkEraserMode.STROKE, InkEraserMode.PIXEL.toggle())
    }
}
