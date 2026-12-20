package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmupLogicTest {

    @Test
    fun picksThreeRecentWrongsExcludingDuePyqWrongDeck() {
        val now = 1_700_000_000_000L
        val day = 24L * 60L * 60L * 1000L
        val attempts = listOf(
            WarmupLogic.AttemptSample("q1", false, now - 2 * day),
            WarmupLogic.AttemptSample("q2", false, now - 5 * day),
            WarmupLogic.AttemptSample("q3", false, now - 10 * day),
            WarmupLogic.AttemptSample("q4", false, now - 15 * day),
            WarmupLogic.AttemptSample("q5", true, now - 1 * day), // correct -> excluded
            WarmupLogic.AttemptSample("q6", false, now - 40 * day), // older than 30d -> excluded
            WarmupLogic.AttemptSample("q2", false, now - 3 * day) // duplicate -> deduped
        )
        val picked = WarmupLogic.pickWarmupQuestionIds(
            attempts = attempts,
            duePyqWrongIds = setOf("q1"),
            nowMs = now,
            limit = 3,
            randomSeed = 42L
        )
        assertEquals(3, picked.size)
        assertEquals(setOf("q2", "q3", "q4"), picked.toSet())
    }

    @Test
    fun returnsEmptyWhenNoEligibleWrongs() {
        val now = 1_700_000_000_000L
        assertTrue(WarmupLogic.pickWarmupQuestionIds(emptyList(), emptySet(), now).isEmpty())
    }
}
