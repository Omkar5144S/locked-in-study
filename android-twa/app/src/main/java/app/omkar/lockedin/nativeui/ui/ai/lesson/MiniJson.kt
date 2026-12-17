package app.omkar.lockedin.nativeui.ui.ai.lesson

/**
 * Bounded, dependency-free JSON reader/writer used by lesson + mastery schemas.
 * No reflection, no eval, no org.json (its android.jar stub throws in JVM tests).
 */
object MiniJson {
    private const val MAX_INPUT_CHARS = 512_000
    private const val MAX_DEPTH = 24

    fun parse(raw: String): Any? {
        if (raw.isEmpty() || raw.length > MAX_INPUT_CHARS) return null
        val p = Parser(raw)
        val value = p.value(0) ?: return null
        p.skipWs()
        return if (p.pos == p.src.length) value else null
    }

    fun obj(value: Any?): Map<String, Any?>? = (value as? Map<*, *>)?.let { map ->
        LinkedHashMap<String, Any?>().also { out ->
            map.forEach { (k, v) -> out[k.toString()] = v }
        }
    }

    fun arr(value: Any?): List<Any?>? = (value as? List<*>)?.toList()

    fun str(value: Any?): String? = when (value) {
        is String -> value
        else -> null
    }

    fun num(value: Any?): Double? = when (value) {
        is Number -> value.toDouble()
        is String -> value.toDoubleOrNull()
        else -> null
    }

    fun bool(value: Any?): Boolean? = when (value) {
        is Boolean -> value
        is String -> when (value.lowercase()) {
            "true" -> true
            "false" -> false
            else -> null
        }
        else -> null
    }

    fun text(value: Any?, fallback: String = ""): String = str(value) ?: fallback

    fun number(value: Any?, fallback: Double = 0.0): Double = num(value) ?: fallback

    fun stringify(value: Any?): String {
        val sb = StringBuilder()
        write(value, sb)
        return sb.toString()
    }

    private fun write(value: Any?, sb: StringBuilder) {
        when (value) {
            null -> sb.append("null")
            is String -> quote(value, sb)
            is Boolean, is Number -> sb.append(value.toString())
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                value.forEach { (k, v) ->
                    if (!first) sb.append(',')
                    first = false
                    quote(k.toString(), sb)
                    sb.append(':')
                    write(v, sb)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                var first = true
                value.forEach { v ->
                    if (!first) sb.append(',')
                    first = false
                    write(v, sb)
                }
                sb.append(']')
            }
            else -> sb.append("null")
        }
    }

    private fun quote(s: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u")
                    sb.append(ch.code.toString(16).padStart(4, '0'))
                } else sb.append(ch)
            }
        }
        sb.append('"')
    }

    private class Parser(val src: String) {
        var pos = 0
            private set

        fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun value(depth: Int): Any? {
            if (depth > MAX_DEPTH) return null
            skipWs()
            if (pos >= src.length) return null
            return when (src[pos]) {
                '{' -> obj(depth + 1)
                '[' -> array(depth + 1)
                '"' -> string()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> number()
            }
        }

        private fun literal(word: String, result: Any?): Any? {
            if (pos + word.length > src.length || src.substring(pos, pos + word.length) != word) return null
            pos += word.length
            return result
        }

        private fun obj(depth: Int): Map<String, Any?>? {
            pos++ // {
            val out = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < src.length && src[pos] == '}') { pos++; return out }
            while (pos < src.length) {
                skipWs()
                val key = string() ?: return null
                skipWs()
                if (pos >= src.length || src[pos] != ':') return null
                pos++
                val v = value(depth)
                out[key] = v
                skipWs()
                if (pos >= src.length) return null
                if (src[pos] == ',') { pos++; continue }
                if (src[pos] == '}') { pos++; return out }
                return null
            }
            return null
        }

        private fun array(depth: Int): List<Any?>? {
            pos++ // [
            val out = ArrayList<Any?>()
            skipWs()
            if (pos < src.length && src[pos] == ']') { pos++; return out }
            while (pos < src.length) {
                out.add(value(depth))
                skipWs()
                if (pos >= src.length) return null
                if (src[pos] == ',') { pos++; continue }
                if (src[pos] == ']') { pos++; return out }
                return null
            }
            return null
        }

        private fun string(): String? {
            if (pos >= src.length || src[pos] != '"') return null
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    if (pos >= src.length) return null
                    when (val esc = src[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            if (pos + 4 > src.length) return null
                            val hex = src.substring(pos, pos + 4)
                            val code = hex.toIntOrNull(16) ?: return null
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> return null
                    }
                } else sb.append(ch)
            }
            return null
        }

        private fun number(): Double? {
            val start = pos
            if (pos < src.length && (src[pos] == '-' || src[pos] == '+')) pos++
            var digits = 0
            while (pos < src.length && src[pos].isDigit()) { pos++; digits++ }
            if (pos < src.length && src[pos] == '.') {
                pos++
                while (pos < src.length && src[pos].isDigit()) { pos++; digits++ }
            }
            if (digits == 0) return null
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                val expMark = pos
                pos++
                if (pos < src.length && (src[pos] == '-' || src[pos] == '+')) pos++
                var expDigits = 0
                while (pos < src.length && src[pos].isDigit()) { pos++; expDigits++ }
                if (expDigits == 0) pos = expMark
            }
            return src.substring(start, pos).toDoubleOrNull()
        }
    }
}
