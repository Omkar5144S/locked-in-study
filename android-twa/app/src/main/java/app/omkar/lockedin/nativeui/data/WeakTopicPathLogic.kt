package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Milestone G7: Weak-Topic 7-Day Study Path (BYOK AI + offline fallback). */
object WeakTopicPathLogic {

    data class DayPlan(
        val day: Int,
        val subTopics: List<String>,
        val questionIds: List<String> = emptyList(),
        val estimatedMinutes: Int = 45,
        val practiceCount: Int = 10
    )

    data class PathPlan(
        val chapter: String,
        val subject: String,
        val days: List<DayPlan>
    )

    fun prefKey(chapter: String): String =
        "weak_topic_path_${chapter.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")}"

    fun prompt(chapter: String, subject: String, contextJson: String): String =
        "Generate a 7-day study path for $subject chapter '$chapter'. " +
            "Student context: ${contextJson.take(1500)}. " +
            "Return JSON: {\"days\":[{\"day\":1,\"subTopics\":[string],\"estimatedMinutes\":int,\"practiceCount\":int}]}."

    fun parseAiResponse(raw: String, chapter: String, subject: String): PathPlan? {
        val clean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching {
            val arr = JSONObject(clean.substring(start, end + 1)).optJSONArray("days") ?: return null
            val days = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val subsArr = o.optJSONArray("subTopics") ?: JSONArray()
                    val subs = buildList {
                        for (j in 0 until subsArr.length()) {
                            val s = subsArr.optString(j).trim()
                            if (s.isNotEmpty()) add(s)
                        }
                    }
                    add(
                        DayPlan(
                            day = o.optInt("day", i + 1).coerceIn(1, 7),
                            subTopics = subs.ifEmpty { listOf("$chapter core review") },
                            estimatedMinutes = o.optInt("estimatedMinutes", 45).coerceIn(15, 180),
                            practiceCount = o.optInt("practiceCount", 10).coerceIn(3, 50)
                        )
                    )
                }
            }
            if (days.isEmpty()) null else PathPlan(chapter, subject, days.sortedBy { it.day })
        }.getOrNull()
    }

    fun fallbackPlan(
        chapter: String,
        subject: String,
        prerequisites: List<String> = emptyList()
    ): PathPlan {
        val prereqNote = prerequisites.take(2).joinToString(", ").ifBlank { "basics" }
        val days = listOf(
            DayPlan(1, listOf("Refresh prerequisites: $prereqNote", "$chapter overview"), estimatedMinutes = 40, practiceCount = 5),
            DayPlan(2, listOf("$chapter core concepts", "Key formulas"), estimatedMinutes = 45, practiceCount = 8),
            DayPlan(3, listOf("Solved examples", "Easy PYQs"), estimatedMinutes = 50, practiceCount = 10),
            DayPlan(4, listOf("Medium PYQs", "Mistake review"), estimatedMinutes = 50, practiceCount = 12),
            DayPlan(5, listOf("Tricky edge cases", "Speed drill"), estimatedMinutes = 45, practiceCount = 12),
            DayPlan(6, listOf("Timed mini-test", "Error log"), estimatedMinutes = 60, practiceCount = 15),
            DayPlan(7, listOf("Full recap", "Flashcard lock-in"), estimatedMinutes = 35, practiceCount = 10)
        )
        return PathPlan(chapter, subject, days)
    }

    fun serialize(plan: PathPlan): String {
        val arr = JSONArray()
        plan.days.forEach { d ->
            arr.put(
                JSONObject()
                    .put("day", d.day)
                    .put("subTopics", JSONArray(d.subTopics))
                    .put("estimatedMinutes", d.estimatedMinutes)
                    .put("practiceCount", d.practiceCount)
            )
        }
        return JSONObject()
            .put("chapter", plan.chapter)
            .put("subject", plan.subject)
            .put("days", arr)
            .toString()
    }

    /** I-19: Return today's mission summary line for injection into Today missions. */
    fun todayMission(plan: PathPlan, dayIndex: Int): String? {
        val clampedDay = dayIndex.coerceIn(1, 7)
        val day = plan.days.firstOrNull { it.day == clampedDay } ?: return null
        val focus = day.subTopics.joinToString(", ")
        return "${plan.chapter} (Day $clampedDay/7): $focus · ${day.practiceCount}Q · ${day.estimatedMinutes}m"
    }

    fun save(context: Context, plan: PathPlan) {
        context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(prefKey(plan.chapter), serialize(plan)).apply()
    }

    fun load(context: Context, chapter: String): PathPlan? {
        val raw = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(prefKey(chapter), null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            parseAiResponse(raw, obj.optString("chapter", chapter), obj.optString("subject", "General"))
        }.getOrNull()
    }
}
