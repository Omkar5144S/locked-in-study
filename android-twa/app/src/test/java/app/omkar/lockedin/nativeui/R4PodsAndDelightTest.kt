package app.omkar.lockedin.nativeui

import app.omkar.lockedin.TodaysThreeWidgetProvider
import app.omkar.lockedin.nativeui.data.DailyMissionEngine
import app.omkar.lockedin.nativeui.data.DailyQuestEngine
import app.omkar.lockedin.nativeui.data.DailyQuestId
import app.omkar.lockedin.nativeui.data.DailyQuestProgress
import app.omkar.lockedin.nativeui.data.EconomyLogic
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.RecapExtras
import app.omkar.lockedin.nativeui.data.ReportCardFormat
import app.omkar.lockedin.nativeui.data.ReportCardLayoutCalculator
import app.omkar.lockedin.nativeui.data.WeeklyReport
import app.omkar.lockedin.nativeui.data.WeeklySubjectSplit
import app.omkar.lockedin.nativeui.ui.rooms.PodCheckIn
import app.omkar.lockedin.nativeui.ui.rooms.PodLogic
import app.omkar.lockedin.nativeui.ui.rooms.RoomMessage
import app.omkar.lockedin.nativeui.ui.rooms.StudyPod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class R4PodsAndDelightTest {

    @Test
    fun podCheckInEncodeDecodeRoundTrip() {
        val wire = PodLogic.encodeCheckIn(45, "2026-12-17", "Finished Electrostatics PYQs")
        val msg = RoomMessage(
            id = "m1",
            senderName = "Omkar",
            text = wire,
            timestampMs = 1_700_000_000L,
            isSelf = true,
            senderUid = "uid_1"
        )
        val decoded = PodLogic.decodeCheckIn(msg)!!
        assertEquals(45, decoded.minutesStudied)
        assertEquals("2026-12-17", decoded.dayKey)
        assertEquals("Finished Electrostatics PYQs", decoded.note)
        assertEquals("uid_1", decoded.senderUid)
    }

    @Test
    fun podSevenDaySummaryAndStreakExcludeBlockedPeers() {
        val checkIns = listOf(
            PodCheckIn("1", "u1", "A", 60, "Physics", "2026-12-17", 10L),
            PodCheckIn("2", "u2", "B", 120, "Chem", "2026-12-16", 9L),
            PodCheckIn("3", "blocked_u", "Spam", 999, "Spam", "2026-12-17", 8L),
            PodCheckIn("4", "u1", "A", 90, "Maths", "2026-12-15", 7L),
            PodCheckIn("5", "u1", "A", 300, "Old", "2026-12-01", 1L)
        )
        val summary = PodLogic.computeSevenDaySummary(
            checkIns = checkIns,
            weeklyTargetMinutes = 600,
            blockedUids = setOf("blocked_u"),
            todayKey = "2026-12-17"
        )
        assertEquals(270, summary.totalMinutes)
        assertEquals(3, summary.podStreakDays)
        assertEquals(1, summary.todayCheckInCount)
        assertTrue(summary.progressFraction in 0.44f..0.46f)
    }

    @Test
    fun podDeepLinkParsingAndShareText() {
        assertEquals("POD7X2", PodLogic.parsePodDeepLink("lockedin://pod/pod7x2?utm=share"))
        assertEquals("AB12CD", PodLogic.parsePodDeepLink("https://lockedin.study/pod/ab12cd"))
        assertNull(PodLogic.parsePodDeepLink("lockedin://focus"))
        assertNull(PodLogic.parsePodDeepLink("lockedin://pod/ab"))

        val pod = StudyPod(podId = "POD7X2", name = "JEE 99%ile", examGoal = "JEE Main", weeklyTargetMinutes = 900)
        val share = PodLogic.buildInviteShareText(pod, "REF999")
        assertTrue(share.contains("lockedin://pod/POD7X2"))
        assertTrue(share.contains("REF999"))
        assertTrue(share.contains("900m"))
    }

    @Test
    fun dailyQuestsAndStreakMilestonesAndPetEvolution() {
        val progress = DailyQuestProgress(
            dayKey = "2026-12-17",
            reviewCards = 12,
            focusMinutes = 25,
            pyqSolved = 4,
            claimedIds = setOf(DailyQuestId.FOCUS_25M)
        )
        val quests = DailyQuestEngine.evaluateQuests(progress)
        val reviewQuest = quests.first { it.quest == DailyQuestId.REVIEW_CARDS }
        val focusQuest = quests.first { it.quest == DailyQuestId.FOCUS_25M }
        val pyqQuest = quests.first { it.quest == DailyQuestId.PYQ_10 }

        assertTrue(reviewQuest.completed && !reviewQuest.claimed)
        assertTrue(focusQuest.completed && focusQuest.claimed)
        assertFalse(pyqQuest.completed)

        assertEquals(7, DailyQuestEngine.newlyReachedMilestone(7, setOf(3)))
        assertEquals(14, DailyQuestEngine.nextStreakMilestone(7))

        val base = EconomyState(coins = 50, petXp = 0)
        val afterReview = EconomyLogic.applyReviewProgress(base, cardsReviewed = 10, nowMs = 100L)
        assertTrue(afterReview.petXp > base.petXp)
        assertTrue(afterReview.coins > base.coins)
        assertEquals(PetMood.CELEBRATING, afterReview.petMoodRaw)

        val afterPyq = EconomyLogic.applyPyqProgress(afterReview, answeredCount = 10, accuracyPercent = 80, nowMs = 200L)
        assertTrue(afterPyq.petXp > afterReview.petXp)

        val mockReaction = DailyQuestEngine.reactionForMock(accuracyPercent = 82, answeredCount = 15)
        assertTrue(mockReaction.celebrate)
        assertTrue(mockReaction.title.contains("82%"))
    }

    @Test
    fun weeklyReportCardLayoutsHaveNoClippingWithRecapExtras() {
        val report = WeeklyReport(
            weekMinutes = 745,
            lastWeekMinutes = 610,
            deltaMinutes = 135,
            bestDayKey = "2026-12-16",
            bestDayLabel = "Wed",
            bestDayMinutes = 180,
            subjectSplit = listOf(
                WeeklySubjectSplit("Physics", 320),
                WeeklySubjectSplit("Chemistry", 240),
                WeeklySubjectSplit("Maths", 185)
            ),
            streakDays = 9,
            suggestion = "Keep steady pace"
        )
        val extras = RecapExtras(
            masteryDeltaText = "Constellation: 5/8 chapters strong",
            mockTrendText = "Mock trend: 74% (+8% vs prev)",
            constellationNodes = listOf(0.8f, 0.6f, 0.9f, 0.4f),
            constellationSummary = "120 PYQs • 74% accuracy",
            inviteCode = "OMK123"
        )
        for (format in ReportCardFormat.entries) {
            val layout = ReportCardLayoutCalculator.compute(report, format, "Omkar", extras)
            assertTrue(layout.insightsBandTop < layout.footerTop)
            assertTrue(layout.footerTop + layout.qrSize <= layout.cardBottom)
            assertEquals("OMK123", layout.extras.inviteCode)
        }
    }

    @Test
    fun todaysThreeWidgetFormatsMissionsAndFallback() {
        val fallback = TodaysThreeWidgetProvider.formatMissionLines(emptyList())
        assertEquals(3, fallback.size)
        assertTrue(fallback[0].startsWith("1."))

        val missions = DailyMissionEngine.rank(
            DailyMissionEngine.Inputs(minutesToday = 0, streakDays = 3, dueCards = 8, availableMinutes = 60)
        )
        val formatted = TodaysThreeWidgetProvider.formatMissionLines(missions)
        assertEquals(3, formatted.size)
        assertTrue(formatted[0].startsWith("1."))
    }
}
