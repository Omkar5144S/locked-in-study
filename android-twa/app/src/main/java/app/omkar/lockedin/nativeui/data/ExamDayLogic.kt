package app.omkar.lockedin.nativeui.data

/**
 * Milestone F2: Exam Day Companion.
 * Transforms TodayCommandCenter when daysToExam == 0 (no new content, breathing + formulas)
 * and renders a lighter post-exam feedback week for daysToExam in -7..-1.
 */
object ExamDayLogic {

    enum class DayState {
        NORMAL,
        EXAM_DAY,
        POST_EXAM_WEEK
    }

    const val BREATHING_MINUTES = 5
    const val HEADLINE_EXAM_DAY = "EXAM DAY"
    const val HEADLINE_POST_EXAM = "Post-exam week"
    const val RULE_NO_NEW_CONTENT = "No new content today — trust your prep."
    const val PROMPT_FEEDBACK = "How did it go?"

    fun isExamDay(daysToExam: Int?): Boolean = daysToExam == 0

    fun isPostExamWeek(daysToExam: Int?): Boolean = daysToExam != null && daysToExam in -7..-1

    fun modeFor(daysToExam: Int?): DayState = when {
        isExamDay(daysToExam) -> DayState.EXAM_DAY
        isPostExamWeek(daysToExam) -> DayState.POST_EXAM_WEEK
        else -> DayState.NORMAL
    }

    fun shouldShowNewContent(daysToExam: Int?): Boolean = !isExamDay(daysToExam)

    fun feedbackPrefKey(examId: String): String =
        "exam_feedback_${examId.trim().ifBlank { "default" }}"

    fun clampRating(rating: Int): Int = rating.coerceIn(1, 5)
}
