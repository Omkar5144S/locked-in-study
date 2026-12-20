package app.omkar.lockedin.nativeui.data

/**
 * Milestone E2: loss-aversion skipped-day nudge.
 * Fires once per skipped day only for established users whose streak is still intact.
 */
object RegretNudgeLogic {
    const val MIN_HISTORY_DAYS = 3

    fun prefKey(dateKey: String): String = "regret_nudge_sent_$dateKey"

    fun shouldFire(
        yesterdayMinutes: Int,
        historyDayCount: Int,
        streakAlreadyBroken: Boolean,
        alreadySentToday: Boolean
    ): Boolean {
        if (alreadySentToday) return false
        if (yesterdayMinutes > 0) return false
        if (historyDayCount < MIN_HISTORY_DAYS) return false
        if (streakAlreadyBroken) return false
        return true
    }

    fun regretNudgeCopy(daysSinceLastSession: Int): Pair<String, String> {
        val title = if (daysSinceLastSession <= 1) "Skipped yesterday" else "Don't break the chain"
        return title to "You skipped yesterday. 3× more likely to quit. 25-min session?"
    }
}
