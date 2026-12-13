package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetentionLogicTest {

    @Test
    fun streakRecovery_allowsOnePerMonth_notTwo_andDoesNotFakeMinutes() {
        val dailyMap = mapOf(
            "2026-12-08" to 45,
            "2026-12-09" to 60,
            "2026-12-10" to 30,
            "2026-12-11" to 50
            // 2026-12-12 missed
        )
        val today = "2026-12-13"

        assertTrue(
            RetentionLogic.shouldOfferStreakRecovery(
                dailyMap = dailyMap,
                recoveredDates = emptySet(),
                today = today,
                lastRecoveryMonth = null,
                dismissedForDate = null
            )
        )
        assertEquals(1, RetentionLogic.remainingRecoveriesThisMonth(null, today))

        // First recovery in 2026-12 succeeds and restores 4-day streak without mutating dailyMap
        val first = RetentionLogic.applyStreakRecovery(
            dailyMap = dailyMap,
            recoveredDates = emptySet(),
            today = today,
            lastRecoveryMonth = null
        )
        assertTrue(first.applied)
        assertEquals("2026-12", first.lastRecoveryMonth)
        assertTrue("2026-12-12" in first.recoveredDates)
        assertEquals(5, first.newStreak)
        assertEquals(0, dailyMap["2026-12-12"] ?: 0)
        assertEquals(0, RetentionLogic.remainingRecoveriesThisMonth(first.lastRecoveryMonth, today))

        // Second recovery in same month (2026-12) is rejected
        val second = RetentionLogic.applyStreakRecovery(
            dailyMap = dailyMap,
            recoveredDates = first.recoveredDates,
            today = "2026-12-20",
            lastRecoveryMonth = first.lastRecoveryMonth
        )
        assertFalse(second.applied)
        assertFalse(
            RetentionLogic.shouldOfferStreakRecovery(
                dailyMap = dailyMap + ("2026-12-18" to 40),
                recoveredDates = first.recoveredDates,
                today = "2026-12-20",
                lastRecoveryMonth = first.lastRecoveryMonth,
                dismissedForDate = null
            )
        )

        // Next calendar month (2027-01) resets monthly recovery allowance
        assertEquals(1, RetentionLogic.remainingRecoveriesThisMonth(first.lastRecoveryMonth, "2027-01-02"))
    }

    @Test
    fun dailyNotification_sendsAtMostOncePerDay_andStopsAfter7DaysInactivity() {
        val today = "2026-12-13"

        // Allowed when never notified today and opened recently
        assertTrue(
            RetentionLogic.canSendDailyNotification(
                lastNotifiedDate = "2026-12-12",
                today = today,
                lastOpenedDate = "2026-12-12"
            )
        )

        // Blocked on same day (never more than one per day)
        assertFalse(
            RetentionLogic.canSendDailyNotification(
                lastNotifiedDate = today,
                today = today,
                lastOpenedDate = today
            )
        )

        // Allowed at 6 days since last open
        assertTrue(
            RetentionLogic.canSendDailyNotification(
                lastNotifiedDate = "2026-12-12",
                today = today,
                lastOpenedDate = "2026-12-07"
            )
        )

        // Stopped at 7+ days of inactivity
        assertFalse(
            RetentionLogic.canSendDailyNotification(
                lastNotifiedDate = "2026-12-06",
                today = today,
                lastOpenedDate = "2026-12-06"
            )
        )
        assertFalse(
            RetentionLogic.canSendDailyNotification(
                lastNotifiedDate = "2026-12-01",
                today = today,
                lastOpenedDate = "2026-12-01"
            )
        )
    }

    @Test
    fun dailyNotificationContent_matchesUserState() {
        val planContent = RetentionLogic.buildDailyNotificationContent(
            plannedChapters = 3,
            plannedHours = 2,
            yesterdayMinutes = 120,
            currentStreak = 5,
            isSunday = false,
            weeklyReportEnabled = true,
            weeklyTotalMinutes = 300,
            weeklyWeakestSubject = "Chemistry"
        )
        assertEquals("Today: 3 chapters, 2h planned", planContent.body)
        assertEquals(DailyNotificationTarget.STUDY_PLAN, planContent.target)

        val streakContent = RetentionLogic.buildDailyNotificationContent(
            plannedChapters = 0,
            plannedHours = 2,
            yesterdayMinutes = 240,
            currentStreak = 4,
            isSunday = false,
            weeklyReportEnabled = true,
            weeklyTotalMinutes = 300,
            weeklyWeakestSubject = "Chemistry"
        )
        assertEquals("You studied 4h yesterday — keep it going", streakContent.body)
        assertEquals(DailyNotificationTarget.FOCUS, streakContent.target)

        val pyqContent = RetentionLogic.buildDailyNotificationContent(
            plannedChapters = 0,
            plannedHours = 0,
            yesterdayMinutes = 0,
            currentStreak = 0,
            isSunday = false,
            weeklyReportEnabled = false,
            weeklyTotalMinutes = 0,
            weeklyWeakestSubject = null
        )
        assertEquals("Today's PYQ is waiting", pyqContent.body)
        assertEquals(DailyNotificationTarget.PYQ_DAILY, pyqContent.target)
    }

    @Test
    fun weeklyReport_computesTotalsBestDaySplitStreakAndSuggestion() {
        val today = "2026-12-13"
        val dailyMap = mapOf(
            // Last week (2026-11-30 .. 2026-12-06)
            "2026-12-01" to 60,
            "2026-12-04" to 90,
            // This week (2026-12-07 .. 2026-12-13)
            "2026-12-08" to 120,
            "2026-12-10" to 180,
            "2026-12-12" to 60,
            "2026-12-13" to 90
        )
        val sessions = mapOf(
            "2026-12-08" to listOf(
                StudySessionRecord("1", "2026-12-08", 120, "Physics", "Deep Work", 1L)
            ),
            "2026-12-10" to listOf(
                StudySessionRecord("2", "2026-12-10", 120, "Maths", "Deep Work", 2L),
                StudySessionRecord("3", "2026-12-10", 60, "Physics", "Pomodoro", 3L)
            ),
            "2026-12-12" to listOf(
                StudySessionRecord("4", "2026-12-12", 60, "Chemistry", "Pomodoro", 4L)
            ),
            "2026-12-13" to listOf(
                StudySessionRecord("5", "2026-12-13", 90, "Maths", "Deep Work", 5L)
            )
        )

        val report = RetentionLogic.computeWeeklyReport(
            dailyMap = dailyMap,
            sessionsByDate = sessions,
            streamSubjects = listOf("Physics", "Chemistry", "Maths"),
            recoveredDates = emptySet(),
            today = today
        )

        assertEquals(450, report.weekMinutes)
        assertEquals(150, report.lastWeekMinutes)
        assertEquals(300, report.deltaMinutes)
        assertEquals("2026-12-10", report.bestDayKey)
        assertEquals("Thu", report.bestDayLabel)
        assertEquals(180, report.bestDayMinutes)
        assertEquals(2, report.streakDays) // 2026-12-12 and 2026-12-13
        assertEquals("Chemistry is your weakest subject this week", report.suggestion)
        assertEquals("Maths", report.subjectSplit[0].subject)
        assertEquals(210, report.subjectSplit[0].minutes)
        assertEquals("Physics", report.subjectSplit[1].subject)
        assertEquals(180, report.subjectSplit[1].minutes)
        assertEquals("Chemistry", report.subjectSplit[2].subject)
        assertEquals(60, report.subjectSplit[2].minutes)
    }
}
