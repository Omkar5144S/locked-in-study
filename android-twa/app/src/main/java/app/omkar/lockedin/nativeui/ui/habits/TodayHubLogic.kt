package app.omkar.lockedin.nativeui.ui.habits

import android.content.Context
import app.omkar.lockedin.nativeui.data.ChapterStage
import app.omkar.lockedin.nativeui.data.ChapterStageStore
import app.omkar.lockedin.nativeui.data.ErrorReasonTag
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import kotlin.math.ceil

enum class SuggestedFocusAction {
    REVIEW_CARDS,
    WORK_ON_ERROR,
    CONTINUE_CHAPTER,
    START_FOCUS
}

data class SuggestedFocus(
    val action: SuggestedFocusAction,
    val label: String,
    val chapterOrSubject: String = ""
)

data class RecentErrorChip(
    val cardId: String,
    val reason: String,
    val chapter: String,
    val label: String
)

data class NextChapterInfo(
    val chapterId: String,
    val statusLabel: String,
    val isInProgress: Boolean
)

data class TodayHubSnapshot(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val dueCardCount: Int = 0,
    val recentErrors: List<RecentErrorChip> = emptyList(),
    val nextChapter: NextChapterInfo? = null,
    val suggestedFocus: SuggestedFocus = SuggestedFocus(
        SuggestedFocusAction.START_FOCUS,
        "Start a focus session"
    ),
    val hasAnyHistory: Boolean = false
)

/**
 * Pure JVM-testable data resolver and deterministic suggestion heuristic for Today Hub (v3.4.1.6 G2).
 */
object TodayHubLogic {
    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

    fun estimateReviewMinutes(dueCardCount: Int): Int =
        if (dueCardCount <= 0) 0 else ceil(dueCardCount * 0.5).toInt().coerceAtLeast(1)

    /**
     * Deterministic heuristic priority:
     * 1. Cards due > 0 -> Review N cards (~M min)
     * 2. Recent errors > 0 -> Work on [top error chapter]
     * 3. Chapter in progress -> Continue chapter X
     * 4. Fallback -> Start a focus session
     */
    fun resolveSuggestedFocus(
        dueCardCount: Int,
        recentErrors: List<RecentErrorChip>,
        nextChapter: NextChapterInfo?
    ): SuggestedFocus = when {
        dueCardCount > 0 -> {
            val mins = estimateReviewMinutes(dueCardCount)
            SuggestedFocus(
                action = SuggestedFocusAction.REVIEW_CARDS,
                label = "Review $dueCardCount cards (~$mins min)"
            )
        }
        recentErrors.isNotEmpty() -> {
            val top = recentErrors.first()
            val target = top.chapter.ifBlank { top.reason }
            SuggestedFocus(
                action = SuggestedFocusAction.WORK_ON_ERROR,
                label = "Work on $target",
                chapterOrSubject = target
            )
        }
        nextChapter != null && nextChapter.isInProgress -> SuggestedFocus(
            action = SuggestedFocusAction.CONTINUE_CHAPTER,
            label = "Continue ${nextChapter.chapterId}",
            chapterOrSubject = nextChapter.chapterId
        )
        else -> SuggestedFocus(
            action = SuggestedFocusAction.START_FOCUS,
            label = "Start a focus session"
        )
    }

    fun extractRecentErrors(
        cards: List<FlashcardItem>,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 3
    ): List<RecentErrorChip> {
        val cutoff = nowMs - SEVEN_DAYS_MS
        return cards
            .asSequence()
            .filter { !it.errorTag.isNullOrBlank() && it.lastReviewedAtMs >= cutoff }
            .sortedByDescending { it.lastReviewedAtMs }
            .map { card ->
                val rawTag = ErrorReasonTag.fromWire(card.errorTag)?.wire ?: card.errorTag.orEmpty()
                val prettyReason = rawTag.lowercase()
                    .split('_')
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
                    .ifBlank { "Error" }
                val chapter = card.subject.ifBlank { "General" }
                RecentErrorChip(
                    cardId = card.id,
                    reason = prettyReason,
                    chapter = chapter,
                    label = "$prettyReason — $chapter"
                )
            }
            .distinctBy { it.label.lowercase() }
            .take(limit)
            .toList()
    }

    fun resolveNextChapter(stages: Map<String, ChapterStage>): NextChapterInfo? {
        val inProgress = stages.entries
            .firstOrNull { (id, stage) ->
                id.isNotBlank() && stage == ChapterStage.LECTURES_DONE_PRACTICE_LEFT
            }
        if (inProgress != null) {
            return NextChapterInfo(
                chapterId = inProgress.key,
                statusLabel = "In progress",
                isInProgress = true
            )
        }
        val notStarted = stages.entries
            .firstOrNull { (id, stage) ->
                id.isNotBlank() && stage == ChapterStage.NOT_STARTED
            }
        return notStarted?.let {
            NextChapterInfo(
                chapterId = it.key,
                statusLabel = "Not started",
                isInProgress = false
            )
        }
    }

    fun loadSnapshot(context: Context, nowMs: Long = System.currentTimeMillis()): TodayHubSnapshot {
        val dailyMap = StudyHistoryStore.getDailyMinutesMap(context)
        val today = StudyHistoryStore.todayKey()
        val recovered = StudyHistoryStore.getRecoveredDates(context)
        val currentStreak = StudyHistoryStore.computeCurrentStreak(dailyMap, today, recovered)
        val longestStreak = maxOf(currentStreak, StudyHistoryStore.computeLongestStreak(dailyMap))

        val decks = RevisionDeckStore.loadAllDecks(context)
        val allCards = decks.flatMap { it.cards }
        val dueCardCount = decks.sumOf { ReviewScheduler.dueCards(it.cards, nowMs).size }
        val recentErrors = extractRecentErrors(allCards, nowMs, limit = 3)
        val stages = ChapterStageStore.getAllStages(context)
        val nextChapter = resolveNextChapter(stages)
        val suggested = resolveSuggestedFocus(dueCardCount, recentErrors, nextChapter)

        val hasAnyHistory = dailyMap.values.any { it > 0 } ||
            allCards.isNotEmpty() ||
            stages.isNotEmpty() ||
            currentStreak > 0

        return TodayHubSnapshot(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            dueCardCount = dueCardCount,
            recentErrors = recentErrors,
            nextChapter = nextChapter,
            suggestedFocus = suggested,
            hasAnyHistory = hasAnyHistory
        )
    }
}
