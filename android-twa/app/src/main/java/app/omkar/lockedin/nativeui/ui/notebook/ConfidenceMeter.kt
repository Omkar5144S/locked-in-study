package app.omkar.lockedin.nativeui.ui.notebook

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import app.omkar.lockedin.nativeui.data.ReviewGrade

/**
 * Patch 5h (v3.5.32) — Pure X-Ray confidence tracking shipped ahead of v3.6.0 UI wiring.
 * Note: `ErrorTagSpacedReview` does not define a rating enum; uses canonical [ReviewGrade]
 * (`AGAIN`, `HARD`, `GOOD`, `EASY`) from `ReviewScheduler.kt`.
 * Persists strictly to `lockedin_xray_confidence_v1` SharedPreferences. Zero Compose/UI.
 */
class ConfidenceMeter(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var lastToggleOnMs: Long = 0L

    @Volatile
    private var lastPeekDurationMs: Long = 0L

    fun onXRayToggled(active: Boolean, nowMs: Long = System.currentTimeMillis()) {
        if (active) {
            lastToggleOnMs = nowMs
            prefs.edit { putLong(KEY_LAST_TOGGLE_ON_MS, nowMs) }
        } else {
            val started = if (lastToggleOnMs > 0L) lastToggleOnMs else prefs.getLong(KEY_LAST_TOGGLE_ON_MS, 0L)
            if (started > 0L && nowMs >= started) {
                lastPeekDurationMs = nowMs - started
                prefs.edit { putLong(KEY_LAST_PEEK_DURATION_MS, lastPeekDurationMs) }
            }
            lastToggleOnMs = 0L
            prefs.edit { remove(KEY_LAST_TOGGLE_ON_MS) }
        }
    }

    fun onAnswerGraded(
        rating: ReviewGrade,
        blockId: String = DEFAULT_BLOCK_ID,
        peekDurationMs: Long? = null
    ) {
        val elapsed = (peekDurationMs ?: readLastPeekDurationMs()).coerceAtLeast(0L)
        val baseScore = when {
            elapsed < FAST_PEEK_THRESHOLD_MS -> 0.25
            elapsed > SLOW_PEEK_THRESHOLD_MS -> 0.90
            else -> {
                val frac = (elapsed - FAST_PEEK_THRESHOLD_MS).toDouble() /
                    (SLOW_PEEK_THRESHOLD_MS - FAST_PEEK_THRESHOLD_MS).toDouble()
                0.25 + (0.90 - 0.25) * frac
            }
        }
        val adjusted = when {
            rating == ReviewGrade.AGAIN && baseScore >= 0.65 -> (baseScore - MISMATCH_PENALTY).coerceIn(0.0, 1.0)
            rating == ReviewGrade.AGAIN -> (baseScore - 0.10).coerceIn(0.0, 1.0)
            rating == ReviewGrade.EASY -> (baseScore + 0.10).coerceIn(0.0, 1.0)
            else -> baseScore.coerceIn(0.0, 1.0)
        }
        prefs.edit {
            putFloat(scoreKey(blockId), adjusted.toFloat())
            putLong(KEY_LAST_PEEK_DURATION_MS, elapsed)
        }
        lastPeekDurationMs = elapsed
    }

    fun computeConfidenceScore(blockId: String): Double {
        val stored = prefs.getFloat(scoreKey(blockId), Float.NaN)
        if (!stored.isNaN()) return stored.toDouble().coerceIn(0.0, 1.0)
        val elapsed = readLastPeekDurationMs()
        if (elapsed <= 0L) return 0.5
        return when {
            elapsed < FAST_PEEK_THRESHOLD_MS -> 0.25
            elapsed > SLOW_PEEK_THRESHOLD_MS -> 0.90
            else -> {
                val frac = (elapsed - FAST_PEEK_THRESHOLD_MS).toDouble() /
                    (SLOW_PEEK_THRESHOLD_MS - FAST_PEEK_THRESHOLD_MS).toDouble()
                (0.25 + (0.90 - 0.25) * frac).coerceIn(0.0, 1.0)
            }
        }
    }

    fun clearAll() {
        lastToggleOnMs = 0L
        lastPeekDurationMs = 0L
        prefs.edit { clear() }
    }

    private fun readLastPeekDurationMs(): Long =
        if (lastPeekDurationMs > 0L) lastPeekDurationMs else prefs.getLong(KEY_LAST_PEEK_DURATION_MS, 0L)

    private fun scoreKey(blockId: String): String = "score_$blockId"

    companion object {
        const val PREFS_NAME = "lockedin_xray_confidence_v1"
        const val DEFAULT_BLOCK_ID = "default"
        const val FAST_PEEK_THRESHOLD_MS = 2_000L
        const val SLOW_PEEK_THRESHOLD_MS = 10_000L
        const val MISMATCH_PENALTY = 0.45
        private const val KEY_LAST_TOGGLE_ON_MS = "last_toggle_on_ms"
        private const val KEY_LAST_PEEK_DURATION_MS = "last_peek_duration_ms"
    }
}
