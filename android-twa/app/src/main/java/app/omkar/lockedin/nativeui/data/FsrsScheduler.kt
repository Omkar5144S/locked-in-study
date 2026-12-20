package app.omkar.lockedin.nativeui.data

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Milestone E12: FSRS-4.5 spaced-repetition scheduler (pure Kotlin).
 *
 * Uses FSRS-4.5 default weights (w0..w16) from open-spaced-repetition/fsrs4anki.
 * Legacy SM-2 card migration mapping when `stability <= 0f || difficulty <= 0f`:
 *   - stability  ≈ max(0.1f, intervalMinutes / 1440f)
 *   - difficulty ≈ clamp(1f, 10f, 11f - easeFactor * 2.4f)
 */
object FsrsScheduler {
    // Default FSRS-4.5 weights (17 parameters: w0..w16).
    private val W = doubleArrayOf(
        0.4872, 1.4003, 3.7145, 13.8206,
        5.1618, 1.2298, 0.8975, 0.031,
        1.6474, 0.1367, 1.0461, 2.1072,
        0.0793, 0.3246, 1.587, 0.2272,
        2.8755
    )

    private const val REQUEST_RETENTION = 0.9
    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0 // 0.9^(-2) - 1
    private const val MIN_DIFFICULTY = 1.0
    private const val MAX_DIFFICULTY = 10.0
    private const val MIN_STABILITY = 0.1
    private const val MINUTES_PER_DAY = 1440.0

    fun migrateFromSm2(card: FlashcardItem): Pair<Float, Float> {
        val intervalDays = (card.intervalMinutes / MINUTES_PER_DAY).coerceAtLeast(MIN_STABILITY)
        val stability = if (card.stability > 0f) card.stability else intervalDays.toFloat()
        val difficulty = if (card.difficulty > 0f) {
            card.difficulty.coerceIn(MIN_DIFFICULTY.toFloat(), MAX_DIFFICULTY.toFloat())
        } else {
            (11.0 - card.easeFactor * 2.4).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY).toFloat()
        }
        return stability to difficulty
    }

    fun schedule(
        card: FlashcardItem,
        rating: ReviewGrade,
        nowMs: Long = System.currentTimeMillis()
    ): FlashcardItem {
        val g = when (rating) {
            ReviewGrade.AGAIN -> 1
            ReviewGrade.HARD -> 2
            ReviewGrade.GOOD -> 3
            ReviewGrade.EASY -> 4
        }

        val (newStability, newDifficulty, nextIntervalMin, nextReps) = if (card.reps <= 0 && card.stability <= 0f) {
            val s = W[g - 1].coerceAtLeast(MIN_STABILITY)
            val d = initDifficulty(g)
            val mins = when (rating) {
                ReviewGrade.AGAIN -> ReviewScheduler.STEP_AGAIN_MINUTES
                ReviewGrade.HARD -> ReviewScheduler.STEP_HARD_MINUTES
                ReviewGrade.GOOD -> max(ReviewScheduler.STEP_GOOD_MINUTES, intervalDaysToMinutes(nextIntervalDays(s)))
                ReviewGrade.EASY -> max(ReviewScheduler.STEP_EASY_MINUTES, intervalDaysToMinutes(nextIntervalDays(s)))
            }
            val reps = if (rating == ReviewGrade.AGAIN) 0 else if (rating == ReviewGrade.EASY) 2 else 1
            StateTuple(s, d, mins, reps)
        } else {
            val (migS, migD) = migrateFromSm2(card)
            val s = migS.toDouble()
            val d = migD.toDouble()
            val elapsedDays = if (card.lastReviewedAtMs > 0L) {
                ((nowMs - card.lastReviewedAtMs).coerceAtLeast(0L) / 86_400_000.0)
            } else {
                (card.intervalMinutes / MINUTES_PER_DAY).coerceAtLeast(0.0)
            }
            val r = retrievability(elapsedDays, s)
            val nextD = nextDifficulty(d, g)
            if (rating == ReviewGrade.AGAIN) {
                val forgetS = nextForgetStability(nextD, s, r)
                StateTuple(forgetS, nextD, ReviewScheduler.STEP_AGAIN_MINUTES, 0)
            } else {
                val recallS = nextRecallStability(nextD, s, r, g)
                val days = nextIntervalDays(recallS)
                val mins = max(ReviewScheduler.STEP_HARD_MINUTES, intervalDaysToMinutes(days))
                StateTuple(recallS, nextD, mins, card.reps + 1)
            }
        }

        // Keep legacy SM-2 easeFactor populated for diagnostics/fallback.
        val nextEase = when (rating) {
            ReviewGrade.AGAIN -> max(ReviewScheduler.MIN_EASE, card.easeFactor - 0.20)
            ReviewGrade.HARD -> max(ReviewScheduler.MIN_EASE, card.easeFactor - 0.15)
            ReviewGrade.GOOD -> card.easeFactor.coerceAtLeast(ReviewScheduler.MIN_EASE)
            ReviewGrade.EASY -> max(ReviewScheduler.MIN_EASE, card.easeFactor + 0.15)
        }

        return card.copy(
            reps = nextReps,
            intervalMinutes = nextIntervalMin,
            easeFactor = nextEase,
            stability = newStability.toFloat(),
            difficulty = newDifficulty.toFloat(),
            dueAtMs = nowMs + nextIntervalMin * 60_000L,
            lastReviewedAtMs = nowMs
        )
    }

    private fun initDifficulty(g: Int): Double =
        (W[4] - (g - 3) * W[5]).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)

    private fun nextDifficulty(d: Double, g: Int): Double {
        val next = d - W[6] * (g - 3)
        return (W[7] * initDifficulty(3) + (1.0 - W[7]) * next).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
    }

    private fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1.0 + FACTOR * elapsedDays / stability.coerceAtLeast(MIN_STABILITY)).pow(DECAY)

    private fun nextRecallStability(d: Double, s: Double, r: Double, g: Int): Double {
        val hardPenalty = if (g == 2) W[15] else 1.0
        val easyBonus = if (g == 4) W[16] else 1.0
        val factor = exp(W[8]) *
            (11.0 - d) *
            s.pow(-W[9]) *
            (exp((1.0 - r) * W[10]) - 1.0) *
            hardPenalty *
            easyBonus
        return (s * (1.0 + factor)).coerceAtLeast(MIN_STABILITY)
    }

    private fun nextForgetStability(d: Double, s: Double, r: Double): Double {
        val forget = W[11] *
            d.pow(-W[12]) *
            ((s + 1.0).pow(W[13]) - 1.0) *
            exp((1.0 - r) * W[14])
        return forget.coerceIn(MIN_STABILITY, s)
    }

    private fun nextIntervalDays(stability: Double): Double {
        val raw = (stability / FACTOR) * (REQUEST_RETENTION.pow(1.0 / DECAY) - 1.0)
        return raw.coerceAtLeast(1.0)
    }

    private fun intervalDaysToMinutes(days: Double): Long =
        (days * MINUTES_PER_DAY).roundToLong().coerceAtLeast(ReviewScheduler.STEP_AGAIN_MINUTES)

    private data class StateTuple(
        val stability: Double,
        val difficulty: Double,
        val intervalMinutes: Long,
        val reps: Int
    )
}
