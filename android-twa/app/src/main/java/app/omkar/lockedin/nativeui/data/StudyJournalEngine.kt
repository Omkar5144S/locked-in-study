package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PyqAttemptEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class JournalDaySummary(
    val dateKey: String,
    val label: String,
    val minutesFocused: Int,
    val sessionsCount: Int,
    val questionsAttempted: Int,
    val questionsCorrect: Int,
    val questionsWrong: Int,
    val weakestChapter: String?,
    val syllabusCompletionPct: Int?,
    val streakDays: Int
) {
    fun oneLineSummary(): String {
        val parts = mutableListOf<String>()
        parts += "$minutesFocused min"
        if (questionsAttempted > 0) {
            parts += "$questionsAttempted questions"
            parts += "$questionsWrong wrong"
        }
        if (!weakestChapter.isNullOrBlank()) {
            parts += "weak: $weakestChapter"
        }
        return "$label: ${parts.joinToString(" · ")}"
    }
}

/**
 * Pure JVM auto study journal builder (Milestone B5).
 * Read-only, zero user input — aggregates sessions and PYQ attempts into daily summaries.
 */
object StudyJournalEngine {

    fun dateKeyForTimestamp(timestampMs: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(timestampMs))
    }

    fun buildLastDays(
        dateKeysDesc: List<String>,
        dailyMinutes: Map<String, Int>,
        sessionCountsByDate: Map<String, Int>,
        attempts: List<PyqAttemptEntity>,
        syllabusCompletionPct: Float? = null,
        streakDays: Int = 0
    ): List<JournalDaySummary> {
        val attemptsByDate = attempts.groupBy { dateKeyForTimestamp(it.timestampMs) }
        val syllabusInt = syllabusCompletionPct?.toInt()

        return dateKeysDesc.mapIndexed { idx, dateKey ->
            val label = when (idx) {
                0 -> "Today"
                1 -> "Yesterday"
                else -> dateKey
            }
            val dayAttempts = attemptsByDate[dateKey].orEmpty()
            val attempted = dayAttempts.size
            val correct = dayAttempts.count { it.correct }
            val wrong = attempted - correct

            val weakest = dayAttempts
                .groupBy { it.chapter }
                .filterKeys { it.isNotBlank() }
                .mapValues { (_, list) ->
                    val c = list.count { it.correct }
                    val w = list.size - c
                    Pair(c.toDouble() / list.size.toDouble(), w)
                }
                .entries
                .sortedWith(compareBy<Map.Entry<String, Pair<Double, Int>>> { it.value.first }.thenByDescending { it.value.second })
                .firstOrNull()
                ?.takeIf { it.value.second > 0 }
                ?.key

            JournalDaySummary(
                dateKey = dateKey,
                label = label,
                minutesFocused = dailyMinutes[dateKey] ?: 0,
                sessionsCount = sessionCountsByDate[dateKey] ?: 0,
                questionsAttempted = attempted,
                questionsCorrect = correct,
                questionsWrong = wrong,
                weakestChapter = weakest,
                syllabusCompletionPct = if (idx == 0) syllabusInt else null,
                streakDays = if (idx == 0) streakDays else 0
            )
        }
    }
}
