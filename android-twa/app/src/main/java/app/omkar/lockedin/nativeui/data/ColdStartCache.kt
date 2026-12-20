package app.omkar.lockedin.nativeui.data

/**
 * Milestone F13: Cold-start in-memory cache for top-3 screens
 * (chapterAccuracy, TodaySnapshot, dueCards count).
 * Invalidated on recordAttempt / deck updates.
 */
object ColdStartCache {

    data class Snapshot(
        val chapterAccuracies: List<PyqChapterAccuracy> = emptyList(),
        val dueCardsCount: Int = 0,
        val warmedAtMs: Long = 0L
    )

    @Volatile
    private var snapshot: Snapshot? = null

    fun put(
        chapterAccuracies: List<PyqChapterAccuracy>,
        dueCardsCount: Int,
        nowMs: Long = System.currentTimeMillis()
    ) {
        snapshot = Snapshot(
            chapterAccuracies = chapterAccuracies,
            dueCardsCount = dueCardsCount,
            warmedAtMs = nowMs
        )
    }

    fun getIfFresh(maxAgeMs: Long = DEFAULT_MAX_AGE_MS, nowMs: Long = System.currentTimeMillis()): Snapshot? {
        val current = snapshot ?: return null
        return if (nowMs - current.warmedAtMs in 0..maxAgeMs) current else null
    }

    fun invalidate() {
        snapshot = null
    }

    const val DEFAULT_MAX_AGE_MS = 5 * 60 * 1000L
}
