package app.omkar.lockedin.nativeui.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class DailyNotificationTarget {
    STUDY_PLAN,
    FOCUS,
    PYQ_DAILY,
    WEEKLY_REPORT
}

data class DailyNotificationContent(
    val title: String,
    val body: String,
    val target: DailyNotificationTarget
)

data class StreakRecoveryResult(
    val applied: Boolean,
    val recoveredDates: Set<String>,
    val lastRecoveryMonth: String?,
    val newStreak: Int
)

data class WeeklySubjectSplit(
    val subject: String,
    val minutes: Int
)

data class WeeklyReport(
    val weekMinutes: Int,
    val lastWeekMinutes: Int,
    val deltaMinutes: Int,
    val bestDayKey: String?,
    val bestDayLabel: String?,
    val bestDayMinutes: Int,
    val subjectSplit: List<WeeklySubjectSplit>,
    val streakDays: Int,
    val suggestion: String
)

/**
 * Pure retention calculations (daily notification gating/content, monthly streak recovery,
 * and weekly report aggregation) with no Android framework dependencies for JVM unit testing.
 */
object RetentionLogic {

    private const val INACTIVITY_CUTOFF_DAYS = 7

    fun monthKey(dateKey: String): String = dateKey.take(7)

    fun addDays(dateKey: String, deltaDays: Int): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply {
            time = fmt.parse(dateKey) ?: return dateKey
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        return fmt.format(cal.time)
    }

    fun daysBetween(startDateKey: String, endDateKey: String): Int {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val start = fmt.parse(startDateKey) ?: return 0
        val end = fmt.parse(endDateKey) ?: return 0
        val diffMs = end.time - start.time
        return (diffMs / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun dayOfWeekShort(dateKey: String): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = fmt.parse(dateKey) ?: return dateKey
        return SimpleDateFormat("EEE", Locale.US).format(date)
    }

    fun formatMinutesShort(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun canSendDailyNotification(
        lastNotifiedDate: String?,
        today: String,
        lastOpenedDate: String?,
        inactivityCutoffDays: Int = INACTIVITY_CUTOFF_DAYS
    ): Boolean {
        if (lastNotifiedDate == today) return false
        if (!lastOpenedDate.isNullOrBlank()) {
            val inactiveDays = daysBetween(lastOpenedDate, today)
            if (inactiveDays >= inactivityCutoffDays) return false
        }
        return true
    }

    fun buildDailyNotificationContent(
        plannedChapters: Int,
        plannedHours: Int,
        yesterdayMinutes: Int,
        currentStreak: Int,
        isSunday: Boolean,
        weeklyReportEnabled: Boolean,
        weeklyTotalMinutes: Int,
        weeklyWeakestSubject: String?
    ): DailyNotificationContent {
        if (isSunday && weeklyReportEnabled && weeklyTotalMinutes > 0) {
            val focusHint = weeklyWeakestSubject?.takeIf { it.isNotBlank() }
                ?.let { "$it needs focus next" }
                ?: "Review your progress"
            return DailyNotificationContent(
                title = "Weekly Study Report",
                body = "${formatMinutesShort(weeklyTotalMinutes)} studied this week • $focusHint",
                target = DailyNotificationTarget.WEEKLY_REPORT
            )
        }
        if (plannedChapters > 0 && plannedHours > 0) {
            val chapterLabel = if (plannedChapters == 1) "chapter" else "chapters"
            return DailyNotificationContent(
                title = "Today's Study Plan",
                body = "Today: $plannedChapters $chapterLabel, ${plannedHours}h planned",
                target = DailyNotificationTarget.STUDY_PLAN
            )
        }
        if (currentStreak > 0 && yesterdayMinutes > 0) {
            return DailyNotificationContent(
                title = "Keep Your ${currentStreak}-Day Streak",
                body = "You studied ${formatMinutesShort(yesterdayMinutes)} yesterday — keep it going",
                target = DailyNotificationTarget.FOCUS
            )
        }
        return DailyNotificationContent(
            title = "Today's PYQ is Ready",
            body = "Today's PYQ is waiting",
            target = DailyNotificationTarget.PYQ_DAILY
        )
    }

    /** Milestone B7: subtle Today streak reinforcement text (no rewards/XP). */
    fun streakVisibilityLine(streakDays: Int): String? = when {
        streakDays >= 30 -> "${streakDays}-day streak · on fire"
        streakDays >= 14 -> "${streakDays}-day streak · lose it today?"
        else -> null
    }

    /** Milestone B7: two re-engagement tiers only (3 days off, 7 days off). */
    fun reengagementCopy(daysOff: Int): Pair<String, String>? = when {
        daysOff >= 7 -> "We saved your streak" to "We saved your streak. Start today →"
        daysOff >= 3 -> "Your streak is waiting" to "Your streak is waiting — 1 session restores it"
        else -> null
    }

    fun remainingRecoveriesThisMonth(lastRecoveryMonth: String?, today: String): Int =
        if (lastRecoveryMonth == monthKey(today)) 0 else 1

    fun shouldOfferStreakRecovery(
        dailyMap: Map<String, Int>,
        recoveredDates: Set<String>,
        today: String,
        lastRecoveryMonth: String?,
        dismissedForDate: String?
    ): Boolean {
        if (remainingRecoveriesThisMonth(lastRecoveryMonth, today) <= 0) return false
        val yesterday = addDays(today, -1)
        if (dismissedForDate == yesterday) return false
        val yesterdayActive = (dailyMap[yesterday] ?: 0) > 0 || yesterday in recoveredDates
        if (yesterdayActive) return false
        val dayBefore = addDays(today, -2)
        return (dailyMap[dayBefore] ?: 0) > 0 || dayBefore in recoveredDates
    }

    fun applyStreakRecovery(
        dailyMap: Map<String, Int>,
        recoveredDates: Set<String>,
        today: String,
        lastRecoveryMonth: String?
    ): StreakRecoveryResult {
        val currentMonth = monthKey(today)
        if (lastRecoveryMonth == currentMonth) {
            return StreakRecoveryResult(
                applied = false,
                recoveredDates = recoveredDates,
                lastRecoveryMonth = lastRecoveryMonth,
                newStreak = computeStreakWithRecovery(dailyMap, recoveredDates, today)
            )
        }
        val yesterday = addDays(today, -1)
        val updatedDates = recoveredDates + yesterday
        return StreakRecoveryResult(
            applied = true,
            recoveredDates = updatedDates,
            lastRecoveryMonth = currentMonth,
            newStreak = computeStreakWithRecovery(dailyMap, updatedDates, today)
        )
    }

    fun computeStreakWithRecovery(
        dailyMap: Map<String, Int>,
        recoveredDates: Set<String>,
        today: String
    ): Int {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply {
            time = fmt.parse(today) ?: return 0
        }
        val todayActive = (dailyMap[today] ?: 0) > 0 || today in recoveredDates
        if (!todayActive) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        var streak = 0
        while (true) {
            val key = fmt.format(cal.time)
            if ((dailyMap[key] ?: 0) > 0 || key in recoveredDates) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    fun computeWeeklyReport(
        dailyMap: Map<String, Int>,
        sessionsByDate: Map<String, List<StudySessionRecord>>,
        streamSubjects: List<String>,
        recoveredDates: Set<String> = emptySet(),
        today: String
    ): WeeklyReport {
        val thisWeekKeys = (6 downTo 0).map { offset -> addDays(today, -offset) }
        val lastWeekKeys = (13 downTo 7).map { offset -> addDays(today, -offset) }

        val weekMinutes = thisWeekKeys.sumOf { (dailyMap[it] ?: 0).coerceAtLeast(0) }
        val lastWeekMinutes = lastWeekKeys.sumOf { (dailyMap[it] ?: 0).coerceAtLeast(0) }
        val deltaMinutes = weekMinutes - lastWeekMinutes

        val bestDayEntry = thisWeekKeys
            .map { key -> key to (dailyMap[key] ?: 0).coerceAtLeast(0) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }

        val subjectTotals = mutableMapOf<String, Int>()
        for (dateKey in thisWeekKeys) {
            val daySessions = sessionsByDate[dateKey].orEmpty().filter { it.minutes > 0 }
            var sessionSum = 0
            for (session in daySessions) {
                val subj = session.subject.trim().ifBlank { "Other focus" }
                subjectTotals[subj] = (subjectTotals[subj] ?: 0) + session.minutes
                sessionSum += session.minutes
            }
            val dayTotal = (dailyMap[dateKey] ?: 0).coerceAtLeast(0)
            val remainder = (dayTotal - sessionSum).coerceAtLeast(0)
            if (remainder > 0) {
                subjectTotals["Other focus"] = (subjectTotals["Other focus"] ?: 0) + remainder
            }
        }

        val subjectSplit = subjectTotals.entries
            .sortedByDescending { it.value }
            .map { WeeklySubjectSplit(subject = it.key, minutes = it.value) }

        val streakDays = computeStreakWithRecovery(dailyMap, recoveredDates, today)

        val suggestion = buildWeeklySuggestion(
            weekMinutes = weekMinutes,
            subjectTotals = subjectTotals,
            streamSubjects = streamSubjects
        )

        return WeeklyReport(
            weekMinutes = weekMinutes,
            lastWeekMinutes = lastWeekMinutes,
            deltaMinutes = deltaMinutes,
            bestDayKey = bestDayEntry?.first,
            bestDayLabel = bestDayEntry?.first?.let { dayOfWeekShort(it) },
            bestDayMinutes = bestDayEntry?.second ?: 0,
            subjectSplit = subjectSplit,
            streakDays = streakDays,
            suggestion = suggestion
        )
    }

    private fun buildWeeklySuggestion(
        weekMinutes: Int,
        subjectTotals: Map<String, Int>,
        streamSubjects: List<String>
    ): String {
        if (weekMinutes <= 0) {
            return "Start with one 25m focus session today"
        }
        val hasTaggedSessions = subjectTotals.entries.any { (key, mins) ->
            mins > 0 &&
                !key.equals("Other focus", ignoreCase = true) &&
                !key.equals("General", ignoreCase = true) &&
                key.isNotBlank()
        }
        if (!hasTaggedSessions) {
            return "No subject tags this week — tag sessions to see balance."
        }
        val candidates = streamSubjects
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val weakest = if (candidates.isNotEmpty()) {
            candidates.minByOrNull { subj ->
                subjectTotals.entries.firstOrNull { it.key.equals(subj, ignoreCase = true) }?.value ?: 0
            }
        } else {
            subjectTotals.entries.minByOrNull { it.value }?.key
        }
        return if (!weakest.isNullOrBlank()) {
            "$weakest is your weakest subject this week"
        } else {
            "Keep logging subject tags for sharper insights"
        }
    }
}
