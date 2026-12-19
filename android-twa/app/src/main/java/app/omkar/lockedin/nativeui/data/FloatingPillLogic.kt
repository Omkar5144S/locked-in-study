package app.omkar.lockedin.nativeui.data

/** Milestone C14: 1-tap floating action pill on Focus (and optionally Practice/Notebook). */
object FloatingPillLogic {
    enum class PillAction(val label: String) {
        EXPLAIN_STEP("Explain Step"),
        MAKE_CARD("Make Card"),
        QUIZ_ME("Quiz Me"),
        DUMP_THOUGHT("Dump Thought")
    }

    enum class PillScreen { FOCUS, PRACTICE, NOTEBOOK }

    /**
     * With BYOK key: all four actions. No key: only Dump Thought (no AI dependency).
     * Practice/Notebook omit actions that only make sense on Focus unless applicable.
     */
    fun actionsFor(hasByokKey: Boolean, screen: PillScreen = PillScreen.FOCUS): List<PillAction> =
        if (!hasByokKey) listOf(PillAction.DUMP_THOUGHT)
        else when (screen) {
            PillScreen.FOCUS -> listOf(
                PillAction.EXPLAIN_STEP,
                PillAction.MAKE_CARD,
                PillAction.QUIZ_ME,
                PillAction.DUMP_THOUGHT
            )
            PillScreen.PRACTICE -> listOf(
                PillAction.EXPLAIN_STEP,
                PillAction.MAKE_CARD,
                PillAction.QUIZ_ME,
                PillAction.DUMP_THOUGHT
            )
            PillScreen.NOTEBOOK -> listOf(
                PillAction.EXPLAIN_STEP,
                PillAction.MAKE_CARD,
                PillAction.DUMP_THOUGHT
            )
        }

    data class PillState(val expanded: Boolean = false)

    fun toggle(state: PillState): PillState = state.copy(expanded = !state.expanded)
    fun collapse(state: PillState): PillState = state.copy(expanded = false)

    /** Prompt for the Explain Step action, grounded in current chapter/context. */
    fun explainPrompt(chapter: String?, studentContextJson: String, screen: PillScreen): String {
        val chapterPart = chapter?.takeIf { it.isNotBlank() } ?: "my weak chapter"
        return when (screen) {
            PillScreen.NOTEBOOK -> "Explain the selected step in detail. Current chapter/context: $chapterPart"
            else -> "Explain my weak chapter ($chapterPart) with one worked example."
        }
    }

    fun quizPrompt(chapter: String?, studentContextJson: String): String {
        val chapterPart = chapter?.takeIf { it.isNotBlank() } ?: "my weak chapter"
        return "Create 3 MCQs on $chapterPart. Format: question, 4 options (A-D), answer, short explanation."
    }

    fun makeCardPrompt(selectedText: String?, chapter: String?): String =
        "Draft one flashcard (front/back) for: ${selectedText?.takeIf { it.isNotBlank() } ?: chapter?.takeIf { it.isNotBlank() } ?: "my weak chapter"}."
}
