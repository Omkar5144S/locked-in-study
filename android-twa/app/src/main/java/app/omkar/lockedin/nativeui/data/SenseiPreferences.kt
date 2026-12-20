package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

enum class SenseiFrequency(val key: String, val label: String) {
    DAILY("daily", "Daily"),
    WEEKLY("weekly", "Weekly"),
    OFF("off", "Off");

    companion object {
        fun fromKey(raw: String?): SenseiFrequency =
            entries.firstOrNull { it.key == raw } ?: DAILY
    }
}

data class SenseiSettings(
    val weeklyPlanEnabled: Boolean = true,
    val patternsEnabled: Boolean = true,
    val examNudgesEnabled: Boolean = true,
    val dailyDigestEnabled: Boolean = true,
    val richNotificationsEnabled: Boolean = true,
    val frequency: SenseiFrequency = SenseiFrequency.DAILY
)

object SenseiPreferences {
    const val PREFS_NAME = "lockedin_sensei_v1"

    private const val KEY_WEEKLY_PLAN = "sensei_weekly_plan_enabled"
    private const val KEY_PATTERNS = "sensei_patterns_enabled"
    private const val KEY_EXAM_NUDGES = "sensei_exam_nudges_enabled"
    private const val KEY_DAILY_DIGEST = "sensei_daily_digest_enabled"
    private const val KEY_RICH_NOTIFICATIONS = "sensei_rich_notifications_enabled"
    private const val KEY_FREQUENCY = "sensei_frequency"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): SenseiSettings {
        val p = prefs(context)
        return SenseiSettings(
            weeklyPlanEnabled = p.getBoolean(KEY_WEEKLY_PLAN, true),
            patternsEnabled = p.getBoolean(KEY_PATTERNS, true),
            examNudgesEnabled = p.getBoolean(KEY_EXAM_NUDGES, true),
            dailyDigestEnabled = p.getBoolean(KEY_DAILY_DIGEST, true),
            richNotificationsEnabled = p.getBoolean(KEY_RICH_NOTIFICATIONS, true),
            frequency = SenseiFrequency.fromKey(p.getString(KEY_FREQUENCY, SenseiFrequency.DAILY.key))
        )
    }

    fun update(context: Context, settings: SenseiSettings) {
        prefs(context).edit {
            putBoolean(KEY_WEEKLY_PLAN, settings.weeklyPlanEnabled)
            putBoolean(KEY_PATTERNS, settings.patternsEnabled)
            putBoolean(KEY_EXAM_NUDGES, settings.examNudgesEnabled)
            putBoolean(KEY_DAILY_DIGEST, settings.dailyDigestEnabled)
            putBoolean(KEY_RICH_NOTIFICATIONS, settings.richNotificationsEnabled)
            putString(KEY_FREQUENCY, settings.frequency.key)
        }
    }

    fun isDailyDigestEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DAILY_DIGEST, true)

    fun isRichNotificationsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_RICH_NOTIFICATIONS, true)

    fun isExamNudgesEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_EXAM_NUDGES, true)

    /** Clears all generated weekly plans, pattern dismissals, and exam nudge flags. */
    fun resetSenseiState(context: Context) {
        val p = prefs(context)
        val keysToRemove = p.all.keys.filter { key ->
            key.startsWith("weekly_plan_") ||
                key.startsWith("pattern_dismissed_") ||
                key.startsWith("pattern_cached_") ||
                key.startsWith("exam_nudge_")
        }
        p.edit {
            keysToRemove.forEach { remove(it) }
        }
    }
}
