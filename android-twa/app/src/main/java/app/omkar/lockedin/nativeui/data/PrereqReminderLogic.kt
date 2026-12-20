package app.omkar.lockedin.nativeui.data

/**
 * Milestone F11: Prerequisite Reminder.
 * Before answering a hard question, checks Concept Graph prerequisites.
 * Shows a non-blocking chip if a prerequisite has <30% accuracy AND 0 attempts in last 7 days.
 */
object PrereqReminderLogic {

    const val PREF_ENABLED = "prerequisite_reminder_enabled"
    const val ACCURACY_THRESHOLD = 0.30f

    data class PrereqGap(
        val chapterId: String,
        val label: String,
        val message: String
    )

    fun checkGap(
        enabled: Boolean,
        chapterId: String,
        edges: List<ConceptGraphLogic.Edge>,
        accuracyByChapter: Map<String, Float>,
        attemptsLast7DaysByChapter: Map<String, Int>
    ): PrereqGap? {
        if (!enabled) return null
        val prereqs = ConceptGraphLogic.prerequisitesOf(chapterId, edges)
        for (prereq in prereqs) {
            val acc = accuracyByChapter[prereq] ?: 0f
            val recentAttempts = attemptsLast7DaysByChapter[prereq] ?: 0
            if (acc < ACCURACY_THRESHOLD && recentAttempts == 0) {
                val label = ConceptGraphLogic.prettyName(prereq)
                return PrereqGap(
                    chapterId = prereq,
                    label = label,
                    message = "Prereq gap: $label — review?"
                )
            }
        }
        return null
    }
}
