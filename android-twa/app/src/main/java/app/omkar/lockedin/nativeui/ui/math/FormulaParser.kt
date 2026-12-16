package app.omkar.lockedin.nativeui.ui.math

sealed interface FormulaNode {
    data class Row(val items: List<FormulaNode>) : FormulaNode
    data class Text(val value: String, val italic: Boolean = false) : FormulaNode
    data class Fraction(val num: FormulaNode, val den: FormulaNode) : FormulaNode
    data class Sqrt(val radicand: FormulaNode, val index: FormulaNode? = null) : FormulaNode
    data class Script(
        val base: FormulaNode,
        val sup: FormulaNode? = null,
        val sub: FormulaNode? = null
    ) : FormulaNode
    data class BigOp(
        val symbol: String,
        val lower: FormulaNode? = null,
        val upper: FormulaNode? = null
    ) : FormulaNode
    data class Vector(val inner: FormulaNode) : FormulaNode
    data class Matrix(
        val rows: List<List<FormulaNode>>,
        val leftDelim: String = "[",
        val rightDelim: String = "]"
    ) : FormulaNode
    data class Chem(val items: List<FormulaNode>) : FormulaNode
}

sealed interface TextOrFormulaSegment {
    data class Plain(val text: String) : TextOrFormulaSegment
    data class Formula(val latex: String, val isDisplay: Boolean) : TextOrFormulaSegment
}

/**
 * Pure-Kotlin offline LaTeX math & `\ce{...}` chemistry parser with bounded recursion depth
 * and literal source fallback on unknown commands.
 */
object FormulaParser {
    private const val MAX_DEPTH = 24

    private val GREEK_AND_SYMBOLS = mapOf(
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
        "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
        "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "pi" to "π", "rho" to "ρ", "sigma" to "σ", "tau" to "τ",
        "upsilon" to "υ", "phi" to "φ", "varphi" to "φ", "chi" to "χ",
        "psi" to "ψ", "omega" to "ω",
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
        "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Phi" to "Φ",
        "Psi" to "Ψ", "Omega" to "Ω",
        "rightarrow" to "→", "to" to "→", "leftarrow" to "←",
        "leftrightarrow" to "↔", "rightleftharpoons" to "⇌",
        "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
        "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
        "times" to "×", "cdot" to "·", "div" to "÷", "pm" to "±", "mp" to "∓",
        "infty" to "∞", "partial" to "∂", "nabla" to "∇",
        "degree" to "°", "circ" to "°", "angle" to "∠", "perp" to "⊥", "parallel" to "∥",
        "sin" to "sin", "cos" to "cos", "tan" to "tan", "cot" to "cot",
        "sec" to "sec", "csc" to "csc", "log" to "log", "ln" to "ln", "exp" to "exp",
        "quad" to "  ", "qquad" to "    ", "," to " ", ";" to " ", ":" to " "
    )

    fun parse(input: String): FormulaNode {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return FormulaNode.Text("")
        val parser = Cursor(trimmed)
        return parser.parseSequence(stopChars = emptySet(), depth = 0)
    }

    fun splitTextAndFormulas(input: String): List<TextOrFormulaSegment> {
        val result = mutableListOf<TextOrFormulaSegment>()
        var i = 0
        val buf = StringBuilder()

        fun flushPlain() {
            if (buf.isNotEmpty()) {
                result.add(TextOrFormulaSegment.Plain(buf.toString()))
                buf.setLength(0)
            }
        }

        while (i < input.length) {
            when {
                input.startsWith("$$", i) -> {
                    val end = input.indexOf("$$", i + 2)
                    if (end > i + 2) {
                        flushPlain()
                        result.add(TextOrFormulaSegment.Formula(input.substring(i + 2, end).trim(), isDisplay = true))
                        i = end + 2
                        continue
                    }
                }
                input.startsWith("\\[", i) -> {
                    val end = input.indexOf("\\]", i + 2)
                    if (end > i + 2) {
                        flushPlain()
                        result.add(TextOrFormulaSegment.Formula(input.substring(i + 2, end).trim(), isDisplay = true))
                        i = end + 2
                        continue
                    }
                }
                input.startsWith("\\(", i) -> {
                    val end = input.indexOf("\\)", i + 2)
                    if (end > i + 2) {
                        flushPlain()
                        result.add(TextOrFormulaSegment.Formula(input.substring(i + 2, end).trim(), isDisplay = false))
                        i = end + 2
                        continue
                    }
                }
                input[i] == '$' -> {
                    val end = input.indexOf('$', i + 1)
                    if (end > i + 1 && !input.substring(i + 1, end).contains('\n')) {
                        flushPlain()
                        result.add(TextOrFormulaSegment.Formula(input.substring(i + 1, end).trim(), isDisplay = false))
                        i = end + 1
                        continue
                    }
                }
                input.startsWith("\\ce{", i) -> {
                    val end = findMatchingBrace(input, i + 3)
                    if (end > i + 3) {
                        flushPlain()
                        result.add(TextOrFormulaSegment.Formula(input.substring(i, end + 1), isDisplay = false))
                        i = end + 1
                        continue
                    }
                }
            }
            buf.append(input[i])
            i++
        }
        flushPlain()
        return result
    }

    private fun findMatchingBrace(text: String, openBraceIdx: Int): Int {
        var depth = 0
        for (idx in openBraceIdx until text.length) {
            when (text[idx]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return idx
                }
            }
        }
        return -1
    }

    private class Cursor(private val src: String) {
        var pos = 0

        fun skipSpaces() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun parseSequence(stopChars: Set<Char>, depth: Int): FormulaNode {
            if (depth > MAX_DEPTH) return FormulaNode.Text(src.substring(pos))
            val items = mutableListOf<FormulaNode>()
            while (pos < src.length) {
                val c = src[pos]
                if (c in stopChars) break
                if (c == '&' || src.startsWith("\\\\", pos)) break
                if (c.isWhitespace()) {
                    pos++
                    continue
                }
                items.add(parseScriptedAtom(depth))
            }
            return when (items.size) {
                0 -> FormulaNode.Text("")
                1 -> items[0]
                else -> FormulaNode.Row(items)
            }
        }

        private fun parseScriptedAtom(depth: Int): FormulaNode {
            var base = parseAtom(depth)
            var sup: FormulaNode? = null
            var sub: FormulaNode? = null
            while (pos < src.length) {
                skipSpaces()
                if (pos >= src.length) break
                when (src[pos]) {
                    '^' -> {
                        pos++
                        sup = parseGroupOrSingle(depth + 1)
                    }
                    '_' -> {
                        pos++
                        sub = parseGroupOrSingle(depth + 1)
                    }
                    else -> break
                }
            }
            if (sup != null || sub != null) {
                base = if (base is FormulaNode.BigOp) {
                    base.copy(
                        lower = sub ?: base.lower,
                        upper = sup ?: base.upper
                    )
                } else {
                    FormulaNode.Script(base = base, sup = sup, sub = sub)
                }
            }
            return base
        }

        private fun parseGroupOrSingle(depth: Int): FormulaNode {
            skipSpaces()
            if (pos >= src.length) return FormulaNode.Text("")
            return if (src[pos] == '{') {
                pos++
                val inner = parseSequence(stopChars = setOf('}'), depth = depth + 1)
                if (pos < src.length && src[pos] == '}') pos++
                inner
            } else {
                parseAtom(depth + 1)
            }
        }

        private fun parseAtom(depth: Int): FormulaNode {
            if (pos >= src.length || depth > MAX_DEPTH) return FormulaNode.Text("")
            val c = src[pos]
            return when (c) {
                '{' -> {
                    pos++
                    val inner = parseSequence(stopChars = setOf('}'), depth = depth + 1)
                    if (pos < src.length && src[pos] == '}') pos++
                    inner
                }
                '\\' -> parseCommand(depth)
                else -> {
                    pos++
                    FormulaNode.Text(c.toString(), italic = c.isLetter())
                }
            }
        }

        private fun parseCommand(depth: Int): FormulaNode {
            pos++ // skip '\'
            if (pos >= src.length) return FormulaNode.Text("\\")
            val first = src[pos]
            if (!first.isLetter()) {
                pos++
                val mapped = GREEK_AND_SYMBOLS[first.toString()]
                return FormulaNode.Text(mapped ?: "\\$first")
            }
            val start = pos
            while (pos < src.length && src[pos].isLetter()) pos++
            val cmd = src.substring(start, pos)
            return when (cmd) {
                "frac", "dfrac", "tfrac" -> {
                    val num = parseGroupOrSingle(depth + 1)
                    val den = parseGroupOrSingle(depth + 1)
                    FormulaNode.Fraction(num, den)
                }
                "sqrt" -> {
                    skipSpaces()
                    var index: FormulaNode? = null
                    if (pos < src.length && src[pos] == '[') {
                        pos++
                        index = parseSequence(stopChars = setOf(']'), depth = depth + 1)
                        if (pos < src.length && src[pos] == ']') pos++
                    }
                    val rad = parseGroupOrSingle(depth + 1)
                    FormulaNode.Sqrt(rad, index)
                }
                "vec" -> FormulaNode.Vector(parseGroupOrSingle(depth + 1))
                "int" -> FormulaNode.BigOp("∫")
                "sum" -> FormulaNode.BigOp("∑")
                "prod" -> FormulaNode.BigOp("∏")
                "lim" -> FormulaNode.BigOp("lim")
                "ce" -> {
                    skipSpaces()
                    if (pos < src.length && src[pos] == '{') {
                        pos++
                        val rawChem = readRawUntilClosingBrace()
                        parseChemExpression(rawChem)
                    } else {
                        FormulaNode.Text("\\ce")
                    }
                }
                "begin" -> parseEnvironment(depth)
                "left", "right" -> {
                    skipSpaces()
                    if (pos < src.length) {
                        val delim = src[pos++]
                        if (delim == '.') FormulaNode.Text("") else FormulaNode.Text(delim.toString())
                    } else FormulaNode.Text("")
                }
                "text", "mathrm", "mathbf" -> {
                    val inner = parseGroupOrSingle(depth + 1)
                    inner
                }
                else -> {
                    val sym = GREEK_AND_SYMBOLS[cmd]
                    FormulaNode.Text(sym ?: "\\$cmd")
                }
            }
        }

        private fun parseEnvironment(depth: Int): FormulaNode {
            skipSpaces()
            if (pos >= src.length || src[pos] != '{') return FormulaNode.Text("\\begin")
            pos++
            val envName = readRawUntilClosingBrace().trim()
            val endTag = "\\end{$envName}"
            val endIdx = src.indexOf(endTag, pos)
            if (endIdx < 0) return FormulaNode.Text("\\begin{$envName}")
            val body = src.substring(pos, endIdx)
            pos = endIdx + endTag.length

            val (leftDelim, rightDelim) = when (envName) {
                "bmatrix" -> "[" to "]"
                "pmatrix" -> "(" to ")"
                "vmatrix" -> "|" to "|"
                "Bmatrix" -> "{" to "}"
                else -> "" to ""
            }
            val rawRows = body.split("\\\\")
            val rows = rawRows.map { rawRow ->
                rawRow.split("&").map { cell ->
                    Cursor(cell.trim()).parseSequence(emptySet(), depth + 1)
                }
            }
            return FormulaNode.Matrix(rows, leftDelim, rightDelim)
        }

        private fun readRawUntilClosingBrace(): String {
            var braceDepth = 1
            val sb = StringBuilder()
            while (pos < src.length && braceDepth > 0) {
                val c = src[pos++]
                when (c) {
                    '{' -> {
                        braceDepth++
                        sb.append(c)
                    }
                    '}' -> {
                        braceDepth--
                        if (braceDepth > 0) sb.append(c)
                    }
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseChemExpression(raw: String): FormulaNode.Chem {
            val items = mutableListOf<FormulaNode>()
            var i = 0
            while (i < raw.length) {
                val c = raw[i]
                when {
                    raw.startsWith("<=>", i) -> {
                        items.add(FormulaNode.Text(" ⇌ "))
                        i += 3
                    }
                    raw.startsWith("->", i) -> {
                        items.add(FormulaNode.Text(" → "))
                        i += 2
                    }
                    raw.startsWith("<-", i) -> {
                        items.add(FormulaNode.Text(" ← "))
                        i += 2
                    }
                    c == '^' -> {
                        i++
                        val sb = StringBuilder()
                        if (i < raw.length && raw[i] == '{') {
                            i++
                            while (i < raw.length && raw[i] != '}') sb.append(raw[i++])
                            if (i < raw.length && raw[i] == '}') i++
                        } else {
                            while (i < raw.length && (raw[i].isDigit() || raw[i] == '+' || raw[i] == '-')) {
                                sb.append(raw[i++])
                            }
                        }
                        val base = items.removeLastOrNull() ?: FormulaNode.Text("")
                        items.add(FormulaNode.Script(base = base, sup = FormulaNode.Text(sb.toString())))
                    }
                    c.isDigit() && items.isNotEmpty() && items.last() !is FormulaNode.Text ||
                        (c.isDigit() && items.lastOrNull()?.let { it is FormulaNode.Text && it.value.lastOrNull()?.let { ch -> ch.isLetter() || ch == ')' || ch == ']' } == true } == true) -> {
                        val sb = StringBuilder()
                        while (i < raw.length && raw[i].isDigit()) sb.append(raw[i++])
                        val base = items.removeAt(items.lastIndex)
                        items.add(FormulaNode.Script(base = base, sub = FormulaNode.Text(sb.toString())))
                    }
                    c == '+' || c == '-' -> {
                        if (i > 0 && raw[i - 1].isWhitespace()) {
                            items.add(FormulaNode.Text(" $c "))
                        } else {
                            items.add(FormulaNode.Text(c.toString()))
                        }
                        i++
                    }
                    else -> {
                        items.add(FormulaNode.Text(c.toString()))
                        i++
                    }
                }
            }
            return FormulaNode.Chem(items)
        }
    }
}
