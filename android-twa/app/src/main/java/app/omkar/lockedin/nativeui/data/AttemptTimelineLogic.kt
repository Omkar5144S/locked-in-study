package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PyqAttemptEntity

/**
 * Milestone F5: Attempt Timeline per question.
 * Sorts attempts chronologically and computes a plain-English summary when attempted > 2 times.
 */
object AttemptTimelineLogic {

    enum class SpeedBand { FAST, NORMAL, SLOW }

    data class TimelineRow(
        val timestampMs: Long,
        val durationMs: Long,
        val speedBand: SpeedBand,
        val correct: Boolean,
        val mistakeTag: String?
    )

    data class TimelineSummary(
        val questionId: String,
        val rows: List<TimelineRow>,
        val totalAttempts: Int,
        val wrongCount: Int,
        val lastCorrectAtMs: Long?,
        val headline: String?
    )

    fun speedBandFor(durationMs: Long): SpeedBand = when {
        durationMs <= 45_000L -> SpeedBand.FAST
        durationMs <= 120_000L -> SpeedBand.NORMAL
        else -> SpeedBand.SLOW
    }

    fun build(
        questionId: String,
        attempts: List<PyqAttemptEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): TimelineSummary {
        val sorted = attempts
            .filter { it.questionId == questionId }
            .sortedByDescending { it.timestampMs }
        val rows = sorted.map {
            TimelineRow(
                timestampMs = it.timestampMs,
                durationMs = it.timeMs,
                speedBand = speedBandFor(it.timeMs),
                correct = it.correct,
                mistakeTag = it.errorClass?.takeIf { t -> t.isNotBlank() }
            )
        }
        val wrongCount = rows.count { !it.correct }
        val lastCorrect = rows.firstOrNull { it.correct }?.timestampMs
        val headline = if (rows.size > 2 && wrongCount > 0) {
            val lastCorrectText = lastCorrect?.let { formatAge(nowMs - it) } ?: "never"
            "This question has beaten you $wrongCount times. Last correct: $lastCorrectText."
        } else {
            null
        }
        return TimelineSummary(
            questionId = questionId,
            rows = rows,
            totalAttempts = rows.size,
            wrongCount = wrongCount,
            lastCorrectAtMs = lastCorrect,
            headline = headline
        )
    }

    fun formatAge(ageMs: Long): String {
        val days = (ageMs.coerceAtLeast(0L) / (24L * 60L * 60L * 1000L)).toInt()
        return when {
            days == 0 -> "today"
            days == 1 -> "1 day ago"
            days < 7 -> "$days days ago"
            days < 14 -> "1 week ago"
            else -> "${days / 7} weeks ago"
        }
    }
}
