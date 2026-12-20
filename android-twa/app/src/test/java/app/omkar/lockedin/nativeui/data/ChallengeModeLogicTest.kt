package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChallengeModeLogicTest {

    @Test
    fun evaluateNeverPersistsOrAffectsStreak() {
        val res = ChallengeModeLogic.evaluate("q99", selectedOption = 2, correctOption = 2, elapsedMs = 12_000L)
        assertTrue(res.isCorrect)
        assertFalse(res.persistedToStats)
        assertFalse(res.seededToWrongDeck)
        assertFalse(res.affectsStreak)
        assertEquals(30, ChallengeModeLogic.DEFAULT_SECONDS_PER_QUESTION)
    }
}
