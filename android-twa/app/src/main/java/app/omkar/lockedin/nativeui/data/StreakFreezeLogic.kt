package app.omkar.lockedin.nativeui.data

import android.content.Context

/**
 * Milestone C15: streak freeze auto-earn / auto-consume.
 *
 * - After 7 consecutive clean days (no misses, no freezes used) silently bank 1 freeze.
 * - Max 2 freezes stored.
 * - Missing a day with a freeze available auto-consumes it; toast
 *   "Your shield saved your streak."
 * - Streak math itself is delegated to [RetentionLogic] recoveredDates path.
 */
object StreakFreezeLogic {
    const val PREFS_NAME = StudyHistoryStore.PREFS_NAME
    const val KEY_FREEZES_AVAILABLE = "streak_freezes_available"
    const val KEY_CLEAN_DAYS = "streak_freeze_clean_days"
    const val KEY_LAST_EVALUATED_DATE = "streak_freeze_last_date"
    const val KEY_FROZEN_DATES = "streak_freeze_frozen_dates"
    const val CLEAN_DAYS_TO_EARN = 7
    const val MAX_FREEZES = 2
    const val CONSUME_TOAST = "Your shield saved your streak."

    data class State(
        val available: Int = 0,
        val cleanDays: Int = 0,
        val lastEvaluatedDate: String = "",
        val frozenDates: Set<String> = emptySet()
    ) {
        fun normalized(): State = copy(
            available = available.coerceIn(0, MAX_FREEZES),
            cleanDays = cleanDays.coerceAtLeast(0)
        )
    }

    data class CleanDayResult(val state: State, val earnedFreeze: Boolean)

    /** Evaluates one day: clean day increments progress and silently banks at 7 (cap 2). */
    fun onCleanDay(state: State, dateKey: String): CleanDayResult {
        val s = state.normalized()
        if (s.lastEvaluatedDate == dateKey) return CleanDayResult(s, false)
        val nextClean = (s.cleanDays + 1).coerceAtMost(CLEAN_DAYS_TO_EARN)
        val canEarn = nextClean >= CLEAN_DAYS_TO_EARN && s.available < MAX_FREEZES
        val updated = if (canEarn) {
            s.copy(available = s.available + 1, cleanDays = 0, lastEvaluatedDate = dateKey)
        } else {
            s.copy(available = s.available, cleanDays = nextClean, lastEvaluatedDate = dateKey)
        }
        return CleanDayResult(updated.normalized(), canEarn)
    }

    /** A miss resets the clean-day counter; does not touch banked freezes. */
    fun onMissedDayWithoutFreeze(state: State, dateKey: String): State =
        state.normalized().copy(cleanDays = 0, lastEvaluatedDate = dateKey)

    data class MissedDayResult(val state: State, val consumed: Boolean, val toast: String?)

    /** Missing a day with a freeze available auto-consumes one freeze for that date. */
    fun onMissedDay(state: State, missedDateKey: String): MissedDayResult {
        val s = state.normalized()
        if (s.available <= 0) {
            return MissedDayResult(onMissedDayWithoutFreeze(s, missedDateKey), false, null)
        }
        if (missedDateKey in s.frozenDates) {
            return MissedDayResult(s.copy(lastEvaluatedDate = missedDateKey), false, null)
        }
        return MissedDayResult(
            state = s.copy(
                available = s.available - 1,
                cleanDays = 0,
                lastEvaluatedDate = missedDateKey,
                frozenDates = s.frozenDates + missedDateKey
            ),
            consumed = true,
            toast = CONSUME_TOAST
        )
    }

    /** Recovered dates feed into RetentionLogic.computeStreakWithRecovery. */
    fun recoveredDatesWithFreezes(base: Set<String>, state: State): Set<String> =
        base + state.frozenDates

    fun shieldLine(available: Int): String? {
        val safe = available.coerceIn(0, MAX_FREEZES)
        if (safe < 1) return null
        return if (safe == 1) "1 shield" else "$safe shields"
    }

    /** Milestone E4: visible shield progress line for TodayCommandCenter. */
    fun shieldProgressLine(available: Int, cleanDays: Int): String? {
        val safeAvail = available.coerceIn(0, MAX_FREEZES)
        val safeClean = cleanDays.coerceAtLeast(0)
        return when {
            safeAvail >= MAX_FREEZES -> "Max shields"
            safeAvail >= 1 -> "1 shield"
            safeClean in 1 until CLEAN_DAYS_TO_EARN -> "$safeClean/$CLEAN_DAYS_TO_EARN to shield"
            else -> null
        }
    }

    fun load(context: Context): State {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val frozen = p.getStringSet(KEY_FROZEN_DATES, emptySet()).orEmpty()
        return State(
            available = p.getInt(KEY_FREEZES_AVAILABLE, 0),
            cleanDays = p.getInt(KEY_CLEAN_DAYS, 0),
            lastEvaluatedDate = p.getString(KEY_LAST_EVALUATED_DATE, "").orEmpty(),
            frozenDates = frozen
        ).normalized()
    }

    fun save(context: Context, state: State) {
        val s = state.normalized()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt(KEY_FREEZES_AVAILABLE, s.available)
            .putInt(KEY_CLEAN_DAYS, s.cleanDays)
            .putString(KEY_LAST_EVALUATED_DATE, s.lastEvaluatedDate)
            .putStringSet(KEY_FROZEN_DATES, s.frozenDates)
            .apply()
    }

    /** Fire-and-forget helper for a clean study day. */
    fun recordCleanDay(context: Context, dateKey: String): CleanDayResult {
        val result = onCleanDay(load(context), dateKey)
        save(context, result.state)
        return result
    }

    /** Used on day rollover: auto-consume freeze for yesterday if it was missed. */
    fun recordMissedDay(context: Context, missedDateKey: String): MissedDayResult {
        val result = onMissedDay(load(context), missedDateKey)
        save(context, result.state)
        return result
    }
}
