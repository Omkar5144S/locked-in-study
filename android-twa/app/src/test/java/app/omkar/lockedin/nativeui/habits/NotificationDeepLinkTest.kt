package app.omkar.lockedin.nativeui.habits

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationDeepLinkTest {
    @Test
    fun morningAndEveningDestinationsAndChannelsMatchSpec() {
        assertEquals("today_hub", HabitNotificationPolicy.DEST_TODAY_HUB)
        assertEquals("focus", HabitNotificationPolicy.DEST_FOCUS)
        assertEquals("study_reminders", HabitNotificationPolicy.CHANNEL_STUDY_REMINDERS)
        assertEquals("streak_alerts", HabitNotificationPolicy.CHANNEL_STREAK_ALERTS)
        assertEquals("open_habit_dest", HabitNotificationPolicy.EXTRA_OPEN_HABIT_DEST)
    }

    @Test
    fun habitPrefKeysMatchSpec() {
        assertEquals("notif_morning_enabled", HabitNotificationPolicy.KEY_MORNING_ENABLED)
        assertEquals("notif_morning_time", HabitNotificationPolicy.KEY_MORNING_TIME)
        assertEquals("notif_evening_enabled", HabitNotificationPolicy.KEY_EVENING_ENABLED)
        assertEquals("notif_evening_time", HabitNotificationPolicy.KEY_EVENING_TIME)
    }
}
