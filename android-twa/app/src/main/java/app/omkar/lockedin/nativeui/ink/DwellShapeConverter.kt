package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Axis-aligned bounding box in pixel coordinates for [DwellShapeConverter] output.
 */
data class ShapeBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
    val maxDim: Float get() = max(width, height)
}

/**
 * Pure-Kotlin geometric shape produced by [DwellShapeConverter.classify].
 * Preserves [items] = `[sourceStrokeId]` per OIIX binding so undo restores the original ink ID.
 */
sealed class DwellShape {
    abstract val shapeKey: String
    abstract val sourceStrokeId: UUID
    abstract val bounds: ShapeBounds

    /** Canonical OIIX binding back to the raw freehand stroke that produced this shape. */
    val items: List<UUID> get() = listOf(sourceStrokeId)

    data class Line(
        val start: InkPointSample,
        val end: InkPointSample,
        val startDecoration: String? = null,
        val endDecoration: String? = null,
        override val sourceStrokeId: UUID,
        override val bounds: ShapeBounds
    ) : DwellShape() {
        override val shapeKey: String
            get() = if (startDecoration == DECORATION_ARROW_HEAD || endDecoration == DECORATION_ARROW_HEAD) {
                "arrow"
            } else {
                "line"
            }
    }

    data class Triangle(
        val vertices: List<InkPointSample>,
        override val sourceStrokeId: UUID,
        override val bounds: ShapeBounds
    ) : DwellShape() {
        override val shapeKey: String = "triangle"
    }

    data class Rectangle(
        val corners: List<InkPointSample>,
        val isSquare: Boolean,
        override val sourceStrokeId: UUID,
        override val bounds: ShapeBounds
    ) : DwellShape() {
        override val shapeKey: String get() = if (isSquare) "square" else "rectangle"
    }

    data class Ellipse(
        val centerX: Float,
        val centerY: Float,
        val rx: Float,
        val ry: Float,
        val isCircle: Boolean,
        override val sourceStrokeId: UUID,
        override val bounds: ShapeBounds
    ) : DwellShape() {
        override val shapeKey: String get() = if (isCircle) "circle" else "ellipse"
    }

    data class Polyline(
        val vertices: List<InkPointSample>,
        override val sourceStrokeId: UUID,
        override val bounds: ShapeBounds
    ) : DwellShape() {
        override val shapeKey: String = "polyline"
    }

    companion object {
        const val DECORATION_ARROW_HEAD = "arrow-head"
    }
}

/**
 * v3.5.1 G1: Dwell-triggered geometric shape classifier (pure Kotlin, zero ML, zero Android deps).
 *
 * Uses [OutlineInk.mmToPx] (`160 * density / 25.4` px/mm) so physical millimeter thresholds
 * match the outline ink pipeline across screen densities.
 */
object DwellShapeConverter {
    const val DWELL_DELAY_MS = 650L
    /** v3.6.2 G2: Fast dwell-to-straighten window (~350–420ms at stroke end). */
    const val DWELL_STRAIGHTEN_MIN_MS = 350L
    const val DWELL_STRAIGHTEN_MAX_MS = 420L
    /** v3.6.2 G2: Snap angle to nearest π/4 multiple iff within 0.13 rad (~7.45°). */
    const val LINE_ANGLE_SNAP_RAD = 0.13
    const val LINE_ANGLE_SNAP_STEP_RAD = PI / 4.0

    fun isDwellStraightenWindow(dwellDurationMs: Long): Boolean =
        dwellDurationMs in DWELL_STRAIGHTEN_MIN_MS..DWELL_STRAIGHTEN_MAX_MS

    /**
     * Snaps [angleRad] to the nearest `k * (π / 4)` multiple iff within [toleranceRad] (0.13 rad).
     * Angles outside tolerance remain untouched so deliberate diagonal lines stay honest.
     */
    fun snapLineAngleRad(
        angleRad: Double,
        toleranceRad: Double = LINE_ANGLE_SNAP_RAD
    ): Double {
        if (!angleRad.isFinite()) return 0.0
        val nearest = kotlin.math.round(angleRad / LINE_ANGLE_SNAP_STEP_RAD) * LINE_ANGLE_SNAP_STEP_RAD
        return if (abs(angleRad - nearest) <= toleranceRad.coerceAtLeast(0.0)) nearest else angleRad
    }

    /**
     * v3.6.2 G2: Pure-geometry dwell-to-straighten.
     * Fits a line between endpoints when straightness passes [LINE_STRAIGHTNESS_MIN] (rejects
     * deliberate curves) and snaps angle to the nearest π/4 multiple if within 0.13 rad.
     */
    fun straightenLineIfEligible(
        points: List<InkPointSample>,
        density: Float = 1f,
        strokeId: UUID = UUID.randomUUID()
    ): DwellShape.Line? {
        if (points.size < 2 || points.any { !it.x.isFinite() || !it.y.isFinite() }) return null
        val safeDensity = density.coerceAtLeast(0.5f)
        val bounds = computeBounds(points)
        val minSizePx = mmToPx(MIN_SHAPE_SIZE_MM, safeDensity)
        val len = pathLength(points)
        if (bounds.maxDim < minSizePx || len < minSizePx) return null
        val first = points.first()
        val last = points.last()
        val dx = last.x - first.x
        val dy = last.y - first.y
        val endpointDist = hypot(dx, dy)
        val straightness = if (len > 1e-4f) endpointDist / len else 0f
        // Reject deliberate curves.
        if (straightness <= LINE_STRAIGHTNESS_MIN || endpointDist < 1e-3f) return null

        val rawAngle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
        val snappedAngle = snapLineAngleRad(rawAngle, LINE_ANGLE_SNAP_RAD)
        val halfLen = endpointDist * 0.5f
        val midX = (first.x + last.x) * 0.5f
        val midY = (first.y + last.y) * 0.5f
        val cosA = kotlin.math.cos(snappedAngle).toFloat()
        val sinA = kotlin.math.sin(snappedAngle).toFloat()
        val p0 = first.copy(x = midX - cosA * halfLen, y = midY - sinA * halfLen)
        val p1 = last.copy(x = midX + cosA * halfLen, y = midY + sinA * halfLen)
        return DwellShape.Line(
            start = p0,
            end = p1,
            sourceStrokeId = strokeId,
            bounds = computeBounds(listOf(p0, p1))
        )
    }

    /**
     * v3.6.2 G2: Smart shape snapping strictly for rough closed loops -> clean Rectangle or Ellipse
     * using RDP simplification and circularity scoring. Returns null for open strokes or scribbles.
     */
    fun snapClosedLoopToShape(
        points: List<InkPointSample>,
        density: Float = 1f,
        strokeId: UUID = UUID.randomUUID()
    ): DwellShape? {
        if (points.size < 4 || points.any { !it.x.isFinite() || !it.y.isFinite() }) return null
        val bounds = computeBounds(points)
        val minSizePx = mmToPx(MIN_SHAPE_SIZE_MM, density.coerceAtLeast(0.5f))
        if (bounds.maxDim < minSizePx) return null
        val endpointDist = hypot(points.last().x - points.first().x, points.last().y - points.first().y)
        if (endpointDist >= CLOSED_LOOP_RATIO * bounds.maxDim) return null
        val classified = classify(points, density, strokeId) ?: return null
        return when (classified) {
            is DwellShape.Rectangle, is DwellShape.Ellipse -> classified
            else -> null
        }
    }

    const val RDP_EPSILON_RATIO = 0.055f
    const val RDP_EPSILON_MIN_MM = 1.2f
    const val RDP_EPSILON_MAX_MM = 4.0f

    const val CLOSED_LOOP_RATIO = 0.35f
    const val MIN_CORNER_TURN_DEG = 55f
    const val SQUARE_SIDE_RATIO_MAX = 1.18f
    const val CIRCULARITY_MIN = 0.55f
    const val CIRCLE_ECCENTRICITY_MAX = 0.14f
    const val LINE_STRAIGHTNESS_MIN = 0.94f

    const val MIN_SHAPE_SIZE_MM = 2.0f
    const val ARROW_LATERAL_MIN_MM = 0.9f
    const val ARROW_LATERAL_MAX_MM = 5.0f
    const val ARROW_BACKWARD_MAX_RATIO = 0.22f
    const val ARROW_BACKWARD_MAX_MM = 7.0f
    const val ARROW_MIN_HITS = 2

    fun mmToPx(mm: Float, density: Float): Float = OutlineInk.mmToPx(mm, density)

    fun computeEpsilonPx(maxDimPx: Float, density: Float): Float {
        val minEps = mmToPx(RDP_EPSILON_MIN_MM, density)
        val maxEps = mmToPx(RDP_EPSILON_MAX_MM, density)
        return (maxDimPx * RDP_EPSILON_RATIO).coerceIn(minEps, maxEps)
    }

    fun pathLength(points: List<InkPointSample>): Float {
        if (points.size < 2) return 0f
        var len = 0f
        for (i in 1 until points.size) {
            len += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        return len
    }

    fun computeBounds(points: List<InkPointSample>): ShapeBounds {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        if (!minX.isFinite()) return ShapeBounds(0f, 0f, 0f, 0f)
        return ShapeBounds(minX, minY, maxX, maxY)
    }

    /**
     * Classifies a finished freehand stroke after the 650ms dwell window.
     * Returns `null` when the stroke should remain freehand ink.
     */
    fun classify(
        points: List<InkPointSample>,
        density: Float = 1f,
        strokeId: UUID = UUID.randomUUID()
    ): DwellShape? {
        if (points.size < 2) return null
        if (points.any { !it.x.isFinite() || !it.y.isFinite() }) return null
        val safeDensity = density.coerceAtLeast(0.5f)
        val bounds = computeBounds(points)
        val maxDim = bounds.maxDim
        val minSizePx = mmToPx(MIN_SHAPE_SIZE_MM, safeDensity)
        val len = pathLength(points)
        if (maxDim < minSizePx || len < minSizePx) return null

        val eps = computeEpsilonPx(maxDim, safeDensity)
        val endpointDist = hypot(points.last().x - points.first().x, points.last().y - points.first().y)

        // 1. Closed loop classification (triangle, square/rectangle, ellipse/circle).
        if (points.size >= 4 && endpointDist < CLOSED_LOOP_RATIO * maxDim) {
            val corners = extractClosedLoopCorners(points, eps)
            when (corners.size) {
                3 -> return DwellShape.Triangle(corners, strokeId, bounds)
                4 -> {
                    val sides = FloatArray(4) { i ->
                        val a = corners[i]
                        val b = corners[(i + 1) % 4]
                        hypot(b.x - a.x, b.y - a.y)
                    }
                    val minSide = sides.minOrNull() ?: 0f
                    val maxSide = sides.maxOrNull() ?: 0f
                    val isSquare = minSide > 1e-3f && (maxSide / minSide) < SQUARE_SIDE_RATIO_MAX
                    return DwellShape.Rectangle(corners, isSquare = isSquare, strokeId, bounds)
                }
                0, 1, 2 -> {
                    val circularity = (4.0 * PI * bounds.width * bounds.height) / (len * len)
                    if (circularity > CIRCULARITY_MIN) {
                        val rx = bounds.width * 0.5f
                        val ry = bounds.height * 0.5f
                        val maxR = max(rx, ry)
                        val isCircle = maxR > 1e-3f && (abs(rx - ry) / maxR) < CIRCLE_ECCENTRICITY_MAX
                        return DwellShape.Ellipse(
                            centerX = bounds.centerX,
                            centerY = bounds.centerY,
                            rx = rx,
                            ry = ry,
                            isCircle = isCircle,
                            sourceStrokeId = strokeId,
                            bounds = bounds
                        )
                    }
                    return null
                }
                else -> return null
            }
        }

        // 2. Open arrow detection (shaft + barb points near either endpoint).
        detectArrow(points, safeDensity, eps, strokeId, bounds)?.let { return it }

        // 3. Open straight line detection.
        val straightness = if (len > 1e-4f) endpointDist / len else 0f
        if (straightness > LINE_STRAIGHTNESS_MIN) {
            return DwellShape.Line(
                start = points.first(),
                end = points.last(),
                startDecoration = null,
                endDecoration = null,
                sourceStrokeId = strokeId,
                bounds = bounds
            )
        }

        // 4. Open polyline with exactly 2 sharp interior corners.
        if (points.size >= 4) {
            val simplified = rdpSimplify(points, eps)
            val sharpVertices = filterOpenChainCorners(simplified, MIN_CORNER_TURN_DEG)
            if (sharpVertices.size == 4) {
                return DwellShape.Polyline(sharpVertices, strokeId, bounds)
            }
        }

        return null
    }

    /**
     * Reuses closed-loop RDP + 55° corner extraction for [InkGestureDetector] surround checks.
     */
    fun countClosedLoopCorners(points: List<InkPointSample>, density: Float = 1f): Int {
        if (points.size < 4) return 0
        val bounds = computeBounds(points)
        if (bounds.maxDim < 1f) return 0
        val eps = computeEpsilonPx(bounds.maxDim, density.coerceAtLeast(0.5f))
        return extractClosedLoopCorners(points, eps).size
    }

    /**
     * Splits a closed loop at its diameter (farthest pair of points), simplifies each half
     * as an open chain with RDP, merges, and filters out shallow vertices (< 55° turn).
     */
    private fun extractClosedLoopCorners(
        points: List<InkPointSample>,
        epsilonPx: Float
    ): List<InkPointSample> {
        val (idxA, idxB) = findDiameterIndices(points)
        if (idxA == idxB) return emptyList()

        val half1 = points.subList(idxA, idxB + 1)
        val half2 = ArrayList<InkPointSample>(points.size - (idxB - idxA) + 1)
        for (i in idxB until points.size) half2.add(points[i])
        for (i in 0..idxA) half2.add(points[i])

        val simp1 = rdpSimplify(half1, epsilonPx)
        val simp2 = rdpSimplify(half2, epsilonPx)

        val merged = ArrayList<InkPointSample>(simp1.size + simp2.size)
        for (i in 0 until simp1.lastIndex) merged.add(simp1[i])
        for (i in 0 until simp2.lastIndex) merged.add(simp2[i])

        val deduped = ArrayList<InkPointSample>(merged.size)
        for (pt in merged) {
            val prev = deduped.lastOrNull()
            if (prev == null || hypot(pt.x - prev.x, pt.y - prev.y) > 1e-2f) {
                deduped.add(pt)
            }
        }
        if (deduped.size >= 2) {
            val first = deduped.first()
            val last = deduped.last()
            if (hypot(first.x - last.x, first.y - last.y) <= 1e-2f) {
                deduped.removeAt(deduped.lastIndex)
            }
        }
        if (deduped.size < 3) return emptyList()

        return deduped.filterIndexed { i, curr ->
            val prev = deduped[(i - 1 + deduped.size) % deduped.size]
            val next = deduped[(i + 1) % deduped.size]
            turnAngleDeg(prev, curr, next) >= MIN_CORNER_TURN_DEG
        }
    }

    private fun filterOpenChainCorners(
        simplified: List<InkPointSample>,
        minAngleDeg: Float
    ): List<InkPointSample> {
        if (simplified.size < 3) return simplified
        val kept = ArrayList<InkPointSample>(simplified.size)
        kept.add(simplified.first())
        for (i in 1 until simplified.lastIndex) {
            if (turnAngleDeg(simplified[i - 1], simplified[i], simplified[i + 1]) >= minAngleDeg) {
                kept.add(simplified[i])
            }
        }
        kept.add(simplified.last())
        return kept
    }

    private fun detectArrow(
        points: List<InkPointSample>,
        density: Float,
        epsilonPx: Float,
        strokeId: UUID,
        bounds: ShapeBounds
    ): DwellShape.Line? {
        if (points.size < 4) return null
        val (idxA, idxB) = findDiameterIndices(points)
        if (idxA == idxB) return null
        val a = points[idxA]
        val b = points[idxB]
        val axisDx = b.x - a.x
        val axisDy = b.y - a.y
        val shaftLen = hypot(axisDx, axisDy)
        val minArrowLen = mmToPx(4.0f, density)
        if (shaftLen < minArrowLen) return null

        val ux = axisDx / shaftLen
        val uy = axisDy / shaftLen
        val nx = -uy
        val ny = ux

        val latMin = mmToPx(ARROW_LATERAL_MIN_MM, density)
        val latMax = mmToPx(ARROW_LATERAL_MAX_MM, density)
        val backMax = min(ARROW_BACKWARD_MAX_RATIO * shaftLen, mmToPx(ARROW_BACKWARD_MAX_MM, density))

        var startHits = 0
        var endHits = 0
        var shaftHits = 0
        var offAxisRejected = false
        val shaftTolerance = max(epsilonPx * 1.15f, shaftLen * 0.06f)

        for (p in points) {
            val rx = p.x - a.x
            val ry = p.y - a.y
            val along = rx * ux + ry * uy
            val lat = abs(rx * nx + ry * ny)
            val distBackFromStart = along
            val distBackFromEnd = shaftLen - along

            val isEndBarb = distBackFromEnd in 0f..backMax && lat in latMin..latMax
            val isStartBarb = distBackFromStart in 0f..backMax && lat in latMin..latMax
            if (isEndBarb) endHits++
            if (isStartBarb) startHits++
            if (lat <= shaftTolerance && along in -shaftTolerance..(shaftLen + shaftTolerance)) {
                shaftHits++
            } else if (!isEndBarb && !isStartBarb) {
                offAxisRejected = true
            }
        }

        if (offAxisRejected) return null
        if (startHits < ARROW_MIN_HITS && endHits < ARROW_MIN_HITS) return null
        if (shaftHits < max(2, (points.size * 0.4f).toInt())) return null

        // Preserve drawn shaft direction based on which diameter endpoint came earlier in time.
        val forward = idxA <= idxB
        val shaftStart = if (forward) a else b
        val shaftEnd = if (forward) b else a
        val startDeco = if ((if (forward) startHits else endHits) >= ARROW_MIN_HITS) {
            DwellShape.DECORATION_ARROW_HEAD
        } else null
        val endDeco = if ((if (forward) endHits else startHits) >= ARROW_MIN_HITS) {
            DwellShape.DECORATION_ARROW_HEAD
        } else null

        return DwellShape.Line(
            start = shaftStart,
            end = shaftEnd,
            startDecoration = startDeco,
            endDecoration = endDeco,
            sourceStrokeId = strokeId,
            bounds = bounds
        )
    }

    /**
     * Converts a classified [DwellShape] into a [SharedStroke] that preserves [original.id]
     * so undo restores the exact raw ink stroke with the exact same OIIX stroke ID.
     */
    fun toSharedStroke(
        original: SharedStroke,
        shape: DwellShape,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ): SharedStroke {
        val w = canvasWidthPx.coerceAtLeast(1f)
        val h = canvasHeightPx.coerceAtLeast(1f)
        fun toNorm(px: Float, py: Float): NormalizedPoint =
            NormalizedPoint((px / w).coerceIn(0f, 1f), (py / h).coerceIn(0f, 1f))

        return when (shape) {
            is DwellShape.Line -> {
                val isArrow = shape.startDecoration == DwellShape.DECORATION_ARROW_HEAD ||
                    shape.endDecoration == DwellShape.DECORATION_ARROW_HEAD
                val reverseForStartArrow = isArrow &&
                    shape.startDecoration == DwellShape.DECORATION_ARROW_HEAD &&
                    shape.endDecoration == null
                val p0 = if (reverseForStartArrow) shape.end else shape.start
                val p1 = if (reverseForStartArrow) shape.start else shape.end
                val decoTag = if (shape.startDecoration != null && shape.endDecoration != null) "both" else ""
                original.copy(
                    shape = if (isArrow) "arrow" else "line",
                    points = listOf(toNorm(p0.x, p0.y), toNorm(p1.x, p1.y)),
                    pointWidths = emptyList(),
                    text = decoTag
                )
            }
            is DwellShape.Triangle -> original.copy(
                shape = "triangle",
                points = shape.vertices.take(3).map { toNorm(it.x, it.y) },
                pointWidths = emptyList()
            )
            is DwellShape.Rectangle -> {
                val b = shape.bounds
                val (left, top, right, bottom) = if (shape.isSquare) {
                    val half = (b.width + b.height) * 0.25f
                    arrayOf(b.centerX - half, b.centerY - half, b.centerX + half, b.centerY + half)
                } else {
                    arrayOf(b.left, b.top, b.right, b.bottom)
                }
                original.copy(
                    shape = "rectangle",
                    points = listOf(toNorm(left, top), toNorm(right, bottom)),
                    pointWidths = emptyList()
                )
            }
            is DwellShape.Ellipse -> {
                val (rx, ry) = if (shape.isCircle) {
                    val r = (shape.rx + shape.ry) * 0.5f
                    r to r
                } else {
                    shape.rx to shape.ry
                }
                original.copy(
                    shape = if (shape.isCircle) "circle" else "ellipse",
                    points = listOf(
                        toNorm(shape.centerX - rx, shape.centerY - ry),
                        toNorm(shape.centerX + rx, shape.centerY + ry)
                    ),
                    pointWidths = emptyList()
                )
            }
            is DwellShape.Polyline -> original.copy(
                shape = "polyline",
                points = shape.vertices.map { toNorm(it.x, it.y) },
                pointWidths = emptyList()
            )
        }
    }

    /**
     * Replaces a stroke by [originalId] in one atomic list transition while keeping order.
     */
    fun replaceStrokeAtomically(
        strokes: List<SharedStroke>,
        originalId: String,
        replacement: SharedStroke
    ): List<SharedStroke> {
        val idx = strokes.indexOfFirst { it.id == originalId }
        if (idx < 0) return strokes
        return strokes.toMutableList().also { it[idx] = replacement }
    }

    internal fun findDiameterIndices(points: List<InkPointSample>): Pair<Int, Int> {
        var bestI = 0
        var bestJ = 0
        var bestDistSq = -1f
        // Subsample when strokes are very long so dwell analysis stays < 1ms on low-end CPUs.
        val step = if (points.size > 96) points.size / 64 else 1
        var i = 0
        while (i < points.size) {
            val pi = points[i]
            var j = i + step
            while (j < points.size) {
                val pj = points[j]
                val dx = pj.x - pi.x
                val dy = pj.y - pi.y
                val dSq = dx * dx + dy * dy
                if (dSq > bestDistSq) {
                    bestDistSq = dSq
                    bestI = i
                    bestJ = j
                }
                j += step
            }
            i += step
        }
        if (points.lastIndex != 0) {
            val last = points.last()
            var k = 0
            while (k < points.lastIndex) {
                val pk = points[k]
                val dx = last.x - pk.x
                val dy = last.y - pk.y
                val dSq = dx * dx + dy * dy
                if (dSq > bestDistSq) {
                    bestDistSq = dSq
                    bestI = k
                    bestJ = points.lastIndex
                }
                k += step
            }
        }
        return if (bestI <= bestJ) bestI to bestJ else bestJ to bestI
    }

    internal fun rdpSimplify(points: List<InkPointSample>, epsilonPx: Float): List<InkPointSample> {
        if (points.size <= 2) return points
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.lastIndex] = true
        rdpRecursive(points, 0, points.lastIndex, epsilonPx * epsilonPx, keep)
        val out = ArrayList<InkPointSample>(points.size)
        for (i in points.indices) {
            if (keep[i]) out.add(points[i])
        }
        return out
    }

    private fun rdpRecursive(
        points: List<InkPointSample>,
        start: Int,
        end: Int,
        epsSq: Float,
        keep: BooleanArray
    ) {
        if (end - start <= 1) return
        val a = points[start]
        val b = points[end]
        var maxDistSq = -1f
        var maxIdx = -1
        for (i in (start + 1) until end) {
            val p = points[i]
            val dSq = InkGeometry.pointToSegmentDistanceSq(p.x, p.y, a.x, a.y, b.x, b.y)
            if (dSq > maxDistSq) {
                maxDistSq = dSq
                maxIdx = i
            }
        }
        if (maxDistSq > epsSq && maxIdx >= 0) {
            keep[maxIdx] = true
            rdpRecursive(points, start, maxIdx, epsSq, keep)
            rdpRecursive(points, maxIdx, end, epsSq, keep)
        }
    }

    private fun turnAngleDeg(
        prev: InkPointSample,
        curr: InkPointSample,
        next: InkPointSample
    ): Float {
        val v1x = curr.x - prev.x
        val v1y = curr.y - prev.y
        val v2x = next.x - curr.x
        val v2y = next.y - curr.y
        val m1 = hypot(v1x, v1y)
        val m2 = hypot(v2x, v2y)
        if (m1 < 1e-3f || m2 < 1e-3f) return 0f
        val cosT = ((v1x * v2x + v1y * v2y) / (m1 * m2)).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(cosT.toDouble())).toFloat()
    }
}
