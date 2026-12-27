package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pixel-space bounding box of an existing stroke or [ExtraBlock] used for gesture intersection.
 */
data class ElementRect(
    val id: String,
    val isBlock: Boolean,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun expanded(marginPx: Float): ElementRect = ElementRect(
        id = id,
        isBlock = isBlock,
        left = left - marginPx,
        top = top - marginPx,
        right = right + marginPx,
        bottom = bottom + marginPx
    )

    fun intersects(other: ShapeBounds): Boolean =
        left <= other.right && right >= other.left && top <= other.bottom && bottom >= other.top
}

/**
 * Nebo-style ink gestures recognized purely geometrically (v3.5.1 G3).
 * `join` and `break` are intentionally omitted because the current data model stores
 * block-level [ExtraBlock.TextBlock.content] strings without per-word layout rects.
 */
sealed class InkGesture {
    data class Scratch(
        val targetStrokeIds: List<String>,
        val targetBlockIds: List<String>
    ) : InkGesture()

    data class Surround(
        val targetStrokeIds: List<String>,
        val targetBlockIds: List<String>,
        val polygon: List<InkPointSample>
    ) : InkGesture()

    data class Underline(
        val targetStrokeIds: List<String>,
        val targetBlockIds: List<String>,
        val yPx: Float,
        val leftPx: Float,
        val rightPx: Float
    ) : InkGesture()

    data class StrikeThrough(
        val targetStrokeIds: List<String>,
        val targetBlockIds: List<String>
    ) : InkGesture()
}

/**
 * Immediate pen-up routing decision enforcing trigger order:
 * `$1 unistroke (G2) -> ink gesture (G3) -> commit raw ink + 420ms dwell shape timer (G1)`.
 */
sealed class PenUpDecision {
    data class UnistrokeMatched(val match: UnistrokeMatch) : PenUpDecision()
    data class GestureMatched(val gesture: InkGesture) : PenUpDecision()
    data object KeepInkAndScheduleDwell : PenUpDecision()
}

/**
 * v3.5.1 G3: Pure-Kotlin ink gesture recognizer (zero Android deps).
 */
object InkGestureDetector {
    const val MARGIN_MM = 1.5f
    const val SCRATCH_MIN_REVERSALS = 3
    const val SCRATCH_LEN_RATIO_MIN = 2.3f
    const val SURROUND_CLOSED_RATIO = 0.25f
    const val SURROUND_MIN_CORNERS = 3
    const val SURROUND_MIN_LEN_MM = 35f
    const val HORIZ_SLOPE_RATIO_MIN = 2.2f
    const val HORIZ_STRAIGHTNESS_MIN = 0.86f
    const val UNDERLINE_REL_MIN = 0.72f
    const val UNDERLINE_REL_MAX = 1.60f
    const val STRIKE_REL_MIN = 0.22f
    const val STRIKE_REL_MAX = 0.78f
    const val STRIKE_MIN_X_OVERLAP_RATIO = 0.45f

    /**
     * Evaluates an incoming finished stroke against nearby [targets] (strokes + blocks).
     * Returns `null` when no gesture matches or when [targets] is empty.
     */
    fun detect(
        points: List<InkPointSample>,
        targets: List<ElementRect>,
        density: Float = 1f
    ): InkGesture? {
        if (points.size < 2 || targets.isEmpty()) return null
        if (points.any { !it.x.isFinite() || !it.y.isFinite() }) return null
        val safeDensity = density.coerceAtLeast(0.5f)
        val marginPx = OutlineInk.mmToPx(MARGIN_MM, safeDensity)
        val bounds = DwellShapeConverter.computeBounds(points)
        val maxDim = bounds.maxDim
        if (maxDim < 1f) return null
        val len = DwellShapeConverter.pathLength(points)
        val expandedTargets = targets.map { it.expanded(marginPx) }

        // 1. Scratch-to-erase: >= 3 sign reversals of (dx + dy), len > 2.3 * maxDim, crosses targets.
        val reversals = countDirectionReversals(points)
        if (reversals >= SCRATCH_MIN_REVERSALS && len > SCRATCH_LEN_RATIO_MIN * maxDim) {
            val crossed = expandedTargets.filter { it.intersects(bounds) }
            if (crossed.isNotEmpty()) {
                return InkGesture.Scratch(
                    targetStrokeIds = crossed.filterNot { it.isBlock }.map { it.id },
                    targetBlockIds = crossed.filter { it.isBlock }.map { it.id }
                )
            }
        }

        // 2. Surround-to-lasso: closed (< 0.25 * maxDim), >= 3 corners, len > 35mm, encloses targets.
        val endDist = hypot(points.last().x - points.first().x, points.last().y - points.first().y)
        val minSurroundLen = OutlineInk.mmToPx(SURROUND_MIN_LEN_MM, safeDensity)
        if (points.size >= 4 && endDist < SURROUND_CLOSED_RATIO * maxDim && len > minSurroundLen) {
            val cornerCount = DwellShapeConverter.countClosedLoopCorners(points, safeDensity)
            if (cornerCount >= SURROUND_MIN_CORNERS) {
                val enclosed = expandedTargets.filter { rect ->
                    pointInPolygon(rect.centerX, rect.centerY, points)
                }
                if (enclosed.isNotEmpty()) {
                    return InkGesture.Surround(
                        targetStrokeIds = enclosed.filterNot { it.isBlock }.map { it.id },
                        targetBlockIds = enclosed.filter { it.isBlock }.map { it.id },
                        polygon = points
                    )
                }
            }
        }

        // 3. Horizontal straight-line gestures: strike-through and underline.
        val dxTotal = abs(points.last().x - points.first().x)
        val dyTotal = abs(points.last().y - points.first().y)
        val straightness = if (len > 1e-4f) endDist / len else 0f
        if (dxTotal > HORIZ_SLOPE_RATIO_MIN * dyTotal && straightness > HORIZ_STRAIGHTNESS_MIN) {
            val midY = (points.first().y + points.last().y) * 0.5f
            val strokeLeft = bounds.left
            val strokeRight = bounds.right

            val strikeTargets = ArrayList<ElementRect>()
            val underlineTargets = ArrayList<ElementRect>()

            for (rect in expandedTargets) {
                val overlapX = min(strokeRight, rect.right) - max(strokeLeft, rect.left)
                if (overlapX <= 0f) continue
                val targetWidth = rect.width.coerceAtLeast(1f)
                val targetHeight = rect.height.coerceAtLeast(1f)
                val rel = (midY - rect.top) / targetHeight

                if (rel > STRIKE_REL_MIN && rel < STRIKE_REL_MAX &&
                    (rect.isBlock || overlapX >= targetWidth * STRIKE_MIN_X_OVERLAP_RATIO)
                ) {
                    strikeTargets.add(rect)
                } else if (rel > UNDERLINE_REL_MIN && rel <= UNDERLINE_REL_MAX) {
                    underlineTargets.add(rect)
                }
            }

            if (strikeTargets.isNotEmpty()) {
                return InkGesture.StrikeThrough(
                    targetStrokeIds = strikeTargets.filterNot { it.isBlock }.map { it.id },
                    targetBlockIds = strikeTargets.filter { it.isBlock }.map { it.id }
                )
            }
            if (underlineTargets.isNotEmpty()) {
                return InkGesture.Underline(
                    targetStrokeIds = underlineTargets.filterNot { it.isBlock }.map { it.id },
                    targetBlockIds = underlineTargets.filter { it.isBlock }.map { it.id },
                    yPx = midY,
                    leftPx = strokeLeft,
                    rightPx = strokeRight
                )
            }
        }

        return null
    }

    /**
     * Exact pen-up arbitration order:
     * 1. When [autoConvertShapes] is `false` (default), NO $1 unistroke conversion runs.
     * 2. When [autoConvertShapes] is `true`, non-`MINUS` $1 symbols win first; `MINUS` yields to gestures.
     * 3. Ink gestures (immediate) — if any target matches, apply gesture and cancel dwell timer.
     * 4. Otherwise keep raw ink (and caller schedules the 650ms dwell timer only when [autoConvertShapes] is `true`).
     */
    fun evaluatePenUp(
        points: List<InkPointSample>,
        targets: List<ElementRect>,
        density: Float = 1f,
        autoConvertShapes: Boolean = false
    ): PenUpDecision {
        if (autoConvertShapes) {
            val nonMinus = UnistrokeRecognizer.recognize(
                points = points,
                density = density,
                excludedSymbols = setOf(UnistrokeSymbol.MINUS)
            )
            if (nonMinus != null) return PenUpDecision.UnistrokeMatched(nonMinus)
        }

        if (targets.isNotEmpty()) {
            val gesture = detect(points, targets, density)
            if (gesture != null) return PenUpDecision.GestureMatched(gesture)
        }

        if (autoConvertShapes) {
            val minusOnly = UnistrokeRecognizer.recognize(
                points = points,
                density = density,
                excludedSymbols = UnistrokeSymbol.entries.filterNot { it == UnistrokeSymbol.MINUS }.toSet()
            )
            if (minusOnly != null) return PenUpDecision.UnistrokeMatched(minusOnly)
        }

        return PenUpDecision.KeepInkAndScheduleDwell
    }

    /**
     * Builds pixel-space [ElementRect]s for all existing strokes and blocks on the active page.
     */
    fun buildTargetRects(
        strokes: List<SharedStroke>,
        blocks: List<ExtraBlock>,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ): List<ElementRect> {
        val w = canvasWidthPx.coerceAtLeast(1f)
        val h = canvasHeightPx.coerceAtLeast(1f)
        val out = ArrayList<ElementRect>(strokes.size + blocks.size)
        for (s in strokes) {
            if (s.isEraser || s.points.isEmpty()) continue
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            for (p in s.points) {
                val px = p.x * w
                val py = p.y * h
                if (px < minX) minX = px
                if (py < minY) minY = py
                if (px > maxX) maxX = px
                if (py > maxY) maxY = py
            }
            if (minX.isFinite()) {
                out.add(ElementRect(id = s.id, isBlock = false, left = minX, top = minY, right = maxX, bottom = maxY))
            }
        }
        for (b in blocks) {
            out.add(
                ElementRect(
                    id = b.id,
                    isBlock = true,
                    left = b.x * w,
                    top = b.y * h,
                    right = (b.x + b.width) * w,
                    bottom = (b.y + b.height) * h
                )
            )
        }
        return out
    }

    internal fun countDirectionReversals(points: List<InkPointSample>): Int {
        var lastSign = 0
        var reversals = 0
        for (i in 1 until points.size) {
            val dx = points[i].x - points[i - 1].x
            val dy = points[i].y - points[i - 1].y
            val delta = dx + dy
            if (abs(delta) < 0.5f) continue
            val sign = if (delta > 0f) 1 else -1
            if (lastSign != 0 && sign != lastSign) {
                reversals++
            }
            lastSign = sign
        }
        return reversals
    }

    internal fun pointInPolygon(px: Float, py: Float, polygon: List<InkPointSample>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val xi = polygon[i].x
            val yi = polygon[i].y
            val xj = polygon[j].x
            val yj = polygon[j].y
            val intersects = ((yi > py) != (yj > py)) &&
                (px < (xj - xi) * (py - yi) / ((yj - yi).takeIf { abs(it) > 1e-6f } ?: 1e-6f) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }
}
