package app.omkar.lockedin.nativeui.data

import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONObject

data class ConceptOfTheDayEntry(
    val dateKey: String,
    val subject: String,
    val chapter: String,
    val title: String,
    val summary: String,
    val practiceQuestionId: String? = null,
    val sourceType: String = ConceptOfTheDay.SOURCE_TYPE
)

/**
 * Pure engine for O20: deterministic daily concept rotation, per-day cache, and offline fallback.
 */
object ConceptOfTheDay {

    const val SOURCE_TYPE = "CONCEPT_DAY"
    const val PREF_PREFIX = "concept_of_day_"

    fun cacheKey(dateKey: String): String = "$PREF_PREFIX$dateKey"

    fun pickChapterIndex(dayOfYear: Int, chapterCount: Int): Int {
        if (chapterCount <= 0) return -1
        return ((dayOfYear - 1).coerceAtLeast(0)) % chapterCount
    }

    fun buildFallback(
        dateKey: String,
        dayOfYear: Int,
        chapters: List<Pair<String, String>>,
        practiceQuestionId: String? = null
    ): ConceptOfTheDayEntry {
        val idx = pickChapterIndex(dayOfYear, chapters.size)
        val (subject, chapter) = if (idx >= 0) chapters[idx] else ("Physics" to "Kinematics")
        return ConceptOfTheDayEntry(
            dateKey = dateKey,
            subject = subject,
            chapter = chapter,
            title = chapter,
            summary = "Key $subject concept from $chapter. Review core formulas and solve one quick MCQ.",
            practiceQuestionId = practiceQuestionId
        )
    }

    fun loadCached(prefs: SharedPreferences, dateKey: String): ConceptOfTheDayEntry? {
        val raw = prefs.getString(cacheKey(dateKey), null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            ConceptOfTheDayEntry(
                dateKey = o.getString("dateKey"),
                subject = o.getString("subject"),
                chapter = o.getString("chapter"),
                title = o.getString("title"),
                summary = o.getString("summary"),
                practiceQuestionId = o.optString("practiceQuestionId").takeIf { it.isNotBlank() },
                sourceType = o.optString("sourceType", SOURCE_TYPE)
            )
        }.getOrNull()
    }

    fun saveCached(prefs: SharedPreferences, entry: ConceptOfTheDayEntry) {
        val json = JSONObject()
            .put("dateKey", entry.dateKey)
            .put("subject", entry.subject)
            .put("chapter", entry.chapter)
            .put("title", entry.title)
            .put("summary", entry.summary)
            .put("practiceQuestionId", entry.practiceQuestionId.orEmpty())
            .put("sourceType", entry.sourceType)
            .toString()
        prefs.edit { putString(cacheKey(entry.dateKey), json) }
    }

    fun toFlashcardPair(entry: ConceptOfTheDayEntry): Pair<String, String> =
        entry.chapter to (entry.summary.ifBlank { "Learn more in Notes" })
}
