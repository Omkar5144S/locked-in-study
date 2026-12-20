package app.omkar.lockedin.nativeui.data

import kotlinx.coroutines.launch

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

    /** Milestone H13: pre-warm ColdStartCache off the main thread from Application.onCreate. */
    @JvmStatic
    fun prewarmAsync(context: android.content.Context) {
        val appCtx = context.applicationContext
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
        ).launch {
            runCatching {
                val app = appCtx as? app.omkar.lockedin.Application
                val stats = app?.getContainer()?.database?.chapterStatsDao()?.getAll().orEmpty()
                val accuracies = stats.map {
                    PyqChapterAccuracy(
                        subject = it.subject,
                        chapter = it.chapter,
                        attempted = it.totalCount,
                        correct = it.correctCount,
                        accuracyPercent = if (it.totalCount > 0) (it.correctCount * 100) / it.totalCount else 0
                    )
                }
                val due = RevisionDeckStore.loadAllDecks(appCtx).sumOf { ReviewScheduler.dueCards(it.cards).size }
                put(chapterAccuracies = accuracies, dueCardsCount = due)
            }
        }
    }

    /** Milestone L7: post-first-frame prefetch so Today & Insights tab switches are instant. */
    @JvmStatic
    fun prefetchPostFirstFrame(context: android.content.Context) {
        if (getIfFresh() == null) {
            prewarmAsync(context)
        }
    }

    const val DEFAULT_MAX_AGE_MS = 5 * 60 * 1000L
}
