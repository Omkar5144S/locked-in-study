package app.omkar.lockedin.nativeui.data

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.WeekFields

/**
 * Milestone D12: Focus Goal Sync.
 *
 * Weekly target in minutes (default 15h, range 5-40h) that auto-scales with
 * exam proximity. Stored in SharedPreferences; no Room migration.
 */
object FocusGoalLogic {
    const val DEFAULT_MINUTES = 15 * 60
    const val MIN_MINUTES = 5 * 60
    const val MAX_MINUTES = 40 * 60
    const val PREFS_KEY_MINUTES = "focus_goal_weekly_minutes"
    const val PREFS_KEY_MODE = "focus_goal_mode"
    const val MODE_ADAPTIVE = "adaptive"

    fun sanitizeTarget(minutes: Int): Int = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)

    /** <14 days: x1.2, 14..60: x1.1, >60 or unknown: x1.0. */
    fun effectiveTarget(baseMinutes: Int, daysToExam: Int?): Int {
        val base = sanitizeTarget(baseMinutes)
        val scale = when {
            daysToExam == null -> 1.0
            daysToExam < 14 -> 1.2
            daysToExam <= 60 -> 1.1
            else -> 1.0
        }
        return (base * scale).toInt()
    }

    fun progressPercent(studiedMinutes: Int, targetMinutes: Int): Int {
        if (targetMinutes <= 0) return 0
        return ((studiedMinutes.toFloat() / targetMinutes) * 100f).toInt().coerceIn(0, 100)
    }

    /** Sums minutes for the current ISO week (Mon-Sun) from dateKey -> minutes. */
    fun minutesThisWeek(dailyMinutes: Map<String, Int>, nowMs: Long): Int {
        val today = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate()
        val week = today.get(WeekFields.ISO.weekOfWeekBasedYear())
        val year = today.get(WeekFields.ISO.weekBasedYear())
        return dailyMinutes.entries.sumOf { (dateKey, minutes) ->
            val date = runCatching { java.time.LocalDate.parse(dateKey) }.getOrNull()
            if (date != null &&
                date.get(WeekFields.ISO.weekOfWeekBasedYear()) == week &&
                date.get(WeekFields.ISO.weekBasedYear()) == year
            ) {
                minutes
            } else {
                0
            }
        }
    }

    fun formatHours(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (m == 0) "${h}h" else "${h}h ${m}m"
    }
}
