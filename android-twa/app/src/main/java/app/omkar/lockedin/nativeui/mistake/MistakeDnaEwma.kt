package app.omkar.lockedin.nativeui.mistake

import app.omkar.lockedin.data.db.DnaProfileLocalEntity
import kotlin.math.pow

/**
 * v3.5.39 G3: Pure-Kotlin 72-hour half-life EWMA decay projection and streak updater.
 */
object MistakeDnaEwma {
    const val HALF_LIFE_HOURS = 72L
    const val HALF_LIFE_MS: Long = HALF_LIFE_HOURS * 3_600_000L
    const val DEFAULT_ALPHA: Float = 0.35f
    const val AUTO_SILENCE_CLEAN_STREAK: Int = 2

    /**
     * Exponential decay factor `2^(-elapsedMs / HALF_LIFE_MS)` with 72-hour half-life.
     */
    fun decayFactor(elapsedMs: Long): Float {
        if (elapsedMs <= 0L) return 1f
        return 2.0.pow(-elapsedMs.toDouble() / HALF_LIFE_MS.toDouble()).toFloat()
    }

    /**
     * Projects [ewmaScore] forward from [lastUpdatedMs] to [nowMs] using the 72-hour half-life.
     */
    fun projectedScore(
        ewmaScore: Float,
        lastUpdatedMs: Long,
        nowMs: Long
    ): Float {
        val base = ewmaScore.coerceIn(0f, 1f)
        if (base == 0f || lastUpdatedMs <= 0L || nowMs <= lastUpdatedMs) return base
        return (base * decayFactor(nowMs - lastUpdatedMs)).coerceIn(0f, 1f)
    }

    /**
     * Updates a profile row after a classified failure on [failureModeBit].
     * Decays prior score to [nowMs], blends weighted error pressure, and resets cleanSolveStreak to 0.
     */
    fun applyFailure(
        existing: DnaProfileLocalEntity?,
        failureModeBit: Int,
        weight: Float,
        nowMs: Long,
        alpha: Float = DEFAULT_ALPHA
    ): DnaProfileLocalEntity {
        val safeAlpha = alpha.coerceIn(0.05f, 1f)
        val safeWeight = weight.coerceIn(0f, 1f)
        val decayed = if (existing != null) {
            projectedScore(existing.ewmaScore, existing.lastUpdatedMs, nowMs)
        } else {
            0f
        }
        val nextScore = (decayed * (1f - safeAlpha) + safeWeight * safeAlpha).coerceIn(0f, 1f)
        return DnaProfileLocalEntity(
            failureMode = failureModeBit,
            ewmaScore = nextScore,
            cleanSolveStreak = 0,
            lastTriggeredMs = existing?.lastTriggeredMs ?: 0L,
            lastUpdatedMs = nowMs
        )
    }

    /**
     * Updates a profile row after a correct solve on a question tagged with [failureModeBit].
     * Preserves the time-decayed error pressure and increments `cleanSolveStreak`.
     */
    fun applyCleanSolve(
        existing: DnaProfileLocalEntity?,
        failureModeBit: Int,
        nowMs: Long
    ): DnaProfileLocalEntity {
        val decayed = if (existing != null) {
            projectedScore(existing.ewmaScore, existing.lastUpdatedMs, nowMs)
        } else {
            0f
        }
        return DnaProfileLocalEntity(
            failureMode = failureModeBit,
            ewmaScore = decayed,
            cleanSolveStreak = (existing?.cleanSolveStreak ?: 0) + 1,
            lastTriggeredMs = existing?.lastTriggeredMs ?: 0L,
            lastUpdatedMs = nowMs
        )
    }

    /**
     * v3.5.45 G1: Pure fold deriving a mode's 72-hour EWMA score strictly from immutable
     * `mistake_events` logs sorted chronologically (UUIDv7 / timestampMs order).
     * Zero mutable state is carried between evaluations.
     */
    fun deriveProfileFromEventLog(
        events: List<app.omkar.lockedin.data.db.MistakeEventEntity>,
        failureModeBit: Int,
        nowMs: Long,
        alpha: Float = DEFAULT_ALPHA
    ): DnaProfileLocalEntity {
        val relevant = events
            .filter { it.failureMode == failureModeBit }
            .sortedWith(compareBy<app.omkar.lockedin.data.db.MistakeEventEntity> { it.timestampMs }.thenBy { it.id })
        if (relevant.isEmpty()) {
            return DnaProfileLocalEntity(
                failureMode = failureModeBit,
                ewmaScore = 0f,
                cleanSolveStreak = 0,
                lastTriggeredMs = 0L,
                lastUpdatedMs = nowMs
            )
        }
        var current: DnaProfileLocalEntity? = null
        for (ev in relevant) {
            current = applyFailure(
                existing = current,
                failureModeBit = failureModeBit,
                weight = ev.weight,
                nowMs = ev.timestampMs,
                alpha = alpha
            )
        }
        val finalScore = projectedScore(
            ewmaScore = current!!.ewmaScore,
            lastUpdatedMs = current.lastUpdatedMs,
            nowMs = nowMs
        )
        return current.copy(
            ewmaScore = finalScore,
            lastUpdatedMs = nowMs
        )
    }

    /**
     * Builds a 16-element decay vector strictly derived from immutable [events].
     */
    fun buildDecayVectorFromLog(
        events: List<app.omkar.lockedin.data.db.MistakeEventEntity>,
        nowMs: Long,
        alpha: Float = DEFAULT_ALPHA
    ): FloatArray {
        val vector = FloatArray(16)
        val byBit = events.groupBy { it.failureMode }
        for ((bit, modeEvents) in byBit) {
            if (bit in 0..15) {
                vector[bit] = deriveProfileFromEventLog(modeEvents, bit, nowMs, alpha).ewmaScore
            }
        }
        return vector
    }

    /**
     * Builds a 16-element decay vector indexed by failure mode bit `0..15`.
     */
    fun buildDecayVector(
        profiles: List<DnaProfileLocalEntity>,
        nowMs: Long
    ): FloatArray {
        val vector = FloatArray(16)
        for (profile in profiles) {
            if (profile.failureMode in 0..15) {
                vector[profile.failureMode] = projectedScore(
                    profile.ewmaScore,
                    profile.lastUpdatedMs,
                    nowMs
                )
            }
        }
        return vector
    }
}
