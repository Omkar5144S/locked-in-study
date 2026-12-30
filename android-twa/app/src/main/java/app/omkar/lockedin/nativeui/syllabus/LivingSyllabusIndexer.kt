package app.omkar.lockedin.nativeui.syllabus

import app.omkar.lockedin.data.db.StrokeGroupDao
import app.omkar.lockedin.data.db.StrokeGroupEntity
import app.omkar.lockedin.data.db.StrokeGroupSyllabusXrefEntity
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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

        /**
         * v3.5.39 G1: Remaps existing `stroke_group_syllabus_xref` rows when a stroke merge
         * or partial erase changes a cluster's deterministic `id`.
         *
         * - Exact ID matches are left intact by `replaceGroupsForPageWithXrefs` (no remap needed).
         * - Removed groups sharing at least one stroke ID with a new group transfer their xrefs
         *   to the best-overlapping new group (tie-breaking on highest stroke overlap, then ID).
         * - On `(newGroupId, nodeId)` conflict, the highest confidence entry wins.
         * - Removed groups with zero overlap against any new group are omitted so the DAO
         *   transaction cascade-deletes their orphaned xref rows.
         */
        fun planXrefMigration(
            oldGroups: List<StrokeGroupEntity>,
            oldXrefs: List<StrokeGroupSyllabusXrefEntity>,
            newGroups: List<StrokeGroupEntity>,
            nowMs: Long
        ): List<StrokeGroupSyllabusXrefEntity> {
            if (oldGroups.isEmpty() || oldXrefs.isEmpty() || newGroups.isEmpty()) return emptyList()
            val newIds = newGroups.map { it.id }.toSet()
            val xrefsByOldGroup = oldXrefs.groupBy { it.strokeGroupId }
            val newStrokeSets = newGroups.map { entity ->
                entity.id to entity.strokeIdsCsv.split(',').filter { it.isNotBlank() }.toSet()
            }
            val merged = LinkedHashMap<Pair<String, String>, StrokeGroupSyllabusXrefEntity>()

            for (oldGroup in oldGroups) {
                if (oldGroup.id in newIds) continue
                val attachedXrefs = xrefsByOldGroup[oldGroup.id] ?: continue
                val oldStrokes = oldGroup.strokeIdsCsv.split(',').filter { it.isNotBlank() }.toSet()
                if (oldStrokes.isEmpty()) continue

                var bestTargetId: String? = null
                var bestOverlap = 0
                for ((candidateId, candidateStrokes) in newStrokeSets) {
                    val overlap = oldStrokes.count { it in candidateStrokes }
                    if (overlap > bestOverlap ||
                        (overlap > 0 && overlap == bestOverlap && (bestTargetId == null || candidateId < bestTargetId))
                    ) {
                        bestOverlap = overlap
                        bestTargetId = candidateId
                    }
                }
                val targetId = bestTargetId ?: continue
                for (xref in attachedXrefs) {
                    val key = targetId to xref.nodeId
                    val candidate = xref.copy(strokeGroupId = targetId, updatedAtMs = maxOf(xref.updatedAtMs, nowMs))
                    val existing = merged[key]
                    if (existing == null || candidate.confidence > existing.confidence) {
                        merged[key] = candidate
                    }
                }
            }
            return merged.values.toList()
        }
    }

    private val inMemoryGroups = ConcurrentHashMap<String, List<StrokeGroup>>()
    private val idleJobs = ConcurrentHashMap<String, Job>()
    // v3.5.40 G1: Single global writer lock eliminates unbounded per-page Mutex retention.
    private val persistMutex = Mutex()

    internal fun trackedMutexCount(): Int = 1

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
        val newEntities = classified.map { it.toEntity() }
        withContext(ioDispatcher) {
            persistMutex.withLock {
                runCatching {
                    val oldGroups = dao.getGroupsForPage(pageId)
                    val oldIds = oldGroups.map { it.id }.toSet()
                    val newIds = newEntities.map { it.id }.toSet()
                    val removedIds = (oldIds - newIds).toList()
                    val preservedXrefs = if (removedIds.isNotEmpty() && newEntities.isNotEmpty()) {
                        val oldXrefs = removedIds.chunked(900).flatMap { chunk ->
                            dao.getXrefsForGroups(chunk)
                        }
                        planXrefMigration(oldGroups, oldXrefs, newEntities, nowMs)
                    } else {
                        emptyList()
                    }
                    if (preservedXrefs.isEmpty()) {
                        dao.replaceGroupsForPage(pageId, newEntities)
                    } else {
                        dao.replaceGroupsForPageWithXrefs(pageId, newEntities, preservedXrefs)
                    }
                }
            }
        }
    }
}
