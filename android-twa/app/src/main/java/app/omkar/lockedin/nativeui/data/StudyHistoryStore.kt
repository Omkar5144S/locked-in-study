package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class StudySessionRecord(
    val id: String,
    val dateKey: String,
    val minutes: Int,
    val subject: String,
    val mode: String,
    val timestampMs: Long,
    val questionsSolved: Int = 0,
    val mistakeNotes: List<String> = emptyList()
)

data class DayStudySummary(
    val dateKey: String,
    val totalMinutes: Int,
    val sessions: List<StudySessionRecord>,
    val subjectMinutes: Map<String, Int>
)

data class FlaggedMistakeEntry(
    val dateKey: String,
    val subject: String,
    val note: String,
    val timestampMs: Long = 0L,
    val isResolved: Boolean = false
) {
    val key: String
        get() = StudyHistoryStore.mistakeEntryKey(dateKey, timestampMs, note)
}

data class MistakeLogSummary(
    val mistakes: List<FlaggedMistakeEntry>,
    val avgSecondsPerQuestion: Int?,
    val totalQuestions: Int,
    val totalMinutes: Int
)

data class StudyAnalytics(
    val todayMinutes: Int,
    val weekMinutes: Int,
    val todayBySubject: Map<String, Int>,
    val todayByIntent: Map<String, Int>,
    val lastSevenDays: List<Pair<String, Int>>
)

/**
 * Persists daily focus minutes, session logs, and streak calculations in SharedPreferences
 * so FocusViewModel and CalendarViewModel stay synchronized.
 */
object StudyHistoryStore {
    const val PREFS_NAME = "lockedin_native_prefs"
    const val KEY_STREAK_DAYS = "streak_days"
    const val KEY_LAST_STREAK_DATE = "last_streak_date"
    const val KEY_TODAY_MINUTES = "today_focus_minutes"
    const val KEY_TODAY_DATE = "today_date"
    private const val KEY_DAILY_MINUTES_JSON = "daily_focus_minutes_json"
    private const val KEY_SESSIONS_JSON = "study_sessions_json"
    private const val KEY_RESOLVED_MISTAKES = "resolved_mistakes_v1"

    fun mistakeEntryKey(dateKey: String, timestampMs: Long, note: String): String =
        "${dateKey}|${timestampMs}|${note.trim()}"

    fun getResolvedMistakeKeys(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_RESOLVED_MISTAKES, emptySet())?.toSet() ?: emptySet()

    fun toggleMistakeResolved(ctx: Context, entry: FlaggedMistakeEntry): Boolean {
        val current = getResolvedMistakeKeys(ctx).toMutableSet()
        val k = entry.key
        val nowResolved = if (current.contains(k)) {
            current.remove(k)
            false
        } else {
            current.add(k)
            true
        }
        prefs(ctx).edit().putStringSet(KEY_RESOLVED_MISTAKES, current).apply()
        return nowResolved
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun yesterdayKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun getDailyMinutesMap(ctx: Context): Map<String, Int> {
        val raw = prefs(ctx).getString(KEY_DAILY_MINUTES_JSON, null)
        val map = mutableMapOf<String, Int>()
        if (!raw.isNullOrBlank()) {
            try {
                val obj = JSONObject(raw)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val mins = obj.optInt(key, 0)
                    if (mins > 0) map[key] = mins
                }
            } catch (_: Exception) {
            }
        }
        // Ensure today's scalar preference is reflected if present
        val p = prefs(ctx)
        val today = todayKey()
        if (p.getString(KEY_TODAY_DATE, "") == today) {
            val todayMins = p.getInt(KEY_TODAY_MINUTES, 0)
            if (todayMins > (map[today] ?: 0)) {
                map[today] = todayMins
            }
        }
        return map
    }

    fun getTotalFocusMinutes(ctx: Context): Int = getDailyMinutesMap(ctx).values.sum()

    fun analytics(ctx: Context, today: String = todayKey()): StudyAnalytics {
        val daily = getDailyMinutesMap(ctx)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply { time = fmt.parse(today) ?: Date() }
        val days = (0..6).map {
            val key = fmt.format(cal.time)
            val mins = daily[key] ?: 0
            cal.add(Calendar.DAY_OF_YEAR, -1)
            key to mins
        }.reversed()
        val sessions = days.flatMap { getSessionsForDate(ctx, it.first) }
        val subjects = sessions.groupBy { it.subject }.mapValues { (_, rows) -> rows.sumOf { it.minutes } }.toMutableMap()
        val intents = sessions.groupBy { it.mode }.mapValues { (_, rows) -> rows.sumOf { it.minutes } }
        val sessionToday = sessions.filter { it.dateKey == today }.sumOf { it.minutes }
        val remainder = ((daily[today] ?: 0) - sessionToday).coerceAtLeast(0)
        if (remainder > 0) subjects["Other focus"] = (subjects["Other focus"] ?: 0) + remainder
        return StudyAnalytics(
            todayMinutes = daily[today] ?: 0,
            weekMinutes = days.sumOf { it.second },
            todayBySubject = subjects,
            todayByIntent = intents,
            lastSevenDays = days
        )
    }

    private fun parseSessionsForDay(dateKey: String, arr: JSONArray): List<StudySessionRecord> {
        val list = mutableListOf<StudySessionRecord>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val mins = item.optInt("minutes", 0)
            if (mins <= 0) continue
            val notesArr = item.optJSONArray("mistakeNotes")
            val notes = buildList {
                if (notesArr != null) {
                    for (j in 0 until notesArr.length()) {
                        val note = notesArr.optString(j, "").trim()
                        if (note.isNotEmpty()) add(note)
                    }
                }
            }
            list.add(
                StudySessionRecord(
                    id = item.optString("id", "$dateKey-$i"),
                    dateKey = dateKey,
                    minutes = mins,
                    subject = item.optString("subject", "").ifBlank { "General" },
                    mode = item.optString("mode", "Focus"),
                    timestampMs = item.optLong("timestampMs", 0L),
                    questionsSolved = item.optInt("questionsSolved", 0).coerceAtLeast(0),
                    mistakeNotes = notes
                )
            )
        }
        return list.sortedByDescending { it.timestampMs }
    }

    fun getSessionsForDate(ctx: Context, dateKey: String): List<StudySessionRecord> {
        val raw = prefs(ctx).getString(KEY_SESSIONS_JSON, null) ?: return emptyList()
        return try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray(dateKey) ?: return emptyList()
            parseSessionsForDay(dateKey, arr)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Collects every flagged mistake note across all saved focus sessions (optionally filtered by subject)
     * and computes average seconds per question (`questionSessionSeconds / totalQuestions` when
     * `totalQuestions > 0`), restricting the numerator strictly to sessions where `questionsSolved > 0`.
     */
    fun getAllFlaggedMistakes(
        ctx: Context,
        subjectFilter: String? = null
    ): MistakeLogSummary {
        val raw = prefs(ctx).getString(KEY_SESSIONS_JSON, null)
            ?: return MistakeLogSummary(emptyList(), null, 0, 0)
        val normalizedFilter = subjectFilter
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("All", ignoreCase = true) }
        return try {
            val root = JSONObject(raw)
            val allSessions = mutableListOf<StudySessionRecord>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val dateKey = keys.next()
                val arr = root.optJSONArray(dateKey) ?: continue
                allSessions.addAll(parseSessionsForDay(dateKey, arr))
            }
            val filtered = if (normalizedFilter == null) {
                allSessions
            } else {
                allSessions.filter { it.subject.equals(normalizedFilter, ignoreCase = true) }
            }
            val totalMinutes = filtered.sumOf { it.minutes }
            val totalQuestions = filtered.sumOf { it.questionsSolved }
            val questionSessionSeconds = filtered
                .filter { it.questionsSolved > 0 }
                .sumOf { it.minutes } * 60
            val avgSecondsPerQuestion = if (totalQuestions > 0) questionSessionSeconds / totalQuestions else null
            val resolvedKeys = getResolvedMistakeKeys(ctx)
            val mistakes = filtered
                .flatMap { session ->
                    session.mistakeNotes.map { note ->
                        val k = mistakeEntryKey(session.dateKey, session.timestampMs, note)
                        FlaggedMistakeEntry(
                            dateKey = session.dateKey,
                            subject = session.subject,
                            note = note,
                            timestampMs = session.timestampMs,
                            isResolved = k in resolvedKeys
                        )
                    }
                }
                .sortedWith(
                    compareByDescending<FlaggedMistakeEntry> { it.timestampMs }
                        .thenByDescending { it.dateKey }
                )
            MistakeLogSummary(
                mistakes = mistakes,
                avgSecondsPerQuestion = avgSecondsPerQuestion,
                totalQuestions = totalQuestions,
                totalMinutes = totalMinutes
            )
        } catch (_: Exception) {
            MistakeLogSummary(emptyList(), null, 0, 0)
        }
    }

    fun getDaySummary(ctx: Context, dateKey: String): DayStudySummary {
        val sessions = getSessionsForDate(ctx, dateKey)
        val dailyMap = getDailyMinutesMap(ctx)
        val sessionTotal = sessions.sumOf { it.minutes }
        val total = maxOf(dailyMap[dateKey] ?: 0, sessionTotal)
        val subjectMap = linkedMapOf<String, Int>()
        for (s in sessions) {
            subjectMap[s.subject] = (subjectMap[s.subject] ?: 0) + s.minutes
        }
        if (total > sessionTotal) {
            val remainder = total - sessionTotal
            subjectMap["Focus"] = (subjectMap["Focus"] ?: 0) + remainder
        }
        return DayStudySummary(
            dateKey = dateKey,
            totalMinutes = total,
            sessions = sessions,
            subjectMinutes = subjectMap
        )
    }

    fun recordSession(
        ctx: Context,
        dateKey: String = todayKey(),
        minutes: Int,
        subject: String,
        mode: String,
        questionsSolved: Int = 0,
        mistakeNotes: List<String> = emptyList()
    ): Pair<Int, Int> {
        if (minutes <= 0) {
            val p = prefs(ctx)
            return Pair(p.getInt(KEY_TODAY_MINUTES, 0), p.getInt(KEY_STREAK_DAYS, 0))
        }
        val p = prefs(ctx)
        val today = todayKey()
        val cleanSubject = subject.trim().ifBlank { "General" }.take(48)

        // 1. Update daily minutes map
        val dailyMap = getDailyMinutesMap(ctx).toMutableMap()
        val updatedDayMins = (dailyMap[dateKey] ?: 0) + minutes
        dailyMap[dateKey] = updatedDayMins
        val dailyObj = JSONObject()
        for ((k, v) in dailyMap) {
            dailyObj.put(k, v)
        }

        // 2. Append session record
        val sessionsRoot = try {
            val raw = p.getString(KEY_SESSIONS_JSON, null)
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
        val dayArr = sessionsRoot.optJSONArray(dateKey) ?: JSONArray()
        val nowMs = System.currentTimeMillis()
        val cleanNotes = mistakeNotes.map { it.trim().take(120) }.filter { it.isNotEmpty() }
        val entry = JSONObject().apply {
            put("id", "${dateKey}_${nowMs}_${dayArr.length()}")
            put("minutes", minutes)
            put("subject", cleanSubject)
            put("mode", mode)
            put("timestampMs", nowMs)
            if (questionsSolved > 0) put("questionsSolved", questionsSolved)
            if (cleanNotes.isNotEmpty()) {
                val arr = JSONArray()
                cleanNotes.forEach { arr.put(it) }
                put("mistakeNotes", arr)
            }
        }
        dayArr.put(entry)
        sessionsRoot.put(dateKey, dayArr)

        // 3. Recalculate streak & today's minutes
        val todayMins = dailyMap[today] ?: 0
        val streak = computeCurrentStreak(dailyMap, today)

        p.edit()
            .putString(KEY_DAILY_MINUTES_JSON, dailyObj.toString())
            .putString(KEY_SESSIONS_JSON, sessionsRoot.toString())
            .putString(KEY_TODAY_DATE, today)
            .putInt(KEY_TODAY_MINUTES, todayMins)
            .putString(KEY_LAST_STREAK_DATE, if (todayMins > 0) today else p.getString(KEY_LAST_STREAK_DATE, ""))
            .putInt(KEY_STREAK_DAYS, streak)
            .apply()

        return Pair(todayMins, streak)
    }

    fun computeCurrentStreak(dailyMap: Map<String, Int>, today: String = todayKey()): Int {
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        // If today has focus minutes, start counting from today; otherwise start from yesterday
        if ((dailyMap[today] ?: 0) <= 0) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        var streak = 0
        while (true) {
            val key = fmt.format(cal.time)
            if ((dailyMap[key] ?: 0) > 0) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    fun computeLongestStreak(dailyMap: Map<String, Int>): Int {
        val activeDates = dailyMap.filterValues { it > 0 }.keys.sorted()
        if (activeDates.isEmpty()) return 0
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        var longest = 1
        var current = 1
        for (i in 1 until activeDates.size) {
            val prev = fmt.parse(activeDates[i - 1])
            val curr = fmt.parse(activeDates[i])
            if (prev != null && curr != null) {
                val diffDays = ((curr.time - prev.time) / (24L * 60L * 60L * 1000L)).toInt()
                if (diffDays == 1) {
                    current++
                    if (current > longest) longest = current
                } else if (diffDays > 1) {
                    current = 1
                }
            }
        }
        return longest
    }
}
