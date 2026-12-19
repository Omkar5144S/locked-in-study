package app.omkar.lockedin.nativeui.data

/** Milestone C6: smart last-session resume chip (pure logic, SP dismissal). */
object LastSessionResumeLogic {
    const val PREFS_NAME = StudyHistoryStore.PREFS_NAME
    const val KEY_LAST_MODE = "last_session_mode"
    const val KEY_LAST_MINUTES = "last_session_minutes"
    const val KEY_LAST_SUBJECT = "last_session_subject"

    data class LastSession(
        val subject: String,
        val minutes: Int,
        val mode: String = "",
        val timestampMs: Long = 0L
    )

    data class Chip(
        val label: String,
        val subject: String,
        val minutes: Int,
        val inProgress: Boolean
    )

    data class Prefill(val subject: String, val minutes: Int)

    fun dismissKey(dateKey: String): String = "last_session_chip_dismissed_$dateKey"

    fun isDismissedToday(context: android.content.Context, dateKey: String): Boolean =
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getBoolean(dismissKey(dateKey), false)

    fun dismissForToday(context: android.content.Context, dateKey: String) {
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(dismissKey(dateKey), true).apply()
    }

    fun formatChip(last: LastSession?, inProgress: Boolean): Chip? {
        if (inProgress && last != null) {
            val subject = last.subject.trim().ifBlank { "General" }
            return Chip("Resume (in progress) · $subject", subject, last.minutes, true)
        }
        if (last == null) return null
        val subject = last.subject.trim().ifBlank { "General" }
        if (last.minutes <= 0) return null
        return Chip("Resume · $subject · ${last.minutes}m", subject, last.minutes, false)
    }

    fun chipFor(
        last: LastSession?,
        inProgress: Boolean,
        dismissedToday: Boolean
    ): Chip? = if (dismissedToday) null else formatChip(last, inProgress)

    /** Tap -> prefill subject/minutes before starting a session. */
    fun prefill(chip: Chip): Prefill {
        val minutes = chip.minutes.coerceIn(5, 180)
        return Prefill(subject = chip.subject, minutes = minutes)
    }

    /** Latest session across daily history map (dateKey -> sessions). */
    fun lastFromHistory(history: Map<String, List<StudySessionRecord>>): LastSession? {
        val latest = history.values.flatten()
            .filter { it.minutes > 0 }
            .maxByOrNull { it.timestampMs }
            ?: return null
        return LastSession(
            subject = latest.subject.trim().ifBlank { "General" },
            minutes = latest.minutes,
            mode = latest.mode,
            timestampMs = latest.timestampMs
        )
    }

    fun saveLast(context: android.content.Context, session: LastSession) {
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_SUBJECT, session.subject)
            .putInt(KEY_LAST_MINUTES, session.minutes)
            .putString(KEY_LAST_MODE, session.mode)
            .apply()
    }

    fun readLast(context: android.content.Context): LastSession? {
        val p = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val subject = p.getString(KEY_LAST_SUBJECT, "")?.trim().orEmpty()
        val minutes = p.getInt(KEY_LAST_MINUTES, 0)
        if (subject.isEmpty() || minutes <= 0) return null
        return LastSession(subject, minutes, p.getString(KEY_LAST_MODE, "").orEmpty())
    }
}
