package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamModeLogicTest {

    @Test
    fun activeBelowFourteenDays() {
        assertTrue(ExamModeLogic.isExamModeActive(13))
        assertTrue(ExamModeLogic.isExamModeActive(7))
        assertTrue(ExamModeLogic.isExamModeActive(1))
        assertTrue(ExamModeLogic.isExamModeActive(0))
    }

    @Test
    fun inactiveAtFourteenOrMore() {
        assertFalse(ExamModeLogic.isExamModeActive(14))
        assertFalse(ExamModeLogic.isExamModeActive(30))
        assertFalse(ExamModeLogic.isExamModeActive(61))
    }

    @Test
    fun nullExamIsInactive() {
        assertFalse(ExamModeLogic.isExamModeActive(null))
    }

    @Test
    fun pastExamIsInactive() {
        assertFalse(ExamModeLogic.isExamModeActive(-1))
    }

    @Test
    fun mockReminderShowsWhenNoRecentMock() {
        val now = 1_700_000_000_000L
        assertTrue(ExamModeLogic.shouldShowMockReminder(null, now))
        assertTrue(ExamModeLogic.shouldShowMockReminder(now - 24L * 60L * 60L * 1000L, now))
        assertFalse(ExamModeLogic.shouldShowMockReminder(now - 60L * 60L * 1000L, now))
    }

    @Test
    fun roomsRouteHiddenOnlyInExamMode() {
        assertTrue(ExamModeLogic.isRouteHidden("rooms", examModeActive = true))
        assertFalse(ExamModeLogic.isRouteHidden("focus", examModeActive = true))
        assertFalse(ExamModeLogic.isRouteHidden("rooms", examModeActive = false))
    }

    @Test
    fun countdownHeadlineUsesExamModePrefix() {
        assertEquals("Exam Mode · 5 days to JEE Main", ExamModeLogic.countdownHeadline(5, "JEE Main"))
        assertEquals("Exam Mode · 1 day to JEE Main", ExamModeLogic.countdownHeadline(1, "JEE Main"))
        assertEquals("Exam Mode · JEE Main is today!", ExamModeLogic.countdownHeadline(0, "JEE Main"))
        assertEquals("", ExamModeLogic.countdownHeadline(null, "JEE Main"))
    }
}
