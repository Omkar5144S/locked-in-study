package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Supported symbolic templates for [UnistrokeRecognizer] (v3.5.1 G2).
 */
enum class UnistrokeSymbol(val key: String, val symbol: String) {
    CHECK("check", "✓"),
    X("x", "✕"),
    PLUS("plus", "+"),
    MINUS("minus", "−"),
    CIRCLE("circle", "○"),
    QUESTION("question", "?")
}

/**
 * Result returned when a short stroke matches a [$1] template below [UnistrokeRecognizer.MATCH_THRESHOLD].
 */
data class UnistrokeMatch(
    val symbol: UnistrokeSymbol,
    val distance: Float
)

/**
 * v3.5.1 G2: Pure-Kotlin $1 unistroke recognizer (Wobbrock et al.) for immediate recognition
 * of short symbolic strokes (checkmark, X, plus, minus, circle, question mark).
 *
 * Pipeline:
 * 1. Resample stroke to 32 equidistant points.
 * 2. Scale uniformly so bounding box fits inside unit square (`max(w, h) = 1`) and center centroid at `(0, 0)`.
 * 3. Compute mean point-to-point Euclidean distance against each normalized 32-point template.
 * 4. Accept if minimum distance < [MATCH_THRESHOLD] (`0.28f`).
 */
object UnistrokeRecognizer {
    const val NUM_POINTS = 32
    const val MATCH_THRESHOLD = 0.28f
    const val MIN_SAMPLES = 4
    const val MAX_SHORT_SAMPLES = 20
    const val MAX_SHORT_MM = 60f

    internal data class Template(
        val symbol: UnistrokeSymbol,
        val normalizedPoints: List<InkPointSample>,
        val allowCyclicShift: Boolean = false,
        val minPathRatio: Float,
        val maxPathRatio: Float
    )

    internal val templates: List<Template> by lazy {
        listOf(
            Template(UnistrokeSymbol.CHECK, normalize(resample(checkRawPoints(), NUM_POINTS)), minPathRatio = 1.10f, maxPathRatio = 2.60f),
            Template(UnistrokeSymbol.X, normalize(resample(xRawPoints(), NUM_POINTS)), minPathRatio = 2.40f, maxPathRatio = 4.80f),
            Template(UnistrokeSymbol.PLUS, normalize(resample(plusRawPoints(), NUM_POINTS)), minPathRatio = 2.00f, maxPathRatio = 4.20f),
            Template(UnistrokeSymbol.MINUS, normalize(resample(minusRawPoints(), NUM_POINTS)), minPathRatio = 0.95f, maxPathRatio = 1.20f),
            Template(
                UnistrokeSymbol.CIRCLE,
                normalize(resample(circleRawPoints(), NUM_POINTS)),
                allowCyclicShift = true,
                minPathRatio = 2.20f,
                maxPathRatio = 4.20f
            ),
            Template(UnistrokeSymbol.QUESTION, normalize(resample(questionRawPoints(), NUM_POINTS)), minPathRatio = 1.30f, maxPathRatio = 3.30f)
        )
    }

    /**
     * Eligible for immediate $1 recognition when short (`< 20` samples AND `< 60mm` path length)
     * and containing at least 4 samples.
     */
    fun isEligible(points: List<InkPointSample>, density: Float = 1f): Boolean {
        if (points.size < MIN_SAMPLES) return false
        if (points.any { !it.x.isFinite() || !it.y.isFinite() }) return false
        val bounds = DwellShapeConverter.computeBounds(points)
        if (bounds.maxDim < 1f) return false
        val maxShortPx = OutlineInk.mmToPx(MAX_SHORT_MM, density.coerceAtLeast(0.5f))
        return points.size < MAX_SHORT_SAMPLES && DwellShapeConverter.pathLength(points) < maxShortPx
    }

    /**
     * Recognizes a stroke against the 6 shipped templates. Returns `null` when ineligible or
     * when the closest template distance is >= [MATCH_THRESHOLD].
     */
    fun recognize(
        points: List<InkPointSample>,
        density: Float = 1f,
        excludedSymbols: Set<UnistrokeSymbol> = emptySet()
    ): UnistrokeMatch? {
        if (!isEligible(points, density)) return null
        return matchIgnoringEligibility(points, excludedSymbols)
    }

    /**
     * Runs template matching directly on [points] (used by unit tests verifying synthetic curves).
     */
    fun matchIgnoringEligibility(
        points: List<InkPointSample>,
        excludedSymbols: Set<UnistrokeSymbol> = emptySet()
    ): UnistrokeMatch? {
        if (points.size < MIN_SAMPLES) return null
        val bounds = DwellShapeConverter.computeBounds(points)
        if (bounds.maxDim < 1e-3f) return null
        val pathLen = DwellShapeConverter.pathLength(points)
        if (pathLen < 1e-3f) return null
        val endDist = hypot(points.last().x - points.first().x, points.last().y - points.first().y)
        val straightness = endDist / pathLen
        val pathRatio = pathLen / bounds.maxDim
        val isFlatHorizontalLine = straightness >= 0.90f && bounds.height <= 0.28f * bounds.width
        val isTwoDimensional = bounds.height >= 0.25f * bounds.maxDim && bounds.width >= 0.20f * bounds.maxDim
        val isClosed = endDist < 0.35f * bounds.maxDim

        val forwardNorm = normalize(resample(points, NUM_POINTS))
        val reversedNorm = normalize(resample(points.asReversed(), NUM_POINTS))

        var bestSymbol: UnistrokeSymbol? = null
        var bestDist = Float.POSITIVE_INFINITY

        for (template in templates) {
            if (template.symbol in excludedSymbols) continue
            // Reject degenerate shape-class mismatches (e.g., flat underline matching CHECK, zigzag matching MINUS).
            if (pathRatio < template.minPathRatio || pathRatio > template.maxPathRatio) continue
            if (template.symbol == UnistrokeSymbol.MINUS) {
                if (!isFlatHorizontalLine) continue
            } else {
                if (!isTwoDimensional || straightness >= 0.90f) continue
                if (template.symbol == UnistrokeSymbol.CIRCLE && !isClosed) continue
            }
            val tPts = template.normalizedPoints
            val dist = if (template.allowCyclicShift) {
                minOf(
                    bestCyclicDistance(forwardNorm, tPts),
                    bestCyclicDistance(reversedNorm, tPts)
                )
            } else {
                minOf(
                    meanEuclideanDistance(forwardNorm, tPts),
                    meanEuclideanDistance(reversedNorm, tPts)
                )
            }
            if (dist < bestDist) {
                bestDist = dist
                bestSymbol = template.symbol
            }
        }

        val winner = bestSymbol ?: return null
        return if (bestDist < MATCH_THRESHOLD) UnistrokeMatch(winner, bestDist) else null
    }

    /**
     * Converts a [$1] match into a clean [SharedStroke] preserving [original.id] so
     * undo restores the exact original ink stroke with the same OIIX stroke ID.
     */
    fun toSharedStroke(
        original: SharedStroke,
        match: UnistrokeMatch,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ): SharedStroke {
        val w = canvasWidthPx.coerceAtLeast(1f)
        val h = canvasHeightPx.coerceAtLeast(1f)
        val pts = original.points
        val minX = pts.minOfOrNull { it.x } ?: 0.5f
        val maxX = pts.maxOfOrNull { it.x } ?: 0.5f
        val minY = pts.minOfOrNull { it.y } ?: 0.5f
        val maxY = pts.maxOfOrNull { it.y } ?: 0.5f
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val boxPx = max((maxX - minX) * w, (maxY - minY) * h)

        return if (match.symbol == UnistrokeSymbol.CIRCLE) {
            val halfW = (maxX - minX) * 0.5f
            val halfH = (maxY - minY) * 0.5f
            val r = (halfW + halfH) * 0.5f
            original.copy(
                shape = "circle",
                points = listOf(
                    NormalizedPoint((cx - r).coerceIn(0f, 1f), (cy - r).coerceIn(0f, 1f)),
                    NormalizedPoint((cx + r).coerceIn(0f, 1f), (cy + r).coerceIn(0f, 1f))
                ),
                pointWidths = emptyList()
            )
        } else {
            val fontSize = boxPx.coerceIn(18f, 44f)
            original.copy(
                shape = "text",
                text = match.symbol.symbol,
                thickness = fontSize,
                points = listOf(NormalizedPoint(cx.coerceIn(0.02f, 0.96f), cy.coerceIn(0.04f, 0.96f))),
                pointWidths = emptyList()
            )
        }
    }

    internal fun resample(points: List<InkPointSample>, n: Int = NUM_POINTS): List<InkPointSample> {
        if (points.size <= 1) return List(n) { points.firstOrNull() ?: InkPointSample(0f, 0f) }
        val totalLen = DwellShapeConverter.pathLength(points)
        if (totalLen < 1e-4f) return List(n) { points.first() }
        val step = totalLen / (n - 1)
        val src = points.toMutableList()
        val out = ArrayList<InkPointSample>(n)
        out.add(src[0])
        var accDist = 0f
        var i = 1
        while (i < src.size && out.size < n) {
            val prev = src[i - 1]
            val curr = src[i]
            val d = hypot(curr.x - prev.x, curr.y - prev.y)
            if (accDist + d >= step && d > 1e-5f) {
                val t = (step - accDist) / d
                val q = InkPointSample(
                    x = prev.x + t * (curr.x - prev.x),
                    y = prev.y + t * (curr.y - prev.y),
                    pressure = prev.pressure + t * (curr.pressure - prev.pressure)
                )
                out.add(q)
                src.add(i, q)
                accDist = 0f
            } else {
                accDist += d
            }
            i++
        }
        while (out.size < n) out.add(points.last())
        return out
    }

    internal fun normalize(points: List<InkPointSample>): List<InkPointSample> {
        if (points.isEmpty()) return emptyList()
        val bounds = DwellShapeConverter.computeBounds(points)
        val scale = 1f / max(bounds.width, bounds.height).coerceAtLeast(1e-4f)
        var sumX = 0f
        var sumY = 0f
        val scaled = points.map { p ->
            val sx = (p.x - bounds.left) * scale
            val sy = (p.y - bounds.top) * scale
            sumX += sx
            sumY += sy
            InkPointSample(sx, sy, p.pressure)
        }
        val cx = sumX / scaled.size
        val cy = sumY / scaled.size
        return scaled.map { InkPointSample(it.x - cx, it.y - cy, it.pressure) }
    }

    private fun meanEuclideanDistance(a: List<InkPointSample>, b: List<InkPointSample>): Float {
        val count = minOf(a.size, b.size)
        if (count == 0) return Float.POSITIVE_INFINITY
        var sum = 0f
        for (i in 0 until count) {
            sum += hypot(a[i].x - b[i].x, a[i].y - b[i].y)
        }
        return sum / count
    }

    private fun bestCyclicDistance(a: List<InkPointSample>, b: List<InkPointSample>): Float {
        val count = minOf(a.size, b.size)
        if (count == 0) return Float.POSITIVE_INFINITY
        var best = Float.POSITIVE_INFINITY
        val step = 4
        var shift = 0
        while (shift < count) {
            var sum = 0f
            for (i in 0 until count) {
                val j = (i + shift) % count
                sum += hypot(a[j].x - b[i].x, a[j].y - b[i].y)
            }
            val mean = sum / count
            if (mean < best) best = mean
            shift += step
        }
        return best
    }

    private fun checkRawPoints(): List<InkPointSample> = listOf(
        InkPointSample(0f, 0.55f),
        InkPointSample(0.32f, 0.90f),
        InkPointSample(1.0f, 0.05f)
    )

    private fun xRawPoints(): List<InkPointSample> = listOf(
        InkPointSample(0f, 0f),
        InkPointSample(0.95f, 0.95f),
        InkPointSample(0.95f, 0.05f),
        InkPointSample(0f, 0.95f)
    )

    private fun plusRawPoints(): List<InkPointSample> = listOf(
        InkPointSample(0f, 0.5f),
        InkPointSample(1f, 0.5f),
        InkPointSample(0.5f, 0.5f),
        InkPointSample(0.5f, 0f),
        InkPointSample(0.5f, 1f)
    )

    private fun minusRawPoints(): List<InkPointSample> = listOf(
        InkPointSample(0f, 0.5f),
        InkPointSample(1f, 0.5f)
    )

    private fun circleRawPoints(): List<InkPointSample> = List(33) { i ->
        val angle = (2.0 * PI * i) / 32.0
        InkPointSample(
            x = (0.5 + 0.5 * cos(angle)).toFloat(),
            y = (0.5 + 0.5 * sin(angle)).toFloat()
        )
    }

    private fun questionRawPoints(): List<InkPointSample> = listOf(
        InkPointSample(0.15f, 0.25f),
        InkPointSample(0.30f, 0.05f),
        InkPointSample(0.65f, 0.05f),
        InkPointSample(0.85f, 0.22f),
        InkPointSample(0.80f, 0.42f),
        InkPointSample(0.50f, 0.58f),
        InkPointSample(0.50f, 0.85f)
    )
}
