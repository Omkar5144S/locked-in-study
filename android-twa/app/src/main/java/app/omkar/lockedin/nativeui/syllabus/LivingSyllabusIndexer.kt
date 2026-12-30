package app.omkar.lockedin.nativeui.syllabus

import app.omkar.lockedin.data.db.StrokeGroupDao
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * v3.5.38 G1/G2: Silent background coordinator for Living Syllabus Tier 0 & 1.
 *
 * - On stroke commit: updates in-memory cluster cache ONLY (zero DB writes during active drawing).
 * - After idle threshold (6s, within 5–8s window) or on page flip:
 *   - Runs Tier 0 spatial grouping on [Dispatchers.Default].
 *   - Runs Tier 1 `$Q` diagram shape recognition on `DIAGRAM` clusters on [Dispatchers.Default].
 *   - Persists `StrokeGroupEntity` rows to Room on [Dispatchers.IO].
 */
class LivingSyllabusIndexer(
    private val scope: CoroutineScope,
    private val strokeGroupDaoProvider: () -> StrokeGroupDao?,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idleThresholdMs: Long = DEFAULT_IDLE_THRESHOLD_MS
) {
    companion object {
        const val DEFAULT_IDLE_THRESHOLD_MS = 6_000L
    }

    private val inMemoryGroups = ConcurrentHashMap<String, List<StrokeGroup>>()
    private val idleJobs = ConcurrentHashMap<String, Job>()

    /**
     * In-memory Tier 0 update invoked on stroke commit.
     * Performs zero Room writes during active drawing and resets the page idle timer.
     */
    fun onStrokeCommitted(
        pageId: String,
        notebookId: String,
        pageStrokes: List<SharedStroke>
    ) {
        if (pageId.isBlank() || notebookId.isBlank()) return
        val snapshot = pageStrokes.toList()
        idleJobs.remove(pageId)?.cancel()
        // Update in-memory clusters strictly off UI thread.
        scope.launch(computeDispatcher) {
            val grouped = StrokeSpatialGrouper.groupStrokes(
                strokes = snapshot,
                pageId = pageId,
                notebookId = notebookId,
                nowMs = System.currentTimeMillis()
            )
            inMemoryGroups[pageId] = grouped
        }
        // Schedule Tier 1 $Q + Room persistence after idle window.
        val job = scope.launch(computeDispatcher) {
            delay(idleThresholdMs)
            runTier1AndPersist(pageId, notebookId, snapshot)
        }
        idleJobs[pageId] = job
    }

    /** Flushes Tier 0 + Tier 1 immediately when flipping away from [pageId]. */
    fun onPageFlip(
        pageId: String,
        notebookId: String,
        pageStrokes: List<SharedStroke>
    ) {
        if (pageId.isBlank() || notebookId.isBlank()) return
        idleJobs.remove(pageId)?.cancel()
        val snapshot = pageStrokes.toList()
        scope.launch(computeDispatcher) {
            runTier1AndPersist(pageId, notebookId, snapshot)
        }
    }

    fun getCachedGroups(pageId: String): List<StrokeGroup> = inMemoryGroups[pageId].orEmpty()

    private suspend fun runTier1AndPersist(
        pageId: String,
        notebookId: String,
        strokes: List<SharedStroke>
    ) {
        val nowMs = System.currentTimeMillis()
        val baseGroups = StrokeSpatialGrouper.groupStrokes(
            strokes = strokes,
            pageId = pageId,
            notebookId = notebookId,
            nowMs = nowMs
        )
        val byId = HashMap<String, SharedStroke>(strokes.size)
        for (s in strokes) byId[s.id] = s

        val classified = baseGroups.map { group ->
            if (group.kind != StrokeGroupKind.DIAGRAM) {
                group
            } else {
                val multiStroke = group.strokeIds.mapNotNull { id ->
                    byId[id]?.points?.takeIf { it.isNotEmpty() }?.map { p -> p.x to p.y }
                }
                val match = DollarQRecognizer.recognize(multiStroke)
                if (match != null) {
                    group.copy(
                        detectedShapeTag = match.shapeTag,
                        indexState = StrokeGroupIndexState.INDEXED,
                        updatedAtMs = nowMs
                    )
                } else {
                    group
                }
            }
        }
        inMemoryGroups[pageId] = classified

        val dao = runCatching { strokeGroupDaoProvider() }.getOrNull() ?: return
        scope.launch(ioDispatcher) {
            runCatching {
                dao.deleteGroupsForPage(pageId)
                if (classified.isNotEmpty()) {
                    dao.upsertGroups(classified.map { it.toEntity() })
                }
            }
        }
    }
}
