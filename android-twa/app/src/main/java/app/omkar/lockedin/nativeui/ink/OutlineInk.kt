package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure-Kotlin outline polygon math for pressure-varied ink rendering (v3.5.0 G2).
 *
 * All geometry functions are free of Android framework classes (`android.graphics.PointF` /
 * `android.graphics.Path`) so they remain unit-testable on the plain JVM without Robolectric.
 */
object OutlineInk {
    /** Default minimum distance between consecutive samples in physical millimeters. */
    const val DEDUPE_MIN_DIST_MM = 0.08f

    /** Default INKFLOW smoothing coefficient (`lerp(prev, curr, 1 - smoothing * 0.6)` => 0.7). */
    const val DEFAULT_SMOOTHING = 0.5f

    /** Default number of arc segments per semicircular stroke cap. */
    const val DEFAULT_CAP_SEGMENTS = 8

    /** Segments used when rendering a single-point dab or degenerate zero-length stroke. */
    const val SINGLE_POINT_SEGMENTS = 12

    /** Raw or smoothed ink sample with normalized pressure/force. */
    data class Sample(
        val x: Float,
        val y: Float,
        val force: Float = 0.5f
    )

    /** Pure-Kotlin 2D polygon vertex (equivalent to `android.graphics.PointF`). */
    data class OutlinePoint(
        val x: Float,
        val y: Float
    )

    /**
     * Converts physical millimeters to canvas pixels using Android's baseline DPI formula
     * (`1 inch = 25.4 mm`, `160 dpi * density`).
     */
    fun mmToPx(mm: Float, density: Float): Float =
        mm.coerceAtLeast(0f) * (160f * density.coerceAtLeast(0.5f) / 25.4f)

    /**
     * Maps each [PenType] preset in [PenStyle.kt] to its pressure sensitivity in `[0.0, 1.0]`.
     * - BALLPOINT: 0.0 (uniform width)
     * - FOUNTAIN: 1.0 (full pressure response)
     * - PENCIL: 0.3
     * - HIGHLIGHTER: 0.0 (constant flat width)
     * - MARKER: 0.2
     * - ERASER: 0.0 (not outline-rendered)
     */
    fun sensitivityForPenType(type: PenType): Float = when (type) {
        PenType.BALLPOINT -> 0f
        PenType.FOUNTAIN -> 1f
        PenType.PENCIL -> 0.3f
        PenType.HIGHLIGHTER -> 0f
        PenType.MARKER -> 0.2f
        PenType.ERASER -> 0f
    }

    /**
     * Computes stroke half-width (radius) from base stroke width, force, and sensitivity:
     * `r = (baseWidth / 2) * (1 + sensitivity * 2.43 * (force - 0.29))`
     * clamped to `[baseWidth * 0.09, baseWidth * 1.3]` (`[base * 0.18, base * 2.6] / 2`).
     */
    fun strokeRadius(baseWidth: Float, force: Float, sensitivity: Float): Float {
        if (!baseWidth.isFinite() || baseWidth <= 0f) return 0f
        val safeForce = (if (force.isFinite()) force else 0.5f).coerceIn(0.05f, 1.0f)
        val safeSens = (if (sensitivity.isFinite()) sensitivity else 0f).coerceIn(0.0f, 1.0f)
        val raw = (baseWidth * 0.5f) * (1f + safeSens * 2.43f * (safeForce - 0.29f))
        return raw.coerceIn(baseWidth * 0.09f, baseWidth * 1.3f)
    }

    /**
     * v3.6.2 G4: Exact InkFlow full stroke width law:
     * `width = base * (1 + sensitivity * 2.43 * (force - 0.29))`, clamped to `[base * 0.18, base * 2.6]`.
     */
    fun inkFlowWidth(baseWidth: Float, force: Float, sensitivity: Float): Float =
        strokeRadius(baseWidth, force, sensitivity) * 2f

    /**
     * v3.6.2 G4: Uniform arc-length resampling strictly preserving `[x, y, force]` triples
     * so force/pressure data is never dropped and NaN coordinates are never emitted.
     */
    fun resampleWithForce(points: List<Sample>, targetStepPx: Float): List<Sample> {
        if (points.size <= 1) return points.filter { it.x.isFinite() && it.y.isFinite() }.map {
            Sample(it.x, it.y, if (it.force.isFinite()) it.force.coerceIn(0.05f, 1f) else 0.5f)
        }
        val finite = points.filter { it.x.isFinite() && it.y.isFinite() }.map {
            Sample(it.x, it.y, if (it.force.isFinite()) it.force.coerceIn(0.05f, 1f) else 0.5f)
        }
        if (finite.size <= 1) return finite
        val step = targetStepPx.coerceAtLeast(0.25f)
        val out = ArrayList<Sample>(finite.size)
        out.add(finite[0])
        var carryDist = 0f
        var prev = finite[0]
        for (i in 1 until finite.size) {
            val curr = finite[i]
            val segLen = hypot(curr.x - prev.x, curr.y - prev.y)
            if (!segLen.isFinite() || segLen < 1e-4f) {
                prev = curr
                continue
            }
            var distAlong = step - carryDist
            while (distAlong <= segLen) {
                val t = (distAlong / segLen).coerceIn(0f, 1f)
                out.add(
                    Sample(
                        x = prev.x + (curr.x - prev.x) * t,
                        y = prev.y + (curr.y - prev.y) * t,
                        force = (prev.force + (curr.force - prev.force) * t).coerceIn(0.05f, 1f)
                    )
                )
                distAlong += step
            }
            carryDist = (carryDist + segLen) % step
            prev = curr
        }
        val last = finite.last()
        if (hypot(out.last().x - last.x, out.last().y - last.y) > 1e-3f) {
            out.add(last)
        }
        return out
    }

    /**
     * Drops consecutive samples closer than [minDistPx] (keeps the first sample).
     */
    fun dedupeSamples(points: List<Sample>, minDistPx: Float): List<Sample> {
        if (points.size <= 1) return points
        val threshold = minDistPx.coerceAtLeast(0f)
        if (threshold <= 0f) return points
        val out = ArrayList<Sample>(points.size)
        var last = points[0]
        if (last.x.isFinite() && last.y.isFinite()) out.add(last)
        for (i in 1 until points.size) {
            val curr = points[i]
            if (!curr.x.isFinite() || !curr.y.isFinite()) continue
            if (out.isEmpty()) {
                out.add(curr)
                last = curr
                continue
            }
            if (hypot(curr.x - last.x, curr.y - last.y) >= threshold) {
                out.add(curr)
                last = curr
            }
        }
        return out
    }

    /**
     * Applies exponential moving-average smoothing in sample space before outline expansion.
     * `p_i = lerp(prev, p_i, 1 - smoothing * 0.6)` -> `0.7` weight on current sample when `smoothing = 0.5`.
     */
    fun smoothSamples(points: List<Sample>, smoothing: Float = DEFAULT_SMOOTHING): List<Sample> {
        if (points.size <= 2) return points
        val alpha = (1f - smoothing.coerceIn(0f, 1f) * 0.6f).coerceIn(0.1f, 1f)
        val out = ArrayList<Sample>(points.size)
        var prev = points[0]
        out.add(prev)
        for (i in 1 until points.size) {
            val curr = points[i]
            val sx = prev.x + (curr.x - prev.x) * alpha
            val sy = prev.y + (curr.y - prev.y) * alpha
            val sf = prev.force + (curr.force - prev.force) * alpha
            val smoothed = Sample(sx, sy, sf)
            out.add(smoothed)
            prev = smoothed
        }
        return out
    }

    /**
     * Builds a closed filled outline polygon around [points] with per-point [radii]:
     * `[left_0..left_{n-1}, endCap..., right_{n-1}..right_0, startCap...]`.
     *
     * Edge cases:
     * - Empty input -> empty polygon.
     * - Single point (or all coincident points) -> 12-segment circle of radius `max(radii)`.
     * - Two points -> ribbon rectangle with two semicircular caps.
     * - Nearly collinear points -> smooth continuous tangents.
     * - Zero-length consecutive segment -> reuses previous valid tangent without NaNs.
     */
    fun buildOutlinePolygon(
        points: List<Sample>,
        radii: List<Float>,
        capSegments: Int = DEFAULT_CAP_SEGMENTS
    ): List<OutlinePoint> {
        if (points.isEmpty()) return emptyList()
        val n = points.size
        val safeRadii = FloatArray(n) { i ->
            val r = radii.getOrElse(i) { radii.lastOrNull() ?: 1f }
            if (r.isFinite()) r.coerceAtLeast(0.05f) else 1f
        }
        if (n == 1) {
            return buildCirclePolygon(points[0].x, points[0].y, safeRadii[0], SINGLE_POINT_SEGMENTS)
        }

        // Compute normalized tangent at each sample; carry forward on zero-length segments.
        val tangentsX = FloatArray(n)
        val tangentsY = FloatArray(n)
        val hasTangent = BooleanArray(n)
        var lastTx = 0f
        var lastTy = 0f
        var foundAnyTangent = false

        for (i in 0 until n) {
            val prev = if (i > 0) points[i - 1] else points[i]
            val next = if (i < n - 1) points[i + 1] else points[i]
            var dx = next.x - prev.x
            var dy = next.y - prev.y
            var len = hypot(dx, dy)
            // Fallback to forward/backward one-sided segment if centered delta collapsed.
            if (len < 1e-6f && i < n - 1) {
                dx = points[i + 1].x - points[i].x
                dy = points[i + 1].y - points[i].y
                len = hypot(dx, dy)
            }
            if (len < 1e-6f && i > 0) {
                dx = points[i].x - points[i - 1].x
                dy = points[i].y - points[i - 1].y
                len = hypot(dx, dy)
            }
            if (len >= 1e-6f && dx.isFinite() && dy.isFinite()) {
                lastTx = dx / len
                lastTy = dy / len
                tangentsX[i] = lastTx
                tangentsY[i] = lastTy
                hasTangent[i] = true
                foundAnyTangent = true
            } else if (foundAnyTangent) {
                tangentsX[i] = lastTx
                tangentsY[i] = lastTy
                hasTangent[i] = true
            }
        }

        if (!foundAnyTangent) {
            var maxR = safeRadii[0]
            for (i in 1 until n) if (safeRadii[i] > maxR) maxR = safeRadii[i]
            return buildCirclePolygon(points[0].x, points[0].y, maxR, SINGLE_POINT_SEGMENTS)
        }

        // Backfill leading samples that preceded the first valid tangent.
        val firstValidIdx = hasTangent.indexOfFirst { it }
        for (i in 0 until firstValidIdx) {
            tangentsX[i] = tangentsX[firstValidIdx]
            tangentsY[i] = tangentsY[firstValidIdx]
        }

        val segs = capSegments.coerceIn(6, 16)
        val capacity = n * 2 + (segs - 1) * 2
        val polygon = ArrayList<OutlinePoint>(capacity)
        val rightEdge = ArrayList<OutlinePoint>(n)

        for (i in 0 until n) {
            val p = points[i]
            val r = safeRadii[i]
            val nx = -tangentsY[i]
            val ny = tangentsX[i]
            polygon.add(OutlinePoint(p.x + nx * r, p.y + ny * r))
            rightEdge.add(OutlinePoint(p.x - nx * r, p.y - ny * r))
        }

        // End cap: sweep from +endNormal (left_{n-1}) around +endTangent to -endNormal (right_{n-1}).
        val endPt = points[n - 1]
        val endR = safeRadii[n - 1]
        val endTx = tangentsX[n - 1]
        val endTy = tangentsY[n - 1]
        val endNx = -endTy
        val endNy = endTx
        for (k in 1 until segs) {
            val angle = (PI * k) / segs
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            polygon.add(
                OutlinePoint(
                    x = endPt.x + (endNx * c + endTx * s) * endR,
                    y = endPt.y + (endNy * c + endTy * s) * endR
                )
            )
        }

        // Right edge reversed: right_{n-1} .. right_0
        for (i in n - 1 downTo 0) {
            polygon.add(rightEdge[i])
        }

        // Start cap: sweep from -startNormal (right_0) around -startTangent to +startNormal (left_0).
        val startPt = points[0]
        val startR = safeRadii[0]
        val startTx = tangentsX[0]
        val startTy = tangentsY[0]
        val startNx = -startTy
        val startNy = startTx
        for (k in 1 until segs) {
            val angle = (PI * k) / segs
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            polygon.add(
                OutlinePoint(
                    x = startPt.x + (-startNx * c - startTx * s) * startR,
                    y = startPt.y + (-startNy * c - startTy * s) * startR
                )
            )
        }

        return polygon
    }

    /** True for freehand pen/highlighter strokes; false for shapes, erasers, and tape bands. */
    fun isOutlineApplicable(stroke: SharedStroke): Boolean =
        !stroke.isEraser && !stroke.isTape && stroke.shape == "freehand" && stroke.points.isNotEmpty()

    /** True for freehand renderer strokes; false for snapped shape strokes or empty strokes. */
    fun isOutlineApplicable(stroke: InkStrokeData): Boolean =
        !stroke.isSnappedShape && stroke.points.isNotEmpty()

    /** Convenience polygon builder for a [SharedStroke] scaled to pixel coordinates. */
    fun outlineForStroke(
        stroke: SharedStroke,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        density: Float = 1f,
        smoothing: Float = DEFAULT_SMOOTHING
    ): List<OutlinePoint> {
        if (!isOutlineApplicable(stroke)) return emptyList()
        val adapterData = InkStrokeAdapter.fromSharedStroke(stroke, canvasWidthPx, canvasHeightPx)
        return outlineForStroke(adapterData, density = density, smoothing = smoothing)
    }

    /** Convenience polygon builder for an [InkStrokeData] (dedupe -> smooth -> radii -> polygon). */
    fun outlineForStroke(
        stroke: InkStrokeData,
        density: Float = 1f,
        smoothing: Float = DEFAULT_SMOOTHING
    ): List<OutlinePoint> {
        if (!isOutlineApplicable(stroke)) return emptyList()
        val rawSamples = stroke.points.map { pt ->
            Sample(
                x = pt.x,
                y = pt.y,
                force = if (stroke.isHighlighter) 0.5f else pt.pressure
            )
        }
        val minDistPx = mmToPx(DEDUPE_MIN_DIST_MM, density)
        val prepared = smoothSamples(dedupeSamples(rawSamples, minDistPx), smoothing)
        if (prepared.isEmpty()) return emptyList()
        val baseWidthPx = (stroke.baseWidthDp * density).coerceAtLeast(0.8f)
        val sensitivity = if (stroke.isHighlighter) 0f else stroke.pressureScale.coerceIn(0f, 1f)
        val radii = prepared.map { sample -> strokeRadius(baseWidthPx, sample.force, sensitivity) }
        return buildOutlinePolygon(prepared, radii)
    }

    private fun buildCirclePolygon(
        cx: Float,
        cy: Float,
        radius: Float,
        segments: Int
    ): List<OutlinePoint> {
        val out = ArrayList<OutlinePoint>(segments)
        for (i in 0 until segments) {
            val angle = (2.0 * PI * i) / segments
            out.add(
                OutlinePoint(
                    x = cx + cos(angle).toFloat() * radius,
                    y = cy + sin(angle).toFloat() * radius
                )
            )
        }
        return out
    }
}
