package app.omkar.lockedin.nativeui.motion

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Verifies the 6 canonical spacing scale tokens defined in [Motion] (v3.3.0.8.2 G3). */
class SpacingScaleTest {

    @Test
    fun spacingScaleConstantsMatchExpectedValues() {
        assertEquals(4.dp, Motion.SPACE_4)
        assertEquals(8.dp, Motion.SPACE_8)
        assertEquals(12.dp, Motion.SPACE_12)
        assertEquals(16.dp, Motion.SPACE_16)
        assertEquals(24.dp, Motion.SPACE_24)
        assertEquals(32.dp, Motion.SPACE_32)
    }
}
