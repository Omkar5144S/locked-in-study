package app.omkar.lockedin.nativeui.ui.notebook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomFeelBatch6Test {
    @Test
    fun computePinchTransform_keepsWorldPointPinnedUnderCentroid() {
        val w = 1000f
        val h = 2000f
        val pivotX = w * 0.5f
        val pivotY = h * 0.5f
        val prevZoom = 1.0f
        val nextZoom = 2.0f
        val prevPanX = 20f
        val prevPanY = -30f
        val prevCx = 200f
        val prevCy = 400f
        val curCx = 250f
        val curCy = 450f

        val (newPanX, newPanY) = PageFrameLogic.computePinchTransform(
            prevCentroidX = prevCx,
            prevCentroidY = prevCy,
            curCentroidX = curCx,
            curCentroidY = curCy,
            curZoom = prevZoom,
            nextZoom = nextZoom,
            panX = prevPanX,
            panY = prevPanY,
            pageWidth = w,
            pageHeight = h
        )

        // World point under prev centroid before transform
        val worldX = (prevCx - prevPanX - pivotX) / prevZoom + pivotX
        val worldY = (prevCy - prevPanY - pivotY) / prevZoom + pivotY
        // Screen position of that same world point after transform
        val screenX = newPanX + pivotX + nextZoom * (worldX - pivotX)
        val screenY = newPanY + pivotY + nextZoom * (worldY - pivotY)

        assertEquals(curCx, screenX, 0.01f)
        assertEquals(curCy, screenY, 0.01f)
    }

    @Test
    fun computeDoubleTapZoom_togglesFitAnd2x() {
        assertEquals(2.0f, PageFrameLogic.computeDoubleTapZoom(1.0f), 0.001f)
        assertEquals(2.0f, PageFrameLogic.computeDoubleTapZoom(1.2f), 0.001f)
        assertEquals(1.0f, PageFrameLogic.computeDoubleTapZoom(2.0f), 0.001f)
        assertEquals(1.0f, PageFrameLogic.computeDoubleTapZoom(1.5f), 0.001f)
    }

    @Test
    fun applyRubberBand_resistsAsymptoticallyPastBounds() {
        assertEquals(50f, PageFrameLogic.applyRubberBand(50f, -100f, 100f), 0.001f)
        val over = PageFrameLogic.applyRubberBand(200f, -100f, 100f, maxOverscrollPx = 96f, resist = 0.35f)
        assertTrue(over > 100f)
        assertTrue(over < 196f)
        assertTrue(over < 200f)
        val under = PageFrameLogic.applyRubberBand(-200f, -100f, 100f, maxOverscrollPx = 96f, resist = 0.35f)
        assertTrue(under < -100f)
        assertTrue(under > -196f)
    }

    @Test
    fun zoomLabel_formatsFitAndPercentagesAcrossRange() {
        assertEquals("Fit Page", PageFrameLogic.zoomLabel(1.0f, isLandscapeImmersive = false))
        assertEquals("Fit Width", PageFrameLogic.zoomLabel(1.0f, isLandscapeImmersive = true))
        assertEquals("50%", PageFrameLogic.zoomLabel(0.5f, isLandscapeImmersive = false))
        assertEquals("400%", PageFrameLogic.zoomLabel(4.0f, isLandscapeImmersive = false))
    }
}
