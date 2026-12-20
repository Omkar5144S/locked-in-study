package app.omkar.lockedin.nativeui.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Single source of truth for streak state across Rail, Insights, Calendar, Focus, and Today.
 *
 * Rule:
 * - `current` = consecutive active days ending today, OR ending yesterday if today is unlogged.
 * - Broken (0) if yesterday = 0 AND today = 0 AND neither is covered by a recovered/frozen date.
 * - `longest` = longest run of consecutive effective dates (active + recovered + frozen).
 */
data class StreakState(
    val current: Int = 0,
    val longest: Int = 0,
    val shields: Int = 0,
    val cleanDays: Int = 0,
    val studiedToday: Boolean = false
) {
    /** Copy for Insights / Today badge depending on today's activity and live streak. */
    fun statusLabel(): String = when {
        studiedToday -> "Studied today"
        current > 0 -> "Study today to extend"
        else -> "Study today to restart"
    }
}

object StreakStateProvider {

    fun compute(
        dailyMap: Map<String, Int>,
        today: String,
        recoveredDates: Set<String> = emptySet(),
        frozenDates: Set<String> = emptySet(),
        shields: Int = 0,
        cleanDays: Int = 0
    ): StreakState {
        val effective = HashSet<String>()
        for ((date, mins) in dailyMap) {
            if (mins > 0 && date <= today) effective.add(date)
        }
        for (d in recoveredDates) {
            if (d <= today) effective.add(d)
        }
        for (d in frozenDates) {
            if (d <= today) effective.add(d)
        }
        val studiedToday = today in effective
        val current = computeCurrent(effective, today)
        val longest = computeLongest(effective)
        return StreakState(
            current = current,
            longest = longest,
            shields = shields.coerceIn(0, StreakFreezeLogic.MAX_FREEZES),
            cleanDays = cleanDays.coerceAtLeast(0),
            studiedToday = studiedToday
        )
    }

    private fun computeCurrent(effective: Set<String>, today: String): Int {
        if (effective.isEmpty()) return 0
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val todayDate = runCatching { fmt.parse(today) }.getOrNull() ?: return 0
        val cal = Calendar.getInstance().apply { time = todayDate }
        if (today !in effective) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        var streak = 0
        while (true) {
            val key = fmt.format(cal.time)
            if (key in effective) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    private fun computeLongest(effective: Set<String>): Int {
        if (effective.isEmpty()) return 0
        val sorted = effective.sorted()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        var longest = 1
        var run = 1
        for (i in 1 until sorted.size) {
            val prev = runCatching { fmt.parse(sorted[i - 1]) }.getOrNull()
            val curr = runCatching { fmt.parse(sorted[i]) }.getOrNull()
            if (prev != null && curr != null) {
                val cal = Calendar.getInstance().apply {
                    time = prev
                    add(Calendar.DAY_OF_YEAR, 1)
                }
                if (fmt.format(cal.time) == sorted[i]) {
                    run++
                    if (run > longest) longest = run
                } else {
                    run = 1
                }
            }
        }
        return longest
    }

    fun load(
        ctx: Context,
        dailyMap: Map<String, Int> = StudyHistoryStore.getDailyMinutesMap(ctx),
        today: String = StudyHistoryStore.todayKey()
    ): StreakState {
        val freeze = StreakFreezeLogic.load(ctx)
        val recovered = StudyHistoryStore.getRecoveredDates(ctx)
        return compute(
            dailyMap = dailyMap,
            today = today,
            recoveredDates = recovered,
            frozenDates = freeze.frozenDates,
            shields = freeze.available,
            cleanDays = freeze.cleanDays
        )
    }
}
