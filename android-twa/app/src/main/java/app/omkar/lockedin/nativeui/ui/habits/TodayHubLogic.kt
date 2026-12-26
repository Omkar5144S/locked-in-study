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
    val label: String,
    val lastReviewedAtMs: Long = 0L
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
    val totalRevisionCards: Int = 0,
    val nextDueInHours: Int? = null,
    val recentErrors: List<RecentErrorChip> = emptyList(),
    val nextChapter: NextChapterInfo? = null,
    val suggestedFocus: SuggestedFocus = SuggestedFocus(
        SuggestedFocusAction.START_FOCUS,
        "Start a focus session"
    ),
    val hasAnyHistory: Boolean = false,
    val hasNotes: Boolean = true,
    val hasCheatSheetItems: Boolean = true
) {
    companion object {
        fun empty(): TodayHubSnapshot = TodayHubSnapshot()
    }
}

internal fun resolveInitialTodayHubState(
    snapshotOverride: TodayHubSnapshot?
): Pair<TodayHubSnapshot, Boolean> =
    if (snapshotOverride != null) snapshotOverride to true else TodayHubSnapshot.empty() to false

internal fun shouldObserveTodayHubLifecycle(
    snapshotOverride: TodayHubSnapshot?
): Boolean = snapshotOverride == null

/**
 * Pure JVM-testable data resolver and deterministic suggestion heuristic for Today Hub (v3.4.1.6 G2).
 */
object TodayHubLogic {
    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

    fun estimateReviewMinutes(dueCardCount: Int): Int =
        if (dueCardCount <= 0) 0 else ceil(dueCardCount * 0.5).toInt().coerceAtLeast(1)

    fun computeNextDueHours(cards: List<FlashcardItem>, nowMs: Long = System.currentTimeMillis()): Int? {
        val nextDueMs = cards
            .asSequence()
            .map { it.dueAtMs }
            .filter { it > nowMs }
            .minOrNull() ?: return null
        val diffMs = nextDueMs - nowMs
        return ceil(diffMs / 3_600_000.0).toInt().coerceAtLeast(1)
    }

    /**
     * Deterministic heuristic priority:
     * 1. Cards due > 0 -> Focus on: Review N cards (~M min)
     * 2. Recent errors > 0 -> Focus on: [subject] — Error tags from N days ago
     * 3. Chapter in progress -> Focus on: Continue chapter X — lectures done
     * 4. Fallback -> Start a focus session
     */
    fun resolveSuggestedFocus(
        dueCardCount: Int,
        recentErrors: List<RecentErrorChip>,
        nextChapter: NextChapterInfo?,
        nowMs: Long = System.currentTimeMillis()
    ): SuggestedFocus = when {
        dueCardCount > 0 -> {
            val mins = estimateReviewMinutes(dueCardCount)
            SuggestedFocus(
                action = SuggestedFocusAction.REVIEW_CARDS,
                label = "Focus on: Review $dueCardCount cards (~$mins min)"
            )
        }
        recentErrors.isNotEmpty() -> {
            val top = recentErrors.first()
            val target = top.chapter.ifBlank { top.reason }
            val reasonSuffix = if (top.lastReviewedAtMs > 0L && nowMs >= top.lastReviewedAtMs) {
                val days = ((nowMs - top.lastReviewedAtMs) / (24L * 60L * 60L * 1000L)).toInt()
                if (days <= 0) " — Error tags from today" else if (days == 1) " — Error tags from 1 day ago" else " — Error tags from $days days ago"
            } else {
                " — ${top.reason}"
            }
            SuggestedFocus(
                action = SuggestedFocusAction.WORK_ON_ERROR,
                label = "Focus on: $target$reasonSuffix",
                chapterOrSubject = target
            )
        }
        nextChapter != null && nextChapter.isInProgress -> SuggestedFocus(
            action = SuggestedFocusAction.CONTINUE_CHAPTER,
            label = "Focus on: ${nextChapter.chapterId} — Lectures done, practice left",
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
                    label = "$prettyReason — $chapter",
                    lastReviewedAtMs = card.lastReviewedAtMs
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
        val nextDueHours = if (dueCardCount == 0 && allCards.isNotEmpty()) {
            computeNextDueHours(allCards, nowMs)
        } else null
        val recentErrors = extractRecentErrors(allCards, nowMs, limit = 3)
        val stages = ChapterStageStore.getAllStages(context)
        val nextChapter = resolveNextChapter(stages)
        val suggested = resolveSuggestedFocus(dueCardCount, recentErrors, nextChapter, nowMs)

        val noteDecks = runCatching {
            app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadAllExistingDecks(context, hydrateAllPages = false)
        }.getOrDefault(emptyList())
        val hasNotes = noteDecks.isNotEmpty()
        val hasCheatSheet = runCatching {
            app.omkar.lockedin.nativeui.ink.CheatSheetLogic.collectCheatSheetEntries(noteDecks).isNotEmpty()
        }.getOrDefault(false)

        val hasAnyHistory = dailyMap.values.any { it > 0 } ||
            allCards.isNotEmpty() ||
            stages.isNotEmpty() ||
            currentStreak > 0

        return TodayHubSnapshot(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            dueCardCount = dueCardCount,
            totalRevisionCards = allCards.size,
            nextDueInHours = nextDueHours,
            recentErrors = recentErrors,
            nextChapter = nextChapter,
            suggestedFocus = suggested,
            hasAnyHistory = hasAnyHistory,
            hasNotes = hasNotes,
            hasCheatSheetItems = hasCheatSheet
        )
    }
}
