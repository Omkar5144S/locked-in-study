package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamDayLogicTest {

    @Test
    fun examDayStateAtZero() {
        assertTrue(ExamDayLogic.isExamDay(0))
        assertFalse(ExamDayLogic.isPostExamWeek(0))
        assertEquals(ExamDayLogic.DayState.EXAM_DAY, ExamDayLogic.modeFor(0))
        assertFalse(ExamDayLogic.shouldShowNewContent(0))
    }

    @Test
    fun postExamWeekCoversMinusSevenToMinusOne() {
        assertTrue(ExamDayLogic.isPostExamWeek(-1))
        assertTrue(ExamDayLogic.isPostExamWeek(-7))
        assertFalse(ExamDayLogic.isPostExamWeek(-8))
        assertEquals(ExamDayLogic.DayState.POST_EXAM_WEEK, ExamDayLogic.modeFor(-3))
        assertTrue(ExamDayLogic.shouldShowNewContent(-3))
    }

    @Test
    fun normalDaysShowNewContent() {
        assertEquals(ExamDayLogic.DayState.NORMAL, ExamDayLogic.modeFor(10))
        assertEquals(ExamDayLogic.DayState.NORMAL, ExamDayLogic.modeFor(null))
        assertTrue(ExamDayLogic.shouldShowNewContent(1))
    }

    @Test
    fun feedbackKeyAndClamp() {
        assertEquals("exam_feedback_jee_main", ExamDayLogic.feedbackPrefKey("jee_main"))
        assertEquals(1, ExamDayLogic.clampRating(0))
        assertEquals(5, ExamDayLogic.clampRating(9))
    }
}
