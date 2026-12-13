package app.omkar.lockedin.nativeui.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure exam countdown calculations with no Android framework dependencies for JVM unit testing.
 */
object ExamCountdownLogic {

    fun daysUntilExam(examDateKey: String, todayKey: String): Int? {
        val cleanExam = examDateKey.trim()
        val cleanToday = todayKey.trim()
        if (cleanExam.isEmpty() || cleanToday.isEmpty()) return null
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        return runCatching {
            val examDate = fmt.parse(cleanExam) ?: return null
            val todayDate = fmt.parse(cleanToday) ?: return null
            val diffMs = examDate.time - todayDate.time
            kotlin.math.round(diffMs.toDouble() / 86_400_000.0).toInt()
        }.getOrNull()
    }

    fun formatCountdownHeadline(daysLeft: Int?, examLabel: String): String {
        val label = examLabel.trim().ifBlank { "Exam" }
        return when {
            daysLeft == null -> "Set exam date in Settings"
            daysLeft > 1 -> "$daysLeft days to $label"
            daysLeft == 1 -> "1 day to $label"
            daysLeft == 0 -> "$label is today!"
            else -> "$label completed"
        }
    }

    fun formatTodayMinutes(minutes: Int): String =
        "${minutes.coerceAtLeast(0)}m studied today"

    fun nextMidnightTriggerMs(nowMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 1)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
