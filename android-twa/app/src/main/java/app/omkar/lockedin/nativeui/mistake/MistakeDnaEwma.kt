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
