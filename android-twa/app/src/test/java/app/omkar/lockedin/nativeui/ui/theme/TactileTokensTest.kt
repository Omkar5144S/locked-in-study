package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.haptics.TactileWaveforms
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TactileTokensTest {

    @Test
    fun matteElevationSpecsMatchBatch1Contract() {
        val l0 = TactileTokens.elevation.forLevel(MatteElevationLevel.L0)
        assertEquals(Color(0xFF000000), l0.darkSurfaceColor)
        assertEquals(0.dp, l0.lightShadowBlurDp)
        assertEquals(0f, l0.darkHighlightAlpha, 0f)

        val l1 = TactileTokens.elevation.forLevel(MatteElevationLevel.L1)
        assertEquals(0.05f, l1.darkHighlightAlpha, 0.0001f)
        assertEquals(24.dp, l1.lightShadowBlurDp)
        assertEquals(8.dp, l1.lightShadowOffsetYDp)
        assertEquals(0.30f, l1.lightShadowAlpha, 0.0001f)
        assertTrue(l1.darkSurfaceColor != l0.darkSurfaceColor)

        val l2 = TactileTokens.elevation.forLevel(MatteElevationLevel.L2)
        assertEquals(0.05f, l2.darkHighlightAlpha, 0.0001f)
        assertEquals(32.dp, l2.lightShadowBlurDp)
        assertEquals(12.dp, l2.lightShadowOffsetYDp)
        assertEquals(0.40f, l2.lightShadowAlpha, 0.0001f)
        assertTrue(l2.darkSurfaceColor != l1.darkSurfaceColor)
    }

    @Test
    fun paperTextureNoiseAlphasStayWithin0To15AndAreDeterministic() {
        val a = PaperTextureCache.generateNoiseAlphas(sizePx = 256, pointCount = 1024)
        val b = PaperTextureCache.generateNoiseAlphas(sizePx = 256, pointCount = 1024)
        assertArrayEquals(a, b)
        assertTrue(a.all { it in 0..PaperTextureCache.MAX_POINT_ALPHA })
        assertEquals(0.03f, PaperTextureCache.DEFAULT_ALPHA, 0.0001f)
    }

    @Test
    fun motionAndHapticTokensMatchSpec() {
        assertEquals(400f, TactileTokens.motion.snappyStiffness, 0f)
        assertEquals(0.7f, TactileTokens.motion.snappyDamping, 0f)
        assertEquals(300f, TactileTokens.motion.stampStiffness, 0f)
        assertEquals(0.6f, TactileTokens.motion.stampDamping, 0f)
        assertEquals(360, TactileTokens.motion.cardFlipDurationMs)

        assertEquals(TactileWaveforms.CELEBRATE, TactileHaptic.CELEBRATE.waveform)
        assertEquals(TactileWaveforms.STAMP, TactileHaptic.STAMP.waveform)
        assertEquals(TactileWaveforms.SETTLE, TactileHaptic.SETTLE.waveform)
    }
}
