package app.omkar.lockedin.nativeui.data

import kotlin.math.roundToInt

/**
 * Milestone I-21: Local mock score calibration (accuracy × time factor × difficulty weight).
 * Works completely offline without an AI key; AI explanation is optional.
 */
object MockCalibrationLogic {

    data class CalibrationResult(
        val rawAccuracyPct: Int,
        val projectedPct: Int,
        val speedPenaltyPct: Int,
        val timeFactor: Double,
        val difficultyWeight: Double,
        val headline: String,
        val detail: String
    )

    fun calibrate(
        accuracyPct: Int,
        elapsedSeconds: Int,
        allowedSeconds: Int,
        difficultyWeight: Double = 1.0
    ): CalibrationResult {
        val safeAcc = accuracyPct.coerceIn(0, 100)
        val safeAllowed = allowedSeconds.coerceAtLeast(60).toDouble()
        val ratio = elapsedSeconds.coerceAtLeast(0).toDouble() / safeAllowed
        val timeFactor = when {
            ratio <= 1.0 -> 1.0
            ratio <= 1.25 -> (1.0 - (ratio - 1.0) * 0.35).coerceIn(0.80, 1.0)
            else -> 0.80
        }
        val clampedDiff = difficultyWeight.coerceIn(0.85, 1.15)
        val projected = (safeAcc * timeFactor * clampedDiff).roundToInt().coerceIn(0, 100)
        val speedPenalty = (projected - safeAcc).coerceAtMost(0)
        val penaltyLabel = when {
            speedPenalty < 0 -> "speed penalty: ${speedPenalty}% (over time)"
            ratio < 0.75 -> "pacing buffer: strong"
            else -> "pacing: on target"
        }
        return CalibrationResult(
            rawAccuracyPct = safeAcc,
            projectedPct = projected,
            speedPenaltyPct = speedPenalty,
            timeFactor = timeFactor,
            difficultyWeight = clampedDiff,
            headline = "Projected today: ${projected}% · $penaltyLabel",
            detail = "Based on ${safeAcc}% accuracy, time ratio ${"%.2f".format(ratio)}x, difficulty ${"%.2f".format(clampedDiff)}x."
        )
    }
}
