package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONObject

/**
 * Milestone D6: 24h per-(chapter, subject) cache for AI explanations.
 * Small JSON in SharedPreferences; no Room migration needed.
 */
object ChapterExplainStore {
    private const val PREFS_NAME = "chapter_explain_cache_v1"
    private const val KEY_ENTRIES = "entries_json"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(context: Context, subject: String, chapter: String, nowMs: Long = System.currentTimeMillis()): String? {
        val entries = runCatching {
            JSONObject(prefs(context).getString(KEY_ENTRIES, "{}") ?: "{}")
        }.getOrElse { JSONObject() }
        val key = ExplainChapterLogic.cacheKey(subject, chapter)
        val entry = entries.optJSONObject(key) ?: return null
        val text = entry.optString("text").trim()
        val at = entry.optLong("at", 0L)
        return text.takeIf {
            it.isNotEmpty() && ExplainChapterLogic.isCacheFresh(at, nowMs)
        }
    }

    fun put(
        context: Context,
        subject: String,
        chapter: String,
        text: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        runCatching {
            val sp = prefs(context)
            val entries = JSONObject(sp.getString(KEY_ENTRIES, "{}") ?: "{}")
            entries.put(
                ExplainChapterLogic.cacheKey(subject, chapter),
                JSONObject().put("text", clean).put("at", nowMs)
            )
            sp.edit().putString(KEY_ENTRIES, entries.toString()).apply()
        }
    }
}
