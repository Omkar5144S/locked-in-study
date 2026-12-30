package app.omkar.lockedin.nativeui.ink

import androidx.annotation.Keep
import app.omkar.lockedin.nativeui.ui.rooms.InkPoint
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import kotlin.math.hypot
import kotlin.math.max

/**
 * v3.6.2 G1: Eraser mode matching Samsung P0 UX semantics.
 * - [STROKE]: removes whole targeted strokes touched by eraser.
 * - [AREA]: intersects stroke samples against a circle or lasso polygon, splitting freehand
 *   strokes into surviving contiguous segments without altering non-targeted object types.
 */
@Keep
enum class EraseMode(val wireName: String) {
    STROKE("stroke"),
    AREA("area");

    companion object {
        fun fromWireName(value: String?): EraseMode =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: STROKE
    }
}

/**
 * v3.6.2 G1: Object-type filter set for targeted erasing (e.g. "erase highlighter only").
 */
@Keep
enum class EraseObjectFilter(val wireName: String) {
    PEN("pen"),
    HIGHLIGHT("highlight"),
    TAPE("tape"),
    SHAPE("shape");

    companion object {
        val ALL: Set<EraseObjectFilter> = entries.toSet()

        fun fromWireName(value: String?): EraseObjectFilter? =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) }
    }
}

/**
 * v3.6.2 G1: Pure-Kotlin eraser engine supporting both whole-stroke and area (circle/lasso)
 * erasure with object-type filtering. Never mutates input strokes; returns the original list
 * reference when no strokes match so callers never emit no-op undo snapshots.
 */
@Keep
object StrokeEraserEngine {

    private val SHAPE_NAMES = setOf(
        "line", "dashed_line", "arrow", "rectangle", "square",
        "circle", "triangle", "ellipse", "polyline"
    )

    fun classifyStroke(stroke: SharedStroke): EraseObjectFilter {
        if (stroke.isTape || stroke.shape.equals("tape", ignoreCase = true)) {
            return EraseObjectFilter.TAPE
        }
        val shapeLower = stroke.shape.lowercase()
        if (shapeLower in SHAPE_NAMES) {
            return EraseObjectFilter.SHAPE
        }
        if (stroke.penStyle.equals("highlighter", ignoreCase = true) ||
            (shapeLower == "freehand" && stroke.alpha <= 0.55f)
        ) {
            return EraseObjectFilter.HIGHLIGHT
        }
        return EraseObjectFilter.PEN
    }

    fun matchesFilter(
        stroke: SharedStroke,
        filter: Set<EraseObjectFilter> = EraseObjectFilter.ALL
    ): Boolean {
        if (stroke.isEraser || filter.isEmpty()) return false
        return classifyStroke(stroke) in filter
    }

    /**
     * Removes entire strokes matching [filter] that come within `hitRadius / zoomScale` of [point].
     */
    fun eraseWholeStrokesFiltered(
        strokes: List<SharedStroke>,
        point: NormalizedPoint,
        hitRadius: Float,
        zoomScale: Float = 1f,
        filter: Set<EraseObjectFilter> = EraseObjectFilter.ALL
    ): List<SharedStroke> {
        if (strokes.isEmpty() || filter.isEmpty()) return strokes
        val effectiveRadius = (hitRadius / zoomScale.coerceIn(0.25f, 8f)).coerceAtLeast(0.004f)
        var changed = false
        val out = ArrayList<SharedStroke>(strokes.size)
        for (stroke in strokes) {
            if (!matchesFilter(stroke, filter)) {
                out.add(stroke)
                continue
            }
            val hit = strokeHitsCircle(stroke, point, effectiveRadius)
            if (hit) {
                changed = true
            } else {
                out.add(stroke)
            }
        }
        return if (changed) out else strokes
    }

    /**
     * Area erase intersecting stroke samples against a circle `(center, radius / zoomScale)`.
     * Freehand strokes split into surviving contiguous segments (dropping 0/1-point crumbs)
     * while preserving pressure/force `rawPoints`, `pointWidths`, `penStyle`, and `alpha`.
     * Shapes and tapes are removed whole if any vertex/segment touches the circle.
     */
    fun eraseAreaCircle(
        strokes: List<SharedStroke>,
        center: NormalizedPoint,
        radius: Float,
        zoomScale: Float = 1f,
        filter: Set<EraseObjectFilter> = EraseObjectFilter.ALL
    ): List<SharedStroke> {
        if (strokes.isEmpty() || filter.isEmpty()) return strokes
        val effectiveRadius = (radius / zoomScale.coerceIn(0.25f, 8f)).coerceAtLeast(0.004f)
        val rSq = effectiveRadius * effectiveRadius
        return eraseAreaByPredicate(strokes, filter) { pt ->
            val dx = pt.x - center.x
            val dy = pt.y - center.y
            dx * dx + dy * dy <= rSq
        }
    }

    /**
     * Area erase intersecting stroke samples against a closed [lassoPolygon] (`>= 3` points).
     */
    fun eraseAreaLasso(
        strokes: List<SharedStroke>,
        lassoPolygon: List<NormalizedPoint>,
        filter: Set<EraseObjectFilter> = EraseObjectFilter.ALL
    ): List<SharedStroke> {
        if (strokes.isEmpty() || lassoPolygon.size < 3 || filter.isEmpty()) return strokes
        val lLeft = lassoPolygon.minOf { it.x }
        val lTop = lassoPolygon.minOf { it.y }
        val lRight = lassoPolygon.maxOf { it.x }
        val lBottom = lassoPolygon.maxOf { it.y }
        return eraseAreaByPredicate(strokes, filter) { pt ->
            pt.x in lLeft..lRight && pt.y in lTop..lBottom &&
                WhiteboardModel.pointInPolygon(pt, lassoPolygon)
        }
    }

    private fun eraseAreaByPredicate(
        strokes: List<SharedStroke>,
        filter: Set<EraseObjectFilter>,
        insideArea: (NormalizedPoint) -> Boolean
    ): List<SharedStroke> {
        var changed = false
        val out = ArrayList<SharedStroke>(strokes.size)

        for (stroke in strokes) {
            if (!matchesFilter(stroke, filter) || stroke.points.isEmpty()) {
                out.add(stroke)
                continue
            }
            val kind = classifyStroke(stroke)
            if (kind == EraseObjectFilter.SHAPE || kind == EraseObjectFilter.TAPE) {
                val hit = stroke.points.any(insideArea)
                if (hit) {
                    changed = true
                } else {
                    out.add(stroke)
                }
                continue
            }

            // Freehand PEN or HIGHLIGHT: split into surviving contiguous runs.
            val pts = stroke.points
            var anyHit = false
            val runs = ArrayList<IntRange>()
            var runStart = -1
            for (i in pts.indices) {
                val hit = insideArea(pts[i])
                if (hit) {
                    anyHit = true
                    if (runStart >= 0) {
                        runs.add(runStart until i)
                        runStart = -1
                    }
                } else if (runStart < 0) {
                    runStart = i
                }
            }
            if (runStart >= 0) {
                runs.add(runStart until pts.size)
            }

            if (!anyHit) {
                out.add(stroke)
                continue
            }
            changed = true
            val validRuns = runs.filter { (it.last - it.first + 1) >= 2 }
            if (validRuns.isEmpty()) continue

            val hasAlignedWidths = stroke.pointWidths.size == pts.size
            val hasAlignedRaw = stroke.rawPoints.size == pts.size
            for ((idx, range) in validRuns.withIndex()) {
                val subPts = pts.subList(range.first, range.last + 1).toList()
                val subWidths = if (hasAlignedWidths) {
                    stroke.pointWidths.subList(range.first, range.last + 1).toList()
                } else {
                    emptyList()
                }
                val subRaw: List<InkPoint> = if (hasAlignedRaw) {
                    stroke.rawPoints.subList(range.first, range.last + 1).toList()
                } else {
                    subPts.mapIndexed { k, p -> InkPoint(p.x, p.y, pressure = 0.5f, timeMs = k.toLong()) }
                }
                val childId = if (idx == 0) stroke.id else "${stroke.id}_seg$idx"
                out.add(
                    stroke.copy(
                        id = childId,
                        points = subPts,
                        pointWidths = subWidths,
                        rawPoints = subRaw
                    )
                )
            }
        }
        return if (changed) out else strokes
    }

    private fun strokeHitsCircle(
        stroke: SharedStroke,
        center: NormalizedPoint,
        radius: Float
    ): Boolean {
        val pts = stroke.points
        if (pts.isEmpty()) return false
        val strokePad = (stroke.thickness * 0.002f).coerceAtLeast(0f)
        val effR = max(radius, radius + strokePad)
        val effRSq = effR * effR
        if (pts.size == 1) {
            val dx = pts[0].x - center.x
            val dy = pts[0].y - center.y
            return dx * dx + dy * dy <= effRSq
        }
        for (i in 0 until pts.lastIndex) {
            val a = pts[i]
            val b = pts[i + 1]
            val distSq = InkGeometry.pointToSegmentDistanceSq(center.x, center.y, a.x, a.y, b.x, b.y)
            if (distSq <= effRSq) return true
        }
        // Fallback check on endpoint distance for degenerate strokes
        val last = pts.last()
        return hypot(last.x - center.x, last.y - center.y) <= effR
    }
}
