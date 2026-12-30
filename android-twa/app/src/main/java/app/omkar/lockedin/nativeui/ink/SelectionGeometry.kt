package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import kotlin.math.max
import kotlin.math.min

/**
 * v3.4.1.4 G4: Cached bounding box + coarse 4-point outline for fast lasso / rectangle hit-testing.
 * Stored out-of-line so [SharedStroke] / [NormalizedPoint] models remain untouched.
 */
data class StrokeSkeleton(
    val strokeId: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val coarseOutline: List<NormalizedPoint>
) {
    fun overlaps(rLeft: Float, rTop: Float, rRight: Float, rBottom: Float): Boolean =
        left <= rRight && right >= rLeft && top <= rBottom && bottom >= rTop
}

class StrokeSkeletonCache {
    private val cache = HashMap<String, Pair<Int, StrokeSkeleton>>()

    /** Diagnostic counters from the most recent query (for tests & perf reporting). */
    var lastPointsTested: Int = 0
        private set
    var lastStrokesSkippedByBbox: Int = 0
        private set

    fun getOrBuild(stroke: SharedStroke): StrokeSkeleton? {
        if (stroke.points.isEmpty()) return null
        val sig = stroke.points.size * 31 + stroke.points.first().hashCode() + stroke.points.last().hashCode()
        val existing = cache[stroke.id]
        if (existing != null && existing.first == sig) return existing.second

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in stroke.points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        val outline = listOf(
            NormalizedPoint(minX, minY),
            NormalizedPoint(maxX, minY),
            NormalizedPoint(maxX, maxY),
            NormalizedPoint(minX, maxY)
        )
        val built = StrokeSkeleton(stroke.id, minX, minY, maxX, maxY, outline)
        cache[stroke.id] = sig to built
        return built
    }

    fun prune(liveIds: Set<String>) {
        cache.keys.retainAll(liveIds)
    }

    fun clear() {
        cache.clear()
        lastPointsTested = 0
        lastStrokesSkippedByBbox = 0
    }

    internal fun resetMetrics() {
        lastPointsTested = 0
        lastStrokesSkippedByBbox = 0
    }

    internal fun recordSkipped() {
        lastStrokesSkippedByBbox++
    }

    internal fun recordPointsTested(count: Int) {
        lastPointsTested += count
    }
}

enum class SelectionMode {
    LASSO,
    RECTANGLE
}

object SelectionGeometry {

    /**
     * Two-phase lasso hit-test:
     * 1. Cheap skeleton bbox overlap check skips non-intersecting strokes in O(1).
     * 2. Full point-in-polygon check runs only for candidates passing the bbox check.
     */
    fun selectStrokesByLassoCached(
        strokes: List<SharedStroke>,
        lassoPolygon: List<NormalizedPoint>,
        cache: StrokeSkeletonCache
    ): List<SharedStroke> {
        cache.resetMetrics()
        if (lassoPolygon.size < 3) return emptyList()
        val lLeft = lassoPolygon.minOf { it.x }
        val lTop = lassoPolygon.minOf { it.y }
        val lRight = lassoPolygon.maxOf { it.x }
        val lBottom = lassoPolygon.maxOf { it.y }

        val result = ArrayList<SharedStroke>()
        for (stroke in strokes) {
            if (stroke.isEraser) continue
            val skel = cache.getOrBuild(stroke) ?: continue
            if (!skel.overlaps(lLeft, lTop, lRight, lBottom)) {
                cache.recordSkipped()
                continue
            }
            // Test coarse 4-point outline first, then full points only if needed
            var hit = skel.coarseOutline.any { WhiteboardModel.pointInPolygon(it, lassoPolygon) }
            if (hit) {
                cache.recordPointsTested(skel.coarseOutline.size)
            } else {
                cache.recordPointsTested(stroke.points.size)
                hit = stroke.points.any { WhiteboardModel.pointInPolygon(it, lassoPolygon) }
            }
            if (hit) {
                result.add(stroke)
            }
        }
        return result
    }

    /**
     * Selects every non-eraser stroke whose cached bounding box intersects the normalized drag rectangle.
     */
    fun selectStrokesByRectangle(
        strokes: List<SharedStroke>,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        cache: StrokeSkeletonCache
    ): List<SharedStroke> {
        cache.resetMetrics()
        val rLeft = min(x1, x2)
        val rTop = min(y1, y2)
        val rRight = max(x1, x2)
        val rBottom = max(y1, y2)

        val result = ArrayList<SharedStroke>()
        for (stroke in strokes) {
            if (stroke.isEraser) continue
            val skel = cache.getOrBuild(stroke) ?: continue
            if (skel.overlaps(rLeft, rTop, rRight, rBottom)) {
                result.add(stroke)
            } else {
                cache.recordSkipped()
            }
        }
        return result
    }

    fun moveStrokes(
        strokes: List<SharedStroke>,
        selectedIds: Set<String>,
        dx: Float,
        dy: Float,
        clampToUnitSquare: Boolean = true
    ): List<SharedStroke> = strokes.map { s ->
        if (s.id !in selectedIds) s
        else s.copy(
            points = s.points.map { p ->
                val nx = p.x + dx
                val ny = p.y + dy
                if (clampToUnitSquare) NormalizedPoint(nx.coerceIn(0f, 1f), ny.coerceIn(0f, 1f))
                else NormalizedPoint(nx, ny)
            }
        )
    }

    fun recolorStrokes(
        strokes: List<SharedStroke>,
        selectedIds: Set<String>,
        colorArgb: Long
    ): List<SharedStroke> = strokes.map { s ->
        if (s.id !in selectedIds) s else s.copy(colorArgb = colorArgb)
    }

    fun deleteStrokes(
        strokes: List<SharedStroke>,
        selectedIds: Set<String>
    ): List<SharedStroke> = strokes.filterNot { it.id in selectedIds }
}

/**
 * v3.5.34 G2: Selection handle visual and touch-target invariants.
 * Visual corner dots stay compact (10–12dp diameter = 5–6dp radius),
 * while invisible hit targets stay generous (24dp diameter = 12dp radius).
 */
object SelectionHandleMetrics {
    const val VISUAL_MIN_RADIUS_DP = 5f
    const val VISUAL_BASE_RADIUS_DP = 5.5f
    const val VISUAL_MAX_RADIUS_DP = 6f
    const val TOUCH_TARGET_DIAMETER_DP = 24f

    fun visualRadiusPx(densityPx: Float, zoomScale: Float): Float {
        val safeDensity = densityPx.coerceAtLeast(0.5f)
        val safeZoom = zoomScale.coerceIn(0.5f, 4f)
        return ((VISUAL_BASE_RADIUS_DP * safeDensity) / safeZoom)
            .coerceIn(VISUAL_MIN_RADIUS_DP * safeDensity, VISUAL_MAX_RADIUS_DP * safeDensity)
    }

    fun normalizedHitRadius(canvasMinDimPx: Float, densityPx: Float): Float {
        val minDim = canvasMinDimPx.coerceAtLeast(1f)
        val targetRadiusPx = (TOUCH_TARGET_DIAMETER_DP * 0.5f) * densityPx.coerceAtLeast(0.5f)
        return (targetRadiusPx / minDim).coerceIn(0.035f, 0.12f)
    }

    fun shouldShowHandles(hasSelection: Boolean, isDragging: Boolean): Boolean =
        hasSelection && !isDragging
}
