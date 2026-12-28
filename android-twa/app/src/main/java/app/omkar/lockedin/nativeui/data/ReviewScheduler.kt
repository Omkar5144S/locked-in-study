package app.omkar.lockedin.nativeui.data

import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToLong

enum class ReviewGrade(val label: String, val defaultStepLabel: String) {
    AGAIN("Again", "10m"),
    HARD("Hard", "12h"),
    GOOD("Good", "1d"),
    EASY("Easy", "4d")
}

data class FlashcardItem(
    val id: String = UUID.randomUUID().toString(),
    val deckId: String,
    val subject: String,
    val front: String,
    val back: String,
    val sourceTag: String = "Notebook",
    val reps: Int = 0,
    val intervalMinutes: Long = 0L,
    val easeFactor: Double = 2.5,
    val dueAtMs: Long = 0L,
    val lastReviewedAtMs: Long = 0L,
    val sourceId: String? = null,
    val sourceType: String? = null,
    // Milestone E12: FSRS-4.5 memory state (0f = unmigrated legacy SM-2 card).
    val stability: Float = 0f,
    val difficulty: Float = 0f,
    // v3.3.0.9: optional error-reason tag & 3d->7d->21d retry stage (backward-compatible).
    val errorTag: String? = null,
    val errorRetryStage: Int = 0,
    // v3.5.13 G1: optional additive source-linkage metadata (RevisionDeckStore GZIP JSON).
    val sourceNoteId: String? = null,
    val sourcePageId: String? = null,
    val sourceBlockId: String? = null,
    val sourceStrokeIds: List<String>? = null
)

data class RevisionDeck(
    val deckId: String,
    val title: String,
    val subject: String,
    val cards: List<FlashcardItem> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Spaced-repetition scheduler backed by FSRS-4.5 ([FsrsScheduler]) since Milestone E12.
 * SM-2 fields (`easeFactor`, `intervalMinutes`) stay populated for fallback/diagnostics.
 */
object ReviewScheduler {
    const val MIN_EASE = 1.3
    const val STEP_AGAIN_MINUTES = 10L
    const val STEP_HARD_MINUTES = 12L * 60L
    const val STEP_GOOD_MINUTES = 24L * 60L
    const val STEP_EASY_MINUTES = 4L * 24L * 60L

    fun grade(
        card: FlashcardItem,
        grade: ReviewGrade,
        nowMs: Long = System.currentTimeMillis()
    ): FlashcardItem = FsrsScheduler.schedule(card, grade, nowMs)

    fun previewIntervalLabel(card: FlashcardItem, grade: ReviewGrade): String {
        val simulated = grade(card, grade, nowMs = 0L)
        return formatMinutes(simulated.intervalMinutes)
    }

    fun formatMinutes(minutes: Long): String {
        return when {
            minutes < 60L -> "${minutes}m"
            minutes < 24L * 60L -> "${minutes / 60L}h"
            else -> "${(minutes / (24L * 60L)).coerceAtLeast(1L)}d"
        }
    }

    fun dueCards(cards: List<FlashcardItem>, nowMs: Long = System.currentTimeMillis()): List<FlashcardItem> {
        return cards.filter { it.dueAtMs <= nowMs }.sortedBy { it.dueAtMs }
    }
}
