package app.omkar.lockedin.nativeui.data

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.WeekFields

/**
 * Milestone D5: Smart Pattern Spotter.
 *
 * Aggregates flagged mistakes from the last 7 days by (subject, errorClass).
 * A pattern surfaces when the same tag repeats at least [THRESHOLD] times.
 * The weekly cache key makes the card show once per ISO week.
 */
data class PatternSuggestion(
    val subject: String,
    val chapter: String,
    val errorClass: MistakeErrorClass,
    val count: Int
)

object PatternSpotterLogic {
    const val THRESHOLD = 3
    const val WINDOW_DAYS = 7

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun computePattern(
        mistakes: List<FlaggedMistakeEntry>,
        nowMs: Long,
        threshold: Int = THRESHOLD
    ): PatternSuggestion? {
        val cutoff = nowMs - WINDOW_DAYS * DAY_MS
        return mistakes
            .asSequence()
            .filter { !it.isResolved && it.timestampMs in cutoff..nowMs }
            .groupBy { it.subject.trim().ifBlank { "General" } to it.errorClass }
            .map { (key, rows) ->
                PatternSuggestion(
                    subject = key.first,
                    chapter = "",
                    errorClass = key.second,
                    count = rows.size
                )
            }
            .filter { it.count >= threshold }
            .sortedWith(compareByDescending<PatternSuggestion> { it.count }.thenBy { it.subject })
            .firstOrNull()
    }

    fun weekOfYear(nowMs: Long): Int =
        Instant.ofEpochMilli(nowMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .get(WeekFields.ISO.weekOfWeekBasedYear())

    fun cacheKey(nowMs: Long): String = "pattern_spotter_week_${weekOfYear(nowMs)}"

    /** Null when this week's card was already dismissed. */
    fun shouldShow(
        mistakes: List<FlaggedMistakeEntry>,
        nowMs: Long,
        dismissedKeys: Set<String>
    ): PatternSuggestion? =
        if (cacheKey(nowMs) in dismissedKeys) null else computePattern(mistakes, nowMs)
}
