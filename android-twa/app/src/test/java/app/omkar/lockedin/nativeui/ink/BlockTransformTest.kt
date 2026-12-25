package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Test

class BlockTransformTest {

    @Test
    fun identityTransform_mapsNormalizedToViewport() {
        val rect = computeBlockScreenRect(
            nx = 0.2f,
            ny = 0.3f,
            nw = 0.4f,
            nh = 0.1f,
            viewportW = 1000f,
            viewportH = 2000f,
            zoomScale = 1f,
            panOffsetX = 0f,
            panOffsetY = 0f
        )
        assertEquals(200f, rect.xPx, 0.01f)
        assertEquals(600f, rect.yPx, 0.01f)
        assertEquals(400f, rect.widthPx, 0.01f)
        assertEquals(200f, rect.heightPx, 0.01f)
    }

    @Test
    fun zoom2AndPan_centerNormalizedMapsToCenterPlusPan() {
        val rect = computeBlockScreenRect(
            nx = 0.5f,
            ny = 0.5f,
            nw = 0.2f,
            nh = 0.1f,
            viewportW = 1000f,
            viewportH = 800f,
            zoomScale = 2f,
            panOffsetX = 100f,
            panOffsetY = 50f
        )
        // Center pivot stays at (500, 400), plus pan (100, 50) = (600, 450)
        assertEquals(600f, rect.xPx, 0.01f)
        assertEquals(450f, rect.yPx, 0.01f)
        assertEquals(400f, rect.widthPx, 0.01f)
        assertEquals(160f, rect.heightPx, 0.01f)
    }

    @Test
    fun zoom2AndPan_offCenterMatchesInkRendererOrder() {
        // InkRenderer: translate(pan) then scale(z, pivot = center)
        val rect = computeBlockScreenRect(
            nx = 0.25f,
            ny = 0.25f,
            nw = 0.5f,
            nh = 0.25f,
            viewportW = 1000f,
            viewportH = 800f,
            zoomScale = 2f,
            panOffsetX = 100f,
            panOffsetY = 50f
        )
        // (250 - 500) * 2 + 500 + 100 = 100
        // (200 - 400) * 2 + 400 + 50 = 50
        assertEquals(100f, rect.xPx, 0.01f)
        assertEquals(50f, rect.yPx, 0.01f)
        assertEquals(1000f, rect.widthPx, 0.01f)
        assertEquals(400f, rect.heightPx, 0.01f)
    }

    @Test
    fun zoomFloor_clampsBelowZeroPointOne() {
        val rect = computeBlockScreenRect(
            nx = 0.5f,
            ny = 0.5f,
            nw = 0.5f,
            nh = 0.5f,
            viewportW = 1000f,
            viewportH = 1000f,
            zoomScale = 0f,
            panOffsetX = 0f,
            panOffsetY = 0f
        )
        assertEquals(50f, rect.widthPx, 0.01f)
        assertEquals(50f, rect.heightPx, 0.01f)
    }
}
