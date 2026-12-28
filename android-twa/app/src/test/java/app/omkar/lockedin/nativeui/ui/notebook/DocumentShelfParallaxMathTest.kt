package app.omkar.lockedin.nativeui.ui.notebook

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentShelfParallaxMathTest {

    @Test
    fun computeRotationX_scalesAndClampsWithinFiveDegrees() {
        assertEquals(0f, DocumentShelfParallaxMath.computeRotationX(0f), 0.0001f)
        assertEquals(2f, DocumentShelfParallaxMath.computeRotationX(100f), 0.0001f)
        assertEquals(-2f, DocumentShelfParallaxMath.computeRotationX(-100f), 0.0001f)
        assertEquals(5f, DocumentShelfParallaxMath.computeRotationX(1000f), 0.0001f)
        assertEquals(-5f, DocumentShelfParallaxMath.computeRotationX(-1000f), 0.0001f)
        assertEquals(0f, DocumentShelfParallaxMath.computeRotationX(Float.NaN), 0.0001f)
    }
}
