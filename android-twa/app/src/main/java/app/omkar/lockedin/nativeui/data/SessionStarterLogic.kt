package app.omkar.lockedin.nativeui.data

/**
 * Milestone D8: Session Starter.
 *
 * AI suggestion when a BYOK key exists; deterministic local fallback otherwise.
 * Local rule: weakest chapter first, avoid the most recently studied subject.
 */
data class StarterSuggestion(
    val focusChapter: String,
    val focusSubject: String,
    val avoidChapter: String,
    val reasoning: String
)

data class ChapterWeakness(
    val chapter: String,
    val subject: String,
    val accuracyPercent: Int
)

object SessionStarterLogic {

    fun prompt(): String =
        "Suggest what this JEE student should study right now. " +
            "Reply in exactly four lines: " +
            "FOCUS_SUBJECT: <subject>\n" +
            "FOCUS_CHAPTER: <chapter>\n" +
            "AVOID_CHAPTER: <chapter>\n" +
            "REASONING: <one short sentence>"

    fun systemContext(studentContext: String): String =
        studentContext.trim().ifBlank { "Indian student preparing for JEE." }

    /** Robust line parser; null when the model did not return a focus chapter. */
    fun parse(text: String): StarterSuggestion? {
        fun field(name: String): String =
            text.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.startsWith(name, ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                .orEmpty()

        val focusChapter = field("FOCUS_CHAPTER")
        if (focusChapter.isBlank()) return null
        return StarterSuggestion(
            focusChapter = focusChapter,
            focusSubject = field("FOCUS_SUBJECT").ifBlank { "General" },
            avoidChapter = field("AVOID_CHAPTER"),
            reasoning = field("REASONING")
        )
    }

    fun localFallback(
        weakChapters: List<ChapterWeakness>,
        subjectRecencyDays: Map<String, Int> = emptyMap()
    ): StarterSuggestion {
        if (weakChapters.isEmpty()) {
            return StarterSuggestion(
                focusChapter = "",
                focusSubject = "General",
                avoidChapter = "",
                reasoning = "Pick any subject and start a 25-minute session."
            )
        }
        val weakest = weakChapters.minWith(compareBy({ it.accuracyPercent }, { it.chapter }))
        val avoid = weakChapters
            .filter { it.chapter != weakest.chapter }
            .minWithOrNull(compareBy { subjectRecencyDays[it.subject] ?: Int.MAX_VALUE })
        return StarterSuggestion(
            focusChapter = weakest.chapter,
            focusSubject = weakest.subject,
            avoidChapter = avoid?.chapter.orEmpty(),
            reasoning = "Weakest chapter first; skip the most recently studied subject."
        )
    }
}
