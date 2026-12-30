package app.omkar.lockedin.nativeui.spatial

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * v3.5.46 G2: Immutable viewport/camera query input for Spatial Memory ghost overlay lookups.
 */
data class GhostViewportQuery(
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int,
    val topicId: Int = -1,
    val excludePageId: Long = -1L,
    val limit: Int = SpatialMemorySearcher.DEFAULT_LIMIT,
    val lassoPolygon: List<SpatialPoint>? = null
) {
    fun normalizedBounds(): SpatialBounds =
        SpatialGeometryFilter.normalizeQueryBounds(minX, maxX, minY, maxY)
}

/**
 * v3.5.46 G2: Immutable ghost overlay cluster snapshot safe to hand to future Compose renderers.
 * Contains read-only decoded stroke batches and metadata; never mutates source stroke tables.
 */
data class GhostOverlayCluster(
    val clusterId: Long,
    val pageId: Long,
    val topicId: Int,
    val bounds: SpatialBounds,
    val strokes: List<SpatialStrokeBatch>,
    val colorHintArgb: Int
)

/**
 * v3.5.46 G2: Lightweight immutable UI state exposed by [GhostOverlayController].
 * Rendering of ghost strokes is intentionally deferred to 3.6.x/3.7.x.
 */
data class GhostOverlayState(
    val isLoading: Boolean = false,
    val clusters: List<GhostOverlayCluster> = emptyList(),
    val queryCount: Long = 0L,
    val lastQueryElapsedMs: Long = 0L,
    val activeViewport: GhostViewportQuery? = null,
    val error: String? = null
)

/**
 * v3.5.46 G2: Debounced (default 100ms) ViewModel-layer coordinator feeding [GhostOverlayState]
 * from [SpatialMemorySearcher]. Coalesces rapid viewport pan/zoom events to avoid R*-Tree query spam.
 */
class GhostOverlayController(
    private val searcher: SpatialMemorySearcher,
    private val scope: CoroutineScope,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private val _state = MutableStateFlow(GhostOverlayState())
    val state: StateFlow<GhostOverlayState> = _state.asStateFlow()

    private var pendingJob: Job? = null
    private var lastSubmittedViewport: GhostViewportQuery? = null
    private var lastQueryExecutedAtMs: Long = -1L

    /**
     * Queues a viewport update with debounce + minimum-interval throttling (max 10 Hz on
     * low-RAM devices) so continuous pan/zoom never spams R*-Tree lookups.
     */
    fun onViewportChanged(viewport: GhostViewportQuery) {
        if (viewport == lastSubmittedViewport && !_state.value.isLoading && pendingJob?.isActive != true) {
            return
        }
        lastSubmittedViewport = viewport
        pendingJob?.cancel()
        pendingJob = scope.launch {
            val now = clockMs()
            val sinceLast = if (lastQueryExecutedAtMs >= 0L) (now - lastQueryExecutedAtMs).coerceAtLeast(0L) else minIntervalMs
            val throttleWait = (minIntervalMs - sinceLast).coerceAtLeast(0L)
            val waitMs = maxOf(debounceMs.coerceAtLeast(0L), throttleWait)
            if (waitMs > 0L) {
                delay(waitMs)
            }
            executeQuery(viewport)
        }
    }

    /** Clears active ghost suggestions and cancels any pending debounced lookup. */
    fun clear() {
        pendingJob?.cancel()
        pendingJob = null
        lastSubmittedViewport = null
        _state.value = GhostOverlayState(queryCount = _state.value.queryCount)
    }

    private suspend fun executeQuery(viewport: GhostViewportQuery) {
        val current = _state.value
        _state.value = current.copy(isLoading = true, activeViewport = viewport, error = null)
        val startedAt = clockMs()
        lastQueryExecutedAtMs = startedAt
        val bounds = viewport.normalizedBounds()
        runCatching {
            searcher.searchRegion(
                queryMinX = bounds.minX,
                queryMaxX = bounds.maxX,
                queryMinY = bounds.minY,
                queryMaxY = bounds.maxY,
                topicId = viewport.topicId,
                excludePageId = viewport.excludePageId,
                limit = viewport.limit,
                lassoPolygon = viewport.lassoPolygon
            )
        }.onSuccess { matches ->
            val elapsed = (clockMs() - startedAt).coerceAtLeast(0L)
            val ghosts = matches.map { m ->
                GhostOverlayCluster(
                    clusterId = m.clusterId,
                    pageId = m.pageId,
                    topicId = m.topicId,
                    bounds = m.bounds,
                    strokes = m.strokes.map { s -> s.copy(points = s.points.toList()) },
                    colorHintArgb = m.colorHintArgb
                )
            }
            _state.value = GhostOverlayState(
                isLoading = false,
                clusters = ghosts,
                queryCount = current.queryCount + 1L,
                lastQueryElapsedMs = elapsed,
                activeViewport = viewport,
                error = null
            )
        }.onFailure { err ->
            val elapsed = (clockMs() - startedAt).coerceAtLeast(0L)
            _state.value = current.copy(
                isLoading = false,
                queryCount = current.queryCount + 1L,
                lastQueryElapsedMs = elapsed,
                activeViewport = viewport,
                error = err.message ?: err.javaClass.simpleName
            )
        }
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS: Long = 100L
        const val DEFAULT_MIN_INTERVAL_MS: Long = 100L // max 10 Hz during continuous pan/zoom
    }
}
