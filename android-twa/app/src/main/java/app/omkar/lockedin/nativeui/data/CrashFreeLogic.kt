package app.omkar.lockedin.nativeui.data

/**
 * Milestone F14: Local Crash-Free Dashboard.
 * Computes 7-day / 30-day counts and "Crash-free for X days" from local CrashLogger timestamps.
 */
object CrashFreeLogic {

    data class Summary(
        val crashesLast7Days: Int,
        val crashesLast30Days: Int,
        val lastCrashTimestampMs: Long?,
        val crashFreeDays: Int?,
        val statusLabel: String
    )

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun compute(
        crashTimestampsMs: List<Long>,
        nowMs: Long = System.currentTimeMillis()
    ): Summary {
        if (crashTimestampsMs.isEmpty()) {
            return Summary(
                crashesLast7Days = 0,
                crashesLast30Days = 0,
                lastCrashTimestampMs = null,
                crashFreeDays = null,
                statusLabel = "No crashes recorded"
            )
        }
        val last = crashTimestampsMs.maxOrNull()!!
        val last7 = crashTimestampsMs.count { nowMs - it in 0..(7L * DAY_MS) }
        val last30 = crashTimestampsMs.count { nowMs - it in 0..(30L * DAY_MS) }
        val freeDays = ((nowMs - last).coerceAtLeast(0L) / DAY_MS).toInt()
        val label = when (freeDays) {
            0 -> "Last crash: today"
            1 -> "Last crash: 1 day ago"
            else -> "Crash-free for $freeDays days"
        }
        return Summary(
            crashesLast7Days = last7,
            crashesLast30Days = last30,
            lastCrashTimestampMs = last,
            crashFreeDays = freeDays,
            statusLabel = label
        )
    }
}
