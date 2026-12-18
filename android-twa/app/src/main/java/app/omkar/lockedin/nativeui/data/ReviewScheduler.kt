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
    val sourceType: String? = null
)

data class RevisionDeck(
    val deckId: String,
    val title: String,
    val subject: String,
    val cards: List<FlashcardItem> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Deterministic SM-2 spaced-repetition scheduler with fixed initial learning steps
 * (Again · 10m, Hard · 12h, Good · 1d, Easy · 4d) and ease floor `max(1.3, ease)`.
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
    ): FlashcardItem {
        val currentEase = max(MIN_EASE, card.easeFactor)
        val (nextReps, nextIntervalMin, nextEase) = if (card.reps <= 0) {
            when (grade) {
                ReviewGrade.AGAIN -> Triple(0, STEP_AGAIN_MINUTES, max(MIN_EASE, currentEase - 0.20))
                ReviewGrade.HARD -> Triple(1, STEP_HARD_MINUTES, max(MIN_EASE, currentEase - 0.15))
                ReviewGrade.GOOD -> Triple(1, STEP_GOOD_MINUTES, currentEase)
                ReviewGrade.EASY -> Triple(2, STEP_EASY_MINUTES, max(MIN_EASE, currentEase + 0.15))
            }
        } else {
            when (grade) {
                ReviewGrade.AGAIN -> Triple(0, STEP_AGAIN_MINUTES, max(MIN_EASE, currentEase - 0.20))
                ReviewGrade.HARD -> {
                    val mins = max(STEP_HARD_MINUTES, (card.intervalMinutes * 1.2).roundToLong())
                    Triple(card.reps + 1, mins, max(MIN_EASE, currentEase - 0.15))
                }
                ReviewGrade.GOOD -> {
                    val mins = if (card.reps == 1) {
                        6L * 24L * 60L
                    } else {
                        max(STEP_GOOD_MINUTES, (card.intervalMinutes * currentEase).roundToLong())
                    }
                    Triple(card.reps + 1, mins, currentEase)
                }
                ReviewGrade.EASY -> {
                    val mins = max(
                        STEP_EASY_MINUTES,
                        (card.intervalMinutes * currentEase * 1.3).roundToLong()
                    )
                    Triple(card.reps + 1, mins, max(MIN_EASE, currentEase + 0.15))
                }
            }
        }
        return card.copy(
            reps = nextReps,
            intervalMinutes = nextIntervalMin,
            easeFactor = nextEase,
            dueAtMs = nowMs + nextIntervalMin * 60_000L,
            lastReviewedAtMs = nowMs
        )
    }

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
