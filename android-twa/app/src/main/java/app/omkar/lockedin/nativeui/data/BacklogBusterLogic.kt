package app.omkar.lockedin.nativeui.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.WeekFields

/**
 * Milestone D11: Backlog Buster Sunday card.
 *
 * Shows the three weakest chapters (accuracy < 60%) on Sundays, dismissible
 * once per ISO week via an SP flag.
 */
object BacklogBusterLogic {
    const val MAX_ACCURACY = 60
    const val LIMIT = 3
    const val DISMISS_PREFIX = "backlog_buster_dismissed_"

    fun isSunday(nowMs: Long): Boolean =
        Instant.ofEpochMilli(nowMs)
            .atZone(ZoneId.systemDefault())
            .dayOfWeek == DayOfWeek.SUNDAY

    fun weakestThree(
        accuracies: List<PyqChapterAccuracy>,
        maxAccuracy: Int = MAX_ACCURACY,
        limit: Int = LIMIT
    ): List<PyqChapterAccuracy> =
        accuracies
            .filter { it.accuracyPercent < maxAccuracy && it.attempted > 0 }
            .sortedWith(compareBy({ it.accuracyPercent }, { it.subject }, { it.chapter }))
            .take(limit)

    fun weekOfYear(nowMs: Long): Int =
        Instant.ofEpochMilli(nowMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .get(WeekFields.ISO.weekOfWeekBasedYear())

    fun dismissKey(nowMs: Long): String = "$DISMISS_PREFIX${weekOfYear(nowMs)}"

    /** Empty unless it is Sunday, the week is not dismissed, and weak chapters exist. */
    fun shouldShow(
        nowMs: Long,
        accuracies: List<PyqChapterAccuracy>,
        dismissedKeys: Set<String>
    ): List<PyqChapterAccuracy> {
        if (!isSunday(nowMs)) return emptyList()
        if (dismissKey(nowMs) in dismissedKeys) return emptyList()
        return weakestThree(accuracies)
    }
}
