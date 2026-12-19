package app.omkar.lockedin.nativeui.data

/**
 * Milestone D9: CBT wrong answers seed the same `pyq_wrong` revision deck as
 * Practice/Timed. Pure mapping so the skip/dedup rules are unit-testable.
 *
 * Skips unanswered, correct, unknown-bank and padded OMR / General rows.
 */
object CbtPyqSeedLogic {
    const val SOURCE_SCREEN = "CbtArena"

    fun wrongPairs(
        questions: List<CbtQuestionState>,
        bankById: Map<String, PyqQuestion>
    ): List<Pair<PyqQuestion, AttemptContext>> =
        questions
            .asSequence()
            .filter {
                it.questionId != null &&
                    it.selectedOption != null &&
                    it.isCorrect == false &&
                    !it.chapter.equals("External / OMR", true) &&
                    !it.chapter.equals("General", true)
            }
            .mapNotNull { q ->
                val question = bankById[q.questionId] ?: return@mapNotNull null
                question to AttemptContext(
                    timeMs = if (q.activeSeconds > 0) q.activeSeconds * 1000L else -1L,
                    errorClass = "CONCEPT",
                    sourceScreen = SOURCE_SCREEN
                )
            }
            .distinctBy { (question, _) -> question.id }
            .toList()
}
