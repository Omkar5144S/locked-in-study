package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Milestone E11: Adaptive Hint Ladder v2.
 * Learns per-question escalation history so repeated L1->L2 or L1->L2->L3 jumps
 * skip unneeded levels on the next attempt and reuse cached hints.
 */
object HintEscalationLogic {
    const val PREFS_NAME = StudyHistoryStore.PREFS_NAME
    const val KEY_HISTORY = "hint_escalation_history"

    data class Entry(
        val level1ShownAt: Long = 0L,
        val level2ShownAt: Long = 0L,
        val level3ShownAt: Long = 0L,
        val escalatedFrom: Set<String> = emptySet()
    )

    fun recordShown(
        history: Map<String, Entry>,
        questionId: String,
        level: HintLadderLogic.Level,
        nowMs: Long = System.currentTimeMillis()
    ): Map<String, Entry> {
        val prev = history[questionId] ?: Entry()
        val updated = when (level) {
            HintLadderLogic.Level.L1 -> prev.copy(level1ShownAt = nowMs)
            HintLadderLogic.Level.L2 -> prev.copy(level2ShownAt = nowMs)
            HintLadderLogic.Level.L3 -> prev.copy(level3ShownAt = nowMs)
        }
        return history + (questionId to updated)
    }

    fun recordEscalation(
        history: Map<String, Entry>,
        questionId: String,
        fromLevel: HintLadderLogic.Level
    ): Map<String, Entry> {
        val prev = history[questionId] ?: Entry()
        val updated = prev.copy(escalatedFrom = prev.escalatedFrom + fromLevel.name)
        return history + (questionId to updated)
    }

    fun initialLevel(
        history: Map<String, Entry>,
        questionId: String
    ): HintLadderLogic.Level {
        val escalated = history[questionId]?.escalatedFrom.orEmpty()
        return when {
            "L1" in escalated && "L2" in escalated -> HintLadderLogic.Level.L3
            "L1" in escalated -> HintLadderLogic.Level.L2
            else -> HintLadderLogic.Level.L1
        }
    }

    fun skipNote(level: HintLadderLogic.Level): String? = when (level) {
        HintLadderLogic.Level.L2 -> "Skipped L1 — you needed L2 last time"
        HintLadderLogic.Level.L3 -> "Skipped L1–L2 — you needed L3 last time"
        HintLadderLogic.Level.L1 -> null
    }

    fun toJson(history: Map<String, Entry>): String {
        val root = JSONObject()
        history.forEach { (qId, entry) ->
            val obj = JSONObject()
            obj.put("level1_shown_at", entry.level1ShownAt)
            obj.put("level2_shown_at", entry.level2ShownAt)
            obj.put("level3_shown_at", entry.level3ShownAt)
            val arr = JSONArray()
            entry.escalatedFrom.sorted().forEach { arr.put(it) }
            obj.put("escalated_from", arr)
            root.put(qId, obj)
        }
        return root.toString()
    }

    fun fromJson(raw: String?): Map<String, Entry> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val map = linkedMapOf<String, Entry>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val qId = keys.next()
                val obj = root.optJSONObject(qId) ?: continue
                val arr = obj.optJSONArray("escalated_from")
                val escalated = buildSet {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                map[qId] = Entry(
                    level1ShownAt = obj.optLong("level1_shown_at", 0L),
                    level2ShownAt = obj.optLong("level2_shown_at", 0L),
                    level3ShownAt = obj.optLong("level3_shown_at", 0L),
                    escalatedFrom = escalated
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun load(context: Context): Map<String, Entry> =
        fromJson(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_HISTORY, null))

    fun save(context: Context, history: Map<String, Entry>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY, toJson(history))
            .apply()
    }
}
