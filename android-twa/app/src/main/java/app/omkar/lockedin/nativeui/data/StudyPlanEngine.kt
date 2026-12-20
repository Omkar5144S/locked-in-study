package app.omkar.lockedin.nativeui.data

import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

data class StudyPlanMonth(
    val monthIndex: Int,
    val title: String,
    val chapters: List<String>,
    val weeklyCheckpoint: String
)

data class FullSyllabusStudyPlan(
    val examLabel: String,
    val examDateKey: String,
    val dailyMinutes: Int,
    val targetScorePct: Int,
    val generatedAtMs: Long,
    val months: List<StudyPlanMonth>
)

/**
 * Pure engine for O21: full-syllabus multi-month study plan stored in SP `study_plan_v1`.
 */
object StudyPlanEngine {

    const val PREF_KEY = "study_plan_v1"

    fun generateLocalPlan(
        examLabel: String,
        examDateKey: String,
        dailyMinutes: Int,
        targetScorePct: Int,
        chapters: List<String>,
        weeksAvailable: Int = 16,
        nowMs: Long = System.currentTimeMillis()
    ): FullSyllabusStudyPlan {
        val monthCount = (weeksAvailable / 4).coerceIn(1, 12)
        val safeChapters = chapters.ifEmpty { listOf("Kinematics", "Atomic Structure", "Cell Biology") }
        val chunkSize = ((safeChapters.size + monthCount - 1) / monthCount).coerceIn(1, 5)
        val months = (0 until monthCount).map { idx ->
            val slice = safeChapters.drop(idx * chunkSize).take(chunkSize)
                .ifEmpty { listOf("Full-Syllabus Revision & Mocks") }
            StudyPlanMonth(
                monthIndex = idx + 1,
                title = "Month ${idx + 1}",
                chapters = slice,
                weeklyCheckpoint = "Complete PYQs + 1 timed test for ${slice.first()}"
            )
        }
        return FullSyllabusStudyPlan(
            examLabel = examLabel.ifBlank { "JEE Main" },
            examDateKey = examDateKey,
            dailyMinutes = dailyMinutes.coerceIn(60, 480),
            targetScorePct = targetScorePct.coerceIn(30, 100),
            generatedAtMs = nowMs,
            months = months
        )
    }

    fun toMissionReason(plan: FullSyllabusStudyPlan, monthIndex: Int = 1, weekIndex: Int = 1): String {
        val month = plan.months.firstOrNull { it.monthIndex == monthIndex } ?: plan.months.firstOrNull()
        val chaptersText = month?.chapters?.take(3)?.joinToString(", ").orEmpty().ifBlank { "core chapters" }
        return "Month ${month?.monthIndex ?: 1} week ${weekIndex.coerceIn(1, 4)}: focus $chaptersText"
    }

    fun serialize(plan: FullSyllabusStudyPlan): String {
        val monthsArr = JSONArray().apply {
            for (m in plan.months) {
                put(
                    JSONObject()
                        .put("monthIndex", m.monthIndex)
                        .put("title", m.title)
                        .put("chapters", JSONArray(m.chapters))
                        .put("weeklyCheckpoint", m.weeklyCheckpoint)
                )
            }
        }
        return JSONObject()
            .put("examLabel", plan.examLabel)
            .put("examDateKey", plan.examDateKey)
            .put("dailyMinutes", plan.dailyMinutes)
            .put("targetScorePct", plan.targetScorePct)
            .put("generatedAtMs", plan.generatedAtMs)
            .put("months", monthsArr)
            .toString()
    }

    fun deserialize(raw: String): FullSyllabusStudyPlan? = runCatching {
        val obj = JSONObject(raw)
        val arr = obj.optJSONArray("months") ?: JSONArray()
        val months = buildList {
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val chArr = m.optJSONArray("chapters") ?: JSONArray()
                val ch = (0 until chArr.length()).mapNotNull { chArr.optString(it).takeIf { s -> s.isNotBlank() } }
                add(
                    StudyPlanMonth(
                        monthIndex = m.optInt("monthIndex", i + 1),
                        title = m.optString("title", "Month ${i + 1}"),
                        chapters = ch,
                        weeklyCheckpoint = m.optString("weeklyCheckpoint", "")
                    )
                )
            }
        }
        FullSyllabusStudyPlan(
            examLabel = obj.optString("examLabel", "JEE Main"),
            examDateKey = obj.optString("examDateKey", ""),
            dailyMinutes = obj.optInt("dailyMinutes", 180),
            targetScorePct = obj.optInt("targetScorePct", 80),
            generatedAtMs = obj.optLong("generatedAtMs", 0L),
            months = months
        )
    }.getOrNull()

    fun save(prefs: SharedPreferences, plan: FullSyllabusStudyPlan) {
        prefs.edit { putString(PREF_KEY, serialize(plan)) }
    }

    fun load(prefs: SharedPreferences): FullSyllabusStudyPlan? =
        prefs.getString(PREF_KEY, null)?.let { deserialize(it) }
}
