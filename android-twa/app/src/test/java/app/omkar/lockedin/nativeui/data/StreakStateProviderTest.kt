package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ui.analytics.AnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakStateProviderTest {

    @Test
    fun activeStreakEndingYesterdayWhenTodayUnlogged() {
        val daily = mapOf(
            "2026-12-17" to 30,
            "2026-12-18" to 45,
            "2026-12-19" to 20
        )
        val state = StreakStateProvider.compute(daily, today = "2026-12-20")
        assertEquals(3, state.current)
        assertEquals(3, state.longest)
        assertFalse(state.studiedToday)
        assertEquals("Study today to extend", state.statusLabel())
    }

    @Test
    fun brokenWhenYesterdayAndTodayBothZeroAndNoFreeze() {
        val daily = mapOf(
            "2026-12-16" to 30,
            "2026-12-17" to 45,
            "2026-12-18" to 20
        )
        val state = StreakStateProvider.compute(daily, today = "2026-12-20")
        assertEquals(0, state.current)
        assertEquals(3, state.longest)
        assertFalse(state.studiedToday)
        assertEquals("Study today to restart", state.statusLabel())
    }

    @Test
    fun freezePreservesStreakAcrossMissedYesterday() {
        val daily = mapOf(
            "2026-12-17" to 30,
            "2026-12-18" to 45
        )
        val state = StreakStateProvider.compute(
            dailyMap = daily,
            today = "2026-12-20",
            frozenDates = setOf("2026-12-19"),
            shields = 1,
            cleanDays = 2
        )
        assertEquals(3, state.current)
        assertEquals(3, state.longest)
        assertEquals(1, state.shields)
        assertEquals(2, state.cleanDays)
    }

    @Test
    fun dayBoundaryRolloverAtMonthEnd() {
        val daily = mapOf(
            "2026-11-29" to 15,
            "2026-11-30" to 25,
            "2026-12-01" to 40
        )
        val state = StreakStateProvider.compute(daily, today = "2026-12-01")
        assertEquals(3, state.current)
        assertEquals(3, state.longest)
        assertTrue(state.studiedToday)
        assertEquals("Studied today", state.statusLabel())
    }

    @Test
    fun allStreakSourcesAgree() {
        val daily = mapOf(
            "2026-12-16" to 25,
            "2026-12-18" to 30,
            "2026-12-19" to 50
        )
        val recovered = setOf("2026-12-17")
        val today = "2026-12-20"
        val unified = StreakStateProvider.compute(daily, today, recoveredDates = recovered)
        val history = StudyHistoryStore.computeCurrentStreak(daily, today, recovered)
        val analytics = AnalyticsEngine.analyzeStreaks(daily, today, recovered)
        val retention = RetentionLogic.computeStreakWithRecovery(daily, recovered, today)

        assertEquals(unified.current, history)
        assertEquals(unified.current, analytics.currentDays)
        assertEquals(unified.current, retention)
        assertEquals(unified.longest, analytics.longestDays)
    }
}
