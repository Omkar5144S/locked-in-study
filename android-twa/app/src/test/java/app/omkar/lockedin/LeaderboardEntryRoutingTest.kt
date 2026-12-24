package app.omkar.lockedin

import app.omkar.lockedin.nativeui.data.LeaderboardEntry
import app.omkar.lockedin.nativeui.data.LeaderboardPeriod
import app.omkar.lockedin.nativeui.data.LeaderboardRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaderboardEntryRoutingTest {

    private val sampleEntry = LeaderboardEntry(
        uid = "uid-1",
        displayName = "Omkar",
        initials = "OM",
        subjectGoal = "Physics",
        minutes = 50,
        points = 65,
        phoneDownMinutes = 30,
        streak = 4
    )

    @Test
    fun cloudFunctionIsPreferredAndSkipsDirectFallbackWhenAvailable() {
        var fallbackCalled = false
        var logMessage = ""

        val route = LeaderboardRepository.pushEntryWithRouting(
            period = LeaderboardPeriod.DAILY,
            entry = sampleEntry,
            periodKey = "2026-12-25",
            pushViaCallable = { true },
            pushDirectFallback = {
                fallbackCalled = true
                true
            },
            onFallback = { logMessage = it }
        )

        assertEquals("cf", route)
        assertFalse(fallbackCalled)
        assertTrue(logMessage.isEmpty())
    }

    @Test
    fun directWriteFallbackRunsAndLogsWhenCloudFunctionUnavailable() {
        var fallbackCalled = false
        var logMessage = ""

        val route = LeaderboardRepository.pushEntryWithRouting(
            period = LeaderboardPeriod.WEEKLY,
            entry = sampleEntry,
            periodKey = "2026-W52",
            pushViaCallable = { false },
            pushDirectFallback = {
                fallbackCalled = true
                true
            },
            onFallback = { logMessage = it }
        )

        assertEquals("direct_fallback", route)
        assertTrue(fallbackCalled)
        assertTrue(logMessage.contains("falling back"))
    }
}
