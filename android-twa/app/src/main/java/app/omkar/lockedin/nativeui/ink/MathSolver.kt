package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.DigitalInkAndShapeHelper
import app.omkar.lockedin.nativeui.ui.rooms.InkPoint
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Self-contained shunting-yard math expression evaluator for Notebook Engine.
 * Supports: + - * / ^ ( ), sqrt(...), pi / π, percentages (%).
 * Zero external dependencies.
 */
object MathSolver {
    private sealed class Token {
        data class Number(val value: Double) : Token()
        data class Op(val symbol: Char) : Token()
        data object FuncSqrt : Token()
        data object LParen : Token()
        data object RParen : Token()
        data object Percent : Token()
    }

    /**
     * Checks if recognized text ends with `=` or `?` and evaluates the preceding expression.
     */
    fun solveEquationText(recognizedText: String): String? {
        val trimmed = recognizedText.trim()
        if (!trimmed.endsWith("=") && !trimmed.endsWith("?")) return null
        val expr = trimmed.dropLast(1).trim()
        if (expr.isEmpty()) return null
        return evaluateExpression(expr)
    }

    /**
     * Convenience wrapper that bridges [InkPointSample]s into the existing
     * [DigitalInkAndShapeHelper] ML Kit Digital Ink recognizer.
     */
    fun solveIfEquationAsync(
        points: List<InkPointSample>,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        onResult: (String?) -> Unit
    ) {
        if (points.size < 2 || canvasWidthPx <= 0f || canvasHeightPx <= 0f) {
            onResult(null)
            return
        }
        val normPoints = points.map {
            NormalizedPoint(
                x = (it.x / canvasWidthPx).coerceIn(0f, 1f),
                y = (it.y / canvasHeightPx).coerceIn(0f, 1f)
            )
        }
        val inkPoints = points.map {
            InkPoint(
                x = (it.x / canvasWidthPx).coerceIn(0f, 1f),
                y = (it.y / canvasHeightPx).coerceIn(0f, 1f),
                pressure = it.pressure,
                timeMs = it.timeMs
            )
        }
        val stroke = SharedStroke(
            id = "math_candidate",
            colorArgb = 0xFFFFFFFFL,
            thickness = 3f,
            points = normPoints,
            authorUid = "local",
            shape = "freehand",
            rawPoints = inkPoints
        )
        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
            strokes = listOf(stroke),
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            onStatus = { },
            onRecognized = { text, _, _ ->
                onResult(solveEquationText(text))
            }
        )
    }

    /**
     * Evaluates an arithmetic expression string using shunting-yard -> RPN evaluation.
     * Returns formatted result string (max 2 decimal places when fractional), or null on failure.
     */
    fun evaluateExpression(expr: String): String? {
        val cleaned = normalizeExpression(expr) ?: return null
        val tokens = tokenize(cleaned) ?: return null
        if (tokens.isEmpty()) return null
        val rpn = toRpn(tokens) ?: return null
        val value = evalRpn(rpn) ?: return null
        if (value.isNaN() || value.isInfinite()) return null
        return formatResult(value)
    }

    private fun normalizeExpression(raw: String): String? {
        var s = raw.trim()
        if (s.endsWith("=") || s.endsWith("?")) {
            s = s.dropLast(1).trim()
        }
        if (s.isEmpty()) return null
        return s
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("²", "^2")
            .replace("³", "^3")
            .replace("√", "sqrt")
            .replace("π", "pi")
            .replace(",", "")
            .replace(Regex("(?<=\\d)\\("), "*(")
            .lowercase(Locale.ROOT)
    }

    private fun tokenize(input: String): List<Token>? {
        val tokens = ArrayList<Token>()
        var i = 0
        val n = input.length
        while (i < n) {
            val ch = input[i]
            when {
                ch.isWhitespace() -> i++
                ch.isDigit() || ch == '.' -> {
                    val start = i
                    var seenDot = false
                    while (i < n && (input[i].isDigit() || input[i] == '.')) {
                        if (input[i] == '.') {
                            if (seenDot) return null
                            seenDot = true
                        }
                        i++
                    }
                    val numStr = input.substring(start, i)
                    val value = numStr.toDoubleOrNull() ?: return null
                    tokens.add(Token.Number(value))
                }
                ch == '(' -> {
                    tokens.add(Token.LParen)
                    i++
                }
                ch == ')' -> {
                    tokens.add(Token.RParen)
                    i++
                }
                ch == '%' -> {
                    tokens.add(Token.Percent)
                    i++
                }
                ch == '+' || ch == '*' || ch == '/' || ch == '^' -> {
                    tokens.add(Token.Op(ch))
                    i++
                }
                ch == '-' -> {
                    val prev = tokens.lastOrNull()
                    val isUnary = prev == null || prev is Token.Op || prev is Token.LParen || prev is Token.FuncSqrt
                    if (isUnary) {
                        tokens.add(Token.Number(0.0))
                    }
                    tokens.add(Token.Op('-'))
                    i++
                }
                ch.isLetter() -> {
                    val start = i
                    while (i < n && input[i].isLetter()) i++
                    when (val ident = input.substring(start, i)) {
                        "sqrt" -> tokens.add(Token.FuncSqrt)
                        "pi" -> tokens.add(Token.Number(PI))
                        else -> return null
                    }
                }
                else -> return null
            }
        }
        return tokens
    }

    private fun precedence(op: Char): Int = when (op) {
        '+', '-' -> 1
        '*', '/' -> 2
        '^' -> 3
        else -> 0
    }

    private fun isRightAssociative(op: Char): Boolean = op == '^'

    private fun toRpn(tokens: List<Token>): List<Token>? {
        val output = ArrayList<Token>()
        val ops = ArrayDeque<Token>()
        for (token in tokens) {
            when (token) {
                is Token.Number -> output.add(token)
                Token.Percent -> output.add(token)
                Token.FuncSqrt -> ops.push(token)
                is Token.Op -> {
                    while (ops.isNotEmpty()) {
                        val top = ops.peek()
                        if (top is Token.FuncSqrt) {
                            output.add(ops.pop())
                        } else if (top is Token.Op) {
                            val higher = precedence(top.symbol) > precedence(token.symbol)
                            val equalLeft = precedence(top.symbol) == precedence(token.symbol) && !isRightAssociative(token.symbol)
                            if (higher || equalLeft) {
                                output.add(ops.pop())
                            } else break
                        } else break
                    }
                    ops.push(token)
                }
                Token.LParen -> ops.push(token)
                Token.RParen -> {
                    var foundLeft = false
                    while (ops.isNotEmpty()) {
                        val top = ops.pop()
                        if (top is Token.LParen) {
                            foundLeft = true
                            break
                        }
                        output.add(top)
                    }
                    if (!foundLeft) return null
                    if (ops.isNotEmpty() && ops.peek() is Token.FuncSqrt) {
                        output.add(ops.pop())
                    }
                }
            }
        }
        while (ops.isNotEmpty()) {
            val top = ops.pop()
            if (top is Token.LParen || top is Token.RParen) return null
            output.add(top)
        }
        return output
    }

    private fun evalRpn(rpn: List<Token>): Double? {
        val stack = ArrayDeque<Double>()
        for (token in rpn) {
            when (token) {
                is Token.Number -> stack.push(token.value)
                Token.Percent -> {
                    if (stack.isEmpty()) return null
                    stack.push(stack.pop() / 100.0)
                }
                Token.FuncSqrt -> {
                    if (stack.isEmpty()) return null
                    val v = stack.pop()
                    if (v < 0.0) return null
                    stack.push(sqrt(v))
                }
                is Token.Op -> {
                    if (stack.size < 2) return null
                    val b = stack.pop()
                    val a = stack.pop()
                    val res = when (token.symbol) {
                        '+' -> a + b
                        '-' -> a - b
                        '*' -> a * b
                        '/' -> {
                            if (b == 0.0) return null
                            a / b
                        }
                        '^' -> a.pow(b)
                        else -> return null
                    }
                    stack.push(res)
                }
                Token.LParen, Token.RParen -> return null
            }
        }
        return if (stack.size == 1) stack.pop() else null
    }

    private fun formatResult(value: Double): String {
        val roundedInt = value.toLong()
        return if (abs(value - roundedInt.toDouble()) < 1e-9) {
            roundedInt.toString()
        } else {
            val formatted = String.format(Locale.US, "%.2f", value)
            formatted.trimEnd('0').trimEnd('.')
        }
    }
}
