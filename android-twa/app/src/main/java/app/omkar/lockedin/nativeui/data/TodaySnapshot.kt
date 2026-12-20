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
    // Milestone D8: subject recency for the local session-starter fallback.
    val subjectRecencyDays: Map<String, Int> = emptyMap(),
    // Milestone E H4: consolidated D1/D2/D5/D11/D12 signals sub-object.
    val signals: TodaySignals = TodaySignals()
) {
    // Backward-compatible accessors for existing UI callers.
    val showMockReminder: Boolean get() = signals.showMockReminder
    val revisitSuggestions: List<RevisitSuggestion> get() = signals.chapterRevisits
    val patternSuggestion: PatternSuggestion? get() = signals.patternSuggestion
    val backlogBusterChapters: List<WeakChapterStat> get() = signals.backlogBuster
    val weeklyGoalStudiedMinutes: Int get() = signals.weeklyGoalStudiedMinutes
    val weeklyGoalTargetMinutes: Int get() = signals.weeklyGoalTargetMinutes

    data class TodaySignals(
        val examModeActive: Boolean = false,
        val showMockReminder: Boolean = false,
        val chapterRevisits: List<RevisitSuggestion> = emptyList(),
        val patternSuggestion: PatternSuggestion? = null,
        val backlogBuster: List<WeakChapterStat> = emptyList(),
        val weeklyGoalStudiedMinutes: Int = 0,
        val weeklyGoalTargetMinutes: Int = 0
    )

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
