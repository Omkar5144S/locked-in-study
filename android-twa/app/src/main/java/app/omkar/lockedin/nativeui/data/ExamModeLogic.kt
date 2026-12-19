package app.omkar.lockedin.nativeui.data

/**
 * Milestone D1: Exam Mode auto-degrade.
 * Active when an exam date is set and daysToExam is 0..13.
 * Inactive at 14+, when no exam is set, or after the exam date has passed.
 */
object ExamModeLogic {
    const val EXAM_MODE_THRESHOLD_DAYS = 14
    const val MOCK_REMINDER_COOLDOWN_MS = 24L * 60L * 60L * 1000L
    const val HIDDEN_SOCIAL_ROUTE = "rooms"

    fun isExamModeActive(daysToExam: Int?): Boolean =
        daysToExam != null && daysToExam in 0 until EXAM_MODE_THRESHOLD_DAYS

    /** True when no mock has been taken in the last 24h. */
    fun shouldShowMockReminder(
        lastMockAtMs: Long?,
        nowMs: Long,
        cooldownMs: Long = MOCK_REMINDER_COOLDOWN_MS
    ): Boolean = lastMockAtMs == null || nowMs - lastMockAtMs >= cooldownMs

    /** Social routes hidden from navigation during exam mode. */
    fun isRouteHidden(route: String, examModeActive: Boolean): Boolean =
        examModeActive && route == HIDDEN_SOCIAL_ROUTE

    fun countdownHeadline(daysToExam: Int?, examLabel: String): String {
        val label = examLabel.trim().ifBlank { "Exam" }
        return when {
            daysToExam == null -> ""
            daysToExam > 1 -> "Exam Mode · $daysToExam days to $label"
            daysToExam == 1 -> "Exam Mode · 1 day to $label"
            daysToExam == 0 -> "Exam Mode · $label is today!"
            else -> ""
        }
    }
}
