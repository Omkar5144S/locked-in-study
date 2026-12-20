package app.omkar.lockedin.nativeui.data

import org.json.JSONArray

/**
 * Milestone F7: Syllabus Gap Finder (BYOK AI + offline keyword overlap fallback).
 */
object SyllabusGapLogic {

    data class GapItem(
        val subject: String,
        val chapter: String,
        val topic: String
    )

    fun prompt(pdfText: String, currentChapters: List<String>): String =
        "Here is a syllabus document:\n${pdfText.take(6000)}\n\n" +
            "Compare to the current JEE Main syllabus (chapters: ${currentChapters.joinToString(", ")}). " +
            "Return topics present in the document but missing from my tracker. " +
            "Return JSON array of {subject, chapter, topic}."

    fun parseAiResponse(raw: String): List<GapItem> {
        val clean = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = clean.indexOf('[')
        val end = clean.lastIndexOf(']')
        if (start < 0 || end <= start) return emptyList()
        return runCatching {
            val arr = JSONArray(clean.substring(start, end + 1))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val topic = obj.optString("topic").trim()
                    if (topic.isNotEmpty()) {
                        add(
                            GapItem(
                                subject = obj.optString("subject", "General").trim(),
                                chapter = obj.optString("chapter", "General").trim(),
                                topic = topic
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    /** Offline fallback when AI fails: flags capitalized/long terms absent from tracked chapters. */
    fun keywordFallback(pdfText: String, currentChapters: List<String>): List<GapItem> {
        val existing = currentChapters
            .flatMap { it.lowercase().split(Regex("[^a-z0-9]+")) }
            .filter { it.length >= 4 }
            .toSet()
        val lines = pdfText.lines()
            .map { it.trim() }
            .filter { it.length in 5..80 }
        val gaps = mutableListOf<GapItem>()
        for (line in lines) {
            val tokens = line.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 5 }
            if (tokens.isNotEmpty() && tokens.none { it in existing }) {
                gaps.add(GapItem(subject = "General", chapter = "Possible Missing", topic = line))
                if (gaps.size >= 10) break
            }
        }
        return gaps
    }
}
