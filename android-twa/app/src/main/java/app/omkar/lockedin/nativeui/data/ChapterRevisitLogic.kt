package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PyqAttemptEntity

/**
 * Milestone D2: Chapter Revisit Nudge.
 *
 * Finds chapters the student has practised before but has not touched for
 * [THRESHOLD_DAYS] days, oldest first, capped at [MAX_SUGGESTIONS].
 * Pure Kotlin: the caller loads [PyqAttemptEntity] rows off the main thread.
 */
data class RevisitSuggestion(
    val chapter: String,
    val subject: String,
    val daysAgo: Int,
    val lastTouchedMs: Long
)

object ChapterRevisitLogic {
    const val THRESHOLD_DAYS = 7
    const val MAX_SUGGESTIONS = 3

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val OMR_CHAPTER = "External / OMR"

    fun computeRevisitSuggestions(
        attempts: List<PyqAttemptEntity>,
        nowMs: Long,
        thresholdDays: Int = THRESHOLD_DAYS,
        limit: Int = MAX_SUGGESTIONS
    ): List<RevisitSuggestion> {
        if (attempts.isEmpty()) return emptyList()
        return attempts
            .asSequence()
            .filter { it.chapter.isNotBlank() && it.chapter != OMR_CHAPTER }
            .groupBy { it.subject to it.chapter }
            .mapNotNull { (key, rows) ->
                val lastTouched = rows.maxOf { it.timestampMs }
                val daysAgo = ((nowMs - lastTouched) / DAY_MS).toInt()
                if (daysAgo >= thresholdDays) {
                    RevisitSuggestion(
                        chapter = key.second,
                        subject = key.first,
                        daysAgo = daysAgo,
                        lastTouchedMs = lastTouched
                    )
                } else {
                    null
                }
            }
            .sortedWith(compareByDescending<RevisitSuggestion> { it.daysAgo }.thenBy { it.chapter })
            .take(limit)
            .toList()
    }
}
