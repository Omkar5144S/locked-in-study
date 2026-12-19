package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONArray

/**
 * Milestone C8: distraction parking lot — session-scoped scratchpad thoughts.
 * Stored in SP as `session_parking_lot_<sessionId>` = JSON array of strings.
 * Auto-saved on close (no save button).
 */
object ParkingLotLogic {
    const val PREFS_NAME = StudyHistoryStore.PREFS_NAME
    const val KEY_PREFIX = "session_parking_lot_"

    fun storeKey(sessionId: String): String = "$KEY_PREFIX$sessionId"

    fun parse(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i, "").trim().takeIf { it.isNotEmpty() } }
        }.getOrDefault(emptyList())
    }

    fun serialize(thoughts: List<String>): String {
        val arr = JSONArray()
        thoughts.map { it.trim() }.filter { it.isNotEmpty() }.forEach { arr.put(it) }
        return arr.toString()
    }

    /** Appends one thought (ignores blank); returns updated list. */
    fun addThought(existing: List<String>, thought: String): List<String> {
        val clean = thought.trim()
        if (clean.isEmpty()) return existing
        return existing + clean
    }

    fun summaryCard(thoughts: List<String>): String? =
        if (thoughts.isEmpty()) null else "You had ${thoughts.size} parked thought${if (thoughts.size == 1) "" else "s"} — review?"

    fun load(context: Context, sessionId: String): List<String> {
        if (sessionId.isBlank()) return emptyList()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(storeKey(sessionId), null)
        return parse(raw)
    }

    fun save(context: Context, sessionId: String, thoughts: List<String>) {
        if (sessionId.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(storeKey(sessionId), serialize(thoughts))
            .apply()
    }

    /** Auto-save entry point used by the sheet/field on close/change. */
    fun appendAndSave(context: Context, sessionId: String, draft: String): List<String> {
        val updated = addThought(load(context, sessionId), draft)
        save(context, sessionId, updated)
        return updated
    }

    fun discard(context: Context, sessionId: String): List<String> {
        save(context, sessionId, emptyList())
        return emptyList()
    }
}
