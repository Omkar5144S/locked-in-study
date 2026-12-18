package app.omkar.lockedin.data.db

import androidx.room.TypeConverter

/**
 * Room converters for String lists.
 *
 * Delimiter: `,` (comma). Escape rule: a literal backslash is encoded as `\\`
 * and a literal comma as `\,`, so any note text round-trips intact. Null or
 * empty stored text decodes to an empty list; null/empty lists encode as "".
 */
class Converters {

    @TypeConverter
    fun fromStringList(value: List<String>?): String {
        if (value.isNullOrEmpty()) return ""
        return value.joinToString(",") { raw ->
            buildString(raw.length) {
                for (ch in raw) {
                    when (ch) {
                        '\\' -> append("\\\\")
                        ',' -> append("\\,")
                        else -> append(ch)
                    }
                }
            }
        }
    }

    @TypeConverter
    fun toStringList(value: String?): List<String> {
        if (value.isNullOrEmpty()) return emptyList()
        val result = ArrayList<String>()
        val current = StringBuilder()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            when {
                ch == '\\' && i + 1 < value.length -> {
                    current.append(value[i + 1])
                    i += 2
                }
                ch == ',' -> {
                    result.add(current.toString())
                    current.setLength(0)
                    i += 1
                }
                else -> {
                    current.append(ch)
                    i += 1
                }
            }
        }
        result.add(current.toString())
        return result
    }
}
