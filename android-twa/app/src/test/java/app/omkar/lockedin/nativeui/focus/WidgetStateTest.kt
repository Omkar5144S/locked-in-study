package app.omkar.lockedin.nativeui.focus

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetStateTest {

    @Test
    fun readyToFocus_whenIdleAndNoStreakOrStudy() {
        val state = FocusWidgetStateResolver.resolve(
            isSessionActive = false,
            remainingMinutes = 0,
            streakDays = 0,
            studyMinutesToday = 0
        )
        assertEquals("Ready to focus", state.title)
        assertEquals(FocusWidgetStateResolver.DEEP_LINK_TODAY, state.deepLink)
    }

    @Test
    fun activeSession_showsRemainingMinutesAndResumeDeepLink() {
        val state = FocusWidgetStateResolver.resolve(
            isSessionActive = true,
            remainingMinutes = 18,
            streakDays = 4,
            studyMinutesToday = 45
        )
        assertEquals("Session 18m left", state.title)
        assertEquals("Resume", state.primaryCta)
        assertEquals(FocusWidgetStateResolver.DEEP_LINK_ACTIVE_SESSION, state.deepLink)
    }

    @Test
    fun idleWithStreak_showsStreakAndStudyHours() {
        val state = FocusWidgetStateResolver.resolve(
            isSessionActive = false,
            remainingMinutes = 0,
            streakDays = 7,
            studyMinutesToday = 120
        )
        assertEquals("Streak 7d • Study 2h", state.title)
        assertEquals(FocusWidgetStateResolver.DEEP_LINK_TODAY, state.deepLink)
    }
}
