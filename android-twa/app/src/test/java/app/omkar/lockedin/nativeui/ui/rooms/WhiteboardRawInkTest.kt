package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertEquals
import org.junit.Test

class WhiteboardRawInkTest {
    @Test
    fun newStrokeRetainsImmutableStylusSamples() {
        val samples = mutableListOf(
            InkPoint(0.1f, 0.2f, pressure = 0.3f, tilt = 0.15f, timeMs = 0L),
            InkPoint(0.4f, 0.5f, pressure = 0.8f, tilt = 0.6f, timeMs = 12L)
        )

        val stroke = WhiteboardModel.newStroke(
            colorArgb = 0xFF000000,
            thickness = 3f,
            points = samples.map { NormalizedPoint(it.x, it.y) },
            rawInkPoints = samples
        )
        samples.clear()

        assertEquals(2, stroke.rawPoints.size)
        assertEquals(0.3f, stroke.rawPoints[0].pressure, 0.0001f)
        assertEquals(0.15f, stroke.rawPoints[0].tilt, 0.0001f)
        assertEquals(12L, stroke.rawPoints[1].timeMs)
    }
}
