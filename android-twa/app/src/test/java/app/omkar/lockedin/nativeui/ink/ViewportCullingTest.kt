package app.omkar.lockedin.nativeui.ink

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewportCullingTest {
    private fun strokeAt(id: String, x: Float, y: Float, count: Int = 10): InkStrokeData {
        val pts = List(count) { i -> InkPointSample(x + i * 2f, y + i * 2f) }
        return InkStrokeData(id = id, points = pts, color = Color.White, baseWidthDp = 2f)
    }

    @Test
    fun cullingFiltersOutStrokesOutsideViewportPlusBuffer() {
        val cache = HashMap<String, InkBounds>()
        val visible = strokeAt("in", 100f, 100f)
        val inBuffer = strokeAt("buf", 460f, 100f) // within 100px buffer of 400
        val outside = strokeAt("out", 900f, 900f)
        val vp = InkBounds(0f, 0f, 400f, 400f)

        val result = InkViewportCulling.filterVisibleStrokes(
            strokes = listOf(visible, inBuffer, outside),
            viewport = vp,
            bufferPx = 100f,
            boundsCache = cache
        )
        assertEquals(listOf("in", "buf"), result.map { it.id })
        assertEquals(3, cache.size)
    }

    @Test
    fun lodThresholdsMatchSpec() {
        assertEquals(4, InkViewportCulling.lodStepForZoom(0.4f))
        assertEquals(2, InkViewportCulling.lodStepForZoom(0.5f))
        assertEquals(2, InkViewportCulling.lodStepForZoom(0.74f))
        assertEquals(1, InkViewportCulling.lodStepForZoom(0.75f))
        assertEquals(1, InkViewportCulling.lodStepForZoom(1.5f))

        val pts = List(20) { i -> InkPointSample(i.toFloat(), i.toFloat()) }
        val coarse = InkViewportCulling.applyLod(pts, 0.3f)
        val medium = InkViewportCulling.applyLod(pts, 0.6f)
        val full = InkViewportCulling.applyLod(pts, 1.0f)
        assertTrue(coarse.size < medium.size)
        assertTrue(medium.size < full.size)
        assertEquals(pts.last(), coarse.last())
        assertEquals(pts.last(), medium.last())
    }

    @Test
    fun incrementalAppendReusesBitmapOnlyOnSingleNonHighlighterAdd() {
        val s1 = strokeAt("1", 10f, 10f)
        val s2 = strokeAt("2", 50f, 50f)
        val hi = s2.copy(id = "hi", isHighlighter = true)

        assertTrue(
            InkViewportCulling.canIncrementalAppend(
                previousCount = 1,
                previousLastId = "1",
                previousViewportKey = "vp1",
                currentViewportKey = "vp1",
                currentStrokes = listOf(s1, s2),
                hasExistingBitmap = true
            )
        )
        assertFalse(
            InkViewportCulling.canIncrementalAppend(
                previousCount = 1,
                previousLastId = "1",
                previousViewportKey = "vp1",
                currentViewportKey = "vp1",
                currentStrokes = listOf(s1, hi),
                hasExistingBitmap = true
            )
        )
        assertFalse(
            InkViewportCulling.canIncrementalAppend(
                previousCount = 2,
                previousLastId = "2",
                previousViewportKey = "vp1",
                currentViewportKey = "vp1",
                currentStrokes = listOf(s1),
                hasExistingBitmap = true
            )
        )
    }
}
