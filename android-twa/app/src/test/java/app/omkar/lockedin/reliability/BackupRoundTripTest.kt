package app.omkar.lockedin.reliability

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure JVM CSV export/parse round-trip verification for sessions, mistakes, and chapter stats.
 */
class BackupRoundTripTest {

    data class Row(val type: String, val dateKey: String, val subject: String, val detail: String, val value: Int)

    private fun escapeCsv(field: String): String =
        if (field.contains(',') || field.contains('"') || field.contains('\n')) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else {
            field
        }

    private fun encodeCsv(rows: List<Row>): String = buildString {
        appendLine("type,dateKey,subject,detail,value")
        rows.forEach { r ->
            appendLine("${r.type},${r.dateKey},${escapeCsv(r.subject)},${escapeCsv(r.detail)},${r.value}")
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                inQuotes && ch == '"' && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }

    private fun decodeCsv(csv: String): List<Row> =
        csv.lineSequence()
            .drop(1)
            .filter { it.isNotBlank() }
            .map { line ->
                val cols = parseCsvLine(line)
                Row(cols[0], cols[1], cols[2], cols[3], cols[4].toInt())
            }
            .toList()

    @Test
    fun csvRoundTripPreservesSessionsMistakesAndChapterStats() {
        val original = listOf(
            Row("session", "2026-12-19", "Physics", "Pomodoro, Optics", 25),
            Row("mistake", "2026-12-19", "Chemistry", "Forgot \"SN2\" inversion", 1),
            Row("chapter_stat", "2026-12-19", "Maths", "Calculus", 82)
        )
        val encoded = encodeCsv(original)
        val decoded = decodeCsv(encoded)
        assertEquals(original, decoded)
    }
}
