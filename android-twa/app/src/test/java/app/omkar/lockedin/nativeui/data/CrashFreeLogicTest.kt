package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrashFreeLogicTest {

    private val day = 24L * 60L * 60L * 1000L

    @Test
    fun emptyCrashListReportsNoCrashes() {
        val summary = CrashFreeLogic.compute(emptyList(), nowMs = 100L * day)
        assertEquals(0, summary.crashesLast7Days)
        assertEquals(0, summary.crashesLast30Days)
        assertNull(summary.crashFreeDays)
        assertEquals("No crashes recorded", summary.statusLabel)
    }

    @Test
    fun computesWindowCountsAndCrashFreeDays() {
        val now = 100L * day
        val summary = CrashFreeLogic.compute(
            crashTimestampsMs = listOf(now - 3 * day, now - 15 * day, now - 45 * day),
            nowMs = now
        )
        assertEquals(1, summary.crashesLast7Days)
        assertEquals(2, summary.crashesLast30Days)
        assertEquals(3, summary.crashFreeDays)
        assertEquals("Crash-free for 3 days", summary.statusLabel)
    }
}
