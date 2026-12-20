package app.omkar.lockedin.nativeui.data

import kotlin.random.Random

/**
 * Milestone E6: 3-question warmup from recent wrong attempts, deduped against
 * questions already due in the `pyq_wrong` SRS deck this week.
 */
object WarmupLogic {
    const val WINDOW_DAYS = 30L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    data class AttemptSample(
        val questionId: String,
        val correct: Boolean,
        val timestampMs: Long
    )

    fun pickWarmupQuestionIds(
        attempts: List<AttemptSample>,
        duePyqWrongIds: Set<String>,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 3,
        randomSeed: Long? = null
    ): List<String> {
        if (limit <= 0) return emptyList()
        val cutoffMs = nowMs - WINDOW_DAYS * DAY_MS
        val candidates = attempts
            .asSequence()
            .filter { !it.correct && it.timestampMs >= cutoffMs && it.questionId.isNotBlank() }
            .map { it.questionId }
            .distinct()
            .filterNot { it in duePyqWrongIds }
            .toList()
        if (candidates.isEmpty()) return emptyList()
        val rng = if (randomSeed != null) Random(randomSeed) else Random.Default
        return candidates.shuffled(rng).take(limit)
    }
}
