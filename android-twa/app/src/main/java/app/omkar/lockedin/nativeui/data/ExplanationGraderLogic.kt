package app.omkar.lockedin.nativeui.data

import org.json.JSONArray
import org.json.JSONObject

/** Milestone G10: AI Explanation Grader (Feynman check). */
object ExplanationGraderLogic {

    data class ExplanationGrade(
        val clarityScore: Int,
        val missingPoints: List<String>,
        val suggestion: String
    )

    fun prompt(concept: String, userExplanation: String, studentContextJson: String = ""): String =
        "Student explains '$concept': \"${userExplanation.trim().take(1500)}\". " +
            (if (studentContextJson.isNotBlank()) "Context: ${studentContextJson.take(600)}. " else "") +
            "Rate clarity 1-5, list 2-3 missing points, suggest concise rewording. " +
            "Return JSON: {\"clarityScore\": int, \"missingPoints\": [string], \"suggestion\": string}."

    fun parseAiResponse(raw: String): ExplanationGrade? {
        val clean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching {
            val o = JSONObject(clean.substring(start, end + 1))
            val arr = o.optJSONArray("missingPoints") ?: JSONArray()
            val missing = buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
            ExplanationGrade(
                clarityScore = o.optInt("clarityScore", 3).coerceIn(1, 5),
                missingPoints = missing,
                suggestion = o.optString("suggestion").trim()
            )
        }.getOrNull()
    }
}
