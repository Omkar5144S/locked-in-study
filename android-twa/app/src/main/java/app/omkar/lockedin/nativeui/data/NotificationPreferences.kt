package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit

/** Local notification toggles and quiet hours — no remote config, no upload. */
object NotificationPreferences {
    const val PREFS_NAME = "lockedin_notification_prefs_v1"
    private const val KEY_TODAY_THREE = "today_three_enabled"
    private const val KEY_QUIET_ENABLED = "quiet_hours_enabled"
    private const val KEY_QUIET_START = "quiet_start_hour"
    private const val KEY_QUIET_END = "quiet_end_hour"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isTodayThreeEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_TODAY_THREE, true)

    fun setTodayThreeEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_TODAY_THREE, enabled) }
    }

    fun setQuietHours(ctx: Context, startHour: Int, endHour: Int, enabled: Boolean) {
        prefs(ctx).edit()
            .putInt(KEY_QUIET_START, startHour.coerceIn(0, 23))
            .putInt(KEY_QUIET_END, endHour.coerceIn(0, 23))
            .putBoolean(KEY_QUIET_ENABLED, enabled)
            .apply()
    }

    fun quietHours(ctx: Context): TodaysThreeLogic.QuietHours? {
        val p = prefs(ctx)
        if (!p.getBoolean(KEY_QUIET_ENABLED, false)) return null
        return TodaysThreeLogic.QuietHours(
            p.getInt(KEY_QUIET_START, 22),
            p.getInt(KEY_QUIET_END, 6)
        )
    }
}
