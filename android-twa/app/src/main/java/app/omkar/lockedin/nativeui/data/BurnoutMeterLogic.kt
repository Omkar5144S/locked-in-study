package app.omkar.lockedin.nativeui.data

/**
 * Milestone F4: Burnout Meter — daily 0-10 check-in with 3-day trend warning
 * and accuracy correlation between high-burnout vs low-burnout days.
 */
object BurnoutMeterLogic {

    const val PREF_PREFIX = "burnout_check_"
    const val PREF_FRIED_MANUAL = "burnout_manual_fried"
    const val HIGH_TREND_THRESHOLD = 7f
    const val PROMPT_TITLE = "How drained are you?"
    const val WARNING_COPY = "You've been at 8+ for 3 days. Consider a lighter day."
    const val FRIED_LABEL = "I'm fried"
    const val TAKE_BREAK_LABEL = "Take a break"

    fun isManuallyFried(prefs: android.content.SharedPreferences): Boolean =
        prefs.getBoolean(PREF_FRIED_MANUAL, false)

    fun setManuallyFried(prefs: android.content.SharedPreferences, fried: Boolean) {
        prefs.edit().putBoolean(PREF_FRIED_MANUAL, fried).apply()
    }

    data class DailyBurnoutSample(
        val dateKey: String,
        val score: Int,
        val accuracy: Float?
    )

    data class BurnoutReport(
        val last3DaysAvg: Float,
        val showWarning: Boolean,
        val highBurnoutAvgAccuracy: Float?,
        val lowBurnoutAvgAccuracy: Float?
    )

    fun prefKeyFor(dateKey: String): String = "$PREF_PREFIX$dateKey"

    fun clampScore(score: Int): Int = score.coerceIn(0, 10)

    fun computeReport(
        recentScores: List<Int>,
        samples: List<DailyBurnoutSample> = emptyList()
    ): BurnoutReport {
        val last3 = recentScores.takeLast(3).map { clampScore(it) }
        val avg3 = if (last3.isEmpty()) 0f else last3.sum().toFloat() / last3.size.toFloat()
        val warning = last3.size >= 3 && avg3 > HIGH_TREND_THRESHOLD

        val highAcc = samples.filter { it.score >= 7 && it.accuracy != null }.mapNotNull { it.accuracy }
        val lowAcc = samples.filter { it.score <= 4 && it.accuracy != null }.mapNotNull { it.accuracy }
        return BurnoutReport(
            last3DaysAvg = avg3,
            showWarning = warning,
            highBurnoutAvgAccuracy = if (highAcc.isEmpty()) null else highAcc.average().toFloat(),
            lowBurnoutAvgAccuracy = if (lowAcc.isEmpty()) null else lowAcc.average().toFloat()
        )
    }
}
