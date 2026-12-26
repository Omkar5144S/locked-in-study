package app.omkar.lockedin.nativeui.ai

import android.content.Context
import app.omkar.lockedin.nativeui.data.ChapterStage
import app.omkar.lockedin.nativeui.data.ChapterStageStore
import app.omkar.lockedin.nativeui.data.ColdStartCache
import app.omkar.lockedin.nativeui.data.ErrorReasonTag
import app.omkar.lockedin.nativeui.data.ErrorTagSpacedReview
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.focus.MicroRetroRecord
import app.omkar.lockedin.nativeui.focus.MicroRetroRingBufferStore

/**
 * Compact, read-only snapshot of student study state for Sensei (v3.4.1.9 G4 deepened).
 */
data class SenseiContextSnapshot(
    val chaptersPracticeOnly: List<String> = emptyList(),
    val chaptersRevised: List<String> = emptyList(),
    val dueErrorCount: Int = 0,
    val totalDueCards: Int = 0,
    val overdueCardCount: Int = 0,
    val topErrorTags: List<Pair<ErrorReasonTag, Int>> = emptyList(),
    val recentErrorTags7d: List<Pair<ErrorReasonTag, Int>> = emptyList(),
    val recentRetros: List<MicroRetroRecord> = emptyList(),
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val todayStudyMinutes: Int = 0,
    val pyqAttempted: Int = 0,
    val pyqAccuracyPercent: Int? = null
) {
    val isEmpty: Boolean
        get() = chaptersPracticeOnly.isEmpty() &&
            chaptersRevised.isEmpty() &&
            dueErrorCount == 0 &&
            totalDueCards == 0 &&
            overdueCardCount == 0 &&
            recentErrorTags7d.isEmpty() &&
            recentRetros.isEmpty() &&
            currentStreak == 0 &&
            longestStreak == 0 &&
            todayStudyMinutes == 0 &&
            pyqAttempted == 0

    fun toPromptBlock(): String = SenseiContextAssembler.formatBlock(this)
}

/**
 * Pure, read-only, token-efficient context assembler for Sensei (v3.4.1.9 G4).
 * Reads chapter stages, due/overdue revision cards, 7-day error tags, streak/study minutes,
 * PYQ accuracy (when cached), and latest [MicroRetroRecord]s without mutating any store.
 */
object SenseiContextAssembler {
    const val MAX_CHAPTERS = 8
    const val MAX_ERROR_TAGS = 3
    const val MAX_RETROS = 3
    const val MAX_NOTE_CHARS = 80
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val SEVEN_DAYS_MS = 7L * DAY_MS

    fun snapshot(
        chapterStages: Map<String, ChapterStage> = emptyMap(),
        cards: List<FlashcardItem> = emptyList(),
        retros: List<MicroRetroRecord> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
        currentStreak: Int = 0,
        longestStreak: Int = 0,
        todayStudyMinutes: Int = 0,
        pyqAttempted: Int = 0,
        pyqAccuracyPercent: Int? = null
    ): SenseiContextSnapshot {
        val practiceOnly = chapterStages.entries
            .asSequence()
            .filter { (id, stage) ->
                id.isNotBlank() && stage == ChapterStage.LECTURES_DONE_PRACTICE_LEFT
            }
            .map { it.key.trim() }
            .distinct()
            .sorted()
            .take(MAX_CHAPTERS)
            .toList()

        val revised = chapterStages.entries
            .asSequence()
            .filter { (id, stage) ->
                id.isNotBlank() && stage == ChapterStage.REVISED
            }
            .map { it.key.trim() }
            .distinct()
            .sorted()
            .take(MAX_CHAPTERS)
            .toList()

        val dueCountsByTag = ErrorTagSpacedReview.dueCountByTag(cards, nowMs)
        val totalDueErrors = dueCountsByTag.values.sum()
        val topTags = dueCountsByTag.entries
            .sortedWith(compareByDescending<Map.Entry<ErrorReasonTag, Int>> { it.value }.thenBy { it.key.wire })
            .take(MAX_ERROR_TAGS)
            .map { it.key to it.value }

        val totalDueCards = cards.count { it.dueAtMs in 1..nowMs || it.dueAtMs == 0L }
        val overdueCards = cards.count { it.dueAtMs > 0L && it.dueAtMs < (nowMs - DAY_MS) }

        val sevenDaysAgo = nowMs - SEVEN_DAYS_MS
        val recentTags7d = cards
            .asSequence()
            .filter { !it.errorTag.isNullOrBlank() && it.lastReviewedAtMs >= sevenDaysAgo }
            .mapNotNull { ErrorReasonTag.fromWire(it.errorTag) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<ErrorReasonTag, Int>> { it.value }.thenBy { it.key.wire })
            .take(MAX_ERROR_TAGS)
            .map { it.key to it.value }

        val latestRetros = retros
            .sortedByDescending { it.timestampMs }
            .take(MAX_RETROS)

        return SenseiContextSnapshot(
            chaptersPracticeOnly = practiceOnly,
            chaptersRevised = revised,
            dueErrorCount = totalDueErrors,
            totalDueCards = if (cards.isEmpty()) 0 else totalDueCards,
            overdueCardCount = overdueCards,
            topErrorTags = topTags,
            recentErrorTags7d = recentTags7d,
            recentRetros = latestRetros,
            currentStreak = currentStreak.coerceAtLeast(0),
            longestStreak = maxOf(currentStreak, longestStreak).coerceAtLeast(0),
            todayStudyMinutes = todayStudyMinutes.coerceAtLeast(0),
            pyqAttempted = pyqAttempted.coerceAtLeast(0),
            pyqAccuracyPercent = pyqAccuracyPercent?.coerceIn(0, 100)
        )
    }

    /**
     * Loads all live study context fields with independent per-field silent fallbacks.
     * Never throws and never blocks the AI call if any local store fails.
     */
    fun loadLiveSnapshot(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): SenseiContextSnapshot {
        val chapterStages = runCatching { ChapterStageStore.getAllStages(context) }
            .getOrDefault(emptyMap())
        val cards = runCatching { RevisionDeckStore.loadAllDecks(context).flatMap { it.cards } }
            .getOrDefault(emptyList())
        val retros = runCatching { MicroRetroRingBufferStore.load(context) }
            .getOrDefault(emptyList())

        val dailyMap = runCatching { StudyHistoryStore.getDailyMinutesMap(context) }
            .getOrDefault(emptyMap())
        val today = runCatching { StudyHistoryStore.todayKey() }.getOrDefault("")
        val recovered = runCatching { StudyHistoryStore.getRecoveredDates(context) }
            .getOrDefault(emptySet())
        val currentStreak = if (today.isNotBlank()) {
            runCatching { StudyHistoryStore.computeCurrentStreak(dailyMap, today, recovered) }.getOrDefault(0)
        } else 0
        val longestStreak = runCatching {
            maxOf(currentStreak, StudyHistoryStore.computeLongestStreak(dailyMap))
        }.getOrDefault(currentStreak)
        val todayMinutes = if (today.isNotBlank()) {
            runCatching { StudyHistoryStore.getUnifiedDailyStudyMinutes(context, today) }
                .getOrElse { dailyMap[today] ?: 0 }
        } else 0

        val pyqStats = runCatching {
            ColdStartCache.getIfFresh(nowMs = nowMs)?.chapterAccuracies.orEmpty()
        }.getOrDefault(emptyList())
        val pyqAttempted = pyqStats.sumOf { it.attempted }
        val pyqCorrect = pyqStats.sumOf { it.correct }
        val pyqAccuracy = if (pyqAttempted > 0) (pyqCorrect * 100) / pyqAttempted else null

        return snapshot(
            chapterStages = chapterStages,
            cards = cards,
            retros = retros,
            nowMs = nowMs,
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            todayStudyMinutes = todayMinutes,
            pyqAttempted = pyqAttempted,
            pyqAccuracyPercent = pyqAccuracy
        )
    }

    fun loadLiveBlock(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): String = loadLiveSnapshot(context, nowMs).toPromptBlock()

    /**
     * Builds a compact context block suitable for prepending/appending to Sensei system prompts.
     * Returns an empty string when there is no signal so prompts stay zero-bloat.
     */
    fun assemble(
        chapterStages: Map<String, ChapterStage> = emptyMap(),
        cards: List<FlashcardItem> = emptyList(),
        retros: List<MicroRetroRecord> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
        currentStreak: Int = 0,
        longestStreak: Int = 0,
        todayStudyMinutes: Int = 0,
        pyqAttempted: Int = 0,
        pyqAccuracyPercent: Int? = null
    ): String = snapshot(
        chapterStages = chapterStages,
        cards = cards,
        retros = retros,
        nowMs = nowMs,
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        todayStudyMinutes = todayStudyMinutes,
        pyqAttempted = pyqAttempted,
        pyqAccuracyPercent = pyqAccuracyPercent
    ).toPromptBlock()

    fun formatBlock(snapshot: SenseiContextSnapshot): String {
        if (snapshot.isEmpty) return ""

        val lines = mutableListOf<String>()
        lines += "[Student Context]"

        if (snapshot.chaptersPracticeOnly.isNotEmpty()) {
            val joined = snapshot.chaptersPracticeOnly.joinToString(", ")
            lines += "Lectures done (skip L1, focus on PYQs/practice): $joined"
        }

        if (snapshot.chaptersRevised.isNotEmpty()) {
            val joined = snapshot.chaptersRevised.joinToString(", ")
            lines += "Revised chapters: $joined"
        }

        if (snapshot.totalDueCards > 0 || snapshot.overdueCardCount > 0) {
            lines += "Revision cards due: ${snapshot.totalDueCards} (overdue: ${snapshot.overdueCardCount})"
        }

        if (snapshot.dueErrorCount > 0) {
            val tagSummary = if (snapshot.topErrorTags.isEmpty()) {
                ""
            } else {
                " (" + snapshot.topErrorTags.joinToString(", ") { (tag, count) ->
                    "${tag.wire}=$count"
                } + ")"
            }
            lines += "Due error retries: ${snapshot.dueErrorCount}$tagSummary"
        }

        if (snapshot.recentErrorTags7d.isNotEmpty()) {
            val tagSummary = snapshot.recentErrorTags7d.joinToString(", ") { (tag, count) ->
                "${tag.wire}=$count"
            }
            lines += "Recent errors (7d): $tagSummary"
        }

        if (snapshot.currentStreak > 0 || snapshot.longestStreak > 0 || snapshot.todayStudyMinutes > 0) {
            lines += "Streak: ${snapshot.currentStreak}d (longest ${snapshot.longestStreak}d); today: ${snapshot.todayStudyMinutes}m"
        }

        if (snapshot.pyqAttempted > 0) {
            val accSuffix = snapshot.pyqAccuracyPercent?.let { " ($it% accuracy)" }.orEmpty()
            lines += "PYQs attempted: ${snapshot.pyqAttempted}$accSuffix"
        }

        if (snapshot.recentRetros.isNotEmpty()) {
            val retroSummary = snapshot.recentRetros.joinToString("; ") { retro ->
                val cleanNote = retro.note
                    .replace('\n', ' ')
                    .replace('\r', ' ')
                    .trim()
                    .take(MAX_NOTE_CHARS)
                if (cleanNote.isEmpty()) {
                    retro.rating.wireValue
                } else {
                    "${retro.rating.wireValue}: $cleanNote"
                }
            }
            lines += "Recent retros: $retroSummary"
        }

        return lines.joinToString("\n")
    }

    /**
     * Additive helper for v3.4.0+ callers. Preserves [baseSystemPrompt] verbatim when
     * [contextBlock] is blank.
     */
    fun appendToSystemPrompt(baseSystemPrompt: String, contextBlock: String): String {
        val cleanContext = contextBlock.trim()
        if (cleanContext.isEmpty()) return baseSystemPrompt
        val cleanBase = baseSystemPrompt.trimEnd()
        return if (cleanBase.isEmpty()) cleanContext else "$cleanBase\n\n$cleanContext"
    }
}
