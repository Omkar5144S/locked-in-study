package app.omkar.lockedin.nativeui.ui.ai.lesson

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Allowlist-only expression evaluator. No eval/JS/reflection. */
object SafePlotExpression {
    private const val MAX_CHARS = 64
    private const val MAX_TOKENS = 48
    private const val MAX_DEPTH = 12
    private val FUNCTIONS = setOf("sin", "cos", "tan", "sqrt", "abs", "ln", "log", "exp")

    fun compile(raw: String): CompiledExpr? {
        val src = raw.trim().lowercase().replace(Regex("\\s+"), "")
        if (src.isEmpty() || src.length > MAX_CHARS) return null
        val tokens = tokenize(src) ?: return null
        if (tokens.size > MAX_TOKENS) return null
        val rpn = toRpn(tokens) ?: return null
        return CompiledExpr(rpn)
    }

    /** n clamped 16..96; invalid samples are null so callers can break the polyline. */
    fun sample(expr: CompiledExpr, xMin: Float, xMax: Float, samples: Int): List<Float?> {
        if (!xMin.isFinite() || !xMax.isFinite() || xMax <= xMin) return emptyList()
        val n = samples.coerceIn(16, LessonCanvasBounds.MAX_PLOT_SAMPLES)
        return (0..n).map { i ->
            val x = xMin + (xMax - xMin) * (i.toFloat() / n.toFloat())
            expr.eval(x)?.takeIf { it.isFinite() && abs(it) <= 1e6f }
        }
    }

    internal sealed class Token {
        data class Num(val value: Float) : Token()
        object Var : Token()
        data class Const(val value: Float) : Token()
        data class Func(val name: String) : Token()
        data class Op(val ch: Char) : Token()
        data class Unary(val ch: Char) : Token()
        object LParen : Token()
        object RParen : Token()
    }

    private fun tokenize(src: String): List<Token>? {
        val out = ArrayList<Token>()
        var i = 0
        var expectOperand = true
        while (i < src.length) {
            val ch = src[i]
            when {
                ch.isDigit() || (ch == '.' && i + 1 < src.length && src[i + 1].isDigit()) -> {
                    val start = i
                    var dots = 0
                    while (i < src.length && (src[i].isDigit() || src[i] == '.')) {
                        if (src[i] == '.') {
                            dots++
                            if (dots > 1) return null
                        }
                        i++
                    }
                    val v = src.substring(start, i).toFloatOrNull() ?: return null
                    if (!v.isFinite()) return null
                    out.add(Token.Num(v))
                    expectOperand = false
                }
                ch.isLetter() -> {
                    val start = i
                    while (i < src.length && src[i].isLetter()) i++
                    val word = src.substring(start, i)
                    if (!expectOperand) return null
                    when (word) {
                        "x", "t" -> out.add(Token.Var)
                        "pi" -> out.add(Token.Const(Math.PI.toFloat()))
                        "e" -> out.add(Token.Const(kotlin.math.E.toFloat()))
                        in FUNCTIONS -> out.add(Token.Func(word))
                        else -> return null
                    }
                    expectOperand = word in FUNCTIONS
                }
                ch == '+' || ch == '-' -> {
                    if (expectOperand) out.add(Token.Unary(ch)) else out.add(Token.Op(ch))
                    i++
                    expectOperand = true
                }
                ch == '*' || ch == '/' || ch == '^' -> {
                    if (expectOperand) return null
                    out.add(Token.Op(ch))
                    i++
                    expectOperand = true
                }
                ch == '(' -> {
                    if (!expectOperand) return null
                    out.add(Token.LParen)
                    i++
                    expectOperand = true
                }
                ch == ')' -> {
                    if (expectOperand) return null
                    out.add(Token.RParen)
                    i++
                    expectOperand = false
                }
                else -> return null // commas, semicolons, property access, underscores, etc.
            }
            if (out.size > MAX_TOKENS) return null
        }
        if (expectOperand) return null
        return out
    }

    private fun precedence(t: Token): Int = when (t) {
        is Token.Op -> when (t.ch) {
            '+' , '-' -> 1
            '*', '/' -> 2
            '^' -> 4
            else -> -1
        }
        is Token.Unary -> 3
        else -> -1
    }

    private fun toRpn(tokens: List<Token>): List<Token>? {
        val output = ArrayList<Token>()
        val stack = ArrayDeque<Token>()
        var depth = 0
        tokens.forEach { t ->
            when (t) {
                is Token.Num, is Token.Var, is Token.Const -> output.add(t)
                is Token.Func -> stack.addLast(t)
                is Token.Unary -> {
                    while (stack.isNotEmpty() && stack.last() is Token.Unary) output.add(stack.removeLast())
                    stack.addLast(t)
                }
                is Token.Op -> {
                    val p = precedence(t)
                    while (stack.isNotEmpty()) {
                        val top = stack.last()
                        val tp = precedence(top)
                        if (tp < 0) break
                        val leftAssoc = t.ch != '^'
                        if (tp > p || (tp == p && leftAssoc)) output.add(stack.removeLast()) else break
                    }
                    stack.addLast(t)
                }
                is Token.LParen -> {
                    depth++
                    if (depth > MAX_DEPTH) return null
                    stack.addLast(t)
                }
                is Token.RParen -> {
                    depth--
                    if (depth < 0) return null
                    var found = false
                    while (stack.isNotEmpty()) {
                        val top = stack.removeLast()
                        if (top is Token.LParen) { found = true; break }
                        output.add(top)
                    }
                    if (!found) return null
                    if (stack.isNotEmpty() && stack.last() is Token.Func) output.add(stack.removeLast())
                }
            }
            if (stack.size > MAX_TOKENS) return null
        }
        while (stack.isNotEmpty()) {
            val t = stack.removeLast()
            if (t is Token.LParen) return null
            output.add(t)
        }
        return output
    }

    internal fun evalRpn(rpn: List<Token>, x: Float): Float? {
        val stack = ArrayDeque<Float>()
        fun pop(): Float? = if (stack.isEmpty()) null else stack.removeLast()
        for (t in rpn) {
            when (t) {
                is Token.Num -> stack.addLast(t.value)
                is Token.Var -> stack.addLast(x)
                is Token.Const -> stack.addLast(t.value)
                is Token.Unary -> {
                    val a = pop() ?: return null
                    stack.addLast(if (t.ch == '-') -a else a)
                }
                is Token.Func -> {
                    val a = pop() ?: return null
                    val v = when (t.name) {
                        "sin" -> sin(a)
                        "cos" -> cos(a)
                        "tan" -> tan(a)
                        "sqrt" -> if (a < 0f) return null else sqrt(a)
                        "abs" -> abs(a)
                        "ln" -> if (a <= 0f) return null else ln(a)
                        "log" -> if (a <= 0f) return null else log10(a)
                        "exp" -> exp(a)
                        else -> return null
                    }.toFloat()
                    if (!v.isFinite()) return null
                    stack.addLast(v)
                }
                is Token.Op -> {
                    val b = pop() ?: return null
                    val a = pop() ?: return null
                    val v = when (t.ch) {
                        '+' -> a + b
                        '-' -> a - b
                        '*' -> a * b
                        '/' -> if (b == 0f || abs(b) < 1e-9f) return null else a / b
                        '^' -> {
                            if (a < 0f && b != b.toInt().toFloat()) return null
                            if (abs(b) > 6f && b != b.toInt().toFloat()) return null
                            a.toDouble().pow(b.toDouble()).toFloat()
                        }
                        else -> return null
                    }
                    if (!v.isFinite() || abs(v) > 1e12f) return null
                    stack.addLast(v)
                }
                is Token.LParen, is Token.RParen -> return null
            }
        }
        return if (stack.size == 1) stack.removeLast() else null
    }
}

class CompiledExpr internal constructor(private val rpn: List<SafePlotExpression.Token>) {
    fun eval(x: Float): Float? = SafePlotExpression.evalRpn(rpn, x)
}
