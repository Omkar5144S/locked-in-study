package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ui.analytics.AnalyticsEngine
import app.omkar.lockedin.nativeui.ui.rooms.PodCheckIn
import app.omkar.lockedin.nativeui.ui.rooms.PodLogic
import app.omkar.lockedin.nativeui.ui.usage.UsageInsightsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * K1 — Verifies all streak callers delegate to StreakStateProvider and return identical values
 * across multiple seeded data states.
 */
class StreakUnificationTest {

    private fun toPodCheckIns(dates: Set<String>): List<PodCheckIn> =
        dates.mapIndexed { idx, d ->
            PodCheckIn(
                id = "c$idx",
                senderUid = "u1",
                senderName = "Test",
                minutesStudied = 30,
                note = "",
                dayKey = d,
                timestampMs = 1_700_000_000_000L + idx
            )
        }

    private fun assertAllCallersAgree(
        dailyMap: Map<String, Int>,
        today: String,
        recovered: Set<String> = emptySet(),
        expectedCurrent: Int,
        expectedLongest: Int
    ) {
        val activeDates = dailyMap.filter { it.value > 0 }.keys
        val effectiveDates = activeDates + recovered

        val provider = StreakStateProvider.compute(dailyMap, today, recoveredDates = recovered)
        assertEquals("StreakStateProvider.current", expectedCurrent, provider.current)
        assertEquals("StreakStateProvider.longest", expectedLongest, provider.longest)

        assertEquals(
            "AnalyticsEngine.computeCurrentStreak",
            provider.current,
            AnalyticsEngine.computeCurrentStreak(activeDates, today, recovered)
        )
        assertEquals(
            "AnalyticsEngine.computeLongestStreak",
            expectedLongest,
            AnalyticsEngine.computeLongestStreak(effectiveDates)
        )
        assertEquals(
            "AnalyticsEngine.analyzeStreaks.currentDays",
            provider.current,
            AnalyticsEngine.analyzeStreaks(dailyMap, today, recovered).currentDays
        )
        assertEquals(
            "StudyHistoryStore.computeCurrentStreak",
            provider.current,
            StudyHistoryStore.computeCurrentStreak(dailyMap, today, recovered)
        )
        assertEquals(
            "RetentionLogic.computeStreakWithRecovery",
            provider.current,
            RetentionLogic.computeStreakWithRecovery(dailyMap, recovered, today)
        )
        assertEquals(
            "UsageInsightsCalculator.buildHeatmapGrid.currentStreak",
            provider.current,
            UsageInsightsCalculator.buildHeatmapGrid(
                dailyMinutes = dailyMap,
                sessionsByDate = emptyMap(),
                recoveredDates = recovered,
                todayKey = today
            ).currentStreak
        )
        assertEquals(
            "PodLogic.computePodStreak",
            provider.current,
            PodLogic.computePodStreak(toPodCheckIns(effectiveDates), emptySet(), today)
        )
    }

    @Test
    fun state1_activeStreakIncludingToday() {
        val daily = mapOf(
            "2026-12-16" to 60,
            "2026-12-17" to 45,
            "2026-12-18" to 90,
            "2026-12-19" to 30,
            "2026-12-20" to 50
        )
        assertAllCallersAgree(daily, today = "2026-12-20", expectedCurrent = 5, expectedLongest = 5)
    }

    @Test
    fun state2_graceDayWithRecoveryBridgingGap() {
        val daily = mapOf(
            "2026-12-10" to 40,
            "2026-12-11" to 40,
            "2026-12-16" to 60,
            "2026-12-17" to 45,
            "2026-12-19" to 30
        )
        assertAllCallersAgree(
            dailyMap = daily,
            today = "2026-12-20",
            recovered = setOf("2026-12-18"),
            expectedCurrent = 4,
            expectedLongest = 4
        )
    }

    @Test
    fun state3_brokenStreakAfterTwoSilentDays() {
        val daily = mapOf(
            "2026-12-15" to 60,
            "2026-12-16" to 60,
            "2026-12-17" to 60
        )
        assertAllCallersAgree(daily, today = "2026-12-20", expectedCurrent = 0, expectedLongest = 3)
    }
}
