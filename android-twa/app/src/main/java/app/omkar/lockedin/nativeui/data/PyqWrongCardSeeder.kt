package app.omkar.lockedin.nativeui.data

import android.content.Context

/**
 * Phase 4a: turns a wrong PYQ answer into a spaced-repetition card in the
 * `pyq_wrong` revision deck. Cards are deduped by question id, so a question
 * answered wrong several times yields one card.
 */
object PyqWrongCardSeeder {
    const val DECK_ID = "pyq_wrong"
    const val SOURCE_TYPE = "pyq_wrong"
    const val MAX_TEXT_LENGTH = 500

    fun cardFor(question: PyqQuestion, nowMs: Long = System.currentTimeMillis()): FlashcardItem {
        val options = question.opts.joinToString("\n") { "- $it" }
        val front = buildString {
            append(question.q.trim())
            if (options.isNotBlank()) append("\n\n").append(options)
        }.trim().take(MAX_TEXT_LENGTH)
        val answerText = question.opts.getOrNull(question.ans) ?: "?"
        val explanation = question.solution.trim()
        val back = buildString {
            append("Correct: ").append(answerText)
            if (explanation.isNotBlank()) append("\n\n").append(explanation)
        }.trim().take(MAX_TEXT_LENGTH)
        return FlashcardItem(
            id = "pyq_wrong_${question.id}",
            deckId = DECK_ID,
            subject = question.subject,
            front = front,
            back = back,
            sourceTag = "PYQ Wrong • ${question.exam}",
            dueAtMs = nowMs,
            sourceId = question.id,
            sourceType = SOURCE_TYPE
        )
    }

    /** Seeds only on a wrong answer; returns true when a new card was written. */
    fun seedForAttempt(context: Context, question: PyqQuestion, correct: Boolean): Boolean {
        if (correct) return false
        return RevisionDeckStore.addAutoCard(
            context = context,
            deckId = DECK_ID,
            card = cardFor(question),
            deckTitle = "PYQ Wrong Answers"
        )
    }
}
