package app.omkar.lockedin.nativeui.ui.rooms

import android.content.Context
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.core.content.edit

/** Local safety brake for Firestore REST traffic. Counters are device-local, not project-wide quotas. */
class FirestoreQuotaGuard(context: Context) {
    companion object {
        const val READ_CAP = 12_000
        const val WRITE_CAP = 4_000
        const val SAVED_MESSAGE = "Daily cloud budget saved • P2P & Offline active"
        private const val PREFS = "lockedin_firestore_daily_budget"
        private const val KEY_DAY = "day_pt"
        private const val KEY_READS = "reads"
        private const val KEY_WRITES = "writes"
        private const val KEY_COOLDOWN_UNTIL_MS = "cooldown_until_ms"
        private val dayFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.of("America/Los_Angeles"))
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun tripRemoteCooldown(durationMs: Long = 120_000L, nowMs: Long = System.currentTimeMillis()) {
        val until = nowMs + durationMs.coerceIn(15_000L, 600_000L)
        prefs.edit { putLong(KEY_COOLDOWN_UNTIL_MS, until) }
    }

    @Synchronized
    fun isCooldownActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        return prefs.getLong(KEY_COOLDOWN_UNTIL_MS, 0L) > nowMs
    }

    @Synchronized
    fun tryConsume(isRead: Boolean, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isCooldownActive(nowMs)) return false
        val today = dayFormatter.format(Instant.ofEpochMilli(nowMs))
        if (prefs.getString(KEY_DAY, null) != today) {
            prefs.edit { putString(KEY_DAY, today); putInt(KEY_READS, 0); putInt(KEY_WRITES, 0) }
        }
        val key = if (isRead) KEY_READS else KEY_WRITES
        val cap = if (isRead) READ_CAP else WRITE_CAP
        val used = prefs.getInt(key, 0)
        if (used >= cap) return false
        prefs.edit { putInt(key, used + 1) }
        return true
    }

    fun status(nowMs: Long = System.currentTimeMillis()): String {
        if (isCooldownActive(nowMs)) return SAVED_MESSAGE
        val today = dayFormatter.format(Instant.ofEpochMilli(nowMs))
        if (prefs.getString(KEY_DAY, null) != today) return "Cloud budget available"
        return if (prefs.getInt(KEY_READS, 0) >= READ_CAP || prefs.getInt(KEY_WRITES, 0) >= WRITE_CAP) SAVED_MESSAGE
        else "Cloud budget available"
    }
}
