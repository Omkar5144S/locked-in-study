package app.omkar.lockedin.nativeui.data

/**
 * Milestone G14: Bulk Import / Export.
 * Supports Quizlet-style CSV import/export, LockedIn JSON deck import, and Anki .apkg format detection.
 */
object BulkImportExportLogic {

    enum class Format { CSV, LOCKEDIN_JSON, ANKI_APKG, UNKNOWN }

    data class CardRow(val front: String, val back: String, val subject: String = "General")

    fun detectFormat(fileName: String, contentPreview: String = ""): Format {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".apkg") -> Format.ANKI_APKG
            lower.endsWith(".json") || contentPreview.trimStart().startsWith("{") -> Format.LOCKEDIN_JSON
            lower.endsWith(".csv") || lower.endsWith(".tsv") || contentPreview.contains(",") -> Format.CSV
            else -> Format.UNKNOWN
        }
    }

    /** Parses simple CSV rows ("Question,Answer" or quoted fields). Skips optional header row. */
    fun parseCsv(raw: String, subject: String = "General"): List<CardRow> {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val dataLines = if (
            lines.first().lowercase().startsWith("front,") ||
            lines.first().lowercase().startsWith("question,")
        ) lines.drop(1) else lines
        return dataLines.mapNotNull { line ->
            val parts = splitCsvLine(line)
            if (parts.size < 2) return@mapNotNull null
            val front = parts[0].trim()
            val back = parts[1].trim()
            if (front.isEmpty() || back.isEmpty()) null else CardRow(front, back, subject)
        }
    }

    fun exportCsv(cards: List<CardRow>): String = buildString {
        appendLine("Question,Answer,Subject")
        cards.forEach { c ->
            appendLine("${csvEscape(c.front)},${csvEscape(c.back)},${csvEscape(c.subject)}")
        }
    }.trimEnd()

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    sb.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out += sb.toString()
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        out += sb.toString()
        return out
    }
}
