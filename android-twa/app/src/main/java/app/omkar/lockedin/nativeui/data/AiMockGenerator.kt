package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.MockTestEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class AiMockRequest(
    val subject: String = "All",
    val chapter: String = "",
    val questionCount: Int = 15,
    val difficulty: String = "Medium",
    val durationMin: Int = 30,
    val examLabel: String = "JEE Main"
)

object AiMockGenerator {

    const val SOURCE_AI_GENERATED = "AI_GENERATED"
    const val REVIEW_DISCLAIMER = "AI-generated — review answers"

    fun buildPrompt(request: AiMockRequest): String {
        val chapterPart = if (request.chapter.isNotBlank()) "Chapter focus: ${request.chapter}." else "Cover high-yield chapters."
        return """
            Generate ${request.questionCount} ${request.examLabel} MCQs in strict JSON array format only.
            Subject: ${request.subject}. $chapterPart Difficulty: ${request.difficulty}.
            Each object must have: "subject", "chapter", "difficulty", "q", "opts" (4 strings), "ans" (0-3 index), "solution".
            Return JSON array only with no markdown fences.
        """.trimIndent()
    }

    fun parseGeneratedQuestions(rawResponse: String): List<PyqQuestion> {
        val trimmed = rawResponse.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('[')
        val end = trimmed.lastIndexOf(']')
        if (start < 0 || end <= start) return emptyList()
        val arr = runCatching { JSONArray(trimmed.substring(start, end + 1)) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val optsArr = obj.optJSONArray("opts") ?: continue
                val opts = (0 until optsArr.length()).mapNotNull { idx ->
                    optsArr.optString(idx).takeIf { it.isNotBlank() }
                }
                val stem = obj.optString("q").trim()
                val ans = obj.optInt("ans", -1)
                if (stem.isBlank() || opts.size < 4 || ans !in 0..3) continue
                add(
                    PyqQuestion(
                        id = obj.optString("id").ifBlank { "ai_mock_${UUID.randomUUID().toString().take(8)}_$i" },
                        subject = obj.optString("subject").ifBlank { "Physics" },
                        chapter = obj.optString("chapter").ifBlank { "Mixed" },
                        year = 2026,
                        difficulty = obj.optString("difficulty").ifBlank { "Medium" },
                        question = stem,
                        options = opts.take(4),
                        correctIndex = ans,
                        explanation = obj.optString("solution").ifBlank { obj.optString("explanation") }
                    )
                )
            }
        }
    }

    fun toMockTestEntity(
        request: AiMockRequest,
        questions: List<PyqQuestion>,
        nowMs: Long = System.currentTimeMillis()
    ): MockTestEntity {
        val idsJson = JSONArray().apply { questions.forEach { put(it.id) } }.toString()
        return MockTestEntity(
            id = "aimock_${UUID.randomUUID().toString().take(8)}",
            title = "AI ${request.subject} Mock (${questions.size}Q)",
            examType = "${request.examLabel} • $SOURCE_AI_GENERATED",
            durationMin = request.durationMin,
            questionCount = questions.size,
            questionIdsJson = idsJson,
            subjectFilter = request.subject.takeUnless { it.equals("All", ignoreCase = true) },
            startedAtMs = nowMs
        )
    }

    fun toCustomPyqJsonArray(questions: List<PyqQuestion>): JSONArray = JSONArray().apply {
        for (q in questions) {
            put(
                JSONObject()
                    .put("id", q.id)
                    .put("subject", q.subject)
                    .put("chapter", q.chapter)
                    .put("difficulty", q.difficulty)
                    .put("q", q.question)
                    .put("opts", JSONArray(q.options))
                    .put("ans", q.correctIndex)
                    .put("solution", q.explanation)
                    .put("aiGenerated", true)
            )
        }
    }
}
