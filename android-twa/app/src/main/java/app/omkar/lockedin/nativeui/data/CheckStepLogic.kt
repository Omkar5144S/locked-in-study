package app.omkar.lockedin.nativeui.data

/**
 * Milestone D7: Whiteboard Lasso -> Check My Step.
 *
 * OCR text is untrusted: only pass it to the AI when it looks like real
 * writing, never when it is garbled or empty.
 */
object CheckStepLogic {
    const val MIN_LETTERS = 3

    fun isUsableOcr(text: String): Boolean {
        val letters = text.count { it.isLetterOrDigit() }
        return letters >= MIN_LETTERS
    }

    fun prompt(roughWork: String): String =
        "The student's rough work: ${roughWork.trim()}. " +
            "Identify the exact step with an error. Show hint first, not the answer. If correct, say so."

    fun systemContext(studentContext: String): String =
        studentContext.trim().ifBlank { "Indian student preparing for JEE." }

    const val FALLBACK_OCR = "Couldn't read your writing — try again or use Hint Ladder"
}
