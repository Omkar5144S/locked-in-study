package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DebriefLogicTest {

    @Test
    fun formatsSummaryWithAndWithoutWeakChapter() {
        assertEquals(
            "47 min · 12 Qs · 3 wrong · weak: Kinematics",
            DebriefLogic.buildSummary(47, 12, 3, "Kinematics")
        )
        assertEquals(
            "25 min · 0 Qs · 0 wrong",
            DebriefLogic.buildSummary(25, 0, 0, null)
        )
    }
}
