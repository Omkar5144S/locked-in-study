package app.omkar.lockedin.nativeui.data

/**
 * Milestone E9: concise post-session auto-summary shown once per session end.
 */
object DebriefLogic {
    fun buildSummary(
        minutes: Int,
        questionsSolved: Int,
        wrongCount: Int,
        weakChapter: String?
    ): String {
        val parts = mutableListOf(
            "${minutes.coerceAtLeast(0)} min",
            "${questionsSolved.coerceAtLeast(0)} Qs",
            "${wrongCount.coerceAtLeast(0)} wrong"
        )
        val weak = weakChapter?.trim()?.takeIf { it.isNotEmpty() }
        if (weak != null) parts.add("weak: $weak")
        return parts.joinToString(" · ")
    }
}
