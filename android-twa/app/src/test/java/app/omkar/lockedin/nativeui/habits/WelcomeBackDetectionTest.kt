package app.omkar.lockedin.nativeui.habits

import app.omkar.lockedin.nativeui.ui.habits.WelcomeBackLogic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomeBackDetectionTest {
    private val hourMs = 3_600_000L

    @Test
    fun showsOnlyWhenAbsentOver48hWithHistoryAndNotShownToday() {
        val now = 200 * hourMs
        assertTrue(
            WelcomeBackLogic.shouldShow(
                lastOpenTs = now - 49 * hourMs,
                nowMs = now,
                hasAnyHistory = true,
                alreadyShownToday = false
            )
        )
        assertFalse(
            WelcomeBackLogic.shouldShow(
                lastOpenTs = now - 47 * hourMs,
                nowMs = now,
                hasAnyHistory = true,
                alreadyShownToday = false
            )
        )
        assertFalse(
            WelcomeBackLogic.shouldShow(
                lastOpenTs = now - 72 * hourMs,
                nowMs = now,
                hasAnyHistory = false,
                alreadyShownToday = false
            )
        )
        assertFalse(
            WelcomeBackLogic.shouldShow(
                lastOpenTs = now - 72 * hourMs,
                nowMs = now,
                hasAnyHistory = true,
                alreadyShownToday = true
            )
        )
        assertFalse(
            WelcomeBackLogic.shouldShow(
                lastOpenTs = 0L,
                nowMs = now,
                hasAnyHistory = true,
                alreadyShownToday = false
            )
        )
    }
}
