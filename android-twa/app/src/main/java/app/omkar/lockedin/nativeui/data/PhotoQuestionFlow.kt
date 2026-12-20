package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ocr.PyqAutoClassifier
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SingleQuestionDraft(
    val id: String = "photo_q_${UUID.randomUUID().toString().take(8)}",
    val subject: String = "Physics",
    val chapter: String = "General",
    val difficulty: String = "Medium",
    val question: String = "",
    val options: List<String> = listOf("", "", "", ""),
    val correctIndex: Int = 0,
    val solution: String = ""
)

/**
 * Pure pipeline for O19: Photo -> OCR -> PyqAutoClassifier -> editable draft -> custom_pyq_json.
 */
object PhotoQuestionFlow {

    const val PREF_KEY_CUSTOM_PYQ = "custom_pyq_json"

    fun draftFromOcrText(rawText: String, @Suppress("UNUSED_PARAMETER") examLabel: String = "JEE Main"): SingleQuestionDraft {
        val cleaned = rawText.trim()
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() }
        val optRegex = Regex("""^\(?[A-Da-d1-4][).:\]]\s*(.+)$""")
        val extractedOpts = mutableListOf<String>()
        val stemLines = mutableListOf<String>()
        for (line in lines) {
            val match = optRegex.matchEntire(line)
            if (match != null && extractedOpts.size < 4) {
                extractedOpts.add(match.groupValues[1].trim())
            } else {
                stemLines.add(line)
            }
        }
        val classification = PyqAutoClassifier.classify(stemLines.joinToString(" ").ifBlank { cleaned }, extractedOpts)
        while (extractedOpts.size < 4) extractedOpts.add("")
        return SingleQuestionDraft(
            subject = classification.subject.ifBlank { "Physics" },
            chapter = classification.chapter.ifBlank { "General" },
            difficulty = classification.difficulty.ifBlank { "Medium" },
            question = stemLines.joinToString(" ").ifBlank { cleaned },
            options = extractedOpts.take(4)
        )
    }

    fun appendToCustomPyqJson(existingJson: String, draft: SingleQuestionDraft): String {
        val arr = runCatching { JSONArray(existingJson.ifBlank { "[]" }) }.getOrElse { JSONArray() }
        val obj = JSONObject()
            .put("id", draft.id)
            .put("subject", draft.subject.trim().ifBlank { "Physics" })
            .put("chapter", draft.chapter.trim().ifBlank { "General" })
            .put("difficulty", draft.difficulty.trim().ifBlank { "Medium" })
            .put("q", draft.question.trim())
            .put("opts", JSONArray(draft.options.map { it.trim() }))
            .put("ans", draft.correctIndex.coerceIn(0, 3))
            .put("solution", draft.solution.trim())
            .put("source", "PHOTO_OCR")
        arr.put(obj)
        return arr.toString()
    }
}
