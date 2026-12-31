package app.omkar.lockedin.nativeui.ui.notebook

import androidx.annotation.Keep
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.omkar.lockedin.data.db.MistakeDnaDao
import app.omkar.lockedin.data.db.SyllabusNodeDao
import app.omkar.lockedin.data.spatial.SpatialMemoryDatabase
import app.omkar.lockedin.nativeui.spatial.Constellation2dEdgeKind
import app.omkar.lockedin.nativeui.spatial.Constellation2dEngine
import app.omkar.lockedin.nativeui.spatial.Constellation2dGraph
import app.omkar.lockedin.nativeui.spatial.Constellation2dLoader
import app.omkar.lockedin.nativeui.spatial.Constellation2dNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.omkar.lockedin.nativeui.spatial.Constellation2dNodeKind
import app.omkar.lockedin.nativeui.spatial.GhostOverlayCluster
import app.omkar.lockedin.nativeui.spatial.GhostViewportQuery
import app.omkar.lockedin.nativeui.spatial.SpatialBounds
import app.omkar.lockedin.nativeui.spatial.SpatialGeometryFilter
import app.omkar.lockedin.nativeui.spatial.SpatialMemorySearcher
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

// Hoisted PathEffects (zero per-frame allocations inside draw blocks).
private val MISTAKE_DNA_DASH_EFFECT: PathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
private val DEEP_CLOSURE_DASH_EFFECT: PathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f)

/**
 * v3.6.4 G1: Pure-Kotlin math helpers for Spatial Memory Ghost Overlay rendering.
 * Uses pure alpha blending (no platform blur effects) and 2-stage R*-Tree viewport bounds.
 */
@Keep
object GhostOverlayRenderMath {

    const val MIN_GHOST_ALPHA: Float = 0.06f
    const val MAX_GHOST_ALPHA: Float = 0.34f
    const val DEFAULT_BASE_ALPHA: Float = 0.22f

    /**
     * Computes deterministic alpha-blended opacity for a ghost stroke cluster.
     * Same-topic clusters render slightly clearer than cross-topic context ghosts.
     */
    fun computeGhostAlpha(
        recencyWeight: Float,
        isSameTopic: Boolean,
        baseAlpha: Float = DEFAULT_BASE_ALPHA
    ): Float {
        val clampedRecency = recencyWeight.coerceIn(0f, 1f)
        val topicMult = if (isSameTopic) 1.0f else 0.72f
        val alpha = baseAlpha * topicMult * (0.55f + 0.45f * clampedRecency)
        return alpha.coerceIn(MIN_GHOST_ALPHA, MAX_GHOST_ALPHA)
    }

    /**
     * Projects the current camera transform `(panX, panY, zoomScale)` into normalized
     * `[0..COORD_SCALE]` bounds suitable for [GhostViewportQuery] / R*-Tree Stage 1 lookup.
     */
    fun viewportToNormalizedQuery(
        panX: Float,
        panY: Float,
        zoomScale: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        topicId: Int = -1,
        excludePageId: Long = -1L,
        limit: Int = SpatialMemorySearcher.DEFAULT_LIMIT
    ): GhostViewportQuery {
        val w = viewportWidth.coerceAtLeast(1f)
        val h = viewportHeight.coerceAtLeast(1f)
        val z = zoomScale.coerceIn(0.25f, 8f)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val normLeft = ((0f - cx - panX) / z + cx) / w
        val normRight = ((w - cx - panX) / z + cx) / w
        val normTop = ((0f - cy - panY) / z + cy) / h
        val normBottom = ((h - cy - panY) / z + cy) / h
        val bounds = SpatialGeometryFilter.normalizeQueryBounds(
            rawMinX = SpatialMemoryDatabase.normalizeCoord(normLeft.coerceIn(0f, 1f)),
            rawMaxX = SpatialMemoryDatabase.normalizeCoord(normRight.coerceIn(0f, 1f)),
            rawMinY = SpatialMemoryDatabase.normalizeCoord(normTop.coerceIn(0f, 1f)),
            rawMaxY = SpatialMemoryDatabase.normalizeCoord(normBottom.coerceIn(0f, 1f))
        )
        return GhostViewportQuery(
            minX = bounds.minX,
            maxX = bounds.maxX,
            minY = bounds.minY,
            maxY = bounds.maxY,
            topicId = topicId,
            excludePageId = excludePageId,
            limit = limit
        )
    }

    /**
     * Filters decoded ghost clusters to those whose AABB overlaps the visible [viewportBounds].
     */
    fun filterVisibleClusters(
        clusters: List<GhostOverlayCluster>,
        viewportBounds: SpatialBounds
    ): List<GhostOverlayCluster> {
        if (clusters.isEmpty()) return emptyList()
        return clusters.filter { it.bounds.overlaps(viewportBounds) }
    }
}

/**
 * v3.6.4 G1: Phase-isolated Ghost Overlay canvas placed beneath the active ink layer.
 * Uses pure alpha blending inside `drawWithCache` — strictly NO platform blur effects,
 * NO active stroke state hoisting, and NO mutation of notebook strokes.
 */
@Composable
internal fun GhostOverlayLayer(
    clusters: List<GhostOverlayCluster>,
    zoomScale: Float,
    panOffsetX: Float,
    panOffsetY: Float,
    activeTopicId: Int = -1,
    isLightPaper: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (clusters.isEmpty()) return
    val fallbackTint = if (isLightPaper) Color(0xFF334155) else Color(0xFF94A3B8)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val visibleBounds = GhostOverlayRenderMath.viewportToNormalizedQuery(
                    panX = panOffsetX,
                    panY = panOffsetY,
                    zoomScale = zoomScale,
                    viewportWidth = w,
                    viewportHeight = h
                ).normalizedBounds()
                val visible = GhostOverlayRenderMath.filterVisibleClusters(clusters, visibleBounds)

                data class CachedGhost(val path: Path, val color: Color, val strokeWidth: Float)
                val cachedPaths = ArrayList<CachedGhost>()
                val total = visible.size.coerceAtLeast(1)
                for ((idx, cluster) in visible.withIndex()) {
                    val recency = 1f - (idx.toFloat() / total.toFloat()) * 0.5f
                    val sameTopic = activeTopicId >= 0 && cluster.topicId == activeTopicId
                    val alpha = GhostOverlayRenderMath.computeGhostAlpha(recency, sameTopic)
                    val baseColor = if (cluster.colorHintArgb != 0) Color(cluster.colorHintArgb) else fallbackTint
                    val drawColor = baseColor.copy(alpha = alpha)
                    val path = Path()
                    for (stroke in cluster.strokes) {
                        val pts = stroke.points
                        if (pts.isEmpty()) continue
                        path.moveTo(pts[0].x * w, pts[0].y * h)
                        if (pts.size == 1) {
                            path.lineTo(pts[0].x * w + 0.5f, pts[0].y * h + 0.5f)
                        } else {
                            for (i in 1 until pts.size) {
                                path.lineTo(pts[i].x * w, pts[i].y * h)
                            }
                        }
                    }
                    cachedPaths.add(CachedGhost(path, drawColor, strokeWidth = 2.4f))
                }

                onDrawBehind {
                    if (cachedPaths.isEmpty()) return@onDrawBehind
                    withTransform({
                        translate(left = panOffsetX, top = panOffsetY)
                        scale(scaleX = zoomScale, scaleY = zoomScale, pivot = Offset(w * 0.5f, h * 0.5f))
                    }) {
                        for (item in cachedPaths) {
                            drawPath(
                                path = item.path,
                                color = item.color,
                                style = Stroke(
                                    width = item.strokeWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }
            }
    )
}

/**
 * v3.6.4 G1: Interactive zoomable, pannable Constellation 2D modal showing notes/concepts
 * connected by Living Syllabus closure edges and Mistake DNA links.
 */
@Composable
internal fun Constellation2dOverlayDialog(
    graph: Constellation2dGraph,
    syllabusNodeDao: SyllabusNodeDao? = null,
    mistakeDnaDao: MistakeDnaDao? = null,
    onOpenNote: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    var loadedGraph by remember(graph) { mutableStateOf(graph) }
    LaunchedEffect(graph, syllabusNodeDao, mistakeDnaDao) {
        if (graph.nodes.isEmpty() && (syllabusNodeDao != null || mistakeDnaDao != null)) {
            loadedGraph = withContext(Dispatchers.IO) {
                Constellation2dLoader.load(
                    syllabusNodeDao = syllabusNodeDao,
                    mistakeDnaDao = mistakeDnaDao
                )
            }
        }
    }
    val activeGraph = loadedGraph
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var showClosureEdges by remember { mutableStateOf(true) }
    var showMistakeEdges by remember { mutableStateOf(true) }
    var showNoteEdges by remember { mutableStateOf(true) }
    var selectedNode by remember(activeGraph) { mutableStateOf<Constellation2dNode?>(activeGraph.nodes.firstOrNull()) }
    val nodeMap = remember(activeGraph) { activeGraph.nodeById }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Constellation 2D",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    val deepLabel = if (activeGraph.deepClosureEdgeCount > 0) " · ${activeGraph.deepClosureEdgeCount} deep ancestry" else ""
                    Text(
                        text = "${activeGraph.nodes.size} nodes · ${activeGraph.chapterCount} chapters · ${activeGraph.edges.size} links$deepLabel (Closure + Mistake DNA)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("Close")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showClosureEdges,
                    onClick = { showClosureEdges = !showClosureEdges },
                    label = { Text("Syllabus", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = showMistakeEdges,
                    onClick = { showMistakeEdges = !showMistakeEdges },
                    label = { Text("Mistake DNA", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = showNoteEdges,
                    onClick = { showNoteEdges = !showNoteEdges },
                    label = { Text("Notes", style = MaterialTheme.typography.labelSmall) }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusLg))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextZoom = (zoomScale * zoom).coerceIn(0.8f, 3.5f)
                            zoomScale = nextZoom
                            val maxPanX = size.width * (nextZoom - 0.8f).coerceAtLeast(0.2f) * 0.6f
                            val maxPanY = size.height * (nextZoom - 0.8f).coerceAtLeast(0.2f) * 0.6f
                            panX = (panX + pan.x).coerceIn(-maxPanX, maxPanX)
                            panY = (panY + pan.y).coerceIn(-maxPanY, maxPanY)
                        }
                    }
                    .pointerInput(activeGraph, zoomScale, panX, panY) {
                        detectTapGestures(
                            onDoubleTap = {
                                zoomScale = 1f
                                panX = 0f
                                panY = 0f
                            },
                            onTap = { tap ->
                                val hit = Constellation2dEngine.hitTestNode(
                                    nodes = activeGraph.nodes,
                                    tapX = tap.x,
                                    tapY = tap.y,
                                    viewportWidth = size.width.toFloat(),
                                    viewportHeight = size.height.toFloat(),
                                    zoomScale = zoomScale,
                                    panX = panX,
                                    panY = panY
                                )
                                if (hit != null) selectedNode = hit
                            }
                        )
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panX
                            translationY = panY
                        }
                ) {
                    drawRect(Brush.verticalGradient(listOf(palette.surface0, palette.surface1)))
                    val w = size.width
                    val h = size.height

                    for (edge in activeGraph.edges) {
                        val drawIt = when (edge.kind) {
                            Constellation2dEdgeKind.CLOSURE -> showClosureEdges
                            Constellation2dEdgeKind.MISTAKE_DNA -> showMistakeEdges
                            Constellation2dEdgeKind.NOTE_LINK -> showNoteEdges
                        }
                        if (!drawIt) continue
                        val from = nodeMap[edge.fromId] ?: continue
                        val to = nodeMap[edge.toId] ?: continue
                        val isDeepClosure = edge.kind == Constellation2dEdgeKind.CLOSURE && edge.depth > 1
                        val col = when (edge.kind) {
                            Constellation2dEdgeKind.CLOSURE ->
                                palette.primary.copy(alpha = if (isDeepClosure) 0.24f + 0.25f * edge.strength else 0.35f + 0.4f * edge.strength)
                            Constellation2dEdgeKind.MISTAKE_DNA -> CrimsonAlert.copy(alpha = 0.45f + 0.45f * edge.strength)
                            Constellation2dEdgeKind.NOTE_LINK -> EmeraldFocus.copy(alpha = 0.38f + 0.35f * edge.strength)
                        }
                        drawLine(
                            color = col,
                            start = Offset(from.x * w, from.y * h),
                            end = Offset(to.x * w, to.y * h),
                            strokeWidth = when {
                                edge.kind == Constellation2dEdgeKind.MISTAKE_DNA -> 2.5f
                                isDeepClosure -> 1.4f
                                else -> 1.8f
                            },
                            pathEffect = when {
                                edge.kind == Constellation2dEdgeKind.MISTAKE_DNA -> MISTAKE_DNA_DASH_EFFECT
                                isDeepClosure -> DEEP_CLOSURE_DASH_EFFECT
                                else -> null
                            }
                        )
                    }

                    for (node in activeGraph.nodes) {
                        val center = Offset(node.x * w, node.y * h)
                        val nodeColor = when (node.kind) {
                            Constellation2dNodeKind.SYLLABUS_ROOT -> palette.primary
                            Constellation2dNodeKind.SYLLABUS_CHAPTER -> AmberStreak
                            Constellation2dNodeKind.NOTE -> EmeraldFocus
                            Constellation2dNodeKind.MISTAKE_CONCEPT -> CrimsonAlert
                        }
                        val radius = (8f * node.weight).coerceIn(6f, 16f)
                        drawCircle(color = nodeColor.copy(alpha = 0.22f), radius = radius * 1.85f, center = center)
                        drawCircle(color = nodeColor, radius = radius, center = center)
                        if (selectedNode?.id == node.id) {
                            drawCircle(
                                color = palette.textPrimary,
                                radius = radius + 4.5f,
                                center = center,
                                style = Stroke(width = 2.4f)
                            )
                        }
                    }
                }
            }

            selectedNode?.let { node ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(palette.surface1)
                        .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = node.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = node.subtitle.ifBlank { node.kind.name.replace('_', ' ') },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    if (node.kind == Constellation2dNodeKind.NOTE && onOpenNote != null) {
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { onOpenNote(node.id.removePrefix("note::")) }) {
                            Text("Open")
                        }
                    }
                }
            }
        }
    }
}
