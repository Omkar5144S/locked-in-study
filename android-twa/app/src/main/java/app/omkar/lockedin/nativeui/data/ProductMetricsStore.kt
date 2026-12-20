/*
 * Local-only product funnel counters. No network, no upload, no analytics SDK.
 * Values are opt-in shareable text only; display lives in Admin Diagnostics.
 */
package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit

object ProductMetricsStore {
    const val PREFS_NAME = "lockedin_product_metrics_v1"

    enum class Event(val key: String, val label: String) {
        ONBOARDING_COMPLETE("onboarding_complete", "Onboarding completed"),
        CAPTURE("capture_used", "Capture used"),
        REVIEW_COMPLETE("review_complete", "Reviews completed"),
        FOCUS_COMPLETE("focus_complete", "Focus sessions finished"),
        SEARCH_SUCCESS("search_success", "Successful searches"),
        STREAK_DAY("streak_day", "Streak days kept")
    }

    data class Snapshot(val counts: Map<Event, Int>) {
        val total: Int get() = counts.values.sum()
    }

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun record(ctx: Context, event: Event) {
        val p = prefs(ctx)
        p.edit().putInt(event.key, p.getInt(event.key, 0) + 1).apply()
    }

    fun snapshot(ctx: Context): Snapshot {
        val p = prefs(ctx)
        return Snapshot(Event.entries.associateWith { p.getInt(it.key, 0) })
    }

    /** Opt-in text for the existing share sheet. Never called automatically. */
    fun shareText(ctx: Context): String = buildString {
        appendLine("LOCKED-IN study activity (local counters only)")
        snapshot(ctx).counts.forEach { (event, count) -> appendLine("${event.label}: $count") }
        appendLine("No data was uploaded.")
    }

    fun reset(ctx: Context) {
        prefs(ctx).edit { clear() }
    }
}
