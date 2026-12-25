package app.omkar.lockedin.nativeui.ink

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Detected geometric shape produced by [ShapeSnapper.detectShape].
 */
sealed class DetectedShape {
    abstract val labelKey: String

    data class Line(val start: InkPointSample, val end: InkPointSample) : DetectedShape() {
        override val labelKey: String = "line"
    }

    data class Circle(val center: InkPointSample, val radius: Float) : DetectedShape() {
        override val labelKey: String = "circle"
    }

    data class Rectangle(val corners: List<InkPointSample>) : DetectedShape() {
        override val labelKey: String = "rectangle"
    }

    data class Arrow(
        val start: InkPointSample,
        val end: InkPointSample,
        val headLeft: InkPointSample,
        val headRight: InkPointSample
    ) : DetectedShape() {
        override val labelKey: String = "arrow"
    }
}

/**
 * Threshold-based shape snap detector (zero dependencies, JVM-testable).
 *
 * Rules:
 * - LINE: start-end distance >= 40dp; all intermediate points within 8dp of straight line.
 * - CIRCLE: closed loop (start-end <= 20dp); distance from centroid within +/-25% of mean radius.
 * - RECTANGLE: closed loop (start-end <= 20dp); 4 dominant corners (turn angle > 60 deg);
 *   intermediate points within 8dp of edges between consecutive corners.
 */
object ShapeSnapper {
    const val MIN_LINE_LENGTH_DP = 40f
    const val MAX_LINE_DEVIATION_DP = 8f
    const val MAX_CLOSED_LOOP_GAP_DP = 20f
    const val CIRCLE_RADIUS_TOLERANCE = 0.25f
    const val MIN_CORNER_ANGLE_DEG = 60f
    const val MIN_ARROW_HEAD_LENGTH_DP = 15f
    const val MAX_ARROW_HEAD_ANGLE_DEG = 55f
    const val MIN_ARROW_HEAD_ANGLE_DEG = 5f

    fun detectShape(
        points: List<InkPointSample>,
        density: Float = 1f
    ): DetectedShape? {
        if (points.size < 3) return null
        val safeDensity = density.coerceAtLeast(0.5f)
        val minLinePx = MIN_LINE_LENGTH_DP * safeDensity
        val maxLineDevPx = MAX_LINE_DEVIATION_DP * safeDensity
        val maxGapPx = MAX_CLOSED_LOOP_GAP_DP * safeDensity

        val start = points.first()
        val end = points.last()
        val endpointDist = hypot(end.x - start.x, end.y - start.y)

        // 1. Check closed shapes first (rectangle, then circle) if endpoints meet.
        if (points.size >= 8 && endpointDist <= maxGapPx) {
            detectRectangle(points, maxLineDevPx)?.let { return it }
            detectCircle(points, minLinePx * 0.25f)?.let { return it }
        }

        // 2. Check arrow before plain line so arrowheads do not fall back to lines or miss.
        detectArrow(points, minLinePx, maxLineDevPx, MIN_ARROW_HEAD_LENGTH_DP * safeDensity)?.let { return it }

        // 3. Check straight line.
        if (endpointDist >= minLinePx && allPointsWithinLine(points, start, end, maxLineDevPx)) {
            return DetectedShape.Line(start, end)
        }

        return null
    }

    /**
     * Converts a [DetectedShape] into clean vector [InkPointSample]s for rendering.
     */
    fun toCleanPoints(shape: DetectedShape, segmentsForCircle: Int = 48): List<InkPointSample> = when (shape) {
        is DetectedShape.Line -> listOf(shape.start, shape.end)
        is DetectedShape.Circle -> {
            val count = segmentsForCircle.coerceAtLeast(16)
            List(count + 1) { i ->
                val angle = (2.0 * PI * i) / count
                InkPointSample(
                    x = shape.center.x + (shape.radius * cos(angle)).toFloat(),
                    y = shape.center.y + (shape.radius * sin(angle)).toFloat(),
                    pressure = 1f
                )
            }
        }
        is DetectedShape.Rectangle -> {
            if (shape.corners.size < 4) shape.corners
            else listOf(
                shape.corners[0],
                shape.corners[1],
                shape.corners[2],
                shape.corners[3],
                shape.corners[0]
            )
        }
        is DetectedShape.Arrow -> listOf(
            shape.start,
            shape.end,
            shape.headLeft,
            shape.end,
            shape.headRight
        )
    }

    /**
     * Detects a single-stroke arrow: straight main shaft (>= 40dp, points within 8dp)
     * followed at the end by an arrowhead barb/vee (>= 15dp, within 30° range of shaft direction).
     */
    private fun detectArrow(
        points: List<InkPointSample>,
        minLinePx: Float,
        maxLineDevPx: Float,
        minHeadLenPx: Float
    ): DetectedShape.Arrow? {
        if (points.size < 4) return null
        val start = points.first()

        // Find the furthest point along the main shaft (potential arrowhead tip).
        var tipIdx = -1
        var maxDist = 0f
        for (i in 1 until points.size - 1) {
            val d = hypot(points[i].x - start.x, points[i].y - start.y)
            if (d > maxDist) {
                maxDist = d
                tipIdx = i
            }
        }
        if (tipIdx < 1 || maxDist < minLinePx) return null

        val tip = points[tipIdx]
        val shaft = points.subList(0, tipIdx + 1)
        if (!allPointsWithinLine(shaft, start, tip, maxLineDevPx)) return null

        val tail = points.subList(tipIdx, points.size)
        if (tail.size < 2) return null

        // Main shaft reverse direction (pointing back from tip toward start).
        val revX = start.x - tip.x
        val revY = start.y - tip.y
        val revLen = hypot(revX, revY)
        if (revLen < 1e-3f) return null

        // Check first barb segment (from tip to the furthest tail endpoint or return vertex).
        var barbEndIdx = tail.size - 1
        var maxBarbDist = 0f
        for (i in 1 until tail.size) {
            val d = hypot(tail[i].x - tip.x, tail[i].y - tip.y)
            if (d > maxBarbDist) {
                maxBarbDist = d
                barbEndIdx = i
            }
        }
        if (maxBarbDist < minHeadLenPx) return null

        val barbEnd = tail[barbEndIdx]
        val bX = barbEnd.x - tip.x
        val bY = barbEnd.y - tip.y
        val cosAngle = ((bX * revX + bY * revY) / (maxBarbDist * revLen)).coerceIn(-1f, 1f)
        val angleDeg = Math.toDegrees(acos(cosAngle.toDouble())).toFloat()
        if (angleDeg < MIN_ARROW_HEAD_ANGLE_DEG || angleDeg > MAX_ARROW_HEAD_ANGLE_DEG) return null

        // Construct clean symmetrical 45-degree arrowhead wings.
        val ux = revX / revLen
        val uy = revY / revLen
        val headLen = maxBarbDist.coerceAtLeast(minHeadLenPx)
        val wingAngle = Math.toRadians(45.0)
        val cosW = cos(wingAngle).toFloat()
        val sinW = sin(wingAngle).toFloat()

        val headLeft = InkPointSample(
            x = tip.x + headLen * (ux * cosW - uy * sinW),
            y = tip.y + headLen * (ux * sinW + uy * cosW),
            pressure = 1f
        )
        val headRight = InkPointSample(
            x = tip.x + headLen * (ux * cosW + uy * sinW),
            y = tip.y + headLen * (-ux * sinW + uy * cosW),
            pressure = 1f
        )
        return DetectedShape.Arrow(start, tip, headLeft, headRight)
    }

    private fun detectCircle(points: List<InkPointSample>, minMeanRadiusPx: Float): DetectedShape.Circle? {
        val count = points.size
        var sumX = 0f
        var sumY = 0f
        for (p in points) {
            sumX += p.x
            sumY += p.y
        }
        val cx = sumX / count
        val cy = sumY / count

        var sumR = 0f
        val radii = FloatArray(count)
        for (i in 0 until count) {
            val r = hypot(points[i].x - cx, points[i].y - cy)
            radii[i] = r
            sumR += r
        }
        val meanR = sumR / count
        if (meanR < minMeanRadiusPx) return null

        val minAllowed = meanR * (1f - CIRCLE_RADIUS_TOLERANCE)
        val maxAllowed = meanR * (1f + CIRCLE_RADIUS_TOLERANCE)
        for (r in radii) {
            if (r < minAllowed || r > maxAllowed) return null
        }
        return DetectedShape.Circle(InkPointSample(cx, cy, pressure = 1f), meanR)
    }

    private fun detectRectangle(
        points: List<InkPointSample>,
        maxEdgeDeviationPx: Float
    ): DetectedShape.Rectangle? {
        val cornerIndices = findDominantCorners(points)
        if (cornerIndices.size != 4) return null

        val corners = cornerIndices.map { points[it] }
        for (side in 0 until 4) {
            val startIdx = cornerIndices[side]
            val endIdx = cornerIndices[(side + 1) % 4]
            val a = corners[side]
            val b = corners[(side + 1) % 4]
            if (hypot(b.x - a.x, b.y - a.y) < maxEdgeDeviationPx) return null

            val sidePoints = collectWrappedSlice(points, startIdx, endIdx)
            if (!allPointsWithinLine(sidePoints, a, b, maxEdgeDeviationPx)) return null
        }
        return DetectedShape.Rectangle(corners)
    }

    private fun findDominantCorners(points: List<InkPointSample>): List<Int> {
        val n = points.size
        val window = (n / 16).coerceIn(1, 5)
        val candidates = ArrayList<Pair<Int, Float>>()
        for (i in 0 until n) {
            val prev = points[(i - window + n) % n]
            val curr = points[i]
            val next = points[(i + window) % n]
            val angle = turnAngleDeg(prev, curr, next)
            if (angle >= MIN_CORNER_ANGLE_DEG) {
                candidates.add(i to angle)
            }
        }
        if (candidates.size < 4) return emptyList()

        // Non-maximum suppression: keep the strongest corner within +/-window*2 indices.
        val minSpacing = (n / 10).coerceAtLeast(window * 2)
        val selected = mutableListOf<Int>()
        for ((idx, _) in candidates.sortedByDescending { it.second }) {
            val tooClose = selected.any { existing ->
                val diff = abs(existing - idx)
                diff < minSpacing || n - diff < minSpacing
            }
            if (!tooClose) {
                selected.add(idx)
            }
            if (selected.size == 4) break
        }
        return if (selected.size == 4) selected.sorted() else emptyList()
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
        val mag1 = hypot(v1x, v1y)
        val mag2 = hypot(v2x, v2y)
        if (mag1 < 1e-3f || mag2 < 1e-3f) return 0f
        val cosTheta = ((v1x * v2x + v1y * v2y) / (mag1 * mag2)).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(cosTheta.toDouble())).toFloat()
    }

    private fun collectWrappedSlice(
        points: List<InkPointSample>,
        startIdx: Int,
        endIdx: Int
    ): List<InkPointSample> {
        val out = ArrayList<InkPointSample>()
        var i = startIdx
        val n = points.size
        while (true) {
            out.add(points[i])
            if (i == endIdx) break
            i = (i + 1) % n
            if (out.size > n) break
        }
        return out
    }

    private fun allPointsWithinLine(
        points: List<InkPointSample>,
        a: InkPointSample,
        b: InkPointSample,
        maxDistancePx: Float
    ): Boolean {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy)
        if (len < 1e-3f) return false
        for (p in points) {
            val dist = abs(dy * p.x - dx * p.y + b.x * a.y - b.y * a.x) / len
            if (dist > maxDistancePx) return false
        }
        return true
    }
}
