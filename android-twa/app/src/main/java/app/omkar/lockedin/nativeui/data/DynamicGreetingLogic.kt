package app.omkar.lockedin.nativeui.data

/**
 * Milestone E5: context-aware 1-line greeting at top of Today.
 * Priority order (first match wins).
 */
object DynamicGreetingLogic {
    fun computeGreeting(
        hourOfDay: Int,
        streakDays: Int,
        daysToExam: Int?,
        minutesToday: Int
    ): String {
        return when {
            streakDays >= 30 -> "Day $streakDays — on fire"
            streakDays >= 14 -> "$streakDays-day streak — keep it up"
            daysToExam != null && daysToExam <= 7 -> "$daysToExam days to exam. Focus."
            daysToExam != null && daysToExam <= 30 -> "3 weeks to go. 45 min today?"
            minutesToday >= 60 -> "You've done enough for today"
            hourOfDay < 12 -> "Morning. Start with a short one?"
            hourOfDay >= 20 -> "Evening. One 25m block?"
            else -> "Ready when you are"
        }
    }
}
