package app.omkar.lockedin.nativeui.syllabus

import app.omkar.lockedin.data.db.StrokeGroupDao
import app.omkar.lockedin.data.db.StrokeGroupEntity
import app.omkar.lockedin.data.db.StrokeGroupSyllabusXrefEntity
import app.omkar.lockedin.data.db.SyllabusNodeDao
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
 * v3.5.43 G3/G4: Summary metrics returned by Tier 2 + Tier 3 dirty-queue batch processing.
 */
data class BatchProcessReport(
    val processed: Int = 0,
    val ocrSuccess: Int = 0,
    val ocrSkippedUnavailable: Int = 0,
    val xrefsWritten: Int = 0,
    val indexedCount: Int = 0,
    val skippedCount: Int = 0
)

/**
 * v3.5.38 G1/G2 + v3.5.43 G3/G4: Silent background coordinator for Living Syllabus Tiers 0–3.
 *
 * - On stroke commit: updates in-memory cluster cache ONLY (zero DB writes during active drawing).
 * - After idle threshold (6s, within 5–8s window), on page flip, or on notebook close:
 *   - Runs Tier 0 spatial grouping on [Dispatchers.Default].
 *   - Runs Tier 1 `$Q` diagram shape recognition on `DIAGRAM` clusters on [Dispatchers.Default].
 *   - Persists `StrokeGroupEntity` rows to Room on [Dispatchers.IO].
 *   - Runs Tier 2 batched ML Kit Digital Ink OCR (one line at a time, graceful Play-services fallback).
 *   - Runs Tier 3 Aho-Corasick concept matching and persists `stroke_group_syllabus_xref` rows.
 */
class LivingSyllabusIndexer(
    private val scope: CoroutineScope,
    private val strokeGroupDaoProvider: () -> StrokeGroupDao?,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idleThresholdMs: Long = DEFAULT_IDLE_THRESHOLD_MS,
    private val syllabusNodeDaoProvider: () -> SyllabusNodeDao? = { null },
    private val ocrEngine: HandwritingOcrEngine? = null,
    private val conceptMatcherProvider: (suspend () -> AhoCorasickConceptMatcher?)? = null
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
        // Schedule Tier 1 $Q + Room persistence + Tier 2/3 batch indexing after idle window.
        val job = scope.launch(computeDispatcher) {
            delay(idleThresholdMs)
            runTier1AndPersist(pageId, notebookId, snapshot)
            if (ocrEngine != null || conceptMatcherProvider != null) {
                processDirtyGroupsForPage(pageId, snapshot.associateBy { it.id })
            }
        }
        idleJobs[pageId] = job
    }

    /** Flushes Tier 0–3 immediately when flipping away from [pageId]. */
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
            processDirtyGroupsForPage(pageId, snapshot.associateBy { it.id })
        }
    }

    /** v3.5.43 G3: Flushes Tier 0–3 immediately when closing a notebook (`CANVAS` -> shelf). */
    fun onNotebookClose(
        pageId: String,
        notebookId: String,
        pageStrokes: List<SharedStroke>
    ) {
        if (pageId.isBlank() || notebookId.isBlank()) return
        idleJobs.remove(pageId)?.cancel()
        val snapshot = pageStrokes.toList()
        scope.launch(computeDispatcher) {
            runTier1AndPersist(pageId, notebookId, snapshot)
            processDirtyGroupsForPage(pageId, snapshot.associateBy { it.id })
        }
    }

    /**
     * v3.5.43 G3/G4: Processes all dirty (`index_state == 0`) stroke groups across pages
     * (suitable for idle background runs or WorkManager workers).
     */
    suspend fun flushDirtyQueue(
        strokesByPage: Map<String, List<SharedStroke>> = emptyMap(),
        limit: Int = 64
    ): BatchProcessReport {
        val dao = runCatching { strokeGroupDaoProvider() }.getOrNull() ?: return BatchProcessReport()
        val dirty = withContext(ioDispatcher) {
            runCatching { dao.getDirtyGroups(limit) }.getOrDefault(emptyList())
        }
        if (dirty.isEmpty()) return BatchProcessReport()
        val strokesIndex = HashMap<String, SharedStroke>()
        for ((_, pageStrokes) in strokesByPage) {
            for (s in pageStrokes) strokesIndex[s.id] = s
        }
        return processGroupBatch(dao, dirty, strokesIndex)
    }

    /**
     * v3.5.43 G3/G4: Runs Tier 2 OCR (one line at a time) and Tier 3 Aho-Corasick matching
     * on dirty (`index_state == 0`) groups for [pageId].
     */
    suspend fun processDirtyGroupsForPage(
        pageId: String,
        strokesById: Map<String, SharedStroke>
    ): BatchProcessReport {
        if (pageId.isBlank()) return BatchProcessReport()
        val dao = runCatching { strokeGroupDaoProvider() }.getOrNull() ?: return BatchProcessReport()
        val dirty = withContext(ioDispatcher) {
            runCatching { dao.getGroupsForPageByState(pageId, StrokeGroupIndexState.DIRTY) }
                .getOrDefault(emptyList())
        }
        if (dirty.isEmpty()) return BatchProcessReport()
        return processGroupBatch(dao, dirty, strokesById)
    }

    private suspend fun ensureMatcherSeeded(): AhoCorasickConceptMatcher? {
        val provider = conceptMatcherProvider ?: return null
        val matcher = runCatching { provider() }.getOrNull() ?: return null
        val nodeDao = runCatching { syllabusNodeDaoProvider() }.getOrNull()
        if (nodeDao != null) {
            withContext(ioDispatcher) {
                runCatching {
                    if (nodeDao.countNodes() == 0) {
                        nodeDao.upsertTree(matcher.tree.nodeEntities, matcher.tree.closures)
                    }
                }
            }
        }
        return matcher
    }

    private suspend fun processGroupBatch(
        dao: StrokeGroupDao,
        dirtyGroups: List<StrokeGroupEntity>,
        strokesById: Map<String, SharedStroke>
    ): BatchProcessReport {
        if (dirtyGroups.isEmpty()) return BatchProcessReport()
        val matcher = ensureMatcherSeeded()
        val engine = ocrEngine
        var processed = 0
        var ocrSuccess = 0
        var ocrUnavailable = 0
        var xrefsWritten = 0
        var indexedCount = 0
        var skippedCount = 0

        for (group in dirtyGroups) {
            processed++
            val nowMs = System.currentTimeMillis()
            val groupStrokes = group.strokeIdsCsv
                .split(',')
                .filter { it.isNotBlank() }
                .mapNotNull { strokesById[it] }

            var recognizedText = group.recognizedText
            var hadOcrHit = !recognizedText.isNullOrBlank()

            // Tier 2: One-line-at-a-time OCR on text lines (skip gracefully when Play services missing).
            if (group.kind == StrokeGroupKind.TEXT_LINE.name && recognizedText.isNullOrBlank() && engine != null) {
                if (!engine.isAvailable()) {
                    ocrUnavailable++
                } else if (groupStrokes.isNotEmpty()) {
                    when (val result = runCatching { engine.recognizeLine(groupStrokes) }.getOrElse {
                        OcrResult.Unavailable("engine_threw:${it.javaClass.simpleName}")
                    }) {
                        is OcrResult.Success -> {
                            recognizedText = result.text.trim()
                            if (recognizedText.isNotBlank()) {
                                hadOcrHit = true
                                ocrSuccess++
                            }
                        }
                        is OcrResult.Unavailable -> {
                            ocrUnavailable++
                        }
                        is OcrResult.Skipped -> Unit
                    }
                }
            }

            // Tier 3: O(N+M) Aho-Corasick text matching + Tier 1 $Q shape-tag lookup.
            val matches = matcher?.match(
                recognizedText = recognizedText,
                detectedShapeTag = group.detectedShapeTag
            ).orEmpty()

            val xrefs = matches.map { m ->
                StrokeGroupSyllabusXrefEntity(
                    strokeGroupId = group.id,
                    nodeId = m.nodeId,
                    confidence = m.confidence,
                    sourceTier = m.sourceTier,
                    updatedAtMs = nowMs,
                    signalSource = m.signalSource,
                    isUserConfirmed = false
                )
            }

            val nextState = if (xrefs.isNotEmpty() || hadOcrHit || !group.detectedShapeTag.isNullOrBlank()) {
                indexedCount++
                StrokeGroupIndexState.INDEXED
            } else {
                skippedCount++
                StrokeGroupIndexState.SKIPPED
            }

            withContext(ioDispatcher) {
                persistMutex.withLock {
                    runCatching {
                        if (xrefs.isNotEmpty()) {
                            dao.upsertXrefs(xrefs)
                            xrefsWritten += xrefs.size
                        }
                        dao.updateRecognizedTextAndState(
                            groupId = group.id,
                            recognizedText = recognizedText,
                            indexState = nextState,
                            updatedAtMs = nowMs
                        )
                    }
                }
            }
        }

        return BatchProcessReport(
            processed = processed,
            ocrSuccess = ocrSuccess,
            ocrSkippedUnavailable = ocrUnavailable,
            xrefsWritten = xrefsWritten,
            indexedCount = indexedCount,
            skippedCount = skippedCount
        )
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
                    val nextState = if (conceptMatcherProvider != null) {
                        // Leave DIRTY so Tier 3 links shapeTag -> syllabus_xref and marks INDEXED.
                        StrokeGroupIndexState.DIRTY
                    } else {
                        StrokeGroupIndexState.INDEXED
                    }
                    group.copy(
                        detectedShapeTag = match.shapeTag,
                        indexState = nextState,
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
