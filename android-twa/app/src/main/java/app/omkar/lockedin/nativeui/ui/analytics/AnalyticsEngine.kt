package app.omkar.lockedin.nativeui.ui.analytics

import app.omkar.lockedin.nativeui.data.StudySessionRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Read-only Study Analytics & Streak Engine.
 *
 * Deliberately pure (no Context, no SharedPreferences, no Android framework types beyond the
 * already-presentation-free [StudySessionRecord] data class) so every rule below is unit-testable
 * on the JVM and cannot mutate study history. The Analytics screen feeds it a snapshot of the
 * existing stores; it never writes back.
 *
 * Date rules: every day boundary is derived with [Calendar.DAY_OF_YEAR] arithmetic in the device
 * time zone, so DST shifts, month ends and year ends cannot create 23/25-hour "days". Date keys
 * stay the app-wide `yyyy-MM-dd` ISO format, which sorts chronologically as plain strings.
 */
object AnalyticsEngine {

    /** Rolling trend ranges exposed by the Analytics screen. */
    enum class TrendWindow(val label: String, val days: Int) {
        WEEK("7D", 7),
        MONTH("30D", 30)
    }

    /** One point in the focus trend chart. [label] is the short axis caption. */
    data class DailyFocusPoint(
        val dateKey: String,
        val label: String,
        val minutes: Int
    )

    /** One row/slice of a subject or focus-mode breakdown. */
    data class BreakdownSlice(
        val label: String,
        val minutes: Int,
        val fraction: Float,
        val sessionCount: Int,
        val colorHex: Long
    )

    data class FocusTotals(
        val todayMinutes: Int,
        val lastSevenDaysMinutes: Int,
        val lastThirtyDaysMinutes: Int,
        val allTimeMinutes: Int,
        val activeDays: Int,
        val averagePerActiveDayMinutes: Int,
        val bestDay: DailyFocusPoint?
    )

    data class StreakSummary(
        val currentDays: Int,
        val longestDays: Int,
        val lastStudyDateKey: String?,
        val studiedToday: Boolean
    )

    data class AnalyticsReport(
        val totals: FocusTotals,
        val trend: List<DailyFocusPoint>,
        val window: TrendWindow,
        val subjects: List<BreakdownSlice>,
        val modes: List<BreakdownSlice>,
        val streaks: StreakSummary,
        val hasData: Boolean
    )

    private const val DATE_PATTERN = "yyyy-MM-dd"

    private val FALLBACK_COLORS = longArrayOf(
        0xFF38BDF8L, // sky
        0xFFFB7185L, // coral rose
        0xFFA78BFAL, // violet
        0xFF22D3EEL, // cyan
        0xFF84CC16L, // lime
        0xFFE879F9L  // fuchsia
    )

    /** Fresh formatter per call: SimpleDateFormat is not thread safe. */
    fun newDateFormatter(): SimpleDateFormat = SimpleDateFormat(DATE_PATTERN, Locale.US)

    /** Parses `yyyy-MM-dd` into a midnight-normalised calendar, or null when unparseable. */
    fun parseDate(dateKey: String): Calendar? {
        val raw = dateKey.trim()
        if (raw.isEmpty()) return null
        val parsed = try {
            newDateFormatter().parse(raw)
        } catch (_: Exception) {
            null
        } ?: return null
        return Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    /** DST-safe day shift; returns null when [dateKey] is not a valid key. */
    fun shiftDateKey(dateKey: String, deltaDays: Int): String? {
        val cal = parseDate(dateKey) ?: return null
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return newDateFormatter().format(cal.time)
    }

    /** Ascending list of [days] date keys ending at (and including) [todayKey]. */
    fun windowKeysEndingAt(todayKey: String, days: Int): List<String> {
        val count = days.coerceAtLeast(1)
        val cal = parseDate(todayKey) ?: return emptyList()
        cal.add(Calendar.DAY_OF_YEAR, -(count - 1))
        val fmt = newDateFormatter()
        return (0 until count).map {
            val key = fmt.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, 1)
            key
        }
    }

    fun intensityForMinutes(minutes: Int): Int = when {
        minutes <= 0 -> 0
        minutes <= 30 -> 1
        minutes <= 60 -> 2
        minutes <= 120 -> 3
        else -> 4
    }

    /**
     * Per-day focus minutes that agree with the rest of the app: the persisted daily bucket and the
     * logged sessions are merged with max() semantics (a session can be newer than the daily bucket,
     * and a cloud restore can top the daily bucket above its sessions). Never invents minutes.
     */
    fun unifiedDailyMinutes(
        dailyMinutes: Map<String, Int>,
        sessionsByDate: Map<String, List<StudySessionRecord>>
    ): Map<String, Int> {
        val merged = LinkedHashMap<String, Int>()
        for ((key, minutes) in dailyMinutes) {
            if (minutes > 0 && parseDate(key) != null) merged[key] = minutes
        }
        for ((key, records) in sessionsByDate) {
            if (parseDate(key) == null) continue
            val sessionMinutes = records.filter {
                it.minutes > 0 && !(it.mode.contains("stopwatch", ignoreCase = true) && it.minutes < 2)
            }.sumOf { it.minutes }
            if (sessionMinutes > (merged[key] ?: 0)) merged[key] = sessionMinutes
        }
        return merged
    }

    /** Stable per-subject colour token (Long ARGB) so charts keep the same colours every render. */
    fun colorForLabel(label: String): Long {
        val lower = label.trim().lowercase(Locale.US)
        return when {
            lower.contains("phys") -> 0xFF6366F1L
            lower.contains("chem") -> 0xFF10B981L
            lower.contains("math") -> 0xFFF59E0BL
            lower.contains("bio") || lower.contains("botan") || lower.contains("zool") -> 0xFFEC4899L
            lower.contains("informatic") || lower.contains("comp") || lower.contains("cs") || lower.contains("cod") -> 0xFF06B6D4L
            lower.contains("english") || lower.contains("hindi") || lower.contains("lang") -> 0xFFA855F7L
            lower.contains("econ") || lower.contains("account") || lower.contains("bus") -> 0xFFF97316L
            lower.contains("hist") || lower.contains("pol") || lower.contains("geo") -> 0xFFF43F5EL
            lower.contains("reason") || lower.contains("logic") || lower.contains("aptitude") -> 0xFF0EA5E9L
            lower.contains("revision") || lower.contains("mock") || lower.contains("test") -> 0xFFFACC15L
            else -> FALLBACK_COLORS[(lower.hashCode() and 0x7FFFFFFF) % FALLBACK_COLORS.size]
        }
    }

    /**
     * Current run of consecutive study days.
     *
     * A day counts when it has recorded minutes or was granted a streak recovery. Today without any
     * minutes is a grace day: it does not break a streak that ended yesterday (the day is still in
     * progress). Two or more silent days end the streak.
     */
    fun computeCurrentStreak(
        activeDates: Set<String>,
        todayKey: String,
        recoveredDates: Set<String> = emptySet()
    ): Int {
        val studied = activeDates + recoveredDates.filter { it <= todayKey }
        if (studied.isEmpty()) return 0
        var cursor = if (todayKey in studied) todayKey else (shiftDateKey(todayKey, -1) ?: return 0)
        if (cursor !in studied) return 0
        var streak = 0
        while (cursor in studied) {
            streak++
            cursor = shiftDateKey(cursor, -1) ?: break
        }
        return streak
    }

    /** Longest run of consecutive study days across all saved history. */
    fun computeLongestStreak(activeDates: Set<String>): Int {
        if (activeDates.isEmpty()) return 0
        val sorted = activeDates.sorted()
        var longest = 1
        var run = 1
        for (index in 1 until sorted.size) {
            val expected = shiftDateKey(sorted[index - 1], 1)
            if (expected != null && expected == sorted[index]) {
                run++
                if (run > longest) longest = run
            } else {
                run = 1
            }
        }
        return longest
    }

    fun analyzeStreaks(
        dailyMinutes: Map<String, Int>,
        todayKey: String,
        recoveredDates: Set<String> = emptySet()
    ): StreakSummary {
        val state = app.omkar.lockedin.nativeui.data.StreakStateProvider.compute(
            dailyMap = dailyMinutes,
            today = todayKey,
            recoveredDates = recoveredDates
        )
        val activeDates = dailyMinutes.filter { it.value > 0 && it.key <= todayKey }.keys
        val effective = activeDates + recoveredDates.filter { it <= todayKey }
        return StreakSummary(
            currentDays = state.current,
            longestDays = state.longest,
            lastStudyDateKey = effective.maxOrNull(),
            studiedToday = state.studiedToday
        )
    }

    /** Full analytics snapshot for the Analytics screen. Pure: identical inputs give identical output. */
    fun buildReport(
        dailyMinutes: Map<String, Int>,
        sessionsByDate: Map<String, List<StudySessionRecord>>,
        window: TrendWindow,
        todayKey: String,
        recoveredDates: Set<String> = emptySet()
    ): AnalyticsReport {
        val unified = unifiedDailyMinutes(dailyMinutes, sessionsByDate)
        val trendKeys = windowKeysEndingAt(todayKey, window.days)
        val trend = trendKeys.map { key ->
            DailyFocusPoint(
                dateKey = key,
                label = axisLabel(key, window.days),
                minutes = unified[key] ?: 0
            )
        }
        val pastOnly = unified.filterKeys { it <= todayKey }
        val bestEntry = pastOnly.entries
            .filter { it.value > 0 }
            .maxWithOrNull(compareBy<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key })
        val activeDays = pastOnly.count { it.value > 0 }
        val allTime = pastOnly.values.sum()

        val relevantSessions = sessionsByDate
            .filterKeys { it <= todayKey }
            .values
            .flatten()
            .filter { it.minutes > 0 && !(it.mode.contains("stopwatch", ignoreCase = true) && it.minutes < 2) }

        val subjects = buildSlices(relevantSessions) { record ->
            record.subject.trim().ifBlank { "General" }
        }
        val modes = buildSlices(relevantSessions) { record ->
            record.mode.trim().ifBlank { "Focus" }
        }

        return AnalyticsReport(
            totals = FocusTotals(
                todayMinutes = unified[todayKey] ?: 0,
                lastSevenDaysMinutes = windowKeysEndingAt(todayKey, 7).sumOf { unified[it] ?: 0 },
                lastThirtyDaysMinutes = windowKeysEndingAt(todayKey, 30).sumOf { unified[it] ?: 0 },
                allTimeMinutes = allTime,
                activeDays = activeDays,
                averagePerActiveDayMinutes = if (activeDays > 0) allTime / activeDays else 0,
                bestDay = bestEntry?.let {
                    DailyFocusPoint(dateKey = it.key, label = axisLabel(it.key, 7), minutes = it.value)
                }
            ),
            trend = trend,
            window = window,
            subjects = subjects,
            modes = modes,
            streaks = analyzeStreaks(unified, todayKey, recoveredDates),
            hasData = activeDays > 0 || relevantSessions.isNotEmpty() || trend.any { it.minutes > 0 }
        )
    }

    private fun buildSlices(
        sessions: List<StudySessionRecord>,
        labelSelector: (StudySessionRecord) -> String
    ): List<BreakdownSlice> {
        val total = sessions.sumOf { it.minutes }
        if (total <= 0) return emptyList()
        return sessions.groupBy(labelSelector)
            .map { (label, rows) ->
                val minutes = rows.sumOf { it.minutes }
                BreakdownSlice(
                    label = label,
                    minutes = minutes,
                    fraction = minutes.toFloat() / total.toFloat(),
                    sessionCount = rows.size,
                    colorHex = colorForLabel(label)
                )
            }
            .sortedWith(compareByDescending<BreakdownSlice> { it.minutes }.thenBy { it.label })
    }

    /** Weekday caption for short ranges, day-of-month for the 30-day range. */
    private fun axisLabel(dateKey: String, days: Int): String {
        val cal = parseDate(dateKey) ?: return dateKey.takeLast(2)
        return if (days <= 7) {
            SimpleDateFormat("EEE", Locale.US).format(cal.time)
        } else {
            cal.get(Calendar.DAY_OF_MONTH).toString()
        }
    }
}
