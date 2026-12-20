package app.omkar.lockedin.nativeui.ui.usage

import app.omkar.lockedin.nativeui.data.LectureCheckpoint
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.StudySessionRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class HeatmapCell(
    val dateKey: String,
    val minutes: Int,
    val intensity: Int,
    val inCurrentStreak: Boolean,
    val subjects: Map<String, Int>,
    val isInRange: Boolean
)

data class HeatmapData(
    val columns: List<List<HeatmapCell>>,
    val monthLabels: List<Pair<Int, String>>,
    val currentStreak: Int,
    val totalDaysActive: Int
)

enum class BestTimeRange(val label: String, val days: Int?) {
    THIS_WEEK("This Week", 7),
    THIS_MONTH("This Month", 30),
    ALL_TIME("All Time", null)
}

data class BestTimeStats(
    val hourlyAverageMinutes: List<Float>,
    val peakStartHour: Int,
    val peakEndHour: Int,
    val peakLabel: String,
    val hasData: Boolean,
    val sessionCount: Int = 0
)

data class SubjectSegment(
    val subject: String,
    val minutes: Int,
    val fraction: Float,
    val sessionCount: Int,
    val chaptersCount: Int,
    val colorHex: Long
)

data class WeekSubjectBalance(
    val weekLabel: String,
    val startDateKey: String,
    val totalMinutes: Int,
    val segments: List<SubjectSegment>
)

data class SubjectBalanceReport(
    val weeks: List<WeekSubjectBalance>,
    val neglectedSubjects: List<String>
)

data class DistractionEvent(
    val packageName: String,
    val appName: String,
    val timestampMs: Long
)

data class DistractionAppSummary(
    val packageName: String,
    val appName: String,
    val openCount: Int,
    val timesFormatted: List<String>
)

data class ScreenTimeBreakdown(
    val totalMinutes: Int,
    val productiveMinutes: Int,
    val distractingMinutes: Int,
    val neutralOtherMinutes: Int
)

data class DistractionScoreReport(
    val score: Int,
    val verdict: String,
    val nextAction: String,
    val sevenDayScores: List<Int>,
    val distractingOpensCount: Int,
    val earlyStoppedCount: Int,
    val cleanSessionsCount: Int,
    val appBreakdown: List<DistractionAppSummary>,
    val hasSufficientData: Boolean = true
)

object UsageInsightsCalculator {

    fun computeScreenTimeBreakdown(
        totalMinutes: Int,
        productiveMinutes: Int,
        distractingMinutes: Int
    ): ScreenTimeBreakdown {
        val safeProd = productiveMinutes.coerceAtLeast(0)
        val safeDist = distractingMinutes.coerceAtLeast(0)
        val safeTotal = totalMinutes.coerceAtLeast(safeProd + safeDist)
        val neutral = (safeTotal - safeProd - safeDist).coerceAtLeast(0)
        return ScreenTimeBreakdown(
            totalMinutes = safeProd + safeDist + neutral,
            productiveMinutes = safeProd,
            distractingMinutes = safeDist,
            neutralOtherMinutes = neutral
        )
    }

    fun shortWeekdayLabel(dateKey: String): String {
        val parsed = runCatching { newDateFmt().parse(dateKey.trim()) }.getOrNull() ?: return dateKey.takeLast(2)
        return SimpleDateFormat("EEE", Locale.US).format(parsed)
    }

    private fun newDateFmt(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun newMonthFmt(): SimpleDateFormat = SimpleDateFormat("MMM", Locale.US)
    private fun newTimeFmt(): SimpleDateFormat = SimpleDateFormat("HH:mm", Locale.US)

    fun intensityForMinutes(minutes: Int): Int = when {
        minutes <= 0 -> 0
        minutes <= 30 -> 1
        minutes <= 60 -> 2
        minutes <= 120 -> 3
        else -> 4
    }

    fun buildHeatmapGrid(
        dailyMinutes: Map<String, Int>,
        sessionsByDate: Map<String, List<StudySessionRecord>>,
        recoveredDates: Set<String> = emptySet(),
        todayKey: String = StudyHistoryStore.todayKey()
    ): HeatmapData {
        val fmt = newDateFmt()
        val monthFmt = newMonthFmt()
        val todayDate = fmt.parse(todayKey) ?: Date()
        val todayCal = Calendar.getInstance().apply {
            time = todayDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val currentStreak = app.omkar.lockedin.nativeui.data.StreakStateProvider.compute(
            dailyMap = dailyMinutes,
            today = todayKey,
            recoveredDates = recoveredDates
        ).current
        val streakDates = computeStreakDateSet(dailyMinutes, recoveredDates, todayKey, currentStreak)

        // End at the end of today's week (Saturday) so the 53x7 grid aligns cleanly by Sunday..Saturday.
        val endOffsetToSat = Calendar.SATURDAY - todayCal.get(Calendar.DAY_OF_WEEK)
        val gridEndCal = (todayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, endOffsetToSat)
        }
        val totalCells = 53 * 7
        val gridStartCal = (gridEndCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -(totalCells - 1))
        }
        val rangeStartCal = (todayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -364)
        }

        val columns = mutableListOf<List<HeatmapCell>>()
        val monthLabels = mutableListOf<Pair<Int, String>>()
        var lastLabeledMonth = -1
        var activeDays = 0

        val cursor = gridStartCal.clone() as Calendar
        for (col in 0 until 53) {
            val rows = mutableListOf<HeatmapCell>()
            for (row in 0 until 7) {
                val dateKey = fmt.format(cursor.time)
                val inRange = !cursor.before(rangeStartCal) && !cursor.after(todayCal)
                val mins = if (inRange) (dailyMinutes[dateKey] ?: 0) else 0
                if (inRange && mins > 0) activeDays++

                val sessions = if (inRange) sessionsByDate[dateKey].orEmpty() else emptyList()
                val subjects = if (inRange) {
                    val grouped = sessions.groupBy { it.subject }
                        .mapValues { (_, list) -> list.sumOf { it.minutes } }
                        .toMutableMap()
                    val sessionSum = grouped.values.sum()
                    val remainder = (mins - sessionSum).coerceAtLeast(0)
                    if (remainder > 0 && grouped.isEmpty()) {
                        grouped["Focus"] = remainder
                    }
                    grouped
                } else {
                    emptyMap()
                }

                if (row == 0 && inRange) {
                    val month = cursor.get(Calendar.MONTH)
                    if (month != lastLabeledMonth) {
                        monthLabels.add(col to monthFmt.format(cursor.time))
                        lastLabeledMonth = month
                    }
                }

                rows.add(
                    HeatmapCell(
                        dateKey = dateKey,
                        minutes = mins,
                        intensity = if (inRange) intensityForMinutes(mins) else 0,
                        inCurrentStreak = inRange && dateKey in streakDates,
                        subjects = subjects,
                        isInRange = inRange
                    )
                )
                cursor.add(Calendar.DAY_OF_YEAR, 1)
            }
            columns.add(rows)
        }

        return HeatmapData(
            columns = columns,
            monthLabels = monthLabels,
            currentStreak = currentStreak,
            totalDaysActive = activeDays
        )
    }

    private fun computeStreakDateSet(
        dailyMinutes: Map<String, Int>,
        recoveredDates: Set<String>,
        todayKey: String,
        streakLength: Int
    ): Set<String> {
        if (streakLength <= 0) return emptySet()
        val fmt = newDateFmt()
        val cal = Calendar.getInstance().apply {
            time = fmt.parse(todayKey) ?: Date()
        }
        val todayMins = dailyMinutes[todayKey] ?: 0
        if (todayMins <= 0 && todayKey !in recoveredDates) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        val result = mutableSetOf<String>()
        repeat(streakLength) {
            val key = fmt.format(cal.time)
            if ((dailyMinutes[key] ?: 0) > 0 || key in recoveredDates) {
                result.add(key)
            }
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return result
    }

    fun computeBestTime(
        sessionsByDate: Map<String, List<StudySessionRecord>>,
        range: BestTimeRange,
        todayKey: String = StudyHistoryStore.todayKey()
    ): BestTimeStats {
        val fmt = newDateFmt()
        val todayDate = fmt.parse(todayKey) ?: Date()
        val cutoffKey = range.days?.let { days ->
            val cal = Calendar.getInstance().apply {
                time = todayDate
                add(Calendar.DAY_OF_YEAR, -(days - 1))
            }
            fmt.format(cal.time)
        }

        val filteredDays = sessionsByDate.filterKeys { key ->
            key <= todayKey && (cutoffKey == null || key >= cutoffKey)
        }

        val hourlyTotals = FloatArray(24)
        var totalSessions = 0
        val cal = Calendar.getInstance()
        for ((_, sessions) in filteredDays) {
            for (session in sessions) {
                if (session.minutes <= 0) continue
                if (StudyHistoryStore.isAccidentalShortStopwatch(session.mode, session.minutes)) continue
                if (session.timestampMs <= 0L) continue
                totalSessions++
                val startMs = (session.timestampMs - session.minutes * 60_000L).coerceAtLeast(0L)
                cal.timeInMillis = startMs
                val hour = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                hourlyTotals[hour] += session.minutes.toFloat()
            }
        }

        if (totalSessions == 0) {
            return BestTimeStats(
                hourlyAverageMinutes = List(24) { 0f },
                peakStartHour = 6,
                peakEndHour = 8,
                peakLabel = "Complete a focus session to discover your peak hours",
                hasData = false
            )
        }

        val activeDayCount = filteredDays.values.count { day ->
            day.any { it.minutes > 0 && !StudyHistoryStore.isAccidentalShortStopwatch(it.mode, it.minutes) && it.timestampMs > 0L }
        }
            .coerceAtLeast(1)
        val averages = hourlyTotals.map { it / activeDayCount.toFloat() }

        var bestStart = 0
        var bestWindowSum = -1f
        for (h in 0 until 24) {
            val next = (h + 1) % 24
            val windowSum = averages[h] + averages[next]
            if (windowSum > bestWindowSum) {
                bestWindowSum = windowSum
                bestStart = h
            }
        }
        val bestEnd = (bestStart + 2) % 24
        val label = String.format(Locale.US, "You focus best at %02d:00–%02d:00", bestStart, bestEnd)

        return BestTimeStats(
            hourlyAverageMinutes = averages,
            peakStartHour = bestStart,
            peakEndHour = bestEnd,
            peakLabel = label,
            hasData = true,
            sessionCount = totalSessions
        )
    }

    fun computeSubjectBalance(
        sessionsByDate: Map<String, List<StudySessionRecord>>,
        checkpointsByDate: Map<String, List<LectureCheckpoint>> = emptyMap(),
        todayKey: String = StudyHistoryStore.todayKey(),
        numWeeks: Int = 4
    ): SubjectBalanceReport {
        val fmt = newDateFmt()
        val labelFmt = SimpleDateFormat("dd MMM", Locale.US)
        val todayDate = fmt.parse(todayKey) ?: Date()
        val endCal = Calendar.getInstance().apply {
            time = todayDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val weeks = mutableListOf<WeekSubjectBalance>()
        for (w in (numWeeks - 1) downTo 0) {
            val weekEnd = (endCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -w * 7) }
            val weekStart = (weekEnd.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }

            val dateKeys = mutableListOf<String>()
            val c = weekStart.clone() as Calendar
            repeat(7) {
                dateKeys.add(fmt.format(c.time))
                c.add(Calendar.DAY_OF_YEAR, 1)
            }

            val weekSessions = dateKeys.flatMap { sessionsByDate[it].orEmpty() }
                .filter {
                    it.minutes > 0 &&
                        !it.subject.contains("break", ignoreCase = true) &&
                        !StudyHistoryStore.isAccidentalShortStopwatch(it.mode, it.minutes)
                }
            val weekCheckpoints = dateKeys.flatMap { checkpointsByDate[it].orEmpty() }

            val bySubject = weekSessions.groupBy { it.subject }
            val totalMinutes = weekSessions.sumOf { it.minutes }

            val segments = if (totalMinutes > 0) {
                bySubject.entries
                    .map { (subject, list) ->
                        val mins = list.sumOf { it.minutes }
                        val checkpointsCount = weekCheckpoints.count {
                            it.subject.equals(subject, ignoreCase = true)
                        }
                        SubjectSegment(
                            subject = subject,
                            minutes = mins,
                            fraction = mins.toFloat() / totalMinutes.toFloat(),
                            sessionCount = list.size,
                            chaptersCount = checkpointsCount,
                            colorHex = StudyHistoryStore.subjectVisualToken(subject).colorHex
                        )
                    }
                    .sortedByDescending { it.minutes }
            } else {
                emptyList()
            }

            val weekLabel = if (w == 0) "This week" else labelFmt.format(weekStart.time)
            weeks.add(
                WeekSubjectBalance(
                    weekLabel = weekLabel,
                    startDateKey = fmt.format(weekStart.time),
                    totalMinutes = totalMinutes,
                    segments = segments
                )
            )
        }

        // Detect subjects under 10% for two consecutive recent weeks (when both weeks have activity).
        val neglected = mutableListOf<String>()
        if (weeks.size >= 2) {
            val prevWeek = weeks[weeks.size - 2]
            val currWeek = weeks[weeks.size - 1]
            if (prevWeek.totalMinutes > 0 && currWeek.totalMinutes > 0) {
                val allSubjects = weeks.flatMap { wk -> wk.segments.map { it.subject } }.distinct()
                for (subject in allSubjects) {
                    if (subject.equals("All Subjects", ignoreCase = true) ||
                        subject.equals("All", ignoreCase = true)
                    ) continue
                    val prevFrac = prevWeek.segments.firstOrNull { it.subject == subject }?.fraction ?: 0f
                    val currFrac = currWeek.segments.firstOrNull { it.subject == subject }?.fraction ?: 0f
                    if (prevFrac < 0.10f && currFrac < 0.10f) {
                        neglected.add(subject)
                    }
                }
            }
        }

        return SubjectBalanceReport(
            weeks = weeks,
            neglectedSubjects = neglected
        )
    }

    fun computeDistractionScore(
        sessionsByDate: Map<String, List<StudySessionRecord>>,
        distractionEvents: List<DistractionEvent>,
        todayKey: String = StudyHistoryStore.todayKey()
    ): DistractionScoreReport {
        val fmt = newDateFmt()
        val timeFmt = newTimeFmt()
        val todayDate = fmt.parse(todayKey) ?: Date()
        val dayKeys = (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                time = todayDate
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            fmt.format(cal.time)
        }

        val sevenDayScores = mutableListOf<Int>()
        val matchedEventsAll = mutableListOf<DistractionEvent>()
        var totalEarlyStopped = 0
        var totalCleanSessions = 0
        var totalFocusMinutes = 0
        var totalCleanMinutes = 0

        for (dayKey in dayKeys) {
            val sessions = sessionsByDate[dayKey].orEmpty()
                .filter {
                    it.minutes > 0 &&
                        !it.mode.contains("break", ignoreCase = true) &&
                        !StudyHistoryStore.isAccidentalShortStopwatch(it.mode, it.minutes)
                }

            val dayEventsMatched = mutableListOf<DistractionEvent>()
            var dayEarlyStopped = 0
            var dayClean = 0

            for (session in sessions) {
                totalFocusMinutes += session.minutes
                val endMs = session.timestampMs
                val startMs = (endMs - session.minutes * 60_000L).coerceAtLeast(0L)
                val opensInSession = if (endMs > 0L) {
                    distractionEvents.filter { ev -> ev.timestampMs in startMs..endMs }
                } else {
                    emptyList()
                }
                dayEventsMatched.addAll(opensInSession)

                val isStopwatch = session.mode.contains("stopwatch", ignoreCase = true)
                val abandonedEarly = session.mode.contains("early", ignoreCase = true) ||
                    session.mode.contains("abandon", ignoreCase = true) ||
                    (!isStopwatch && session.minutes < 13)
                if (abandonedEarly) {
                    dayEarlyStopped++
                } else if (opensInSession.isEmpty()) {
                    dayClean++
                    totalCleanMinutes += session.minutes
                }
            }

            matchedEventsAll.addAll(dayEventsMatched)
            totalEarlyStopped += dayEarlyStopped
            totalCleanSessions += dayClean

            val dayScore = scoreFromCounts(
                distractingOpens = dayEventsMatched.size,
                earlyStopped = dayEarlyStopped,
                cleanSessions = dayClean
            )
            sevenDayScores.add(dayScore)
        }

        val totalSessions = totalCleanSessions + totalEarlyStopped
        val hasSufficientData = totalSessions >= 1 && totalFocusMinutes >= 10

        val rawOverallScore = scoreFromCounts(
            distractingOpens = matchedEventsAll.size,
            earlyStopped = totalEarlyStopped,
            cleanSessions = totalCleanSessions
        )
        val highFocusRatio = totalFocusMinutes > 0 &&
            (totalCleanMinutes.toFloat() / totalFocusMinutes.toFloat()) >= 0.65f &&
            totalCleanSessions >= totalEarlyStopped
        val overallScore = if (!hasSufficientData) {
            0
        } else if (highFocusRatio) {
            rawOverallScore.coerceAtLeast(55)
        } else {
            rawOverallScore
        }

        val verdict = when {
            !hasSufficientData -> "Not enough data"
            overallScore >= 80 -> "Locked in"
            overallScore >= 50 || highFocusRatio -> "Mostly focused"
            else -> "Easily distracted"
        }

        val nextAction = when {
            !hasSufficientData ->
                "Complete at least 10 minutes of focus to calculate your distraction score."
            matchedEventsAll.isNotEmpty() -> {
                val topApp = matchedEventsAll.groupingBy { it.appName }.eachCount().maxByOrNull { it.value }?.key
                if (topApp != null) {
                    "Next step: add $topApp to your focus blocklist before your next session."
                } else {
                    "Next step: turn on Strict Focus Mode during your peak study hours."
                }
            }
            totalEarlyStopped > 0 ->
                "Next step: try a shorter 25-minute timer to build steady completion momentum."
            else ->
                "Next step: keep your current rhythm—steady sessions keep distractions low."
        }

        val appBreakdown = matchedEventsAll
            .groupBy { it.packageName }
            .map { (pkg, events) ->
                val sorted = events.sortedByDescending { it.timestampMs }
                DistractionAppSummary(
                    packageName = pkg,
                    appName = sorted.first().appName,
                    openCount = sorted.size,
                    timesFormatted = sorted.take(5).map { timeFmt.format(Date(it.timestampMs)) }
                )
            }
            .sortedByDescending { it.openCount }

        return DistractionScoreReport(
            score = overallScore,
            verdict = verdict,
            nextAction = nextAction,
            sevenDayScores = sevenDayScores,
            distractingOpensCount = matchedEventsAll.size,
            earlyStoppedCount = totalEarlyStopped,
            cleanSessionsCount = totalCleanSessions,
            appBreakdown = appBreakdown,
            hasSufficientData = hasSufficientData
        )
    }

    fun scoreFromCounts(
        distractingOpens: Int,
        earlyStopped: Int,
        cleanSessions: Int
    ): Int {
        val raw = 100 - (distractingOpens * 8) - (earlyStopped * 10) + (cleanSessions * 3)
        return raw.coerceIn(0, 100)
    }

    fun buildLast30DaysCsv(
        dailyMinutes: Map<String, Int>,
        sessionsByDate: Map<String, List<StudySessionRecord>>,
        todayKey: String = StudyHistoryStore.todayKey()
    ): String {
        val fmt = newDateFmt()
        val todayDate = fmt.parse(todayKey) ?: Date()
        val cal = Calendar.getInstance().apply {
            time = todayDate
            add(Calendar.DAY_OF_YEAR, -29)
        }

        val sb = StringBuilder()
        sb.appendLine("date,total_minutes,sessions_count,subjects,questions_solved")
        repeat(30) {
            val dateKey = fmt.format(cal.time)
            val sessions = sessionsByDate[dateKey].orEmpty()
            val totalMins = maxOf(dailyMinutes[dateKey] ?: 0, sessions.sumOf { it.minutes })
            val subjects = sessions.map { it.subject }.distinct().joinToString("; ")
            val questions = sessions.sumOf { it.questionsSolved }
            sb.append(csvEscape(dateKey)).append(',')
                .append(totalMins).append(',')
                .append(sessions.size).append(',')
                .append(csvEscape(subjects)).append(',')
                .append(questions).appendLine()
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        if (value.none { it == ',' || it == '"' || it == '\n' || it == '\r' }) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }
}
