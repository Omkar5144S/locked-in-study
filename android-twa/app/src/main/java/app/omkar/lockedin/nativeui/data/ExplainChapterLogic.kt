package app.omkar.lockedin.nativeui.data

/**
 * Milestone D6: Explain My Weak Chapter (BYOK AI).
 *
 * Chapter-level prompt (different from the question-level Hint Ladder) and
 * the 24h cache rule so the same chapter is not re-asked all day.
 */
object ExplainChapterLogic {
    const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L

    fun prompt(chapter: String, subject: String): String {
        val cleanChapter = chapter.trim().ifBlank { "this chapter" }
        val cleanSubject = subject.trim().ifBlank { "JEE" }
        return "Explain $cleanChapter ($cleanSubject) for JEE in 5 bullet points. " +
            "Focus on concepts student keeps missing."
    }

    fun systemContext(studentContext: String): String =
        studentContext.trim().ifBlank { "Indian student preparing for JEE." }

    fun isCacheFresh(cachedAtMs: Long, nowMs: Long): Boolean =
        cachedAtMs > 0L && nowMs >= cachedAtMs && nowMs - cachedAtMs < CACHE_TTL_MS

    fun cacheKey(subject: String, chapter: String): String =
        "${subject.trim().lowercase()}|${chapter.trim().lowercase()}"
}
