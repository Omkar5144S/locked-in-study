package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Milestone G9: Custom Question Generator (BYOK AI). */
object CustomQuestionGeneratorLogic {

    const val PREF_CUSTOM_PYQ_JSON = "custom_pyq_json"

    data class Spec(
        val subject: String,
        val chapter: String,
        val count: Int = 5,
        val difficulty: String = "medium",
        val timePerQuestionSec: Int = 30,
        val style: String = "JEE Main"
    )

    data class GeneratedQuestion(
        val id: String,
        val subject: String,
        val chapter: String,
        val q: String,
        val opts: List<String>,
        val ans: Int,
        val solution: String,
        val difficulty: String
    )

    fun prompt(spec: Spec, studentContextJson: String = ""): String =
        "Generate ${spec.count.coerceIn(1, 20)} multiple choice questions in ${spec.style} style. " +
            "Subject: ${spec.subject}. Chapter: ${spec.chapter}. Difficulty: ${spec.difficulty}. " +
            (if (studentContextJson.isNotBlank()) "Context: ${studentContextJson.take(800)}. " else "") +
            "Format: JSON array of {\"q\": string, \"opts\": [string,string,string,string], \"ans\": index(0-3), \"solution\": string}."

    fun parseAiResponse(raw: String, spec: Spec): List<GeneratedQuestion> {
        val clean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = clean.indexOf('[')
        val end = clean.lastIndexOf(']')
        if (start < 0 || end <= start) return emptyList()
        return runCatching {
            val arr = JSONArray(clean.substring(start, end + 1))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val q = o.optString("q").trim()
                    val optsArr = o.optJSONArray("opts") ?: continue
                    val opts = buildList {
                        for (j in 0 until optsArr.length()) {
                            add(optsArr.optString(j).trim())
                        }
                    }.filter { it.isNotEmpty() }
                    if (q.isEmpty() || opts.size < 2) continue
                    val ans = o.optInt("ans", 0).coerceIn(0, opts.lastIndex)
                    add(
                        GeneratedQuestion(
                            id = "gen_${System.currentTimeMillis()}_$i",
                            subject = spec.subject,
                            chapter = spec.chapter,
                            q = q,
                            opts = opts,
                            ans = ans,
                            solution = o.optString("solution").trim(),
                            difficulty = spec.difficulty
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveQuestions(context: Context, items: List<GeneratedQuestion>) {
        if (items.isEmpty()) return
        val prefs = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        val existing = runCatching { JSONArray(prefs.getString(PREF_CUSTOM_PYQ_JSON, "[]")) }.getOrDefault(JSONArray())
        items.forEach { item ->
            existing.put(
                JSONObject()
                    .put("id", item.id)
                    .put("subject", item.subject)
                    .put("chapter", item.chapter)
                    .put("q", item.q)
                    .put("opts", JSONArray(item.opts))
                    .put("ans", item.ans)
                    .put("solution", item.solution)
                    .put("difficulty", item.difficulty)
            )
        }
        prefs.edit().putString(PREF_CUSTOM_PYQ_JSON, existing.toString()).apply()
    }
}
