package app.omkar.lockedin.nativeui.habits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSchedulingTest {
    @Test
    fun quietHoursSuppressLateNightAndEarlyMorning() {
        assertTrue(HabitNotificationPolicy.isQuietHour(22))
        assertTrue(HabitNotificationPolicy.isQuietHour(23))
        assertTrue(HabitNotificationPolicy.isQuietHour(0))
        assertTrue(HabitNotificationPolicy.isQuietHour(6))
        assertFalse(HabitNotificationPolicy.isQuietHour(7))
        assertFalse(HabitNotificationPolicy.isQuietHour(20))
        assertFalse(HabitNotificationPolicy.isQuietHour(21))
    }

    @Test
    fun perDayCapEnforcesMaxThreeNotifications() {
        assertTrue(HabitNotificationPolicy.canSendNow(sentToday = 0, hourOfDay = 8))
        assertTrue(HabitNotificationPolicy.canSendNow(sentToday = 2, hourOfDay = 20))
        assertFalse(HabitNotificationPolicy.canSendNow(sentToday = 3, hourOfDay = 12))
        assertFalse(HabitNotificationPolicy.canSendNow(sentToday = 0, hourOfDay = 23))
    }

    @Test
    fun timeParsingAndFormattingRoundTrip() {
        assertEquals(8 to 0, HabitNotificationPolicy.parseTime("08:00", 9, 30))
        assertEquals(20 to 45, HabitNotificationPolicy.parseTime("20:45", 8, 0))
        assertEquals(9 to 30, HabitNotificationPolicy.parseTime("bad", 9, 30))
        assertEquals("08:05", HabitNotificationPolicy.formatTime(8, 5))
    }

    @Test
    fun morningAndEveningCopyRules() {
        val morningDue = HabitNotificationPolicy.buildMorningCopy(dueCards = 5, streakDays = 3)
        assertNotNull(morningDue)
        assertTrue(morningDue!!.second.contains("5 cards due today"))

        val morningStreakOnly = HabitNotificationPolicy.buildMorningCopy(dueCards = 0, streakDays = 4)
        assertNotNull(morningStreakOnly)
        assertTrue(morningStreakOnly!!.second.contains("4-day streak"))

        assertNull(HabitNotificationPolicy.buildMorningCopy(dueCards = 0, streakDays = 0))
        assertNull(HabitNotificationPolicy.buildEveningCopy(studiedToday = true, streakDays = 10))
        assertTrue(HabitNotificationPolicy.buildEveningCopy(studiedToday = false, streakDays = 7)!!.second.contains("7-day streak at risk"))
    }
}
