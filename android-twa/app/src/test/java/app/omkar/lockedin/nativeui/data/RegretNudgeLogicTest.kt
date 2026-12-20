package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegretNudgeLogicTest {

    @Test
    fun firesOnceWhenYesterdaySkippedAndHistoryAndStreakValid() {
        assertTrue(
            RegretNudgeLogic.shouldFire(
                yesterdayMinutes = 0,
                historyDayCount = 5,
                streakAlreadyBroken = false,
                alreadySentToday = false
            )
        )
        assertFalse(
            RegretNudgeLogic.shouldFire(
                yesterdayMinutes = 0,
                historyDayCount = 5,
                streakAlreadyBroken = false,
                alreadySentToday = true
            )
        )
    }

    @Test
    fun doesNotFireWithoutHistoryOrIfStreakBrokenOrStudiedYesterday() {
        assertFalse(RegretNudgeLogic.shouldFire(0, 0, false, false))
        assertFalse(RegretNudgeLogic.shouldFire(0, 2, false, false))
        assertFalse(RegretNudgeLogic.shouldFire(0, 5, true, false))
        assertFalse(RegretNudgeLogic.shouldFire(25, 5, false, false))
    }

    @Test
    fun copyContainsLossAversionPromptAndUniqueDateKey() {
        val (_, body) = RegretNudgeLogic.regretNudgeCopy(1)
        assertTrue(body.contains("skipped yesterday", ignoreCase = true))
        assertTrue(body.contains("25-min"))
        assertTrue(RegretNudgeLogic.prefKey("2026-12-20").endsWith("2026-12-20"))
    }
}
