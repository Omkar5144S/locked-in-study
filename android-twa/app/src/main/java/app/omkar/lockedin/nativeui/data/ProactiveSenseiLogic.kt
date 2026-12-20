package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class PlanItem(
    val type: String, // "weak_chapter" | "uncovered" | "exam_countdown" | "review"
    val title: String,
    val reason: String,
    val cta: String = "Start"
)

data class WeeklyPlan(
    val weekStart: String,
    val items: List<PlanItem>,
    val generatedAtMs: Long,
    val usedAI: Boolean
)

/**
 * Milestone L9: Deterministic + optional BYOK AI weekly study plan generator.
 */
object ProactiveSenseiLogic {

    fun isoWeekKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            firstDayOfWeek = Calendar.SUNDAY
        }
        val year = cal.get(Calendar.YEAR)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    fun weekStartKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            firstDayOfWeek = Calendar.SUNDAY
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun generateWeeklyPlan(
        context: StudentContextLogic.Input,
        nowMs: Long = System.currentTimeMillis(),
        dueCardsCount: Int = 0
    ): WeeklyPlan {
        val items = mutableListOf<PlanItem>()

        // 1. Weakest chapter first
        val weakest = context.weakChapters
            .sortedWith(compareBy<StudentContextLogic.WeakChapter> { it.accuracyPercent }.thenByDescending { it.attempted })
            .firstOrNull()
        if (weakest != null) {
            items.add(
                PlanItem(
                    type = "weak_chapter",
                    title = weakest.chapter,
                    reason = "${weakest.subject} · ${weakest.accuracyPercent}% accuracy",
                    cta = "Start"
                )
            )
        }

        // 2. Uncovered syllabus chapter
        val nextChapter = context.syllabusCompletion.nextChapter
        if (!nextChapter.isNullOrBlank()) {
            val subject = context.syllabusCompletion.nextSubject.orEmpty()
            items.add(
                PlanItem(
                    type = "uncovered",
                    title = nextChapter,
                    reason = if (subject.isNotBlank()) "Next in $subject syllabus" else "Uncovered syllabus topic",
                    cta = "See"
                )
            )
        }

        // 3. Exam countdown pressure
        val daysToExam = context.daysToExam
        if (daysToExam != null && daysToExam in 0..45) {
            items.add(
                PlanItem(
                    type = "exam_countdown",
                    title = if (daysToExam <= 14) "Full mock + Formula Bank" else "Timed mock test",
                    reason = if (daysToExam == 0) "Exam today" else "$daysToExam days to exam",
                    cta = "Start"
                )
            )
        }

        // 4. Review due flashcards or fallback drill
        if (items.size < 3) {
            if (dueCardsCount > 0) {
                items.add(
                    PlanItem(
                        type = "review",
                        title = "Review $dueCardsCount due cards",
                        reason = "Lock in spaced repetition",
                        cta = "Start"
                    )
                )
            } else {
                items.add(
                    PlanItem(
                        type = "review",
                        title = "25m Focus Sprint",
                        reason = "Keep your ${context.streak.current}-day streak moving",
                        cta = "Start"
                    )
                )
            }
        }

        return WeeklyPlan(
            weekStart = weekStartKey(nowMs),
            items = items.take(3),
            generatedAtMs = nowMs,
            usedAI = false
        )
    }

    fun parseAiPlanJson(rawJson: String, nowMs: Long = System.currentTimeMillis()): WeeklyPlan? =
        runCatching {
            val trimmed = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val obj = JSONObject(trimmed)
            val arr = obj.optJSONArray("items") ?: return null
            val items = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val title = item.optString("title").trim()
                    if (title.isBlank()) continue
                    add(
                        PlanItem(
                            type = item.optString("type", "review"),
                            title = title,
                            reason = item.optString("reason", ""),
                            cta = item.optString("cta", "Start")
                        )
                    )
                }
            }
            if (items.isEmpty()) return null
            WeeklyPlan(
                weekStart = weekStartKey(nowMs),
                items = items.take(3),
                generatedAtMs = nowMs,
                usedAI = true
            )
        }.getOrNull()

    fun serialize(plan: WeeklyPlan): String {
        val arr = JSONArray()
        for (item in plan.items) {
            arr.put(
                JSONObject()
                    .put("type", item.type)
                    .put("title", item.title)
                    .put("reason", item.reason)
                    .put("cta", item.cta)
            )
        }
        return JSONObject()
            .put("weekStart", plan.weekStart)
            .put("generatedAtMs", plan.generatedAtMs)
            .put("usedAI", plan.usedAI)
            .put("items", arr)
            .toString()
    }

    fun deserialize(raw: String): WeeklyPlan? = runCatching {
        val obj = JSONObject(raw)
        val arr = obj.optJSONArray("items") ?: return null
        val items = buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                add(
                    PlanItem(
                        type = item.optString("type", "review"),
                        title = item.optString("title"),
                        reason = item.optString("reason"),
                        cta = item.optString("cta", "Start")
                    )
                )
            }
        }
        WeeklyPlan(
            weekStart = obj.optString("weekStart"),
            items = items,
            generatedAtMs = obj.optLong("generatedAtMs", 0L),
            usedAI = obj.optBoolean("usedAI", false)
        )
    }.getOrNull()

    fun loadOrGenerate(
        context: Context,
        input: StudentContextLogic.Input,
        nowMs: Long = System.currentTimeMillis(),
        dueCardsCount: Int = 0
    ): WeeklyPlan? {
        val settings = SenseiPreferences.load(context)
        if (!settings.weeklyPlanEnabled || settings.frequency == SenseiFrequency.OFF) return null
        val weekKey = isoWeekKey(nowMs)
        val p = SenseiPreferences.prefs(context)
        if (p.getBoolean("weekly_plan_dismissed_$weekKey", false)) return null

        val cached = p.getString("weekly_plan_$weekKey", null)?.let { deserialize(it) }
        if (cached != null) return cached

        val generated = generateWeeklyPlan(input, nowMs, dueCardsCount)
        p.edit { putString("weekly_plan_$weekKey", serialize(generated)) }
        return generated
    }

    fun dismissCurrentWeek(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val weekKey = isoWeekKey(nowMs)
        SenseiPreferences.prefs(context).edit {
            putBoolean("weekly_plan_dismissed_$weekKey", true)
        }
    }
}
