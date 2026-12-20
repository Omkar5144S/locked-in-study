package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HintEscalationLogicTest {

    @Test
    fun skipsLevelsBasedOnPreviousEscalations() {
        var history = emptyMap<String, HintEscalationLogic.Entry>()
        assertEquals(HintLadderLogic.Level.L1, HintEscalationLogic.initialLevel(history, "q1"))
        assertNull(HintEscalationLogic.skipNote(HintLadderLogic.Level.L1))

        history = HintEscalationLogic.recordShown(history, "q1", HintLadderLogic.Level.L1, 100L)
        history = HintEscalationLogic.recordEscalation(history, "q1", HintLadderLogic.Level.L1)
        assertEquals(HintLadderLogic.Level.L2, HintEscalationLogic.initialLevel(history, "q1"))
        assertTrue(HintEscalationLogic.skipNote(HintLadderLogic.Level.L2)!!.contains("Skipped L1"))

        history = HintEscalationLogic.recordEscalation(history, "q1", HintLadderLogic.Level.L2)
        assertEquals(HintLadderLogic.Level.L3, HintEscalationLogic.initialLevel(history, "q1"))
        assertTrue(HintEscalationLogic.skipNote(HintLadderLogic.Level.L3)!!.contains("Skipped L1–L2"))
    }
}
