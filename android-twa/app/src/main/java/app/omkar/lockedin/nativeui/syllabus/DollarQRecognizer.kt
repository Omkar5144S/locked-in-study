package app.omkar.lockedin.nativeui.syllabus

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * v3.5.38 G2: Result from the [$Q] Super-Quick Point-Cloud Recognizer.
 */
data class DollarQMatch(
    val shapeTag: String,
    val distance: Float,
    val score: Float,
    val fullCloudMatchesEvaluated: Int,
    val totalTemplates: Int
) {
    /** Fraction of templates that required full O(N²) cloud matching after LUT lower-bound pruning. */
    val evaluatedRatio: Float
        get() = if (totalTemplates <= 0) 0f else fullCloudMatchesEvaluated.toFloat() / totalTemplates.toFloat()
}

/**
 * Pure-Kotlin implementation of the `$Q` Super-Quick Point-Cloud Recognizer
 * (Vatavu, Anthony, Wobbrock, CHI 2018) tailored for JEE/NEET schematic diagrams.
 *
 * Uses integer-quantized 32-point clouds, a 64×64 spatial lookup table (LUT) per template,
 * and early-abandoning lower-bound pruning to eliminate most full `$P` cloud matches.
 */
object DollarQRecognizer {
    const val NUM_POINTS = 32
    const val LUT_SIZE = 64
    private const val MAX_INT_COORD = 1024
    private const val LUT_SCALE_FACTOR = (MAX_INT_COORD / LUT_SIZE).toFloat()
    private const val EARLY_ABANDON_STEP = 4
    private const val ACCEPT_SCORE_THRESHOLD = 0.35f

    private class CloudPoint(val x: Float, val y: Float, val strokeId: Int)

    private class IntPoint(val x: Int, val y: Int, val strokeId: Int)

    private class Template(
        val tag: String,
        val points: Array<IntPoint>,
        val lut: IntArray
    )

    private val templates: List<Template> by lazy { buildDefaultTemplates() }

    /**
     * Recognizes a multi-stroke schematic diagram against the built-in `$Q` template bank.
     * Each inner list represents one stroke as `(x, y)` coordinates in any uniform scale.
     */
    fun recognize(
        strokes: List<List<Pair<Float, Float>>>,
        minScore: Float = ACCEPT_SCORE_THRESHOLD
    ): DollarQMatch? {
        val raw = ArrayList<CloudPoint>(64)
        for (sIdx in strokes.indices) {
            val s = strokes[sIdx]
            for (pIdx in s.indices) {
                val (x, y) = s[pIdx]
                if (x.isFinite() && y.isFinite()) {
                    raw.add(CloudPoint(x, y, sIdx))
                }
            }
        }
        if (raw.size < 2) return null

        val candidate = normalizeToIntCloud(raw) ?: return null
        val candidateLut = buildLut(candidate)

        var bestDist = Float.POSITIVE_INFINITY
        var bestTag: String? = null
        var fullEvaluations = 0

        for (i in templates.indices) {
            val tmpl = templates[i]
            val lbForward = computeLowerBound(candidate, tmpl.points, tmpl.lut, bestDist)
            if (lbForward >= bestDist) continue
            val lbReverse = computeLowerBound(tmpl.points, candidate, candidateLut, bestDist)
            if (lbReverse >= bestDist) continue

            fullEvaluations++
            val d1 = cloudDistance(candidate, tmpl.points, bestDist)
            val d2 = cloudDistance(tmpl.points, candidate, bestDist)
            val d = min(d1, d2)
            if (d < bestDist) {
                bestDist = d
                bestTag = tmpl.tag
            }
        }

        val tag = bestTag ?: return null
        // Normalize average squared-distance proxy into intuitive [0f, 1f] confidence.
        val avgDist = (bestDist / NUM_POINTS.toFloat()).coerceAtLeast(0f)
        val score = (1f - (avgDist / 500_000f)).coerceIn(0f, 1f)
        if (score < minScore) return null

        return DollarQMatch(
            shapeTag = tag,
            distance = bestDist,
            score = score,
            fullCloudMatchesEvaluated = fullEvaluations,
            totalTemplates = templates.size
        )
    }

    private fun computeLowerBound(
        pts1: Array<IntPoint>,
        pts2: Array<IntPoint>,
        lut2: IntArray,
        limit: Float
    ): Float {
        var sum = 0f
        var i = 0
        while (i < NUM_POINTS) {
            val p1 = pts1[i]
            val lx = (p1.x / LUT_SCALE_FACTOR).toInt().coerceIn(0, LUT_SIZE - 1)
            val ly = (p1.y / LUT_SCALE_FACTOR).toInt().coerceIn(0, LUT_SIZE - 1)
            val idx = lut2[ly * LUT_SIZE + lx]
            val p2 = pts2[idx]
            val dx = (p1.x - p2.x).toFloat()
            val dy = (p1.y - p2.y).toFloat()
            sum += dx * dx + dy * dy
            if (sum >= limit) return sum
            i += EARLY_ABANDON_STEP
        }
        return sum * EARLY_ABANDON_STEP
    }

    private fun cloudDistance(
        pts1: Array<IntPoint>,
        pts2: Array<IntPoint>,
        limit: Float
    ): Float {
        val matched = BooleanArray(NUM_POINTS)
        var sum = 0f
        var i = 0
        while (i < NUM_POINTS) {
            val p1 = pts1[i]
            var bestIdx = -1
            var minSq = Float.POSITIVE_INFINITY
            for (j in 0 until NUM_POINTS) {
                if (matched[j]) continue
                val p2 = pts2[j]
                val dx = (p1.x - p2.x).toFloat()
                val dy = (p1.y - p2.y).toFloat()
                val dSq = dx * dx + dy * dy
                if (dSq < minSq) {
                    minSq = dSq
                    bestIdx = j
                }
            }
            if (bestIdx >= 0) {
                matched[bestIdx] = true
                sum += minSq
                if (sum >= limit) return sum
            }
            i++
        }
        return sum
    }

    private fun normalizeToIntCloud(points: List<CloudPoint>): Array<IntPoint>? {
        val resampled = resample(points, NUM_POINTS)
        if (resampled.size != NUM_POINTS) return null

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in resampled) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        val span = max(maxX - minX, maxY - minY)
        if (span <= 1e-4f || !span.isFinite()) return null

        var cx = 0f
        var cy = 0f
        val scaled = Array(NUM_POINTS) { i ->
            val p = resampled[i]
            val sx = (p.x - minX) / span
            val sy = (p.y - minY) / span
            cx += sx
            cy += sy
            CloudPoint(sx, sy, p.strokeId)
        }
        cx /= NUM_POINTS.toFloat()
        cy /= NUM_POINTS.toFloat()

        return Array(NUM_POINTS) { i ->
            val p = scaled[i]
            val qx = (((p.x - cx) + 0.5f) * (MAX_INT_COORD - 1)).roundToInt().coerceIn(0, MAX_INT_COORD - 1)
            val qy = (((p.y - cy) + 0.5f) * (MAX_INT_COORD - 1)).roundToInt().coerceIn(0, MAX_INT_COORD - 1)
            IntPoint(qx, qy, p.strokeId)
        }
    }

    private fun resample(points: List<CloudPoint>, n: Int): List<CloudPoint> {
        val totalLen = pathLength(points)
        if (totalLen <= 1e-4f || !totalLen.isFinite()) {
            return List(n) { i -> points[i.coerceAtMost(points.lastIndex)] }
        }
        val interval = totalLen / (n - 1).toFloat()
        val src = points.toMutableList()
        val out = ArrayList<CloudPoint>(n)
        out.add(src[0])
        var accum = 0f
        var i = 1
        while (i < src.size && out.size < n) {
            val prev = src[i - 1]
            val cur = src[i]
            if (cur.strokeId == prev.strokeId) {
                val d = hypot((cur.x - prev.x).toDouble(), (cur.y - prev.y).toDouble()).toFloat()
                if (accum + d >= interval && d > 1e-5f) {
                    val t = ((interval - accum) / d).coerceIn(0f, 1f)
                    val nx = prev.x + t * (cur.x - prev.x)
                    val ny = prev.y + t * (cur.y - prev.y)
                    val q = CloudPoint(nx, ny, cur.strokeId)
                    out.add(q)
                    src.add(i, q)
                    accum = 0f
                } else {
                    accum += d
                }
            }
            i++
        }
        while (out.size < n) {
            out.add(src.last())
        }
        return out
    }

    private fun pathLength(points: List<CloudPoint>): Float {
        var len = 0f
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            if (a.strokeId == b.strokeId) {
                len += hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
            }
        }
        return len
    }

    private fun buildLut(points: Array<IntPoint>): IntArray {
        val lut = IntArray(LUT_SIZE * LUT_SIZE)
        for (ly in 0 until LUT_SIZE) {
            val wy = (ly + 0.5f) * LUT_SCALE_FACTOR
            for (lx in 0 until LUT_SIZE) {
                val wx = (lx + 0.5f) * LUT_SCALE_FACTOR
                var bestIdx = 0
                var bestSq = Float.POSITIVE_INFINITY
                for (i in 0 until NUM_POINTS) {
                    val p = points[i]
                    val dx = wx - p.x
                    val dy = wy - p.y
                    val dSq = dx * dx + dy * dy
                    if (dSq < bestSq) {
                        bestSq = dSq
                        bestIdx = i
                    }
                }
                lut[ly * LUT_SIZE + lx] = bestIdx
            }
        }
        return lut
    }

    private fun makeTemplate(tag: String, strokes: List<List<Pair<Float, Float>>>): Template {
        val raw = ArrayList<CloudPoint>(64)
        for (sIdx in strokes.indices) {
            for ((x, y) in strokes[sIdx]) {
                raw.add(CloudPoint(x, y, sIdx))
            }
        }
        val cloud = checkNotNull(normalizeToIntCloud(raw)) { "Invalid template: $tag" }
        return Template(tag = tag, points = cloud, lut = buildLut(cloud))
    }

    private fun buildDefaultTemplates(): List<Template> {
        fun sampleLine(x1: Float, y1: Float, x2: Float, y2: Float, steps: Int = 6): List<Pair<Float, Float>> =
            List(steps + 1) { i ->
                val t = i.toFloat() / steps.toFloat()
                (x1 + (x2 - x1) * t) to (y1 + (y2 - y1) * t)
            }

        fun circleStroke(rx: Float, ry: Float, steps: Int = 28): List<Pair<Float, Float>> =
            List(steps + 1) { i ->
                val a = (2.0 * PI * i) / steps
                (0.5f + rx * cos(a).toFloat()) to (0.5f + ry * sin(a).toFloat())
            }

        fun polygonStroke(vertices: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
            val out = ArrayList<Pair<Float, Float>>()
            for (i in 0 until vertices.lastIndex) {
                val seg = sampleLine(vertices[i].first, vertices[i].second, vertices[i + 1].first, vertices[i + 1].second, 5)
                if (out.isEmpty()) out.addAll(seg) else out.addAll(seg.drop(1))
            }
            return out
        }

        // RECTANGLE
        val rect = makeTemplate(
            "RECTANGLE",
            listOf(polygonStroke(listOf(0.15f to 0.25f, 0.85f to 0.25f, 0.85f to 0.75f, 0.15f to 0.75f, 0.15f to 0.25f)))
        )

        // TRIANGLE
        val tri = makeTemplate(
            "TRIANGLE",
            listOf(polygonStroke(listOf(0.5f to 0.15f, 0.88f to 0.82f, 0.12f to 0.82f, 0.5f to 0.15f)))
        )

        // ELLIPSE (elongated horizontal & vertical)
        val ellipseH = makeTemplate("ELLIPSE", listOf(circleStroke(0.42f, 0.22f)))
        val ellipseV = makeTemplate("ELLIPSE", listOf(circleStroke(0.22f, 0.42f)))

        // PULLEY_CIRCLE (circle + axle dot/rope)
        val pulley = makeTemplate(
            "PULLEY_CIRCLE",
            listOf(
                circleStroke(0.32f, 0.32f, 24),
                sampleLine(0.18f, 0.5f, 0.18f, 0.92f, 4),
                sampleLine(0.82f, 0.5f, 0.82f, 0.92f, 4)
            )
        )
        val pulleySimple = makeTemplate("PULLEY_CIRCLE", listOf(circleStroke(0.36f, 0.36f, 28)))

        // RESISTOR_ZIGZAG
        val resistor = makeTemplate(
            "RESISTOR_ZIGZAG",
            listOf(
                polygonStroke(
                    listOf(
                        0.05f to 0.50f,
                        0.20f to 0.50f,
                        0.28f to 0.28f,
                        0.38f to 0.72f,
                        0.48f to 0.28f,
                        0.58f to 0.72f,
                        0.68f to 0.28f,
                        0.76f to 0.50f,
                        0.95f to 0.50f
                    )
                )
            )
        )

        // SINE_WAVE (1 full period)
        val sine = makeTemplate(
            "SINE_WAVE",
            listOf(
                List(32) { i ->
                    val t = i / 31f
                    (0.05f + 0.9f * t) to (0.5f - 0.32f * sin(2.0 * PI * t).toFloat())
                }
            )
        )

        // BENZENE_RING (regular hexagon + inner circle)
        val hexVerts = List(7) { i ->
            val a = Math.toRadians(-90.0 + i * 60.0)
            (0.5f + 0.38f * cos(a).toFloat()) to (0.5f + 0.38f * sin(a).toFloat())
        }
        val benzene = makeTemplate(
            "BENZENE_RING",
            listOf(polygonStroke(hexVerts), circleStroke(0.18f, 0.18f, 16))
        )
        val benzeneHexOnly = makeTemplate("BENZENE_RING", listOf(polygonStroke(hexVerts)))

        // ARROW (horizontal & diagonal)
        val arrowH = makeTemplate(
            "ARROW",
            listOf(
                sampleLine(0.10f, 0.50f, 0.90f, 0.50f, 8),
                polygonStroke(listOf(0.70f to 0.30f, 0.90f to 0.50f, 0.70f to 0.70f))
            )
        )
        val vectorDiag = makeTemplate(
            "VECTOR",
            listOf(
                sampleLine(0.15f, 0.85f, 0.85f, 0.15f, 8),
                polygonStroke(listOf(0.62f to 0.15f, 0.85f to 0.15f, 0.85f to 0.38f))
            )
        )

        return listOf(
            rect, tri, ellipseH, ellipseV, pulley, pulleySimple,
            resistor, sine, benzene, benzeneHexOnly, arrowH, vectorDiag
        )
    }

    /** Utility used by tests and diagnostics to compute Euclidean scale sanity. */
    internal fun templateCount(): Int = templates.size
    internal fun supportedTags(): Set<String> = templates.mapTo(HashSet()) { it.tag }
}
