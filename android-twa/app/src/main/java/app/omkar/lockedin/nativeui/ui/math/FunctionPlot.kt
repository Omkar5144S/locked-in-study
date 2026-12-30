package app.omkar.lockedin.nativeui.ui.math
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Recursive-descent safe math expression parser & evaluator for `y = f(x)`.
 * Supports `+ - * / ^`, parentheses, constants `pi`/`e`, and `sin, cos, tan, sqrt, abs, ln, exp`.
 */
object MathExpressionEvaluator {
    private const val MAX_EXPR_LEN = 160

    fun isValid(expression: String): Boolean = compile(expression) != null

    fun evaluate(expression: String, x: Double): Double? {
        val fn = compile(expression) ?: return null
        return fn(x)
    }

    fun compile(expression: String): ((Double) -> Double)? {
        val clean = expression.trim()
            .removePrefix("y=")
            .removePrefix("y =")
            .removePrefix("f(x)=")
            .removePrefix("f(x) =")
            .trim()
        if (clean.isEmpty() || clean.length > MAX_EXPR_LEN) return null
        return runCatching {
            val parser = ExprParser(clean)
            val node = parser.parseExpression()
            if (!parser.isAtEnd()) error("Unexpected trailing token")
            val fn: (Double) -> Double = { xVal -> evalNode(node, xVal) }
            // Quick sanity check
            fn(0.0)
            fn
        }.getOrNull()
    }

    private sealed interface Node {
        data class Const(val v: Double) : Node
        data object VarX : Node
        data class UnaryNeg(val inner: Node) : Node
        data class Binary(val op: Char, val left: Node, val right: Node) : Node
        data class Call(val name: String, val arg: Node) : Node
    }

    private fun evalNode(node: Node, x: Double): Double = when (node) {
        is Node.Const -> node.v
        Node.VarX -> x
        is Node.UnaryNeg -> -evalNode(node.inner, x)
        is Node.Binary -> {
            val l = evalNode(node.left, x)
            val r = evalNode(node.right, x)
            when (node.op) {
                '+' -> l + r
                '-' -> l - r
                '*' -> l * r
                '/' -> if (abs(r) < 1e-12) Double.NaN else l / r
                '^' -> l.pow(r)
                else -> Double.NaN
            }
        }
        is Node.Call -> {
            val a = evalNode(node.arg, x)
            when (node.name) {
                "sin" -> sin(a)
                "cos" -> cos(a)
                "tan" -> tan(a)
                "sqrt" -> if (a < 0.0) Double.NaN else sqrt(a)
                "abs" -> abs(a)
                "ln" -> if (a <= 0.0) Double.NaN else ln(a)
                "log" -> if (a <= 0.0) Double.NaN else log10(a)
                "exp" -> exp(a)
                else -> Double.NaN
            }
        }
    }

    private class ExprParser(private val src: String) {
        private var pos = 0

        fun isAtEnd(): Boolean {
            skipSpaces()
            return pos >= src.length
        }

        private fun skipSpaces() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? {
            skipSpaces()
            return if (pos < src.length) src[pos] else null
        }

        fun parseExpression(): Node {
            var left = parseTerm()
            while (true) {
                when (peek()) {
                    '+' -> { pos++; left = Node.Binary('+', left, parseTerm()) }
                    '-' -> { pos++; left = Node.Binary('-', left, parseTerm()) }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): Node {
            var left = parsePower()
            while (true) {
                val p = peek()
                when {
                    p == '*' -> { pos++; left = Node.Binary('*', left, parsePower()) }
                    p == '/' -> { pos++; left = Node.Binary('/', left, parsePower()) }
                    // Implicit multiplication: 2x, 2(x+1), x(x+1)
                    p == '(' || p?.isLetter() == true -> {
                        left = Node.Binary('*', left, parsePower())
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parsePower(): Node {
            val base = parseUnary()
            return if (peek() == '^') {
                pos++
                Node.Binary('^', base, parsePower())
            } else {
                base
            }
        }

        private fun parseUnary(): Node {
            return when (peek()) {
                '+' -> { pos++; parseUnary() }
                '-' -> { pos++; Node.UnaryNeg(parseUnary()) }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Node {
            val c = peek() ?: error("Unexpected end of expression")
            if (c == '(') {
                pos++
                val inner = parseExpression()
                if (peek() != ')') error("Missing ')'")
                pos++
                return inner
            }
            if (c.isDigit() || c == '.') {
                val start = pos
                while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
                return Node.Const(src.substring(start, pos).toDouble())
            }
            if (c.isLetter()) {
                val start = pos
                while (pos < src.length && src[pos].isLetter()) pos++
                val ident = src.substring(start, pos).lowercase()
                if (peek() == '(') {
                    pos++
                    val arg = parseExpression()
                    if (peek() != ')') error("Missing ')' after $ident")
                    pos++
                    return Node.Call(ident, arg)
                }
                return when (ident) {
                    "x" -> Node.VarX
                    "pi" -> Node.Const(PI)
                    "e" -> Node.Const(E)
                    else -> error("Unknown identifier $ident")
                }
            }
            error("Unexpected character $c")
        }
    }
}

fun drawFunctionPlotToCanvas(
    drawScope: DrawScope,
    textMeasurer: TextMeasurer,
    bounds: Rect,
    expression: String,
    curveColor: Color,
    xRange: Float = 8f,
    panX: Float = 0f,
    panY: Float = 0f
) {
    val compiled = MathExpressionEvaluator.compile(expression)
    drawScope.drawRect(
        color = LockedInColors.TranslucentBlue90020,
        topLeft = bounds.topLeft,
        size = bounds.size
    )
    drawScope.drawRect(
        color = SlateBorder,
        topLeft = bounds.topLeft,
        size = bounds.size,
        style = Stroke(width = 1.5f)
    )

    val halfX = xRange.coerceIn(0.5f, 100f)
    val aspect = (bounds.height / bounds.width.coerceAtLeast(1f)).coerceIn(0.3f, 3f)
    val halfY = halfX * aspect

    val minX = -halfX + panX
    val maxX = halfX + panX
    val minY = -halfY + panY
    val maxY = halfY + panY

    fun toScreenX(wx: Float): Float = bounds.left + ((wx - minX) / (maxX - minX)) * bounds.width
    fun toScreenY(wy: Float): Float = bounds.bottom - ((wy - minY) / (maxY - minY)) * bounds.height

    drawScope.clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom) {
        val gridColor = Color.White.copy(alpha = 0.08f)
        val axisColor = Color.White.copy(alpha = 0.35f)
        val step = when {
            halfX <= 3f -> 0.5f
            halfX <= 12f -> 1f
            halfX <= 30f -> 5f
            else -> 10f
        }
        var gx = kotlin.math.floor(minX / step) * step
        while (gx <= maxX) {
            val sx = toScreenX(gx)
            drawLine(gridColor, Offset(sx, bounds.top), Offset(sx, bounds.bottom), strokeWidth = 1f)
            gx += step
        }
        var gy = kotlin.math.floor(minY / step) * step
        while (gy <= maxY) {
            val sy = toScreenY(gy)
            drawLine(gridColor, Offset(bounds.left, sy), Offset(bounds.right, sy), strokeWidth = 1f)
            gy += step
        }

        // Axes
        if (0f in minX..maxX) {
            val ax = toScreenX(0f)
            drawLine(axisColor, Offset(ax, bounds.top), Offset(ax, bounds.bottom), strokeWidth = 1.8f)
        }
        if (0f in minY..maxY) {
            val ay = toScreenY(0f)
            drawLine(axisColor, Offset(bounds.left, ay), Offset(bounds.right, ay), strokeWidth = 1.8f)
        }

        // Plot curve
        if (compiled != null) {
            val samples = 180
            val path = Path()
            var penDown = false
            var prevY = 0f
            for (i in 0..samples) {
                val t = i.toFloat() / samples
                val wx = minX + t * (maxX - minX)
                val wy = compiled(wx.toDouble()).toFloat()
                if (wy.isNaN() || wy.isInfinite()) {
                    penDown = false
                    continue
                }
                val sx = toScreenX(wx)
                val sy = toScreenY(wy)
                if (!penDown || abs(sy - prevY) > bounds.height * 0.85f) {
                    path.moveTo(sx, sy)
                    penDown = true
                } else {
                    path.lineTo(sx, sy)
                }
                prevY = sy
            }
            drawPath(
                path = path,
                color = curveColor,
                style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Label — strictly measured & padded inside bounds so "y = sin(x)" never clips
        val padOuter = 6f
        val padH = 6f
        val padV = 3f
        val maxTextW = (bounds.width - (padOuter + padH) * 2f).toInt().coerceAtLeast(16)
        val label = textMeasurer.measure(
            text = "y = $expression",
            style = LockedInTypography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxTextW)
        )
        val pillW = (label.size.width + padH * 2f).coerceAtMost((bounds.width - padOuter * 2f).coerceAtLeast(0f))
        val pillH = (label.size.height + padV * 2f).coerceAtMost((bounds.height - padOuter * 2f).coerceAtLeast(0f))
        val pillLeft = bounds.left + padOuter
        val pillTop = bounds.top + padOuter
        drawRect(
            color = LockedInColors.TranslucentBlue900,
            topLeft = Offset(pillLeft, pillTop),
            size = Size(pillW, pillH)
        )
        drawText(
            textLayoutResult = label,
            color = curveColor,
            topLeft = Offset(pillLeft + padH, pillTop + padV)
        )
    }
}

@Composable
fun InteractiveFunctionPlotterDialog(
    initialExpression: String = "sin(x)",
    onInsertPlot: (expression: String) -> Unit,
    onDismiss: () -> Unit
) {
    var expression by remember { mutableStateOf(initialExpression) }
    var xRange by remember { mutableFloatStateOf(8f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    val textMeasurer = rememberTextMeasurer()
    val isValid = remember(expression) { MathExpressionEvaluator.isValid(expression) }
    val presets = remember { listOf("sin(x)", "x^2 - 4", "exp(-x^2)", "ln(abs(x)+1)", "cos(2*x)/2") }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLockedInPalette.current.surface,
        title = {
            Text(stringResource(R.string.math_function_plotter), color = TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = expression,
                    onValueChange = { expression = it },
                    label = { Text("y = f(x)") },
                    singleLine = true,
                    isError = !isValid,
                    supportingText = {
                        Text(
                            if (isValid) "Pinch to zoom, drag to pan" else "Supports + - * / ^, sin, cos, tan, sqrt, abs, ln, exp",
                            color = if (isValid) TextMuted else LockedInColors.Rose400Alt,
                            style = LockedInTypography.labelSmall)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (expression == preset) LocalLockedInPalette.current.primary.copy(alpha = 0.25f) else SlateElevated)
                                .border(
                                    1.dp,
                                    if (expression == preset) LocalLockedInPalette.current.primary else SlateBorder,
                                    RoundedCornerShape(Dimens.radiusSm)
                                )
                                .clickable {
                                    expression = preset
                                    xRange = 8f
                                    panX = 0f
                                    panY = 0f
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (expression == preset) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright else TextSecondary
                            )
                        }
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(ObsidianBg)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val prevRange = xRange
                                xRange = (xRange / zoom).coerceIn(1f, 50f)
                                val scale = prevRange * 2f / size.width.coerceAtLeast(1)
                                panX -= pan.x * scale
                                panY += pan.y * scale
                            }
                        }
                ) {
                    drawFunctionPlotToCanvas(
                        drawScope = this,
                        textMeasurer = textMeasurer,
                        bounds = Rect(0f, 0f, size.width, size.height),
                        expression = expression,
                        curveColor = LockedInColors.CyberObsidianAccent,
                        xRange = xRange,
                        panX = panX,
                        panY = panY
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onInsertPlot(expression.trim()) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary)
            ) {
                Text(stringResource(R.string.math_insert_slide))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.nb_cancel), color = TextSecondary)
            }
        }
    )
}
