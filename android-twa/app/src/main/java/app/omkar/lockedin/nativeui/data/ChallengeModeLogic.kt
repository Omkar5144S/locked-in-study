package app.omkar.lockedin.nativeui.data

/**
 * Milestone F6: Practice Challenge Mode.
 * Timed exploration mode (30s/question) with NO Room persistence, NO streak impact,
 * and NO auto-seeding into the pyq_wrong deck.
 */
object ChallengeModeLogic {

    const val MODE_NAME = "CHALLENGE"
    const val DEFAULT_SECONDS_PER_QUESTION = 30
    const val BANNER_COPY = "Practice challenge — for exploration only"

    data class ChallengeResult(
        val questionId: String,
        val selectedOption: Int,
        val correctOption: Int,
        val isCorrect: Boolean,
        val elapsedMs: Long,
        val persistedToStats: Boolean = false,
        val seededToWrongDeck: Boolean = false,
        val affectsStreak: Boolean = false
    )

    fun evaluate(
        questionId: String,
        selectedOption: Int,
        correctOption: Int,
        elapsedMs: Long
    ): ChallengeResult = ChallengeResult(
        questionId = questionId,
        selectedOption = selectedOption,
        correctOption = correctOption,
        isCorrect = selectedOption == correctOption,
        elapsedMs = elapsedMs.coerceAtLeast(0L),
        persistedToStats = false,
        seededToWrongDeck = false,
        affectsStreak = false
    )
}
