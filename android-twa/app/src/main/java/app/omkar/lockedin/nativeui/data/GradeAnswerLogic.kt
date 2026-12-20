package app.omkar.lockedin.nativeui.data

/**
 * Milestone E8: AI-graded written answer + offline keyword-overlap fallback.
 */
object GradeAnswerLogic {
    data class GradeResult(val score: Int, val feedback: String, val usedFallback: Boolean)

    fun prompt(question: String, solution: String, userAnswer: String): String =
        "Question: ${question.trim()}. Correct answer: ${solution.trim()}. " +
            "Student's explanation: ${userAnswer.trim()}. " +
            "Grade 1-5 (1=wrong reasoning, 5=perfect). " +
            "Give 2-line feedback on what's missing. Rubric in mind: accuracy, reasoning chain, clarity."

    fun localFallbackGrade(solution: String, userAnswer: String): GradeResult {
        val stop = setOf("the", "and", "for", "with", "that", "this", "from", "into", "then", "thus", "are", "was")
        val solWords = tokenize(solution, stop)
        val usrWords = tokenize(userAnswer, stop)
        if (solWords.isEmpty()) {
            val score = if (userAnswer.trim().length >= 10) 3 else 1
            return GradeResult(score, "Could not compare against solution text.\nCheck your reasoning steps manually.", true)
        }
        val matched = solWords.intersect(usrWords)
        val missing = solWords.minus(usrWords)
        val ratio = matched.size.toDouble() / solWords.size.toDouble()
        val score = when {
            ratio >= 0.75 -> 5
            ratio >= 0.55 -> 4
            ratio >= 0.35 -> 3
            ratio >= 0.15 -> 2
            else -> 1
        }
        val mentioned = matched.take(3).joinToString(", ").ifBlank { "none" }
        val omitted = missing.take(3).joinToString(", ").ifBlank { "none" }
        return GradeResult(
            score = score,
            feedback = "Mentioned: $mentioned.\nMissing: $omitted.",
            usedFallback = true
        )
    }

    private fun tokenize(text: String, stop: Set<String>): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in stop }
            .toSet()
}
