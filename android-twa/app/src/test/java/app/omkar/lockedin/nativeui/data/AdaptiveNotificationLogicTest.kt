package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveNotificationLogicTest {

    @Test
    fun peakHourTest_keepsDefaultWithFewerThanFiveSessions() {
        val samples = listOf(
            AdaptiveNotificationLogic.SessionHourSample(21, 60),
            AdaptiveNotificationLogic.SessionHourSample(21, 60),
            AdaptiveNotificationLogic.SessionHourSample(21, 60),
            AdaptiveNotificationLogic.SessionHourSample(21, 60)
        )
        assertEquals(8, AdaptiveNotificationLogic.computePeakHour(samples, defaultHour = 8))
    }

    @Test
    fun peakHourTest_picksHourWithMostMinutes() {
        val samples = listOf(
            AdaptiveNotificationLogic.SessionHourSample(9, 25),
            AdaptiveNotificationLogic.SessionHourSample(9, 25),
            AdaptiveNotificationLogic.SessionHourSample(19, 60),
            AdaptiveNotificationLogic.SessionHourSample(19, 45),
            AdaptiveNotificationLogic.SessionHourSample(15, 30)
        )
        assertEquals(19, AdaptiveNotificationLogic.computePeakHour(samples, defaultHour = 8))
    }

    @Test
    fun schedulerTest_reschedulesOnlyWhenShiftedMoreThanOneHour() {
        assertFalse(AdaptiveNotificationLogic.shouldReschedule(storedHour = 19, computedHour = 20))
        assertFalse(AdaptiveNotificationLogic.shouldReschedule(storedHour = 19, computedHour = 18))
        assertTrue(AdaptiveNotificationLogic.shouldReschedule(storedHour = 19, computedHour = 21))
        assertTrue(AdaptiveNotificationLogic.shouldReschedule(storedHour = -1, computedHour = 19))
    }

    @Test
    fun contextAwareCopy_prefersDueCardsThenWeakChapterThenDefault() {
        assertEquals(
            "Daily" to "3 cards due — 5 min",
            AdaptiveNotificationLogic.contextAwareCopy(3, "Kinematics", "Daily", "Default")
        )
        assertEquals(
            "Daily" to "Kinematics — one card",
            AdaptiveNotificationLogic.contextAwareCopy(0, "Kinematics", "Daily", "Default")
        )
        assertEquals(
            "Daily" to "Default",
            AdaptiveNotificationLogic.contextAwareCopy(0, null, "Daily", "Default")
        )
    }
}
