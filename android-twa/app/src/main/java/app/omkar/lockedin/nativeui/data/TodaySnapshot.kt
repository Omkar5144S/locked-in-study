/*
 * Pure-JVM assembly of the "Today" command center state. Combines existing
 * countdown + mission engines without Android or Compose dependencies.
 */
package app.omkar.lockedin.nativeui.data

data class TodaySnapshot(
    val examHeadline: String = "Set exam date in Settings",
    val streakDays: Int = 0,
    val minutesToday: Int = 0,
    val dueCards: Int = 0,
    val weakChapterLabels: List<String> = emptyList(),
    val recentNotes: List<RecentNote> = emptyList(),
    val missions: List<DailyMissionEngine.Mission> = emptyList(),
    val syllabusCompletionPct: Float? = null,
    val nextUncoveredChapter: String? = null,
    val nextUncoveredChapterSubject: String? = null,
    val readinessPct: Int? = null,
    val readinessHint: String? = null,
    // Milestone C11: weak chapter stats for auto-nudge badge.
    val weakChapterStats: List<WeakChapterStat> = emptyList(),
    // Milestone D1: Exam Mode / mock reminder signals.
    val daysToExam: Int? = null,
    val examLabel: String = "",
    val showMockReminder: Boolean = false,
    // Milestone D2: chapters untouched for 7+ days.
    val revisitSuggestions: List<RevisitSuggestion> = emptyList(),
    // Milestone D5: weekly mistake-pattern drill card.
    val patternSuggestion: PatternSuggestion? = null,
    // Milestone D8: subject recency for the local session-starter fallback.
    val subjectRecencyDays: Map<String, Int> = emptyMap(),
    // Milestone D11: Sunday Backlog Buster chapters (weakest 3).
    val backlogBusterChapters: List<WeakChapterStat> = emptyList(),
    // Milestone D12: weekly focus goal progress.
    val weeklyGoalStudiedMinutes: Int = 0,
    val weeklyGoalTargetMinutes: Int = 0
) {
    data class WeakChapterStat(
        val chapter: String,
        val subject: String,
        val accuracyPercent: Int,
        val attempted: Int
    )
    /** One indexed notebook page, enough to open the Study Lens. */
    data class RecentNote(
        val id: String,
        val title: String,
        val page: Int,
        val text: String
    )

    data class WeakChapter(
        val chapter: String,
        val subject: String,
        val accuracyPercent: Int
    )

    companion object {
        fun build(
            streakDays: Int = 0,
            minutesToday: Int = 0,
            dueCards: Int = 0,
            weakChapters: List<WeakChapter> = emptyList(),
            subjectRecencyDays: Map<String, Int> = emptyMap(),
            daysToExam: Int? = null,
            examLabel: String = "",
            availableMinutes: Int = DailyMissionEngine.DEFAULT_AVAILABLE_MINUTES,
            recentNotes: List<RecentNote> = emptyList(),
            syllabusCompletionPct: Float? = null,
            nextUncoveredChapter: String? = null,
            nextUncoveredChapterSubject: String? = null,
            readinessPct: Int? = null,
            readinessHint: String? = null
        ): TodaySnapshot {
            val engineWeak = weakChapters.map {
                DailyMissionEngine.ChapterStrength(
                    chapter = it.chapter,
                    subject = it.subject,
                    accuracy = it.accuracyPercent.coerceIn(0, 100) / 100f
                )
            }
            return TodaySnapshot(
                examHeadline = ExamCountdownLogic.formatCountdownHeadline(daysToExam, examLabel),
                streakDays = streakDays,
                minutesToday = minutesToday,
                dueCards = dueCards,
                weakChapterLabels = weakChapters.take(3).map { "${it.subject}: ${it.chapter}" },
                recentNotes = recentNotes.take(3),
                subjectRecencyDays = subjectRecencyDays,
                missions = DailyMissionEngine.rank(
                    DailyMissionEngine.Inputs(
                        minutesToday = minutesToday,
                        streakDays = streakDays,
                        dueCards = dueCards,
                        weakChapters = engineWeak,
                        subjectRecencyDays = subjectRecencyDays,
                        daysToExam = daysToExam,
                        availableMinutes = availableMinutes,
                        recentNoteTitles = recentNotes.map { it.title }
                    )
                ),
                syllabusCompletionPct = syllabusCompletionPct,
                nextUncoveredChapter = nextUncoveredChapter,
                nextUncoveredChapterSubject = nextUncoveredChapterSubject,
                readinessPct = readinessPct,
                readinessHint = readinessHint,
                daysToExam = daysToExam,
                examLabel = examLabel
            )
        }
    }
}
