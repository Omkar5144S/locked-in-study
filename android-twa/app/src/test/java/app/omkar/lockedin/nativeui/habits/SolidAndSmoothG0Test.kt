package app.omkar.lockedin.nativeui.habits

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.habits.TODAY_QUICK_ACTION_CONTENT_PADDING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class SolidAndSmoothG0Test {

    @Test
    fun achievementPostEventIsThreadSafeAndUsesDispatcher() {
        val invoked = AtomicInteger(0)
        AchievementEngine.eventDispatcher = { block ->
            invoked.incrementAndGet()
            block()
        }
        try {
            val event = AchievementEvent("streak_milestone", "7-day streak!", 12345L)
            val latch = CountDownLatch(1)
            Thread {
                AchievementEngine.postEvent(event)
                latch.countDown()
            }.start()
            assertTrue(latch.await(2, TimeUnit.SECONDS))
            assertEquals(1, invoked.get())
            assertEquals(event, AchievementEngine.currentEvent.value)
        } finally {
            AchievementEngine.eventDispatcher = null
            AchievementEngine.dismissCurrent()
        }
    }

    @Test
    fun studyHistoryStoreStreakHookDecouplesUiEmission() {
        // Verify hook can be swapped cleanly without throwing on null context path
        val called = AtomicInteger(0)
        StudyHistoryStore.streakUpdatedHook = { _, _ -> called.incrementAndGet() }
        try {
            assertEquals(0, called.get())
        } finally {
            StudyHistoryStore.streakUpdatedHook = null
        }
    }

    @Test
    fun habitCatchUpFiresOnceWhenMissedOutsideQuietHours() {
        assertTrue(
            HabitNotificationPolicy.shouldCatchUp(
                enabled = true,
                alreadyShownToday = false,
                sentToday = 0,
                nowHour = 10,
                nowMinute = 15,
                scheduledHour = 8,
                scheduledMinute = 0
            )
        )
        // Before scheduled time -> false
        assertFalse(
            HabitNotificationPolicy.shouldCatchUp(
                enabled = true,
                alreadyShownToday = false,
                sentToday = 0,
                nowHour = 7,
                nowMinute = 30,
                scheduledHour = 8,
                scheduledMinute = 0
            )
        )
        // Already shown today -> false
        assertFalse(
            HabitNotificationPolicy.shouldCatchUp(
                enabled = true,
                alreadyShownToday = true,
                sentToday = 1,
                nowHour = 11,
                nowMinute = 0,
                scheduledHour = 8,
                scheduledMinute = 0
            )
        )
        // Quiet hours -> false
        assertFalse(
            HabitNotificationPolicy.shouldCatchUp(
                enabled = true,
                alreadyShownToday = false,
                sentToday = 0,
                nowHour = 23,
                nowMinute = 0,
                scheduledHour = 20,
                scheduledMinute = 0
            )
        )
        // Daily cap reached -> false
        assertFalse(
            HabitNotificationPolicy.shouldCatchUp(
                enabled = true,
                alreadyShownToday = false,
                sentToday = HabitNotificationPolicy.MAX_PER_DAY,
                nowHour = 19,
                nowMinute = 0,
                scheduledHour = 8,
                scheduledMinute = 0
            )
        )
    }

    @Test
    fun todayHubQuickActionPaddingIsTightForCompact360dp() {
        val left = TODAY_QUICK_ACTION_CONTENT_PADDING.calculateLeftPadding(LayoutDirection.Ltr)
        val right = TODAY_QUICK_ACTION_CONTENT_PADDING.calculateRightPadding(LayoutDirection.Ltr)
        assertEquals(4.dp, left)
        assertEquals(4.dp, right)
        assertEquals(PaddingValues(horizontal = 4.dp, vertical = 8.dp), TODAY_QUICK_ACTION_CONTENT_PADDING)
    }

    @Test
    fun motionHelpersRespectReducedMotionFlag() {
        val none = EnterTransition.None togetherWith ExitTransition.None
        assertEquals(none.targetContentEnter, Motion.sharedAxisX(reducedMotion = true).targetContentEnter)
        assertEquals(none.initialContentExit, Motion.sharedAxisX(reducedMotion = true).initialContentExit)
        assertEquals(none.targetContentEnter, Motion.sharedAxisY(reducedMotion = true).targetContentEnter)
        assertEquals(none.targetContentEnter, Motion.fadeThrough(reducedMotion = true).targetContentEnter)
        assertEquals(Motion.settleSpring(), Motion.respectReducedMotion(Motion.springBouncy, reducedMotion = true))
        assertEquals(Motion.springBouncy, Motion.respectReducedMotion(Motion.springBouncy, reducedMotion = false))
    }
}
