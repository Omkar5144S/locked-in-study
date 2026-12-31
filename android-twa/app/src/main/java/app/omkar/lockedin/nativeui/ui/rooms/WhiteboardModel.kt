package app.omkar.lockedin.nativeui.ui.rooms

import app.omkar.lockedin.nativeui.sync.HlcTimestamp
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.pow

data class MathSolveResult(val answer: String, val value: Double)
data class InkTextStyle(val colorArgb: Long, val fontSizePx: Float, val baselineY: Float, val leftX: Float)

data class NormalizedPoint(val x: Float, val y: Float) {
    init { require(x.isFinite() && y.isFinite()) }
}

/** Original sampled input; time is relative to the stroke start. */
data class InkPoint(val x: Float, val y: Float, val pressure: Float = 1f, val tilt: Float = 0f, val timeMs: Long = 0L) {
    init { require(x.isFinite() && y.isFinite() && pressure.isFinite() && tilt.isFinite()) }
}

data class SharedStroke(
    val id: String,
    val colorArgb: Long,
    val thickness: Float,
    val points: List<NormalizedPoint>,
    val isEraser: Boolean = false,
    val authorUid: String = "",
    val epoch: Int = 0,
    val createdAtMs: Long = 0L,
    val shape: String = "freehand",
    val isDashed: Boolean = false,
    val alpha: Float = 1f,
    val text: String = "",
    val imageUri: String = "",
    val pointWidths: List<Float> = emptyList(),
    val penStyle: String = "fountain",
    val rawPoints: List<InkPoint> = points.mapIndexed { i, p -> InkPoint(p.x, p.y, timeMs = i.toLong()) },
    /** R3 Step 4: tape stroke — an opaque band that hides content until tapped. */
    val isTape: Boolean = false,
    /** v3.6.9 G3: Hybrid Logical Clock timestamp for deterministic field-level LWW room convergence. */
    val hlcTimestamp: String = ""
) {
    init { require(id.isNotBlank() && thickness > 0f) }
}

data class LaserPointerPulse(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val colorArgb: Long = 0xFFFF2A85,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class WhiteboardMode(val label: String) {
    PERSONAL("Personal Scratchpad"),
    SHARED("Shared Room Board")
}

enum class WhiteboardTool {
    PEN, HIGHLIGHTER, LINE, DASHED_LINE, ARROW, RECTANGLE, CIRCLE, TRIANGLE, ELLIPSE, TEXT, PHOTO, CLOZE, LASSO, LASER, ERASER,
    /** R3 Step 4: drag out a tape band, tap it to reveal/hide. */
    TAPE
}

enum class PenStyle(val id: String, val label: String) {
    FOUNTAIN("fountain", "Fountain"),
    BALLPOINT("ballpoint", "Ballpoint"),
    BRUSH("brush", "Felt Marker"),
    CHISEL_CALLIGRAPHY("chisel_calligraphy", "Chisel Calligraphy"),
    PENCIL("pencil", "Pencil");

    companion object {
        fun fromId(id: String?): PenStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FOUNTAIN
    }
}

enum class EraserMode(val id: String, val label: String) {
    WHOLE_STROKE("whole", "Whole Stroke"),
    PARTIAL_PIXEL("partial", "Partial / Pixel");

    companion object {
        fun fromId(id: String?): EraserMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: WHOLE_STROKE
    }
}

enum class WhiteboardGridMode(val label: String) {
    NONE("Blank"),
    DOTS("Dot Grid"),
    RULED("Ruled"),
    CORNELL("Cornell"),
    SQUARE("Graph"),
    ISOMETRIC("Isometric")
}

data class DualWhiteboardState(
    val mode: WhiteboardMode = WhiteboardMode.PERSONAL,
    val tool: WhiteboardTool = WhiteboardTool.PEN,
    val penStyle: PenStyle = PenStyle.FOUNTAIN,
    val eraserMode: EraserMode = EraserMode.WHOLE_STROKE,
    val gridMode: WhiteboardGridMode = WhiteboardGridMode.DOTS,
    val paperBackgroundArgb: Long = 0L,
    val selectedColorArgb: Long = 0xFFFFFFFF,
    val customColorSwatches: List<Long> = emptyList(),
    val strokeThickness: Float = 4f,
    val personalStrokes: List<SharedStroke> = emptyList(),
    val sharedStrokes: List<SharedStroke> = emptyList(),
    val personalRedoStack: List<SharedStroke> = emptyList(),
    val sharedRedoStack: List<SharedStroke> = emptyList(),
    val zoomScale: Float = 1f,
    val panOffsetX: Float = 0f,
    val panOffsetY: Float = 0f,
    val clearEpoch: Int = 0,
    val isFullscreen: Boolean = false,
    val isCollapsed: Boolean = false,
    val panelHeightDp: Int = 240,
    val zoomWindowEnabled: Boolean = false,
    val zoomWindowMinimized: Boolean = false,
    val zoomDockScale: Float = 2.5f,
    val zoomAutoAdvance: Boolean = true,
    val zoomViewfinder: WhiteboardModel.ZoomViewfinder = WhiteboardModel.ZoomViewfinder(),
    val recallViewEnabled: Boolean = false,
    val palmGuardEnabled: Boolean = false,
    val hasPersonalRedo: Boolean = false
) {
    val activeStrokes: List<SharedStroke>
        get() = if (mode == WhiteboardMode.SHARED) sharedStrokes else personalStrokes

    val canUndo: Boolean
        get() = activeStrokes.isNotEmpty()

    val canRedo: Boolean
        get() = if (mode == WhiteboardMode.SHARED) sharedRedoStack.isNotEmpty() else (personalRedoStack.isNotEmpty() || hasPersonalRedo)
}

sealed interface WhiteboardEvent {
    data class Stroke(val value: SharedStroke) : WhiteboardEvent
    data class Undo(val strokeId: String) : WhiteboardEvent
    data object Clear : WhiteboardEvent
}

/** Small versioned wire format safe for unordered/repeated peer delivery and late-join snapshots. */
object WhiteboardModel {
    const val MAX_UNDO_STACK = 50
    data class WorldViewportBounds(val left: Float, val top: Float, val right: Float, val bottom: Float)

    /**
     * Converts a screen viewport plus a per-edge screen overscan margin into world
     * coordinates. Pan/zoom use the same centered transform as the canvas renderer.
     */
    fun overscannedWorldViewportBounds(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        zoomScale: Float,
        panOffsetX: Float,
        panOffsetY: Float,
        screenOverscanFraction: Float = 0.25f
    ): WorldViewportBounds {
        val width = canvasWidthPx.coerceAtLeast(1f)
        val height = canvasHeightPx.coerceAtLeast(1f)
        val zoom = zoomScale.coerceAtLeast(0.25f)
        val overscan = screenOverscanFraction.coerceAtLeast(0f)
        val panXNorm = panOffsetX / width
        val panYNorm = panOffsetY / height
        return WorldViewportBounds(
            left = 0.5f - (0.5f + overscan + panXNorm) / zoom,
            top = 0.5f - (0.5f + overscan + panYNorm) / zoom,
            right = 0.5f + (0.5f + overscan - panXNorm) / zoom,
            bottom = 0.5f + (0.5f + overscan - panYNorm) / zoom
        )
    }

    fun deriveInkTextStyle(
        strokes: List<SharedStroke>,
        bounds: NormalizedBounds,
        canvasHeightPx: Float
    ): InkTextStyle? {
        val ink = strokes.filter { !it.isEraser && it.shape == "freehand" }
        if (ink.isEmpty()) return null
        fun averageChannel(shift: Int): Long = ink.map { ((it.colorArgb shr shift) and 0xFF).toDouble() }.average().toLong().coerceIn(0L, 255L)
        val a = averageChannel(24)
        val r = averageChannel(16)
        val g = averageChannel(8)
        val b = averageChannel(0)
        val color = (a shl 24) or (r shl 16) or (g shl 8) or b
        val estimatedSize = ((bounds.bottom - bounds.top).coerceAtLeast(0.025f) * canvasHeightPx.coerceAtLeast(1f) * 0.95f)
            .coerceIn(16f, 72f)
        return InkTextStyle(color, estimatedSize, bounds.bottom, bounds.left)
    }

    /** Evaluates arithmetic expressions and one-variable linear equations locally. */
    fun solveMathExpression(expression: String): MathSolveResult? = runCatching {
        var source = expression.trim()
            .replace("\\times", "*").replace("\\cdot", "*").replace("\\div", "/").replace("\\sqrt", "sqrt")
            .replace("×", "*").replace("·", "*").replace("÷", "/")
            .replace('−', '-').replace('–', '-').replace('—', '-')
            .replace("$", "").replace(" ", "")
        val superscriptDigits = mapOf(
            '⁰' to '0', '¹' to '1', '²' to '2', '³' to '3', '⁴' to '4',
            '⁵' to '5', '⁶' to '6', '⁷' to '7', '⁸' to '8', '⁹' to '9'
        )
        if (source.any { it in superscriptDigits }) {
            val sb = StringBuilder(source.length + 4)
            var i = 0
            while (i < source.length) {
                val c = source[i]
                if (c in superscriptDigits) {
                    sb.append('^')
                    while (i < source.length && source[i] in superscriptDigits) {
                        sb.append(superscriptDigits[source[i]])
                        i++
                    }
                } else {
                    sb.append(c)
                    i++
                }
            }
            source = sb.toString()
        }
        // Normalize multiplication written as 'x' between two numbers (e.g. "3x2=" -> "3*2=")
        // while preserving algebraic linear variable terms like "2x+3=7".
        source = source.replace(Regex("(?<=\\d)[xX](?=\\d)"), "*")
        if (source.endsWith("=?")) {
            source = source.dropLast(1)
        }
        val fractionPattern = Regex("\\\\frac\\{([^{}]+)}\\{([^{}]+)}")
        repeat(6) {
            val expanded = fractionPattern.replace(source) { match -> "((${match.groupValues[1]})/(${match.groupValues[2]}))" }
            if (expanded == source) return@repeat
            source = expanded
        }
        source = source.replace('{', '(').replace('}', ')')
        if (source.isBlank() || source.length > 256) return null
        val eqAt = source.indexOf('=')
        if (!source.contains('x', ignoreCase = true) && (eqAt < 0 || eqAt == source.lastIndex)) {
            val evaluated = app.omkar.lockedin.nativeui.ink.MathSolver.evaluateExpression(source) ?: return null
            val num = evaluated.toDoubleOrNull() ?: return null
            return MathSolveResult(evaluated, num)
        }
        val result = if (eqAt >= 0) {
            if (source.indexOf('=', eqAt + 1) >= 0) return null
            val leftText = source.substring(0, eqAt)
            val rightText = source.substring(eqAt + 1)
            if (leftText.isBlank()) return null
            val left = LinearExpressionParser(leftText).parse()
            if (rightText.isBlank()) {
                if (left.coefficient != 0.0) return null
                left.constant
            } else {
                val right = LinearExpressionParser(rightText).parse()
                val coefficient = left.coefficient - right.coefficient
                if (kotlin.math.abs(coefficient) < 1e-12) return null
                (right.constant - left.constant) / coefficient
            }
        } else {
            val value = LinearExpressionParser(source).parse()
            if (value.coefficient != 0.0) return null
            value.constant
        }
        if (!result.isFinite() || kotlin.math.abs(result) > 1.0e12 ||
            (result != 0.0 && kotlin.math.abs(result) < 1.0e-10)
        ) return null
        val decimal = java.math.BigDecimal.valueOf(result).setScale(8, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
        val answer = if (decimal.compareTo(java.math.BigDecimal.ZERO) == 0) "0" else decimal.toPlainString()
        MathSolveResult(answer, result)
    }.getOrNull()

    private data class LinearExpression(val coefficient: Double, val constant: Double)

    /** Bounded recursive-descent parser; nonlinear variable operations return no result. */
    private class LinearExpressionParser(private val text: String) {
        private var index = 0

        fun parse(): LinearExpression {
            val value = parseSum()
            require(index == text.length)
            require(value.coefficient.isFinite() && value.constant.isFinite())
            return value
        }

        private fun parseSum(): LinearExpression {
            var value = parseProduct()
            while (index < text.length) {
                when (text[index]) {
                    '+' -> { index++; value = add(value, parseProduct(), 1.0) }
                    '-' -> { index++; value = add(value, parseProduct(), -1.0) }
                    else -> return value
                }
            }
            return value
        }

        private fun parseProduct(): LinearExpression {
            var value = parseUnary()
            while (index < text.length) {
                when (text[index]) {
                    '*' -> { index++; value = multiply(value, parseUnary()) }
                    '/' -> {
                        index++
                        val divisor = parseUnary()
                        require(divisor.coefficient == 0.0 && divisor.constant != 0.0)
                        value = LinearExpression(value.coefficient / divisor.constant, value.constant / divisor.constant)
                    }
                    else -> if (startsPrimary(text[index])) value = multiply(value, parseUnary()) else return value
                }
            }
            return value
        }

        private fun parseUnary(): LinearExpression = when {
            index < text.length && text[index] == '+' -> { index++; parseUnary() }
            index < text.length && text[index] == '-' -> { index++; scale(parseUnary(), -1.0) }
            text.startsWith("sqrt(", index) -> {
                index += 4
                val inside = parsePrimary() // consumes the opening parenthesis and its contents
                root(inside)
            }
            index < text.length && text[index] == '√' -> { index++; root(parseUnary()) }
            else -> parsePower()
        }

        private fun parsePower(): LinearExpression {
            var base = parsePrimary()
            if (index < text.length && text[index] == '^') {
                index++
                val exponent = parseUnary()
                require(exponent.coefficient == 0.0)
                if (base.coefficient != 0.0) {
                    require(exponent.constant == 0.0 || exponent.constant == 1.0)
                    if (exponent.constant == 0.0) base = LinearExpression(0.0, 1.0)
                }
                else base = LinearExpression(0.0, base.constant.pow(exponent.constant))
            }
            return base
        }

        private fun parsePrimary(): LinearExpression {
            require(index < text.length)
            if (text[index] == '(') {
                index++
                val value = parseSum()
                require(index < text.length && text[index] == ')')
                index++
                return value
            }
            if (text[index] == 'x' || text[index] == 'X') {
                index++
                return LinearExpression(1.0, 0.0)
            }
            val start = index
            var dotSeen = false
            while (index < text.length) {
                val c = text[index]
                if (c.isDigit()) index++
                else if (c == '.' && !dotSeen) { dotSeen = true; index++ }
                else break
            }
            require(index > start)
            val number = text.substring(start, index).toDouble()
            require(number.isFinite())
            return LinearExpression(0.0, number)
        }

        private fun startsPrimary(c: Char): Boolean = c == '(' || c == 'x' || c == 'X' || c == '√' || c.isDigit() || c == '.'
        private fun add(a: LinearExpression, b: LinearExpression, sign: Double) =
            LinearExpression(a.coefficient + sign * b.coefficient, a.constant + sign * b.constant)
        private fun scale(a: LinearExpression, factor: Double) = LinearExpression(a.coefficient * factor, a.constant * factor)
        private fun multiply(a: LinearExpression, b: LinearExpression): LinearExpression {
            require(a.coefficient == 0.0 || b.coefficient == 0.0)
            return LinearExpression(a.coefficient * b.constant + b.coefficient * a.constant, a.constant * b.constant)
        }
        private fun root(a: LinearExpression): LinearExpression {
            require(a.coefficient == 0.0 && a.constant >= 0.0)
            return LinearExpression(0.0, kotlin.math.sqrt(a.constant))
        }
    }

    fun newStroke(
        colorArgb: Long,
        thickness: Float,
        points: List<NormalizedPoint>,
        isEraser: Boolean = false,
        authorUid: String = "",
        epoch: Int = 0,
        shape: String = "freehand",
        isDashed: Boolean = false,
        alpha: Float = 1f,
        text: String = "",
        imageUri: String = "",
        pointWidths: List<Float> = emptyList(),
        penStyle: String = "fountain",
        smartInkRefinement: Boolean = true,
        rawInkPoints: List<InkPoint>? = null,
        unrestricted: Boolean = false,
        isTape: Boolean = false
    ): SharedStroke {
        val rawPoints = points.toList()
        val finalPoints = when (shape) {
            "line", "dashed_line", "arrow", "rectangle", "circle", "ellipse", "plot", "cloze", "tape" -> {
                listOfNotNull(points.firstOrNull(), points.lastOrNull()).distinct().let {
                    if (it.size == 1 && points.size >= 2) listOf(points.first(), points.last()) else it
                }
            }
            "polyline" -> rawPoints
            "triangle" -> when {
                points.size >= 3 && points.size <= 4 && points.distinct().size == 3 -> points.take(3)
                points.size >= 2 -> {
                    val p0 = points.first()
                    val p1 = points.last()
                    val left = minOf(p0.x, p1.x)
                    val right = maxOf(p0.x, p1.x)
                    val top = minOf(p0.y, p1.y)
                    val bottom = maxOf(p0.y, p1.y)
                    listOf(
                        NormalizedPoint((left + right) * 0.5f, top),
                        NormalizedPoint(left, bottom),
                        NormalizedPoint(right, bottom)
                    )
                }
                else -> points
            }
            "text", "photo", "mindmap_hub", "mindmap_branch" -> listOfNotNull(points.firstOrNull())
            else -> {
                // Preserve short handwriting movements; the old 0.25–0.4% canvas
                // threshold discarded equation details before the curve fit ran.
                val decimated = decimatePoints(rawPoints, minDist = if (smartInkRefinement) 0.00065f else 0.0004f)
                if (smartInkRefinement) simplifyAndRefineStroke(decimated, unrestricted = unrestricted) else decimated
            }
        }
        val finalWidths = if (shape == "freehand" && !isEraser && pointWidths.isNotEmpty()) {
            resamplePointWidths(smoothPointWidths(pointWidths), finalPoints.size)
        } else {
            emptyList()
        }
        return SharedStroke(
            id = UUID.randomUUID().toString(),
            colorArgb = colorArgb,
            thickness = thickness.coerceIn(0.5f, 24f),
            points = finalPoints,
            isEraser = isEraser,
            authorUid = authorUid,
            epoch = epoch,
            createdAtMs = System.currentTimeMillis(),
            shape = shape,
            isDashed = isDashed,
            alpha = alpha.coerceIn(0.1f, 1f),
            text = text,
            imageUri = imageUri,
            pointWidths = finalWidths,
            penStyle = penStyle,
            rawPoints = rawInkPoints?.toList() ?: rawPoints.mapIndexed { i, p -> InkPoint(p.x, p.y, pointWidths.getOrNull(i)?.div(thickness)?.coerceIn(0.1f, 4f) ?: 1f, timeMs = i.toLong()) },
            isTape = isTape || shape == "tape"
        )
    }

    /**
     * Corner-aware multi-pass Quadratic Bezier / Chaikin curve smoothing for crisp,
     * jitter-free hand-drawn ink while preserving sharp corners on letters & equations.
     */
    fun smoothStrokeBezier(points: List<NormalizedPoint>): List<NormalizedPoint> =
        smoothStrokeBezier(points, passes = 2, preserveCorners = true)

    fun smoothStrokeBezier(
        points: List<NormalizedPoint>,
        passes: Int = 2,
        preserveCorners: Boolean = true,
        unrestricted: Boolean = false
    ): List<NormalizedPoint> {
        if (points.size <= 3) return points
        // Infinite-canvas coordinates legitimately live outside the unit square.
        // Only clamp on bounded paper boards; smoothing itself is a convex blend,
        // so unclamped interior points cannot drift outside for in-bounds input.
        fun clamp(value: Float): Float = if (unrestricted) value else value.coerceIn(0f, 1f)
        var cur = points
        repeat(passes.coerceIn(1, 3)) {
            val out = ArrayList<NormalizedPoint>(cur.size)
            out.add(cur.first())
            for (i in 1 until cur.lastIndex) {
                val p0 = cur[i - 1]
                val p1 = cur[i]
                val p2 = cur[i + 1]
                val v1x = p1.x - p0.x
                val v1y = p1.y - p0.y
                val v2x = p2.x - p1.x
                val v2y = p2.y - p1.y
                val d1 = hypot(v1x.toDouble(), v1y.toDouble()).toFloat()
                val d2 = hypot(v2x.toDouble(), v2y.toDouble()).toFloat()
                val isSharpCorner = if (preserveCorners && d1 > 1e-5f && d2 > 1e-5f) {
                    val cosTheta = (v1x * v2x + v1y * v2y) / (d1 * d2)
                    cosTheta < 0.25f
                } else false
                val isModerateBend = if (preserveCorners && !isSharpCorner && d1 > 1e-5f && d2 > 1e-5f) {
                    val cosTheta = (v1x * v2x + v1y * v2y) / (d1 * d2)
                    cosTheta < 0.72f
                } else false

                if (isSharpCorner) {
                    // Keep sharp vertices crisp (lightly damped) so math symbols (+, =, √, 2, x) & letters stay recognizable
                    val cosTheta = (v1x * v2x + v1y * v2y) / (d1 * d2)
                    val wSide = if (cosTheta < -0.15f) 0.04f else 0.08f
                    val wMid = 1f - 2f * wSide
                    val kx = clamp(wSide * p0.x + wMid * p1.x + wSide * p2.x)
                    val ky = clamp(wSide * p0.y + wMid * p1.y + wSide * p2.y)
                    out.add(NormalizedPoint(kx, ky))
                } else if (isModerateBend) {
                    val bx = clamp(0.18f * p0.x + 0.64f * p1.x + 0.18f * p2.x)
                    val by = clamp(0.18f * p0.y + 0.64f * p1.y + 0.18f * p2.y)
                    out.add(NormalizedPoint(bx, by))
                } else {
                    val mid1 = NormalizedPoint(
                        clamp((p0.x + p1.x) * 0.5f),
                        clamp((p0.y + p1.y) * 0.5f)
                    )
                    val mid2 = NormalizedPoint(
                        clamp((p1.x + p2.x) * 0.5f),
                        clamp((p1.y + p2.y) * 0.5f)
                    )
                    val bx = clamp(0.25f * mid1.x + 0.5f * p1.x + 0.25f * mid2.x)
                    val by = clamp(0.25f * mid1.y + 0.5f * p1.y + 0.25f * mid2.y)
                    out.add(NormalizedPoint(bx, by))
                }
            }
            out.add(cur.last())
            cur = out
        }
        return cur
    }

    /**
     * Corner-preserving simplification + adaptive smoothing for Smart Ink Refinement.
     * Preserves crisp vertices on handwriting and math symbols while removing stylus jitter.
     */
    fun simplifyAndRefineStroke(
        points: List<NormalizedPoint>,
        unrestricted: Boolean = false
    ): List<NormalizedPoint> {
        if (points.size <= 3) return points
        val simplified = if (points.size >= 8) {
            rdpSimplify(points, epsilon = 0.0012f)
        } else {
            points
        }
        val active = if (simplified.size >= 4) simplified else points
        return smoothStrokeBezier(active, passes = 2, preserveCorners = true, unrestricted = unrestricted)
    }

    fun decimatePoints(points: List<NormalizedPoint>, minDist: Float = 0.004f): List<NormalizedPoint> {
        if (points.size <= 2) return points.toList()
        val out = ArrayList<NormalizedPoint>(points.size)
        out.add(points.first())
        for (i in 1 until points.size) {
            val prev = out.last()
            val cur = points[i]
            if (hypot((cur.x - prev.x).toDouble(), (cur.y - prev.y).toDouble()) >= minDist || i == points.lastIndex) {
                out.add(cur)
            }
        }
        return out
    }

    private fun formatCompactFloat(v: Float): String {
        val scaled = kotlin.math.round(v * 10000.0) / 10000.0
        val s = scaled.toString()
        return if (s.endsWith(".0")) s.dropLast(2) else s
    }

    fun compactFormatPoints(points: List<NormalizedPoint>): String =
        points.joinToString(";") { "${formatCompactFloat(it.x)},${formatCompactFloat(it.y)}" }

    fun encodeRawPointsCompact(raw: List<InkPoint>): String =
        raw.joinToString(";") {
            "${formatCompactFloat(it.x)},${formatCompactFloat(it.y)},${formatCompactFloat(it.pressure)},${formatCompactFloat(it.tilt)},${it.timeMs}"
        }

    fun decodeRawPointsCompact(encoded: String): List<InkPoint> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split(';').mapIndexedNotNull { i, item ->
            val parts = item.split(',')
            if (parts.size < 2) return@mapIndexedNotNull null
            val x = parts[0].toFloatOrNull() ?: return@mapIndexedNotNull null
            val y = parts[1].toFloatOrNull() ?: return@mapIndexedNotNull null
            val p = parts.getOrNull(2)?.toFloatOrNull() ?: 1f
            val t = parts.getOrNull(3)?.toFloatOrNull() ?: 0f
            val ms = parts.getOrNull(4)?.toLongOrNull() ?: i.toLong()
            if (!x.isFinite() || !y.isFinite() || !p.isFinite() || !t.isFinite()) null
            else InkPoint(x, y, p, t, ms)
        }
    }

    fun encodePoints(points: List<NormalizedPoint>): String =
        points.joinToString(";") { "${it.x},${it.y}" }

    fun decodePoints(encoded: String): List<NormalizedPoint> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split(';').mapNotNull { pair ->
            val xy = pair.split(',')
            if (xy.size != 2) return@mapNotNull null
            val x = xy[0].toFloatOrNull() ?: return@mapNotNull null
            val y = xy[1].toFloatOrNull() ?: return@mapNotNull null
            NormalizedPoint(x, y)
        }
    }

    fun encode(event: WhiteboardEvent): String = when (event) {
        is WhiteboardEvent.Stroke -> {
            val s = event.value
            val pts = s.points.joinToString(";") { "${it.x},${it.y}" }
            val safeText = s.text.replace("|", " ").replace("\n", " ")
            val safeAuthor = s.authorUid.replace("|", "")
            val safeHlc = s.hlcTimestamp.replace("|", "")
            "wb1|s|${s.id}|${s.colorArgb}|${s.thickness}|$pts|${s.shape}|${if (s.isDashed) 1 else 0}|${s.alpha}|${if (s.isEraser) 1 else 0}|$safeText|${s.penStyle}|${if (s.isTape || s.shape == "tape") 1 else 0}|$safeAuthor|${s.epoch}|${s.createdAtMs}|$safeHlc"
        }
        is WhiteboardEvent.Undo -> "wb1|u|${event.strokeId}"
        WhiteboardEvent.Clear -> "wb1|c"
    }

    fun decode(encoded: String): WhiteboardEvent {
        val fields = encoded.split('|')
        require(fields.firstOrNull() == "wb1")
        return when (fields.getOrNull(1)) {
            "c" -> WhiteboardEvent.Clear
            "u" -> WhiteboardEvent.Undo(fields.getOrNull(2)?.takeIf(String::isNotBlank) ?: error("Missing stroke id"))
            "s" -> {
                require(fields.size >= 6)
                val points = fields[5].takeIf(String::isNotEmpty)?.split(';')?.map { pair ->
                    val xy = pair.split(','); require(xy.size == 2)
                    NormalizedPoint(xy[0].toFloat().coerceIn(0f, 1f), xy[1].toFloat().coerceIn(0f, 1f))
                }.orEmpty()
                val shape = fields.getOrNull(6)?.takeIf { it.isNotBlank() } ?: "freehand"
                val isDashed = fields.getOrNull(7) == "1"
                val alpha = fields.getOrNull(8)?.toFloatOrNull()?.coerceIn(0.1f, 1f) ?: 1f
                val isEraser = fields.getOrNull(9) == "1"
                val text = fields.getOrNull(10) ?: ""
                val penStyle = fields.getOrNull(11)?.takeIf { it.isNotBlank() } ?: "fountain"
                val isTape = fields.getOrNull(12) == "1"
                val authorUid = fields.getOrNull(13).orEmpty()
                val epoch = fields.getOrNull(14)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                val createdAtMs = fields.getOrNull(15)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                val hlcTimestamp = fields.getOrNull(16).orEmpty()
                WhiteboardEvent.Stroke(
                    SharedStroke(
                        id = fields[2],
                        colorArgb = fields[3].toLong(),
                        thickness = fields[4].toFloat(),
                        points = points,
                        isEraser = isEraser,
                        authorUid = authorUid,
                        epoch = epoch,
                        createdAtMs = createdAtMs,
                        shape = shape,
                        isDashed = isDashed,
                        alpha = alpha,
                        text = text,
                        penStyle = penStyle,
                        isTape = isTape || shape == "tape",
                        hlcTimestamp = hlcTimestamp
                    )
                )
            }
            else -> error("Unknown whiteboard event")
        }
    }

    fun apply(current: List<SharedStroke>, event: WhiteboardEvent): List<SharedStroke> = when (event) {
        is WhiteboardEvent.Stroke -> {
            val existingIdx = current.indexOfFirst { it.id == event.value.id }
            if (existingIdx < 0) {
                current + event.value
            } else {
                val merged = mergeStrokeLww(current[existingIdx], event.value)
                if (merged == current[existingIdx]) current
                else current.toMutableList().apply { set(existingIdx, merged) }
            }
        }
        is WhiteboardEvent.Undo -> current.filterNot { it.id == event.strokeId }
        WhiteboardEvent.Clear -> emptyList()
    }

    fun merge(current: List<SharedStroke>, incoming: Iterable<WhiteboardEvent>): List<SharedStroke> =
        incoming.fold(current, ::apply)

    /** Strict dual-board state helpers ensuring Personal Scratchpad never leaks to Shared Board. */
    fun addStroke(
        state: DualWhiteboardState,
        stroke: SharedStroke,
        targetMode: WhiteboardMode = state.mode
    ): DualWhiteboardState = when (targetMode) {
        WhiteboardMode.PERSONAL -> state.copy(
            personalStrokes = apply(state.personalStrokes, WhiteboardEvent.Stroke(stroke)).takeLast(300),
            personalRedoStack = emptyList()
        )
        WhiteboardMode.SHARED -> state.copy(
            sharedStrokes = apply(state.sharedStrokes, WhiteboardEvent.Stroke(stroke)).takeLast(300),
            sharedRedoStack = emptyList()
        )
    }

    /**
     * R2 Step 1a: stroke prediction for low-latency ink.
     *
     * Extrapolates [count] points from the last segment velocity so the live
     * stroke is drawn ahead of the next frame; real samples replace the
     * prediction as they arrive (the prediction is render-only, never committed).
     * Total extension is clamped to [maxExtension] in normalized units so a fast
     * flick cannot overshoot, and points are clamped to the page unless
     * [unrestricted] (infinite canvas). Returns a list starting with the last
     * real point (so it connects), or empty when prediction is not meaningful.
     */
    fun predictStrokePoints(
        points: List<NormalizedPoint>,
        unrestricted: Boolean,
        count: Int = 2,
        maxExtension: Float = 0.02f
    ): List<NormalizedPoint> {
        if (points.size < 3 || count <= 0) return emptyList()
        val last = points.last()
        val prev = points[points.size - 2]
        val vx = last.x - prev.x
        val vy = last.y - prev.y
        val stepLen = hypot(vx.toDouble(), vy.toDouble()).toFloat()
        if (stepLen <= 0f || !stepLen.isFinite()) return emptyList()
        val totalLen = stepLen * count
        val scale = if (totalLen > maxExtension) maxExtension / totalLen else 1f
        val sx = vx * scale
        val sy = vy * scale
        val out = ArrayList<NormalizedPoint>(count + 1)
        out.add(last)
        for (i in 1..count) {
            var px = last.x + sx * i
            var py = last.y + sy * i
            if (!unrestricted) {
                px = px.coerceIn(0f, 1f)
                py = py.coerceIn(0f, 1f)
            }
            val candidate = NormalizedPoint(px, py)
            if (candidate != out.last()) out.add(candidate)
        }
        return if (out.size > 1) out else emptyList()
    }

    fun undoLast(
        state: DualWhiteboardState,
        authorUid: String? = null,
        targetMode: WhiteboardMode = state.mode
    ): Pair<DualWhiteboardState, SharedStroke?> {
        val list = if (targetMode == WhiteboardMode.SHARED) state.sharedStrokes else state.personalStrokes
        val idx = if (authorUid.isNullOrBlank()) {
            list.lastIndex
        } else {
            list.indexOfLast { it.authorUid.isBlank() || it.authorUid == authorUid }
        }
        if (idx < 0) return state to null
        val removed = list[idx]
        val nextList = list.filterIndexed { i, _ -> i != idx }
        val nextState = if (targetMode == WhiteboardMode.SHARED) {
            state.copy(
                sharedStrokes = nextList,
                sharedRedoStack = (state.sharedRedoStack + removed).takeLast(MAX_UNDO_STACK)
            )
        } else {
            state.copy(
                personalStrokes = nextList,
                personalRedoStack = (state.personalRedoStack + removed).takeLast(MAX_UNDO_STACK)
            )
        }
        return nextState to removed
    }

    fun redoLast(
        state: DualWhiteboardState,
        targetMode: WhiteboardMode = state.mode
    ): Pair<DualWhiteboardState, SharedStroke?> {
        val redoStack = if (targetMode == WhiteboardMode.SHARED) state.sharedRedoStack else state.personalRedoStack
        val restored = redoStack.lastOrNull() ?: return state to null
        val nextRedo = redoStack.dropLast(1)
        val nextState = if (targetMode == WhiteboardMode.SHARED) {
            state.copy(
                sharedStrokes = apply(state.sharedStrokes, WhiteboardEvent.Stroke(restored)).takeLast(300),
                sharedRedoStack = nextRedo
            )
        } else {
            state.copy(
                personalStrokes = apply(state.personalStrokes, WhiteboardEvent.Stroke(restored)).takeLast(300),
                personalRedoStack = nextRedo
            )
        }
        return nextState to restored
    }

    fun clearActive(
        state: DualWhiteboardState,
        targetMode: WhiteboardMode = state.mode
    ): DualWhiteboardState = when (targetMode) {
        WhiteboardMode.PERSONAL -> state.copy(personalStrokes = emptyList(), personalRedoStack = emptyList())
        WhiteboardMode.SHARED -> state.copy(clearEpoch = state.clearEpoch + 1, sharedStrokes = emptyList(), sharedRedoStack = emptyList())
    }

    /**
     * v3.6.9 G3: Deterministic field-level LWW merge for two versions of the same stroke ID.
     * Uses Hybrid Logical Clock ordering when present; ties break deterministically on
     * `(epoch, createdAtMs, authorUid, points.size)` so convergence is commutative & associative.
     */
    fun mergeStrokeLww(local: SharedStroke, remote: SharedStroke): SharedStroke {
        if (local.id != remote.id) return local
        val hlcCmp = if (local.hlcTimestamp.isNotBlank() || remote.hlcTimestamp.isNotBlank()) {
            HlcTimestamp.compareStrings(local.hlcTimestamp, remote.hlcTimestamp)
        } else {
            0
        }
        val winnerIsRemote = when {
            hlcCmp != 0 -> hlcCmp < 0
            local.epoch != remote.epoch -> remote.epoch > local.epoch
            local.createdAtMs != remote.createdAtMs -> remote.createdAtMs > local.createdAtMs
            local.authorUid != remote.authorUid -> remote.authorUid > local.authorUid
            local.points.size != remote.points.size -> remote.points.size > local.points.size
            else -> false
        }
        val winner = if (winnerIsRemote) remote else local
        val loser = if (winnerIsRemote) local else remote
        return winner.copy(
            authorUid = winner.authorUid.ifBlank { loser.authorUid },
            text = winner.text.ifBlank { loser.text },
            imageUri = winner.imageUri.ifBlank { loser.imageUri },
            pointWidths = if (winner.pointWidths.isNotEmpty()) winner.pointWidths else loser.pointWidths,
            hlcTimestamp = winner.hlcTimestamp.ifBlank { loser.hlcTimestamp },
            createdAtMs = maxOf(winner.createdAtMs, loser.createdAtMs),
            epoch = maxOf(winner.epoch, loser.epoch)
        )
    }

    /**
     * v3.6.9 G3: Deterministic HLC-based room stroke merge that NEVER drops in-flight
     * WebRTC P2P strokes or pending local edits while Firestore catches up.
     */
    fun mergeRemoteShared(
        state: DualWhiteboardState,
        remoteStrokes: List<SharedStroke>,
        remoteClearEpoch: Int,
        pendingLocalStrokes: List<SharedStroke> = emptyList(),
        deletedStrokeIds: Set<String> = emptySet()
    ): DualWhiteboardState {
        val effectiveEpoch = maxOf(state.clearEpoch, remoteClearEpoch)
        val byId = linkedMapOf<String, SharedStroke>()

        fun upsert(stroke: SharedStroke) {
            if (stroke.epoch < effectiveEpoch) return
            if (stroke.id in deletedStrokeIds) return
            val existing = byId[stroke.id]
            byId[stroke.id] = if (existing == null) stroke else mergeStrokeLww(existing, stroke)
        }

        // Preserve already-received P2P/local shared strokes >= effectiveEpoch so stale
        // Firestore polls can never erase strokes still in flight across devices.
        for (s in state.sharedStrokes) upsert(s)
        for (s in remoteStrokes) upsert(s)
        for (s in pendingLocalStrokes) upsert(s)

        val sorted = byId.values.sortedWith(
            Comparator { a, b ->
                val hlcCmp = if (a.hlcTimestamp.isNotBlank() && b.hlcTimestamp.isNotBlank()) {
                    HlcTimestamp.compareStrings(a.hlcTimestamp, b.hlcTimestamp)
                } else {
                    0
                }
                if (hlcCmp != 0) return@Comparator hlcCmp
                val msCmp = a.createdAtMs.compareTo(b.createdAtMs)
                if (msCmp != 0) return@Comparator msCmp
                a.id.compareTo(b.id)
            }
        ).takeLast(300)
        return state.copy(clearEpoch = effectiveEpoch, sharedStrokes = sorted)
    }

    /**
     * Pure notebook stroke record encoder preserving every `lockedin_notebook_v1` ink field
     * (shape, isDashed, alpha, text, penStyle, pointWidths, raw normalized points) so the
     * offline-first notebook round trips stay unit-testable without Android framework JSON.
     */
    fun encodeNotebookStrokes(strokes: List<SharedStroke>): String =
        strokes.takeLast(300).joinToString(separator = "\n") { encodeNotebookStroke(it) }

    fun encodeNotebookStroke(s: SharedStroke): String {
        val safeId = s.id.replace("|", "_").replace("\n", "_").replace("\r", "_")
        val safeText = s.text.replace("|", " ").replace("\n", " ").replace("\r", " ")
        return listOf(
            safeId,
            s.colorArgb.toString(),
            s.thickness.toString(),
            if (s.isEraser) "1" else "0",
            s.epoch.toString(),
            s.createdAtMs.toString(),
            s.shape.ifBlank { "freehand" },
            if (s.isDashed) "1" else "0",
            s.alpha.toString(),
            safeText,
            s.penStyle.ifBlank { "fountain" },
            s.pointWidths.joinToString(",") { it.toString() },
            encodePoints(s.points),
            if (s.isTape || s.shape == "tape") "1" else "0"
        ).joinToString("|");
    }

    fun decodeNotebookStrokes(raw: String?): List<SharedStroke> {
        if (raw.isNullOrBlank()) return emptyList();
        return raw.lineSequence()
            .mapNotNull { line -> line.trim().takeIf { it.isNotEmpty() }?.let { decodeNotebookStroke(it) } }
            .filter { it.points.isNotEmpty() }
            .toList();
    }

    fun decodeNotebookStroke(raw: String): SharedStroke? {
        val parts = raw.split('|');
        if (parts.size < 13) return null;
        val id = parts[0].trim();
        if (id.isBlank()) return null;
        val thickness = parts[2].toFloat();
        val points = decodePoints(parts[12]);
        if (thickness <= 0f || points.isEmpty()) return null;
        return SharedStroke(
            id = id,
            colorArgb = parts[1].toLong(),
            thickness = thickness,
            points = points,
            isEraser = parts[3] == "1",
            authorUid = "",
            epoch = parts[4].toInt(),
            createdAtMs = parts[5].toLong(),
            shape = parts[6].ifBlank { "freehand" },
            isDashed = parts[7] == "1",
            alpha = parts[8].toFloat(),
            text = parts[9],
            imageUri = "",
            pointWidths = parts[11].split(',').filter { it.isNotBlank() }.map { it.toFloat() },
            penStyle = parts[10].ifBlank { "fountain" },
            isTape = parts.getOrNull(13) == "1" || parts[6] == "tape"
        );
    }

    fun serializePersonalStrokes(strokes: List<SharedStroke>): String {
        return strokes.takeLast(300).joinToString(separator = "\n") { s ->
            val safeId = s.id.replace("|", "_").replace("\n", "").replace("\r", "")
            val eraserFlag = if (s.isEraser) "1" else "0"
            val shapeTag = s.shape.ifBlank { "freehand" }
            val styleTag = s.penStyle.ifBlank { "fountain" }
            "$safeId|${s.colorArgb}|${s.thickness}|$eraserFlag|${s.createdAtMs}|$shapeTag|${encodePoints(s.points)}|$styleTag|${if (s.isTape || shapeTag == "tape") 1 else 0}"
        }
    }

    fun deserializePersonalStrokes(raw: String?): List<SharedStroke> {
        if (raw.isNullOrBlank()) return emptyList()
        val knownShapes = setOf(
            "freehand", "line", "dashed_line", "arrow", "rectangle", "circle", "ellipse", "triangle", "polyline",
            "text", "photo", "plot", "cloze", "mindmap_hub", "mindmap_branch", "tape"
        )
        return buildList {
            for (line in raw.lineSequence()) {
                if (line.isBlank()) continue
                val parts = line.split('|')
                if (parts.size < 6) continue
                val id = parts[0].trim()
                if (id.isBlank()) continue
                val color = parts[1].toLongOrNull() ?: 0xFFFFFFFF
                val thickness = (parts[2].toFloatOrNull() ?: 4f).coerceAtLeast(0.5f)
                val isEraser = parts[3] == "1" || parts[3].equals("true", ignoreCase = true)
                val ts = parts[4].toLongOrNull() ?: 0L
                val hasShapeField = parts.size >= 7 && parts[5] in knownShapes
                val shape = if (hasShapeField) parts[5] else "freehand"
                val ptsRaw = if (hasShapeField) parts[6] else parts.drop(5).joinToString("|")
                val penStyle = if (hasShapeField && parts.size >= 8) parts[7].ifBlank { "fountain" } else "fountain"
                val pts = decodePoints(ptsRaw)
                if (pts.isEmpty()) continue
                add(
                    SharedStroke(
                        id = id,
                        colorArgb = color,
                        thickness = thickness,
                        points = pts,
                        isEraser = isEraser,
                        createdAtMs = ts,
                        shape = shape,
                        penStyle = penStyle,
                        isTape = parts.getOrNull(8) == "1" || shape == "tape"
                    )
                )
            }
        }
    }

    fun mapScreenToNormalizedCanvas(
        screenX: Float,
        screenY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        zoomScale: Float = 1f,
        panOffsetX: Float = 0f,
        panOffsetY: Float = 0f,
        unrestricted: Boolean = false
    ): NormalizedPoint {
        val safeW = canvasWidth.coerceAtLeast(1f)
        val safeH = canvasHeight.coerceAtLeast(1f)
        val safeZoom = zoomScale.coerceIn(0.25f, 5.0f)
        val cx = (screenX - safeW * 0.5f - panOffsetX) / safeZoom + safeW * 0.5f
        val cy = (screenY - safeH * 0.5f - panOffsetY) / safeZoom + safeH * 0.5f
        val nx = cx / safeW
        val ny = cy / safeH
        return if (unrestricted) {
            // Infinite canvas: keep the true unbounded coordinate so strokes drawn
            // outside the initial viewport survive pan/zoom round-trips.
            NormalizedPoint(x = nx, y = ny)
        } else {
            NormalizedPoint(x = nx.coerceIn(0f, 1f), y = ny.coerceIn(0f, 1f))
        }
    }

    fun exportFileName(mode: WhiteboardMode, nowMs: Long = System.currentTimeMillis()): String {
        val tag = if (mode == WhiteboardMode.SHARED) "shared" else "personal"
        return "lockedin_whiteboard_${tag}_${nowMs}.png"
    }

    data class NormalizedBounds(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    ) {
        val centerX: Float get() = (left + right) * 0.5f
        val centerY: Float get() = (top + bottom) * 0.5f
    }

    enum class SelectionHandle {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER
    }

    fun isSelectableShapeOrItem(stroke: SharedStroke): Boolean =
        stroke.shape in setOf(
            "rectangle", "circle", "ellipse", "triangle", "polyline", "line", "dashed_line", "arrow",
            "text", "photo", "plot", "cloze", "mindmap_hub", "mindmap_branch"
        )

    fun strokeBounds(stroke: SharedStroke): NormalizedBounds? {
        if (stroke.points.isEmpty()) return null
        return when (stroke.shape) {
            "text", "mindmap_hub", "mindmap_branch" -> {
                val p = stroke.points.first()
                val estW = (stroke.text.length * 0.016f).coerceIn(0.12f, 0.45f)
                NormalizedBounds(
                    left = p.x.coerceIn(0f, 0.92f),
                    top = (p.y - 0.045f).coerceIn(0f, 0.92f),
                    right = (p.x + estW).coerceIn(0.05f, 1f),
                    bottom = (p.y + 0.015f).coerceIn(0.05f, 1f)
                )
            }
            "photo", "plot", "cloze" -> {
                if (stroke.points.size >= 2) {
                    val p0 = stroke.points.first()
                    val p1 = stroke.points.last()
                    NormalizedBounds(
                        left = minOf(p0.x, p1.x),
                        top = minOf(p0.y, p1.y),
                        right = maxOf(p0.x, p1.x),
                        bottom = maxOf(p0.y, p1.y)
                    )
                } else {
                    val p = stroke.points.first()
                    NormalizedBounds(
                        left = p.x,
                        top = p.y,
                        right = (p.x + 0.36f).coerceAtMost(1f),
                        bottom = (p.y + 0.24f).coerceAtMost(1f)
                    )
                }
            }
            else -> {
                if (stroke.points.size < 2) return null
                val xs = stroke.points.map { it.x }
                val ys = stroke.points.map { it.y }
                NormalizedBounds(
                    left = xs.min(),
                    top = ys.min(),
                    right = xs.max(),
                    bottom = ys.max()
                )
            }
        }
    }

    fun hitTestSelectionHandle(
        pt: NormalizedPoint,
        bounds: NormalizedBounds,
        hitRadius: Float = 0.045f,
        zoomScale: Float = 1f
    ): SelectionHandle? {
        // Normalized-space hit radii must shrink/grow inversely with zoom so the
        // grabbable handle stays the same physical size at 0.25x and 5x.
        val effectiveRadius = hitRadius / zoomScale.coerceIn(0.25f, 5f)
        val candidates = listOf(
            SelectionHandle.TOP_LEFT to NormalizedPoint(bounds.left, bounds.top),
            SelectionHandle.TOP_RIGHT to NormalizedPoint(bounds.right, bounds.top),
            SelectionHandle.BOTTOM_LEFT to NormalizedPoint(bounds.left, bounds.bottom),
            SelectionHandle.BOTTOM_RIGHT to NormalizedPoint(bounds.right, bounds.bottom),
            SelectionHandle.CENTER to NormalizedPoint(bounds.centerX, bounds.centerY)
        )
        return candidates.minByOrNull { (_, handlePt) ->
            hypot((pt.x - handlePt.x).toDouble(), (pt.y - handlePt.y).toDouble())
        }?.takeIf { (_, handlePt) ->
            hypot((pt.x - handlePt.x).toDouble(), (pt.y - handlePt.y).toDouble()) <= effectiveRadius
        }?.first
    }

    fun transformStrokeByHandle(
        stroke: SharedStroke,
        handle: SelectionHandle,
        deltaX: Float,
        deltaY: Float,
        unrestricted: Boolean = false
    ): SharedStroke {
        val bounds = strokeBounds(stroke) ?: return stroke
        if (handle == SelectionHandle.CENTER) {
            val clampedDx = if (unrestricted) deltaX else deltaX.coerceIn(-bounds.left, 1f - bounds.right)
            val clampedDy = if (unrestricted) deltaY else deltaY.coerceIn(-bounds.top, 1f - bounds.bottom)
            return stroke.copy(
                points = stroke.points.map { p ->
                    val nx = p.x + clampedDx
                    val ny = p.y + clampedDy
                    if (unrestricted) NormalizedPoint(nx, ny)
                    else NormalizedPoint(nx.coerceIn(0f, 1f), ny.coerceIn(0f, 1f))
                }
            )
        }
        val minSpan = 0.03f
        val newLeft = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.BOTTOM_LEFT ->
                if (unrestricted) minOf(bounds.left + deltaX, bounds.right - minSpan)
                else (bounds.left + deltaX).coerceIn(0f, bounds.right - minSpan)
            else -> bounds.left
        }
        val newRight = when (handle) {
            SelectionHandle.TOP_RIGHT, SelectionHandle.BOTTOM_RIGHT ->
                if (unrestricted) maxOf(bounds.right + deltaX, bounds.left + minSpan)
                else (bounds.right + deltaX).coerceIn(bounds.left + minSpan, 1f)
            else -> bounds.right
        }
        val newTop = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.TOP_RIGHT ->
                if (unrestricted) minOf(bounds.top + deltaY, bounds.bottom - minSpan)
                else (bounds.top + deltaY).coerceIn(0f, bounds.bottom - minSpan)
            else -> bounds.top
        }
        val newBottom = when (handle) {
            SelectionHandle.BOTTOM_LEFT, SelectionHandle.BOTTOM_RIGHT ->
                if (unrestricted) maxOf(bounds.bottom + deltaY, bounds.top + minSpan)
                else (bounds.bottom + deltaY).coerceIn(bounds.top + minSpan, 1f)
            else -> bounds.bottom
        }
        fun clampOut(x: Float, y: Float): NormalizedPoint =
            if (unrestricted) NormalizedPoint(x, y) else NormalizedPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
        return when (stroke.shape) {
            "text", "mindmap_hub", "mindmap_branch" -> stroke.copy(
                points = listOf(
                    if (unrestricted) NormalizedPoint(newLeft, newTop + 0.045f)
                    else NormalizedPoint(newLeft.coerceIn(0f, 0.92f), (newTop + 0.045f).coerceIn(0.05f, 0.95f))
                )
            )
            "photo", "plot", "cloze" -> stroke.copy(
                points = listOf(
                    NormalizedPoint(newLeft, newTop),
                    NormalizedPoint(newRight, newBottom)
                )
            )
            "line", "dashed_line", "arrow" -> {
                val p0 = stroke.points.first()
                val p1 = stroke.points.last()
                val oldW = (bounds.right - bounds.left).coerceAtLeast(0.001f)
                val oldH = (bounds.bottom - bounds.top).coerceAtLeast(0.001f)
                val mapPt = { p: NormalizedPoint ->
                    clampOut(
                        newLeft + ((p.x - bounds.left) / oldW) * (newRight - newLeft),
                        newTop + ((p.y - bounds.top) / oldH) * (newBottom - newTop)
                    )
                }
                stroke.copy(points = listOf(mapPt(p0), mapPt(p1)))
            }
            "triangle" -> {
                val oldW = (bounds.right - bounds.left).coerceAtLeast(0.001f)
                val oldH = (bounds.bottom - bounds.top).coerceAtLeast(0.001f)
                stroke.copy(
                    points = stroke.points.map { p ->
                        clampOut(
                            newLeft + ((p.x - bounds.left) / oldW) * (newRight - newLeft),
                            newTop + ((p.y - bounds.top) / oldH) * (newBottom - newTop)
                        )
                    }
                )
            }
            else -> stroke.copy(
                points = listOf(
                    NormalizedPoint(newLeft, newTop),
                    NormalizedPoint(newRight, newBottom)
                )
            )
        }
    }

    fun updateStrokeInState(
        state: DualWhiteboardState,
        updated: SharedStroke,
        targetMode: WhiteboardMode = state.mode
    ): DualWhiteboardState = when (targetMode) {
        WhiteboardMode.PERSONAL -> state.copy(
            personalStrokes = state.personalStrokes.map { if (it.id == updated.id) updated else it }
        )
        WhiteboardMode.SHARED -> state.copy(
            sharedStrokes = state.sharedStrokes.map { if (it.id == updated.id) updated else it }
        )
    }

    // ---- Velocity-Tapered Ink ----

    fun computeVelocityTaperedWidth(
        baseThickness: Float,
        screenDistancePx: Float,
        deltaTimeMs: Long
    ): Float {
        val safeBase = baseThickness.coerceAtLeast(0.5f)
        val dt = deltaTimeMs.coerceAtLeast(1L).toFloat()
        val velocityPxPerMs = (screenDistancePx.coerceAtLeast(0f) / dt).coerceIn(0f, 5f)
        // Slower strokes -> slightly fuller ink (1.28x); fast flicks -> tapered tip (0.48x)
        val t = ((velocityPxPerMs - 0.25f) / 2.25f).coerceIn(0f, 1f)
        val factor = 1.28f - t * (1.28f - 0.48f)
        return (safeBase * factor).coerceIn(safeBase * 0.45f, safeBase * 1.35f)
    }

    fun computeStyledPointWidth(
        baseThickness: Float,
        penStyle: PenStyle,
        screenDistancePx: Float,
        deltaTimeMs: Long
    ): Float {
        val safeBase = baseThickness.coerceIn(0.5f, 24f)
        return when (penStyle) {
            PenStyle.BALLPOINT -> safeBase
            PenStyle.FOUNTAIN -> computeVelocityTaperedWidth(safeBase, screenDistancePx, deltaTimeMs)
            PenStyle.BRUSH -> {
                val dt = deltaTimeMs.coerceAtLeast(1L).toFloat()
                val velocityPxPerMs = (screenDistancePx.coerceAtLeast(0f) / dt).coerceIn(0f, 5f)
                val t = ((velocityPxPerMs - 0.2f) / 2.4f).coerceIn(0f, 1f)
                val factor = 1.55f - t * (1.55f - 0.58f)
                (safeBase * factor).coerceIn(safeBase * 0.52f, (safeBase * 1.6f).coerceAtMost(32f))
            }
            PenStyle.CHISEL_CALLIGRAPHY -> {
                val dt = deltaTimeMs.coerceAtLeast(1L).toFloat()
                val speed = (screenDistancePx.coerceAtLeast(0f) / dt).coerceIn(0f, 5f)
                val taper = 1.38f - ((speed - 0.25f) / 3.75f).coerceIn(0f, 1f) * 0.34f
                (safeBase * taper).coerceIn(safeBase * 0.72f, (safeBase * 1.45f).coerceAtMost(32f))
            }
            PenStyle.PENCIL -> {
                val velocityWidth = computeVelocityTaperedWidth(safeBase, screenDistancePx, deltaTimeMs)
                (velocityWidth * 0.72f).coerceIn(safeBase * 0.42f, safeBase)
            }
        }
    }

    fun smoothPointWidths(rawWidths: List<Float>): List<Float> {
        if (rawWidths.size <= 2) return rawWidths
        return rawWidths.indices.map { i ->
            val prev = rawWidths[(i - 1).coerceAtLeast(0)]
            val cur = rawWidths[i]
            val next = rawWidths[(i + 1).coerceAtMost(rawWidths.lastIndex)]
            (prev + cur * 2f + next) * 0.25f
        }
    }

    private fun resamplePointWidths(widths: List<Float>, targetSize: Int): List<Float> {
        if (widths.isEmpty() || targetSize <= 0) return emptyList()
        if (widths.size == targetSize) return widths
        if (targetSize == 1) return listOf(widths.first())
        return List(targetSize) { idx ->
            val pos = idx.toFloat() / (targetSize - 1).toFloat() * (widths.size - 1).toFloat()
            val lo = pos.toInt().coerceIn(0, widths.lastIndex)
            val hi = (lo + 1).coerceIn(0, widths.lastIndex)
            val frac = pos - lo
            widths[lo] * (1f - frac) + widths[hi] * frac
        }
    }

    // ---- GoodNotes-Style Precision Zoom Window ----

    data class ZoomViewfinder(
        val left: Float = 0.08f,
        val top: Float = 0.25f,
        val width: Float = 0.36f,
        val height: Float = 0.16f
    ) {
        val right: Float get() = left + width
        val bottom: Float get() = top + height
        fun toBounds(): NormalizedBounds = NormalizedBounds(left, top, right, bottom)
    }

    fun clampZoomViewfinder(
        vf: ZoomViewfinder,
        minW: Float = 0.14f,
        maxW: Float = 0.72f,
        minH: Float = 0.08f,
        maxH: Float = 0.45f,
        unrestricted: Boolean = false
    ): ZoomViewfinder {
        val w = vf.width.coerceIn(minW, maxW)
        val h = vf.height.coerceIn(minH, maxH)
        val l = if (unrestricted) vf.left else vf.left.coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val t = if (unrestricted) vf.top else vf.top.coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return ZoomViewfinder(left = l, top = t, width = w, height = h)
    }

    fun mapZoomDockToNormalizedCanvas(
        dockX: Float,
        dockY: Float,
        dockWidth: Float,
        dockHeight: Float,
        viewfinder: ZoomViewfinder,
        unrestricted: Boolean = false
    ): NormalizedPoint {
        val safeW = dockWidth.coerceAtLeast(1f)
        val safeH = dockHeight.coerceAtLeast(1f)
        val u = (dockX / safeW).coerceIn(0f, 1f)
        val v = (dockY / safeH).coerceIn(0f, 1f)
        val nx = viewfinder.left + u * viewfinder.width
        val ny = viewfinder.top + v * viewfinder.height
        return if (unrestricted) {
            NormalizedPoint(nx, ny)
        } else {
            NormalizedPoint(nx.coerceIn(0f, 1f), ny.coerceIn(0f, 1f))
        }
    }

    fun transformZoomViewfinderByHandle(
        vf: ZoomViewfinder,
        handle: SelectionHandle,
        deltaX: Float,
        deltaY: Float,
        unrestricted: Boolean = false
    ): ZoomViewfinder {
        val clamped = clampZoomViewfinder(vf, unrestricted = unrestricted)
        if (handle == SelectionHandle.CENTER) {
            return clampZoomViewfinder(
                clamped.copy(
                    left = if (unrestricted) clamped.left + deltaX
                    else (clamped.left + deltaX).coerceIn(0f, (1f - clamped.width).coerceAtLeast(0f)),
                    top = if (unrestricted) clamped.top + deltaY
                    else (clamped.top + deltaY).coerceIn(0f, (1f - clamped.height).coerceAtLeast(0f))
                ),
                unrestricted = unrestricted
            )
        }
        val minW = 0.14f
        val minH = 0.08f
        val newLeft = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.BOTTOM_LEFT ->
                if (unrestricted) clamped.left + deltaX
                else (clamped.left + deltaX).coerceIn(0f, clamped.right - minW)
            else -> clamped.left
        }
        val newRight = when (handle) {
            SelectionHandle.TOP_RIGHT, SelectionHandle.BOTTOM_RIGHT ->
                if (unrestricted) clamped.right + deltaX
                else (clamped.right + deltaX).coerceIn(clamped.left + minW, 1f)
            else -> clamped.right
        }
        val newTop = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.TOP_RIGHT ->
                if (unrestricted) clamped.top + deltaY
                else (clamped.top + deltaY).coerceIn(0f, clamped.bottom - minH)
            else -> clamped.top
        }
        val newBottom = when (handle) {
            SelectionHandle.BOTTOM_LEFT, SelectionHandle.BOTTOM_RIGHT ->
                if (unrestricted) clamped.bottom + deltaY
                else (clamped.bottom + deltaY).coerceIn(clamped.top + minH, 1f)
            else -> clamped.bottom
        }
        return clampZoomViewfinder(
            ZoomViewfinder(
                left = newLeft,
                top = newTop,
                width = newRight - newLeft,
                height = newBottom - newTop
            ),
            unrestricted = unrestricted
        )
    }

    fun advanceZoomViewfinderNextLine(
        vf: ZoomViewfinder,
        stepYFraction: Float = 0.85f,
        marginLeft: Float = 0.08f,
        unrestricted: Boolean = false
    ): ZoomViewfinder {
        val clamped = clampZoomViewfinder(vf, unrestricted = unrestricted)
        val nextLeft = if (unrestricted) marginLeft
        else marginLeft.coerceIn(0f, (1f - clamped.width).coerceAtLeast(0f))
        val nextTop = if (unrestricted) clamped.top + clamped.height * stepYFraction
        else (clamped.top + clamped.height * stepYFraction).coerceIn(0f, (1f - clamped.height).coerceAtLeast(0f))
        return clamped.copy(left = nextLeft, top = nextTop)
    }

    /**
     * GoodNotes-style auto-carriage: when a stroke ends in the right 25% of the Zoom Dock,
     * advance the viewfinder horizontally; if it reaches the right page margin, wrap to the
     * left margin one line lower.
     */
    fun carriageReturnAdvance(
        vf: ZoomViewfinder,
        lastStrokeRightX: Float,
        rightZoneFraction: Float = 0.75f,
        stepXFraction: Float = 0.45f,
        stepYFraction: Float = 0.85f,
        marginLeft: Float = 0.08f,
        rightMargin: Float = 0.94f,
        unrestricted: Boolean = false
    ): ZoomViewfinder {
        val clamped = clampZoomViewfinder(vf, unrestricted = unrestricted)
        val triggerX = clamped.left + clamped.width * rightZoneFraction
        if (lastStrokeRightX < triggerX) return clamped
        val candidateLeft = clamped.left + clamped.width * stepXFraction
        return if (candidateLeft + clamped.width <= rightMargin) {
            clamped.copy(left = candidateLeft)
        } else {
            advanceZoomViewfinderNextLine(
                clamped,
                stepYFraction = stepYFraction,
                marginLeft = marginLeft,
                unrestricted = unrestricted
            )
        }
    }

    /**
     * Snaps an endpoint relative to [anchor] to horizontal (0°/180°), vertical (90°/270°),
     * or 45° diagonals when within [toleranceDeg].
     */
    fun snapEndpointAngle(
        anchor: NormalizedPoint,
        end: NormalizedPoint,
        toleranceDeg: Double = 6.5,
        unrestricted: Boolean = false
    ): NormalizedPoint {
        val dx = (end.x - anchor.x).toDouble()
        val dy = (end.y - anchor.y).toDouble()
        val len = hypot(dx, dy)
        if (len < 0.02) return end
        val angleDeg = Math.toDegrees(kotlin.math.atan2(dy, dx))
        val snappedDeg = (kotlin.math.round(angleDeg / 45.0) * 45.0)
        if (kotlin.math.abs(angleDeg - snappedDeg) <= toleranceDeg) {
            val rad = Math.toRadians(snappedDeg)
            val nx = anchor.x + (len * kotlin.math.cos(rad)).toFloat()
            val ny = anchor.y + (len * kotlin.math.sin(rad)).toFloat()
            return if (unrestricted) NormalizedPoint(nx, ny)
            else NormalizedPoint(nx.coerceIn(0f, 1f), ny.coerceIn(0f, 1f))
        }
        return end
    }

    /**
     * Snaps a shape endpoint to nearby existing endpoints/centers on the canvas for clean
     * Snap-to-Object diagrams (circuits, ray optics, triangles, free-body diagrams).
     */
    fun snapPointToExistingObjects(
        pt: NormalizedPoint,
        existingStrokes: List<SharedStroke>,
        snapRadius: Float = 0.022f
    ): NormalizedPoint {
        var best = pt
        var bestDist = snapRadius.toDouble()
        for (s in existingStrokes) {
            if (s.isEraser || s.points.isEmpty()) continue
            val candidates = when (s.shape) {
                "line", "dashed_line", "arrow" -> listOfNotNull(s.points.firstOrNull(), s.points.lastOrNull())
                "triangle" -> s.points
                "rectangle", "circle" -> {
                    val b = strokeBounds(s) ?: continue
                    listOf(
                        NormalizedPoint(b.left, b.top),
                        NormalizedPoint(b.right, b.top),
                        NormalizedPoint(b.left, b.bottom),
                        NormalizedPoint(b.right, b.bottom),
                        NormalizedPoint(b.centerX, b.centerY)
                    )
                }
                else -> emptyList()
            }
            for (c in candidates) {
                val d = hypot((pt.x - c.x).toDouble(), (pt.y - c.y).toDouble())
                if (d < bestDist) {
                    bestDist = d
                    best = c
                }
            }
        }
        return best
    }

    fun pointToSegmentDistance(
        p: NormalizedPoint,
        a: NormalizedPoint,
        b: NormalizedPoint
    ): Float {
        val vx = b.x - a.x
        val vy = b.y - a.y
        val wx = p.x - a.x
        val wy = p.y - a.y
        val lenSq = vx * vx + vy * vy
        if (lenSq <= 1e-8f) {
            return hypot(wx.toDouble(), wy.toDouble()).toFloat()
        }
        val t = ((wx * vx + wy * vy) / lenSq).coerceIn(0f, 1f)
        val projX = a.x + t * vx
        val projY = a.y + t * vy
        return hypot((p.x - projX).toDouble(), (p.y - projY).toDouble()).toFloat()
    }

    private fun rdpSimplify(points: List<NormalizedPoint>, epsilon: Float): List<NormalizedPoint> {
        if (points.size <= 2) return points
        var maxDist = 0f
        var maxIdx = 0
        val start = points.first()
        val end = points.last()
        for (i in 1 until points.lastIndex) {
            val d = pointToSegmentDistance(points[i], start, end)
            if (d > maxDist) {
                maxDist = d
                maxIdx = i
            }
        }
        return if (maxDist > epsilon) {
            val left = rdpSimplify(points.subList(0, maxIdx + 1), epsilon)
            val right = rdpSimplify(points.subList(maxIdx, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(start, end)
        }
    }

    /**
     * Classifies a motionless hold-to-snap freehand stroke into "line", "arrow", "circle",
     * "triangle", or "rectangle". Returns null when the stroke resembles regular handwriting.
     */
    fun classifyHoldToSnapShape(
        points: List<NormalizedPoint>,
        unrestricted: Boolean = false
    ): Pair<String, List<NormalizedPoint>>? {
        if (points.size < 8) return null
        // Seed from the first point (not the unit square) so strokes drawn
        // outside [0,1] on an infinite canvas get correct bounds.
        var minX = points.first().x
        var maxX = points.first().x
        var minY = points.first().y
        var maxY = points.first().y
        var pathLen = 0f
        for (i in points.indices) {
            val p = points[i]
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
            if (i > 0) {
                pathLen += hypot((p.x - points[i - 1].x).toDouble(), (p.y - points[i - 1].y).toDouble()).toFloat()
            }
        }
        val w = (maxX - minX).coerceAtLeast(0.01f)
        val h = (maxY - minY).coerceAtLeast(0.01f)
        val diag = hypot(w.toDouble(), h.toDouble()).toFloat()
        if (diag < 0.05f || pathLen <= 0f) return null

        val first = points.first()
        val last = points.last()
        val startEndDist = hypot((last.x - first.x).toDouble(), (last.y - first.y).toDouble()).toFloat()

        // Rectangle loops occupy most of their bounding box and have a small number
        // of strong turns. Classify them before the ellipse radial-error test, which
        // can otherwise accept rounded/noisy box corners as a circle.
        if (startEndDist < diag * 0.30f) {
            fun polygonArea(poly: List<NormalizedPoint>): Double {
                if (poly.size < 3) return 0.0
                var twiceArea = 0.0
                for (i in poly.indices) {
                    val a = poly[i]
                    val b = poly[(i + 1) % poly.size]
                    twiceArea += a.x.toDouble() * b.y - b.x.toDouble() * a.y
                }
                return kotlin.math.abs(twiceArea) * 0.5
            }
            val distinct = points.distinctBy { Pair((it.x * 10000).toInt(), (it.y * 10000).toInt()) }
            val sorted = distinct.sortedWith(compareBy<NormalizedPoint> { it.x }.thenBy { it.y })
            fun cross(o: NormalizedPoint, a: NormalizedPoint, b: NormalizedPoint): Double =
                (a.x - o.x).toDouble() * (b.y - o.y) - (a.y - o.y).toDouble() * (b.x - o.x)
            val lower = mutableListOf<NormalizedPoint>()
            for (p in sorted) {
                while (lower.size >= 2 && cross(lower[lower.lastIndex - 1], lower.last(), p) <= 0.0) lower.removeAt(lower.lastIndex)
                lower.add(p)
            }
            val upper = mutableListOf<NormalizedPoint>()
            for (p in sorted.asReversed()) {
                while (upper.size >= 2 && cross(upper[upper.lastIndex - 1], upper.last(), p) <= 0.0) upper.removeAt(upper.lastIndex)
                upper.add(p)
            }
            val hull = (lower.dropLast(1) + upper.dropLast(1))
            val boxArea = (w * h).toDouble().coerceAtLeast(1e-9)
            val fillRatio = polygonArea(points) / boxArea
            val hullFillRatio = polygonArea(hull) / boxArea
            val solidity = if (polygonArea(hull) > 0.0) polygonArea(points) / polygonArea(hull) else 0.0
            val simplified = rdpSimplify(points + first, epsilon = (diag * 0.035f).coerceAtLeast(0.006f))
                .let { if (it.size > 1 && hypot((it.last().x - it.first().x).toDouble(), (it.last().y - it.first().y).toDouble()) < diag * 0.3f) it.dropLast(1) else it }
            var strongTurns = 0
            if (simplified.size >= 3) {
                for (i in simplified.indices) {
                    val p0 = simplified[(i - 1 + simplified.size) % simplified.size]
                    val p1 = simplified[i]
                    val p2 = simplified[(i + 1) % simplified.size]
                    val ax = p1.x - p0.x
                    val ay = p1.y - p0.y
                    val bx = p2.x - p1.x
                    val by = p2.y - p1.y
                    val lenA = hypot(ax.toDouble(), ay.toDouble())
                    val lenB = hypot(bx.toDouble(), by.toDouble())
                    if (lenA > 1e-5 && lenB > 1e-5) {
                        val cosine = ((ax * bx + ay * by) / (lenA * lenB)).coerceIn(-1.0, 1.0)
                        if (kotlin.math.acos(cosine) >= Math.toRadians(40.0)) strongTurns++
                    }
                }
            }
            if (fillRatio >= 0.86 && hullFillRatio >= 0.88 && solidity >= 0.92 && strongTurns in 3..8) {
                return "rectangle" to listOf(NormalizedPoint(minX, minY), NormalizedPoint(maxX, maxY))
            }
        }

        // 1. Straight line (chord ratio + perpendicular deviation check + magnetic 0/45/90° snap)
        val ratio = startEndDist / pathLen
        if (ratio > 0.88f) {
            val maxDev = points.maxOf { pointToSegmentDistance(it, first, last) }
            if (maxDev <= (startEndDist * 0.075f).coerceAtLeast(0.014f)) {
                val snappedEnd = snapEndpointAngle(first, last, unrestricted = unrestricted)
                return "line" to listOf(first, snappedEnd)
            }
        }

        // 2. Arrow (straight shaft + arrowhead tip hook)
        if (ratio in 0.68f..0.91f && startEndDist > diag * 0.72f) {
            val shaftIdx = ((points.size - 1) * 0.68f).toInt().coerceIn(2, points.lastIndex)
            val shaftPt = points[shaftIdx]
            val shaftDist = hypot((shaftPt.x - first.x).toDouble(), (shaftPt.y - first.y).toDouble()).toFloat()
            var shaftLen = 0f
            for (i in 1..shaftIdx) {
                shaftLen += hypot((points[i].x - points[i - 1].x).toDouble(), (points[i].y - points[i - 1].y).toDouble()).toFloat()
            }
            val shaftMaxDev = (0..shaftIdx).maxOf { pointToSegmentDistance(points[it], first, shaftPt) }
            if (shaftLen > 0f && shaftDist / shaftLen > 0.89f && shaftMaxDev <= (shaftDist * 0.08f).coerceAtLeast(0.015f)) {
                val snappedTip = snapEndpointAngle(first, shaftPt, unrestricted = unrestricted)
                return "arrow" to listOf(first, snappedTip)
            }
        }

        // 3. Closed loop -> Circle / Ellipse vs Triangle vs Rectangle
        if (startEndDist < diag * 0.30f) {
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val rx = w * 0.5f
            val ry = h * 0.5f
            val avgRadialErr = points.map { p ->
                val nx = (p.x - cx) / rx
                val ny = (p.y - cy) / ry
                kotlin.math.abs(hypot(nx.toDouble(), ny.toDouble()).toFloat() - 1f)
            }.average()
            if (avgRadialErr < 0.21) {
                val aspect = minOf(w, h) / maxOf(w, h)
                return if (aspect >= 0.82f) {
                    val r = ((w + h) * 0.25f).coerceAtLeast(0.02f)
                    "circle" to listOf(
                        NormalizedPoint(
                            if (unrestricted) cx - r else (cx - r).coerceIn(0f, 1f),
                            if (unrestricted) cy - r else (cy - r).coerceIn(0f, 1f)
                        ),
                        NormalizedPoint(
                            if (unrestricted) cx + r else (cx + r).coerceIn(0f, 1f),
                            if (unrestricted) cy + r else (cy + r).coerceIn(0f, 1f)
                        )
                    )
                } else {
                    "circle" to listOf(NormalizedPoint(minX, minY), NormalizedPoint(maxX, maxY))
                }
            }

            // Check Triangle via RDP simplification
            val simplified = rdpSimplify(points, epsilon = (diag * 0.085f).coerceAtLeast(0.015f))
            val triVerts = if (simplified.size >= 4 &&
                hypot((simplified.last().x - simplified.first().x).toDouble(), (simplified.last().y - simplified.first().y).toDouble()) < diag * 0.30f
            ) {
                simplified.dropLast(1)
            } else {
                simplified
            }
            if (triVerts.size == 3) {
                val a = triVerts[0]
                val b = triVerts[1]
                val c = triVerts[2]
                val avgTriErr = points.map { p ->
                    minOf(
                        pointToSegmentDistance(p, a, b),
                        pointToSegmentDistance(p, b, c),
                        pointToSegmentDistance(p, c, a)
                    )
                }.average()
                if (avgTriErr < diag * 0.075) {
                    return "triangle" to listOf(a, b, c)
                }
            }

            // Check Rectangle via proximity to bounding box edges
            val avgBoxErr = points.map { p ->
                minOf(
                    kotlin.math.abs(p.x - minX),
                    kotlin.math.abs(p.x - maxX),
                    kotlin.math.abs(p.y - minY),
                    kotlin.math.abs(p.y - maxY)
                )
            }.average()
            if (avgBoxErr < diag * 0.11) {
                return "rectangle" to listOf(NormalizedPoint(minX, minY), NormalizedPoint(maxX, maxY))
            }
        }
        return null
    }

    /**
     * Whole-Stroke Eraser: deletes any stroke (freehand or shape) whose geometry or bounds
     * comes within [hitRadius] of [eraserPt].
     */
    fun eraseWholeStrokes(
        strokes: List<SharedStroke>,
        eraserPt: NormalizedPoint,
        hitRadius: Float = 0.032f,
        zoomScale: Float = 1f
    ): List<SharedStroke> {
        // Zoom-invariant eraser: normalized radius = radius / zoomScale so the
        // physical footprint is constant at 0.25x and 5x zoom.
        val effectiveHitRadius = hitRadius / zoomScale.coerceIn(0.25f, 5f)
        return strokes.filterNot { stroke ->
            if (stroke.isEraser || stroke.points.isEmpty()) return@filterNot false
            when (stroke.shape) {
                "text", "photo", "plot", "cloze", "mindmap_hub", "mindmap_branch" -> {
                    val b = strokeBounds(stroke) ?: return@filterNot false
                    eraserPt.x in (b.left - effectiveHitRadius)..(b.right + effectiveHitRadius) &&
                        eraserPt.y in (b.top - effectiveHitRadius)..(b.bottom + effectiveHitRadius)
                }
                "rectangle" -> {
                    val b = strokeBounds(stroke) ?: return@filterNot false
                    val tl = NormalizedPoint(b.left, b.top)
                    val tr = NormalizedPoint(b.right, b.top)
                    val bl = NormalizedPoint(b.left, b.bottom)
                    val br = NormalizedPoint(b.right, b.bottom)
                    minOf(
                        pointToSegmentDistance(eraserPt, tl, tr),
                        pointToSegmentDistance(eraserPt, tr, br),
                        pointToSegmentDistance(eraserPt, br, bl),
                        pointToSegmentDistance(eraserPt, bl, tl)
                    ) <= effectiveHitRadius
                }
                "triangle" -> {
                    if (stroke.points.size < 3) return@filterNot false
                    val a = stroke.points[0]
                    val b = stroke.points[1]
                    val c = stroke.points[2]
                    minOf(
                        pointToSegmentDistance(eraserPt, a, b),
                        pointToSegmentDistance(eraserPt, b, c),
                        pointToSegmentDistance(eraserPt, c, a)
                    ) <= effectiveHitRadius
                }
                else -> {
                    if (stroke.points.size == 1) {
                        val p = stroke.points.first()
                        hypot((p.x - eraserPt.x).toDouble(), (p.y - eraserPt.y).toDouble()) <= effectiveHitRadius
                    } else {
                        (0 until stroke.points.lastIndex).any { idx ->
                            pointToSegmentDistance(eraserPt, stroke.points[idx], stroke.points[idx + 1]) <= effectiveHitRadius
                        }
                    }
                }
            }
        }
    }

    /**
     * Partial / Pixel Eraser: carves out points of freehand strokes intersecting circle
     * ([eraserPt], [hitRadius]) and splits remaining runs into clean vector fragments so
     * Paper Background Colors never show mismatched eraser streaks.
     */
    /**
     * R3 Step 1 — pixel eraser on one stroke. Splits the stroke wherever the
     * eraser circle touches it and returns the surviving fragments. Every
     * parallel sample array (pointWidths / rawPoints) is sliced with the same
     * index range so a fragment never carries stale stylus samples.
     */
    fun eraseStrokeAtPoint(
        stroke: SharedStroke,
        eraserPt: NormalizedPoint,
        hitRadius: Float = 0.028f,
        zoomScale: Float = 1f
    ): List<SharedStroke> {
        val radius = hitRadius / zoomScale.coerceIn(0.25f, 5f)
        if (stroke.isEraser || stroke.shape != "freehand" || stroke.points.isEmpty()) return listOf(stroke)
        if (stroke.points.size == 1) {
            val p = stroke.points.first()
            val inside = hypot((p.x - eraserPt.x).toDouble(), (p.y - eraserPt.y).toDouble()) <= radius
            return if (inside) emptyList() else listOf(stroke)
        }
        val hasWidths = stroke.pointWidths.size == stroke.points.size
        val hasRaw = stroke.rawPoints.size == stroke.points.size
        data class Frag(
            val pts: MutableList<NormalizedPoint> = mutableListOf(),
            val widths: MutableList<Float> = mutableListOf(),
            val raw: MutableList<InkPoint> = mutableListOf()
        )
        val segments = mutableListOf<Frag>()
        var cur = Frag()
        fun flush() {
            if (cur.pts.size >= 2) segments.add(cur)
            cur = Frag()
        }
        for (i in stroke.points.indices) {
            val p = stroke.points[i]
            val inside = hypot((p.x - eraserPt.x).toDouble(), (p.y - eraserPt.y).toDouble()) <= radius
            // Split when the retained segment crosses the eraser circle even if
            // its sampled endpoints sit outside it (sparse ink, fast stylus).
            val crosses = !inside && cur.pts.lastOrNull()?.let { prev ->
                pointToSegmentDistance(eraserPt, prev, p) <= radius
            } == true
            if (inside || crosses) flush()
            if (!inside) {
                cur.pts.add(p)
                if (hasWidths) cur.widths.add(stroke.pointWidths[i])
                if (hasRaw) cur.raw.add(stroke.rawPoints[i])
            }
        }
        flush()
        return segments.mapIndexed { idx, frag ->
            stroke.copy(
                // First fragment keeps the original id so undo/remote refs stay valid.
                id = if (idx == 0) stroke.id else UUID.randomUUID().toString(),
                points = frag.pts,
                pointWidths = if (hasWidths && frag.widths.size == frag.pts.size) frag.widths else emptyList(),
                rawPoints = if (hasRaw && frag.raw.size == frag.pts.size) frag.raw else frag.pts.mapIndexed { i, p -> InkPoint(p.x, p.y, timeMs = i.toLong()) }
            )
        }
    }

    fun erasePartialStrokes(
        strokes: List<SharedStroke>,
        eraserPt: NormalizedPoint,
        hitRadius: Float = 0.028f,
        zoomScale: Float = 1f
    ): List<SharedStroke> = strokes.flatMap { eraseStrokeAtPoint(it, eraserPt, hitRadius, zoomScale) }

    /** R3 Step 4: normalized rectangle covered by a tape band (first/last drag points). */
    fun tapeBounds(stroke: SharedStroke): NormalizedBounds? {
        if (!stroke.isTape || stroke.points.size < 2) return null
        val a = stroke.points.first()
        val b = stroke.points.last()
        return NormalizedBounds(
            left = minOf(a.x, b.x),
            top = minOf(a.y, b.y),
            right = maxOf(a.x, b.x),
            bottom = maxOf(a.y, b.y)
        )
    }

    /** R3 Step 4: tap target for reveal/hide — a small pad makes short tapes tappable. */
    fun isPointOnTape(pt: NormalizedPoint, stroke: SharedStroke, pad: Float = 0.012f): Boolean {
        val b = tapeBounds(stroke) ?: return false
        return pt.x >= b.left - pad && pt.x <= b.right + pad &&
            pt.y >= b.top - pad && pt.y <= b.bottom + pad
    }

    fun computeInkBounds(strokes: List<SharedStroke>): NormalizedBounds? {
        val pts = strokes.flatMap { it.points }
        if (pts.isEmpty()) return null
        return NormalizedBounds(
            left = pts.minOf { it.x }.coerceIn(0.03f, 0.90f),
            top = pts.minOf { it.y }.coerceIn(0.03f, 0.90f),
            right = pts.maxOf { it.x }.coerceIn(0.05f, 0.98f),
            bottom = pts.maxOf { it.y }.coerceIn(0.05f, 0.96f)
        )
    }

    // ---- Freehand Lasso Selection & Single-Step Group Transform ----

    fun pointInPolygon(pt: NormalizedPoint, polygon: List<NormalizedPoint>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val pi = polygon[i]
            val pj = polygon[j]
            val intersects = ((pi.y > pt.y) != (pj.y > pt.y)) &&
                (pt.x < (pj.x - pi.x) * (pt.y - pi.y) / ((pj.y - pi.y).let { if (kotlin.math.abs(it) < 1e-7f) 1e-7f else it }) + pi.x)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun segmentsIntersect(
        a: NormalizedPoint,
        b: NormalizedPoint,
        c: NormalizedPoint,
        d: NormalizedPoint
    ): Boolean {
        fun orient(p: NormalizedPoint, q: NormalizedPoint, r: NormalizedPoint): Float =
            (q.x - p.x) * (r.y - p.y) - (q.y - p.y) * (r.x - p.x)

        fun onSegment(p: NormalizedPoint, q: NormalizedPoint, r: NormalizedPoint): Boolean =
            q.x in minOf(p.x, r.x) - 1e-6f..maxOf(p.x, r.x) + 1e-6f &&
                q.y in minOf(p.y, r.y) - 1e-6f..maxOf(p.y, r.y) + 1e-6f

        val o1 = orient(a, b, c)
        val o2 = orient(a, b, d)
        val o3 = orient(c, d, a)
        val o4 = orient(c, d, b)

        if (((o1 > 0f && o2 < 0f) || (o1 < 0f && o2 > 0f)) &&
            ((o3 > 0f && o4 < 0f) || (o3 < 0f && o4 > 0f))) {
            return true
        }
        if (kotlin.math.abs(o1) < 1e-6f && onSegment(a, c, b)) return true
        if (kotlin.math.abs(o2) < 1e-6f && onSegment(a, d, b)) return true
        if (kotlin.math.abs(o3) < 1e-6f && onSegment(c, a, d)) return true
        if (kotlin.math.abs(o4) < 1e-6f && onSegment(c, b, d)) return true
        return false
    }

    private fun boundsOverlap(a: NormalizedBounds, b: NormalizedBounds): Boolean =
        a.left <= b.right && a.right >= b.left && a.top <= b.bottom && a.bottom >= b.top

    fun strokeIntersectsLasso(
        stroke: SharedStroke,
        lassoPolygon: List<NormalizedPoint>,
        lassoBounds: NormalizedBounds
    ): Boolean {
        if (lassoPolygon.size < 3 || stroke.points.isEmpty()) return false
        val sb = strokeBounds(stroke)
        if (sb != null && !boundsOverlap(sb, lassoBounds)) return false

        if (stroke.points.any { pointInPolygon(it, lassoPolygon) }) return true

        // Check bounds corners inside lasso for box-shaped items (text, plot, cloze, photo)
        if (sb != null) {
            val corners = listOf(
                NormalizedPoint(sb.left, sb.top),
                NormalizedPoint(sb.right, sb.top),
                NormalizedPoint(sb.left, sb.bottom),
                NormalizedPoint(sb.right, sb.bottom)
            )
            if (corners.any { pointInPolygon(it, lassoPolygon) }) return true
        }

        // Segment-polygon intersection check
        if (stroke.points.size >= 2) {
            for (i in 0 until stroke.points.lastIndex) {
                val p0 = stroke.points[i]
                val p1 = stroke.points[i + 1]
                var j = lassoPolygon.lastIndex
                for (k in lassoPolygon.indices) {
                    if (segmentsIntersect(p0, p1, lassoPolygon[j], lassoPolygon[k])) return true
                    j = k
                }
            }
        }
        return false
    }

    fun selectStrokesByLasso(
        strokes: List<SharedStroke>,
        lassoPolygon: List<NormalizedPoint>
    ): List<SharedStroke> {
        if (lassoPolygon.size < 3) return emptyList()
        val lassoBounds = NormalizedBounds(
            left = lassoPolygon.minOf { it.x },
            top = lassoPolygon.minOf { it.y },
            right = lassoPolygon.maxOf { it.x },
            bottom = lassoPolygon.maxOf { it.y }
        )
        return strokes.filter { !it.isEraser && strokeIntersectsLasso(it, lassoPolygon, lassoBounds) }
    }

    fun unionBounds(strokes: List<SharedStroke>): NormalizedBounds? {
        val allBounds = strokes.mapNotNull { strokeBounds(it) }
        if (allBounds.isEmpty()) return null
        return NormalizedBounds(
            left = allBounds.minOf { it.left },
            top = allBounds.minOf { it.top },
            right = allBounds.maxOf { it.right },
            bottom = allBounds.maxOf { it.bottom }
        )
    }

    fun transformGroupStrokes(
        strokes: List<SharedStroke>,
        groupBounds: NormalizedBounds,
        handle: SelectionHandle,
        deltaX: Float,
        deltaY: Float,
        unrestricted: Boolean = false
    ): List<SharedStroke> {
        if (strokes.isEmpty()) return strokes
        if (handle == SelectionHandle.CENTER) {
            val clampedDx = if (unrestricted) deltaX else deltaX.coerceIn(-groupBounds.left, 1f - groupBounds.right)
            val clampedDy = if (unrestricted) deltaY else deltaY.coerceIn(-groupBounds.top, 1f - groupBounds.bottom)
            return strokes.map { s ->
                s.copy(
                    points = s.points.map { p ->
                        val nx = p.x + clampedDx
                        val ny = p.y + clampedDy
                        if (unrestricted) NormalizedPoint(nx, ny)
                        else NormalizedPoint(nx.coerceIn(0f, 1f), ny.coerceIn(0f, 1f))
                    },
                    rawPoints = s.rawPoints.map { p ->
                        val nx = p.x + clampedDx
                        val ny = p.y + clampedDy
                        p.copy(x = if (unrestricted) nx else nx.coerceIn(0f, 1f), y = if (unrestricted) ny else ny.coerceIn(0f, 1f))
                    }
                )
            }
        }
        val minSpan = 0.04f
        val newLeft = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.BOTTOM_LEFT ->
                if (unrestricted) minOf(groupBounds.left + deltaX, groupBounds.right - minSpan)
                else (groupBounds.left + deltaX).coerceIn(0f, groupBounds.right - minSpan)
            else -> groupBounds.left
        }
        val newRight = when (handle) {
            SelectionHandle.TOP_RIGHT, SelectionHandle.BOTTOM_RIGHT ->
                if (unrestricted) maxOf(groupBounds.right + deltaX, groupBounds.left + minSpan)
                else (groupBounds.right + deltaX).coerceIn(groupBounds.left + minSpan, 1f)
            else -> groupBounds.right
        }
        val newTop = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.TOP_RIGHT ->
                if (unrestricted) minOf(groupBounds.top + deltaY, groupBounds.bottom - minSpan)
                else (groupBounds.top + deltaY).coerceIn(0f, groupBounds.bottom - minSpan)
            else -> groupBounds.top
        }
        val newBottom = when (handle) {
            SelectionHandle.BOTTOM_LEFT, SelectionHandle.BOTTOM_RIGHT ->
                if (unrestricted) maxOf(groupBounds.bottom + deltaY, groupBounds.top + minSpan)
                else (groupBounds.bottom + deltaY).coerceIn(groupBounds.top + minSpan, 1f)
            else -> groupBounds.bottom
        }
        val oldW = (groupBounds.right - groupBounds.left).coerceAtLeast(0.001f)
        val oldH = (groupBounds.bottom - groupBounds.top).coerceAtLeast(0.001f)
        val newW = newRight - newLeft
        val newH = newBottom - newTop
        return strokes.map { s ->
            s.copy(
                points = s.points.map { p ->
                    val nx = newLeft + ((p.x - groupBounds.left) / oldW) * newW
                    val ny = newTop + ((p.y - groupBounds.top) / oldH) * newH
                    if (unrestricted) NormalizedPoint(nx, ny) else NormalizedPoint(nx.coerceIn(0f, 1f), ny.coerceIn(0f, 1f))
                },
                rawPoints = s.rawPoints.map { p ->
                    val nx = newLeft + ((p.x - groupBounds.left) / oldW) * newW
                    val ny = newTop + ((p.y - groupBounds.top) / oldH) * newH
                    p.copy(
                        x = if (unrestricted) nx else nx.coerceIn(0f, 1f),
                        y = if (unrestricted) ny else ny.coerceIn(0f, 1f)
                    )
                }
            )
        }
    }

    fun recolorGroupStrokes(strokes: List<SharedStroke>, colorArgb: Long): List<SharedStroke> =
        strokes.map { it.copy(colorArgb = colorArgb) }

    fun replaceStrokesById(
        allStrokes: List<SharedStroke>,
        updatedGroup: List<SharedStroke>
    ): List<SharedStroke> {
        val byId = updatedGroup.associateBy { it.id }
        return allStrokes.map { byId[it.id] ?: it }
    }

    data class StrokeBounds(
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float
    )

    /**
     * Lightweight spatial hash grid for O(visible) viewport rendering, erasing, and lasso queries.
     * Preserves original stroke z-order on query results without duplicates.
     */
    class StrokeSpatialGrid(
        private val strokes: List<SharedStroke>,
        private val cellSize: Float = 0.25f
    ) {
        private val cells = HashMap<Long, MutableList<Int>>()
        private val boundsList = ArrayList<StrokeBounds?>(strokes.size)

        init {
            val inv = 1f / cellSize.coerceAtLeast(0.05f)
            for (i in strokes.indices) {
                val b = computeStrokeBounds(strokes[i])
                boundsList.add(b)
                if (b == null) continue
                val cx0 = kotlin.math.floor(b.minX * inv).toInt()
                val cy0 = kotlin.math.floor(b.minY * inv).toInt()
                val cx1 = kotlin.math.floor(b.maxX * inv).toInt()
                val cy1 = kotlin.math.floor(b.maxY * inv).toInt()
                for (cx in cx0..cx1) {
                    for (cy in cy0..cy1) {
                        val key = (cx.toLong() shl 32) or (cy.toLong() and 0xFFFFFFFFL)
                        cells.getOrPut(key) { ArrayList(4) }.add(i)
                    }
                }
            }
        }

        fun queryBounds(left: Float, top: Float, right: Float, bottom: Float): List<SharedStroke> {
            if (strokes.isEmpty()) return emptyList()
            val inv = 1f / cellSize.coerceAtLeast(0.05f)
            val cx0 = kotlin.math.floor(left * inv).toInt()
            val cy0 = kotlin.math.floor(top * inv).toInt()
            val cx1 = kotlin.math.floor(right * inv).toInt()
            val cy1 = kotlin.math.floor(bottom * inv).toInt()
            val seen = BooleanArray(strokes.size)
            val matchedIndices = ArrayList<Int>()
            for (cx in cx0..cx1) {
                for (cy in cy0..cy1) {
                    val key = (cx.toLong() shl 32) or (cy.toLong() and 0xFFFFFFFFL)
                    val bucket = cells[key] ?: continue
                    for (idx in bucket) {
                        if (!seen[idx]) {
                            val b = boundsList[idx]
                            if (b != null && b.maxX >= left && b.minX <= right && b.maxY >= top && b.minY <= bottom) {
                                seen[idx] = true
                                matchedIndices.add(idx)
                            }
                        }
                    }
                }
            }
            matchedIndices.sort()
            return matchedIndices.map { strokes[it] }
        }

        fun queryPoint(pt: NormalizedPoint, radius: Float): List<SharedStroke> =
            queryBounds(pt.x - radius, pt.y - radius, pt.x + radius, pt.y + radius)
    }

    enum class GestureTransitionDecision {
        REJECT_PALM,
        ABORT_AND_START_STYLUS,
        COMMIT_AND_MULTI_TRANSFORM,
        ABORT_AND_MULTI_TRANSFORM
    }

    /**
     * Pure gesture-transition policy when a second pointer arrives during an active canvas gesture.
     * Stylus writing stays isolated from finger pan/zoom; deliberate finger ink is preserved.
     */
    fun resolveSecondPointerTransition(
        activePointerIsStylus: Boolean,
        incomingIsStylus: Boolean,
        isDrawingInk: Boolean,
        pointCount: Int,
        movedDistancePx: Float,
        minCommitDistancePx: Float = 18f
    ): GestureTransitionDecision {
        if (incomingIsStylus) {
            return if (activePointerIsStylus) GestureTransitionDecision.REJECT_PALM
            else GestureTransitionDecision.ABORT_AND_START_STYLUS
        }
        if (activePointerIsStylus) {
            return GestureTransitionDecision.REJECT_PALM
        }
        if (isDrawingInk && (pointCount >= 4 || movedDistancePx >= minCommitDistancePx)) {
            return GestureTransitionDecision.COMMIT_AND_MULTI_TRANSFORM
        }
        return GestureTransitionDecision.ABORT_AND_MULTI_TRANSFORM
    }

    /** Computes normalized axis-aligned bounding box for spatial viewport culling on Infinite Canvas Boards. */
    fun computeStrokeBounds(stroke: SharedStroke): StrokeBounds? {
        if (stroke.points.isEmpty()) return null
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
        // Single-point items (text, photo, mindmap nodes) occupy extra normalized area
        if (stroke.shape in setOf("text", "photo", "plot", "cloze", "mindmap_hub", "mindmap_branch")) {
            maxX += 0.55f
            maxY += 0.45f
        }
        return StrokeBounds(minX, minY, maxX, maxY)
    }

    /** Returns true if the stroke's bounding box intersects the visible normalized viewport rect (with margin). */
    fun isStrokeVisibleInViewport(
        stroke: SharedStroke,
        viewportLeft: Float,
        viewportTop: Float,
        viewportRight: Float,
        viewportBottom: Float,
        margin: Float = 0.06f
    ): Boolean {
        val bounds = computeStrokeBounds(stroke) ?: return false
        return bounds.maxX >= (viewportLeft - margin) &&
            bounds.minX <= (viewportRight + margin) &&
            bounds.maxY >= (viewportTop - margin) &&
            bounds.minY <= (viewportBottom + margin)
    }

    /**
     * Computes (zoomScale, panOffsetX, panOffsetY) to fit all strokes inside the viewport
     * with padding, or returns (1f, 0f, 0f) when empty.
     */
    fun fitViewToStrokes(
        strokes: List<SharedStroke>,
        canvasWidth: Float,
        canvasHeight: Float,
        minZoom: Float = 0.25f,
        maxZoom: Float = 5.0f
    ): Triple<Float, Float, Float> {
        if (strokes.isEmpty() || canvasWidth <= 1f || canvasHeight <= 1f) {
            return Triple(1f, 0f, 0f)
        }
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (stroke in strokes) {
            val b = computeStrokeBounds(stroke) ?: continue
            if (b.minX < minX) minX = b.minX
            if (b.minY < minY) minY = b.minY
            if (b.maxX > maxX) maxX = b.maxX
            if (b.maxY > maxY) maxY = b.maxY
        }
        if (!minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) {
            return Triple(1f, 0f, 0f)
        }
        val spanW = (maxX - minX).coerceAtLeast(0.15f)
        val spanH = (maxY - minY).coerceAtLeast(0.15f)
        val fitZoom = (0.86f / maxOf(spanW, spanH)).coerceIn(minZoom, maxZoom)
        val centerX = (minX + maxX) * 0.5f
        val centerY = (minY + maxY) * 0.5f
        val panX = (0.5f - centerX) * canvasWidth * fitZoom
        val panY = (0.5f - centerY) * canvasHeight * fitZoom
        return Triple(fitZoom, panX, panY)
    }

    val darkPaperInkPalette: List<Long> = listOf(
        0xFFFFFFFFL, // Crisp White
        0xFF00F5D4L, // Electric Cyan
        0xFFFACC15L, // Solar Yellow
        0xFF60A5FAL, // Sky Blue
        0xFFFB7185L, // Coral Rose
        0xFF34D399L  // Mint Emerald
    )

    val lightPaperInkPalette: List<Long> = listOf(
        0xFF111827L, // Obsidian Ink
        0xFF1D4ED8L, // Cobalt Blue
        0xFFDC2626L, // Crimson Red
        0xFF047857L, // Forest Green
        0xFF7C3AEDL, // Royal Violet
        0xFFD97706L  // Amber Ochre
    )

    fun calibrateInkColorForPaper(colorArgb: Long, isLightPaper: Boolean): Long {
        return if (isLightPaper) {
            if (colorArgb == 0xFFFFFFFFL || colorArgb == 0xFFF8FAFCL || colorArgb == 0xFF00F5D4L || colorArgb == 0xFFFACC15L) {
                0xFF111827L
            } else {
                colorArgb
            }
        } else {
            if (colorArgb == 0xFF111827L || colorArgb == 0xFF0F172AL) {
                0xFFFFFFFFL
            } else {
                colorArgb
            }
        }
    }

    data class CanvasRulerState(
        val enabled: Boolean = false,
        val centerX: Float = 0.5f,
        val centerY: Float = 0.5f,
        val angleDeg: Float = 0f,
        val halfLengthFrac: Float = 0.40f,
        val halfThicknessPx: Float = 44f
    )

    enum class RulerHitZone {
        NONE, BODY, ROTATE_HANDLE, EDGE_SNAP
    }

    data class RulerHitResult(
        val zone: RulerHitZone,
        val edgeSign: Float = -1f
    )

    fun rulerHalfLengthPx(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        halfLengthFrac: Float = 0.40f
    ): Float = (minOf(canvasWidthPx, canvasHeightPx).coerceAtLeast(1f) * halfLengthFrac).coerceAtLeast(80f)

    fun snapRulerAngle(rawDeg: Float, snapThresholdDeg: Float = 2.5f): Float {
        var norm = ((rawDeg % 360f) + 360f) % 360f
        if (norm > 180f) norm -= 360f
        val targets = floatArrayOf(-180f, -135f, -90f, -45f, 0f, 45f, 90f, 135f, 180f)
        for (target in targets) {
            if (abs(norm - target) <= snapThresholdDeg) {
                return if (target == -180f) 180f else target
            }
        }
        return norm
    }

    fun hitTestRuler(
        screenX: Float,
        screenY: Float,
        ruler: CanvasRulerState,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        edgeSnapMarginPx: Float = 42f
    ): RulerHitResult {
        if (!ruler.enabled || canvasWidthPx <= 1f || canvasHeightPx <= 1f) {
            return RulerHitResult(RulerHitZone.NONE)
        }
        val cx = ruler.centerX * canvasWidthPx
        val cy = ruler.centerY * canvasHeightPx
        val halfLen = rulerHalfLengthPx(canvasWidthPx, canvasHeightPx, ruler.halfLengthFrac)
        val halfThick = ruler.halfThicknessPx.coerceAtLeast(18f)
        val rad = Math.toRadians(ruler.angleDeg.toDouble())
        val ux = cos(rad).toFloat()
        val uy = sin(rad).toFloat()
        val nx = -uy
        val ny = ux

        val knobT = (halfLen - halfThick * 0.85f).coerceAtLeast(0f)
        val knobX = cx + knobT * ux
        val knobY = cy + knobT * uy
        if (hypot((screenX - knobX).toDouble(), (screenY - knobY).toDouble()).toFloat() <= halfThick * 1.15f) {
            return RulerHitResult(RulerHitZone.ROTATE_HANDLE)
        }

        val dx = screenX - cx
        val dy = screenY - cy
        val tAlong = dx * ux + dy * uy
        val dPerp = dx * nx + dy * ny

        if (abs(tAlong) <= halfLen && abs(dPerp) <= halfThick) {
            return RulerHitResult(RulerHitZone.BODY)
        }

        if (abs(tAlong) <= halfLen + edgeSnapMarginPx && abs(abs(dPerp) - halfThick) <= edgeSnapMarginPx) {
            return RulerHitResult(RulerHitZone.EDGE_SNAP, edgeSign = if (dPerp <= 0f) -1f else 1f)
        }

        return RulerHitResult(RulerHitZone.NONE)
    }

    fun projectScreenPointOntoRulerEdge(
        screenX: Float,
        screenY: Float,
        ruler: CanvasRulerState,
        edgeSign: Float,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        inkGapPx: Float = 2f
    ): Pair<Float, Float> {
        val cx = ruler.centerX * canvasWidthPx
        val cy = ruler.centerY * canvasHeightPx
        val halfLen = rulerHalfLengthPx(canvasWidthPx, canvasHeightPx, ruler.halfLengthFrac)
        val halfThick = ruler.halfThicknessPx.coerceAtLeast(18f) + inkGapPx
        val rad = Math.toRadians(ruler.angleDeg.toDouble())
        val ux = cos(rad).toFloat()
        val uy = sin(rad).toFloat()
        val nx = -uy
        val ny = ux

        val dx = screenX - cx
        val dy = screenY - cy
        val tAlong = (dx * ux + dy * uy).coerceIn(-halfLen, halfLen)
        val sx = cx + tAlong * ux + edgeSign * halfThick * nx
        val sy = cy + tAlong * uy + edgeSign * halfThick * ny
        return sx to sy
    }
}
