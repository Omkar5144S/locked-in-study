package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Milestone D13: YouTube Split with Resume.
 *
 * Persists a small JSON list in SharedPreferences (survives app switch):
 * `youtube_resume_list` = [{url, title, chapter, subject, savedAtMs, lastPlayedMs}].
 */
data class YouTubeResumeEntry(
    val url: String,
    val title: String,
    val chapter: String,
    val subject: String,
    val savedAtMs: Long,
    val lastPlayedMs: Long
) {
    val timestampSec: Int get() = YouTubeResumeStorage.timestampOf(url)
}

object YouTubeResumeStorage {
    const val PREFS_NAME = "youtube_resume_v1"
    const val KEY_LIST = "youtube_resume_list"
    const val MAX_ENTRIES = 20

    fun watchUrl(videoId: String, second: Int? = null): String {
        val base = "https://www.youtube.com/watch?v=$videoId"
        return if (second == null || second < 0) base else withTimestamp(base, second)
    }

    /** Appends `t=<seconds>` respecting an existing query string. */
    fun withTimestamp(url: String, second: Int): String {
        val clean = url.trim()
        if (clean.isEmpty() || second < 0) return clean
        val withoutOldT = clean.replace(Regex("([?&])t=\\d+"), "$1").trimEnd('?', '&')
        val separator = if (withoutOldT.contains('?')) "&" else "?"
        return "$withoutOldT${separator}t=$second"
    }

    fun timestampOf(url: String): Int =
        Regex("[?&]t=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

    fun formatTimestamp(second: Int): String {
        val safe = second.coerceAtLeast(0)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    fun parseEntries(json: String?): List<YouTubeResumeEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val url = o.optString("url").trim()
                if (url.isEmpty()) return@mapNotNull null
                YouTubeResumeEntry(
                    url = url,
                    title = o.optString("title"),
                    chapter = o.optString("chapter"),
                    subject = o.optString("subject"),
                    savedAtMs = o.optLong("savedAtMs"),
                    lastPlayedMs = o.optLong("lastPlayedMs")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun serialize(entries: List<YouTubeResumeEntry>): String {
        val array = JSONArray()
        entries.forEach { e ->
            array.put(
                JSONObject()
                    .put("url", e.url)
                    .put("title", e.title)
                    .put("chapter", e.chapter)
                    .put("subject", e.subject)
                    .put("savedAtMs", e.savedAtMs)
                    .put("lastPlayedMs", e.lastPlayedMs)
            )
        }
        return array.toString()
    }

    /** Dedupes by URL, newest first, capped at [MAX_ENTRIES]. */
    fun upsert(existing: List<YouTubeResumeEntry>, entry: YouTubeResumeEntry): List<YouTubeResumeEntry> =
        (listOf(entry) + existing.filterNot { it.url == entry.url })
            .sortedByDescending { it.lastPlayedMs }
            .take(MAX_ENTRIES)

    fun list(context: Context): List<YouTubeResumeEntry> =
        parseEntries(prefs(context).getString(KEY_LIST, null))

    fun save(context: Context, entry: YouTubeResumeEntry) {
        val updated = upsert(list(context), entry)
        prefs(context).edit().putString(KEY_LIST, serialize(updated)).apply()
    }

    fun remove(context: Context, url: String) {
        val updated = list(context).filterNot { it.url == url }
        prefs(context).edit().putString(KEY_LIST, serialize(updated)).apply()
    }

    fun markPlayed(context: Context, url: String, nowMs: Long = System.currentTimeMillis()) {
        val entries = list(context)
            .map { if (it.url == url) it.copy(lastPlayedMs = nowMs) else it }
            .sortedByDescending { it.lastPlayedMs }
        prefs(context).edit().putString(KEY_LIST, serialize(entries)).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
