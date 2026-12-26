package app.omkar.lockedin.nativeui.habits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementTriggerTest {
    @Test
    fun chapterCompletedFiresEvent() {
        val event = AchievementEngine.evaluateChapterCompleted("Electrostatics", nowMs = 100L)
        assertEquals(AchievementTrigger.CHAPTER_COMPLETED.type, event.type)
        assertTrue(event.message.contains("Electrostatics"))
    }

    @Test
    fun cardMasteredRequiresThresholdReps() {
        assertNull(AchievementEngine.evaluateCardMastered(repetitions = 2))
        val event = AchievementEngine.evaluateCardMastered(repetitions = 3)
        assertNotNull(event)
        assertEquals(AchievementTrigger.CARD_MASTERED.type, event!!.type)
    }

    @Test
    fun mockAcedRequiresThresholdPercent() {
        assertNull(AchievementEngine.evaluateMockAced(79))
        val event = AchievementEngine.evaluateMockAced(85)
        assertNotNull(event)
        assertEquals(AchievementTrigger.MOCK_ACED.type, event!!.type)
    }

    @Test
    fun streakMilestonesFireOncePerThreshold() {
        assertNull(AchievementEngine.evaluateStreakMilestone(streakDays = 6, lastCelebratedMilestone = 0))
        assertEquals(
            AchievementTrigger.STREAK_HIT.type,
            AchievementEngine.evaluateStreakMilestone(streakDays = 7, lastCelebratedMilestone = 0)?.type
        )
        assertNull(AchievementEngine.evaluateStreakMilestone(streakDays = 7, lastCelebratedMilestone = 7))
        assertTrue(
            AchievementEngine.evaluateStreakMilestone(streakDays = 30, lastCelebratedMilestone = 7)!!
                .message.contains("30-day")
        )
        assertTrue(
            AchievementEngine.evaluateStreakMilestone(streakDays = 100, lastCelebratedMilestone = 30)!!
                .message.contains("100-day")
        )
    }

    @Test
    fun firstCardTodayFiresOncePerDay() {
        assertNotNull(AchievementEngine.evaluateFirstCardToday("2026-12-26", "2026-12-25"))
        assertNull(AchievementEngine.evaluateFirstCardToday("2026-12-26", "2026-12-26"))
    }

    @Test
    fun appendHistoryJsonMaintainsValidTrimmedArray() {
        var json: String? = null
        repeat(5) { i ->
            json = AchievementEngine.appendHistoryJson(
                existingJson = json,
                event = AchievementEvent("t$i", "m$i", i.toLong()),
                maxItems = 3
            )
        }
        assertNotNull(json)
        assertTrue(json!!.contains("\"t2\""))
        assertTrue(json!!.contains("\"t4\""))
        assertTrue(!json!!.contains("\"t0\""))
    }
}
