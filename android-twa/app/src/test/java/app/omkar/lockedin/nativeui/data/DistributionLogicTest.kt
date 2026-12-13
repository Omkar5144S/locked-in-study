package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class DistributionLogicTest {

    private fun sampleReport() = WeeklyReport(
        weekMinutes = 870,
        lastWeekMinutes = 600,
        deltaMinutes = 270,
        bestDayKey = "2026-12-10",
        bestDayLabel = "Thu",
        bestDayMinutes = 180,
        subjectSplit = listOf(
            WeeklySubjectSplit("Physics", 420),
            WeeklySubjectSplit("Organic Chem", 270),
            WeeklySubjectSplit("Maths", 180)
        ),
        streakDays = 12,
        suggestion = "Strong week! Lock in 1 revision block."
    )

    // 1. Report card renders at both sizes without clipping
    @Test
    fun reportCardLayoutFitsBothSizesWithoutClipping() {
        val report = sampleReport()
        for (format in listOf(ReportCardFormat.STORY, ReportCardFormat.SQUARE)) {
            val layout = ReportCardLayoutCalculator.compute(report, format, "Omkar")
            assertEquals(format.width, layout.width)
            assertEquals(format.height, layout.height)
            assertTrue("cardLeft >= 0", layout.cardLeft >= 0f)
            assertTrue("cardTop >= 0", layout.cardTop >= 0f)
            assertTrue("cardRight <= width", layout.cardRight <= layout.width.toFloat())
            assertTrue("cardBottom <= height", layout.cardBottom <= layout.height.toFloat())
            assertTrue("header inside card", layout.headerY > layout.cardTop)
            assertTrue("hero below header", layout.heroY > layout.headerY)
            assertTrue("subjects below hero", layout.subjectBarsTop > layout.heroY)
            val lastSubjectBottom = layout.subjectBarsTop + layout.maxSubjectsShown * layout.subjectRowHeight
            assertTrue(
                "subjects ($lastSubjectBottom) must not overlap footer (${layout.footerTop}) for $format",
                lastSubjectBottom <= layout.footerTop
            )
            assertTrue(
                "footer + QR must fit inside cardBottom for $format",
                layout.footerTop + layout.qrSize <= layout.cardBottom
            )
            assertEquals("14h 30m", layout.heroHoursText)
            assertEquals("12d streak", layout.streakText)
            assertEquals("Physics", layout.bestSubjectText)
        }
    }

    // 2. Referral code is stable per user
    @Test
    fun referralCodeIsStableAndDeterministicPerUid() {
        val code1 = ReferralLogic.deriveInviteCode("uid_user_alpha_123")
        val code2 = ReferralLogic.deriveInviteCode("uid_user_alpha_123")
        val codeOther = ReferralLogic.deriveInviteCode("uid_user_beta_456")

        assertEquals(ReferralLogic.CODE_LENGTH, code1.length)
        assertTrue(ReferralLogic.isValidCodeFormat(code1))
        assertEquals(code1, code2)
        assertNotEquals(code1, codeOther)
        assertEquals("", ReferralLogic.deriveInviteCode("   "))
        assertEquals("Join me on LOCKED-IN — code $code1", ReferralLogic.buildShareMessage(code1))
    }

    // 3. Referral only counts after a completed session (and rejects self/duplicate)
    @Test
    fun referralRequiresCompletedSessionAndRejectsSelfOrDuplicate() {
        val referrerCode = ReferralLogic.deriveInviteCode("referrer_uid_1")
        val newUserUid = "new_user_uid_2"
        val ownCode = ReferralLogic.deriveInviteCode(newUserUid)

        assertFalse(
            "Must not count before completing 1 focus session",
            ReferralLogic.canCompleteReferral(
                currentUid = newUserUid,
                enteredCode = referrerCode,
                alreadyClaimed = false,
                hasCompletedSession = false
            )
        )

        assertTrue(
            "Counts once session is completed",
            ReferralLogic.canCompleteReferral(
                currentUid = newUserUid,
                enteredCode = referrerCode,
                alreadyClaimed = false,
                hasCompletedSession = true
            )
        )

        assertFalse(
            "Must not allow claiming twice",
            ReferralLogic.canCompleteReferral(
                currentUid = newUserUid,
                enteredCode = referrerCode,
                alreadyClaimed = true,
                hasCompletedSession = true
            )
        )

        assertFalse(
            "Must not allow self-referral",
            ReferralLogic.canCompleteReferral(
                currentUid = newUserUid,
                enteredCode = ownCode,
                alreadyClaimed = false,
                hasCompletedSession = true
            )
        )
    }

    // 4. Referral cap at 10
    @Test
    fun referralRewardsCapAtTen() {
        assertEquals(10, ReferralLogic.MAX_REFERRALS)
        assertEquals(3, ReferralLogic.countNewRewardableReferrals(totalVerifiedCount = 3, alreadyRewardedCount = 0))
        assertEquals(2, ReferralLogic.countNewRewardableReferrals(totalVerifiedCount = 10, alreadyRewardedCount = 8))
        assertEquals(0, ReferralLogic.countNewRewardableReferrals(totalVerifiedCount = 15, alreadyRewardedCount = 10))
        assertEquals(0, ReferralLogic.countNewRewardableReferrals(totalVerifiedCount = 4, alreadyRewardedCount = 6))
    }

    // 5. Widget shows the right day count
    @Test
    fun examCountdownWidgetComputesExactDayCount() {
        assertNull(ExamCountdownLogic.daysUntilExam("", "2026-12-13"))
        assertNull(ExamCountdownLogic.daysUntilExam("invalid-date", "2026-12-13"))
        assertEquals(39, ExamCountdownLogic.daysUntilExam("2027-01-21", "2026-12-13"))
        assertEquals(1, ExamCountdownLogic.daysUntilExam("2026-12-14", "2026-12-13"))
        assertEquals(0, ExamCountdownLogic.daysUntilExam("2026-12-13", "2026-12-13"))
        assertEquals(-2, ExamCountdownLogic.daysUntilExam("2026-12-11", "2026-12-13"))

        assertEquals("39 days to JEE Main", ExamCountdownLogic.formatCountdownHeadline(39, "JEE Main"))
        assertEquals("1 day to JEE Main", ExamCountdownLogic.formatCountdownHeadline(1, "JEE Main"))
        assertEquals("JEE Main is today!", ExamCountdownLogic.formatCountdownHeadline(0, "JEE Main"))
        assertEquals("Set exam date in Settings", ExamCountdownLogic.formatCountdownHeadline(null, "JEE Main"))
        assertEquals("45m studied today", ExamCountdownLogic.formatTodayMinutes(45))

        val nowMs = 1_765_632_000_000L // arbitrary timestamp
        val nextMidnight = ExamCountdownLogic.nextMidnightTriggerMs(nowMs, TimeZone.getTimeZone("UTC"))
        assertTrue("Midnight alarm must be in the future", nextMidnight > nowMs)
    }
}
