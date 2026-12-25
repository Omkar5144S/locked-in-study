package app.omkar.lockedin.nativeui.ui.profile

import app.omkar.lockedin.nativeui.motion.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileLayoutTest {

    @Test
    fun twoColumnStatGridFitsWithin360dpCompactPhone() {
        val screenWidthDp = 360
        val outerPaddingDp = Motion.spaceCardPaddingDp * 2
        val gapDp = Motion.spaceCardGapDp
        val availableWidthDp = screenWidthDp - outerPaddingDp - gapDp
        val columnWidthDp = availableWidthDp / 2
        assertTrue("Expected positive 2-col card width on 360dp screen, got $columnWidthDp", columnWidthDp >= 140)
        assertTrue(
            "Inner card padding must fit comfortably inside column width",
            columnWidthDp > Motion.spaceCardPaddingDp * 2
        )
    }

    @Test
    fun profileSubtitleDeduplicatesClassLevel() {
        assertEquals(
            "Class 11 • JEE 2028",
            formatProfileSubtitle(classLevel = "11", examTarget = "Class 11 • JEE 2028")
        )
        assertEquals(
            "Class 12 · NEET",
            formatProfileSubtitle(classLevel = "12", examTarget = "NEET")
        )
    }
}
