package app.omkar.lockedin.nativeui.ui.pods

import app.omkar.lockedin.data.db.PublicProfileEntity
import app.omkar.lockedin.nativeui.data.FriendsLogic
import app.omkar.lockedin.nativeui.data.PetMood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class PodLivenessTest {

    private fun profile(uid: String, name: String, updatedAt: Long, focusMinutes: Int = 0) =
        PublicProfileEntity(
            uid = uid,
            displayName = name,
            inviteCode = "TST123",
            streak = 1,
            xp = 100,
            focusMinutes = focusMinutes,
            chaptersDone = 2,
            examTarget = "JEE",
            classLevel = "12",
            lastSyncedAt = updatedAt
        )

    @Test
    fun lastActiveChipClassifiesTodayYesterdayAndStale() {
        val now = 10 * PodLiveness.DAY_MS
        assertNull(PodLiveness.lastActiveStatus(null, now))
        assertEquals(LastActiveTier.TODAY, PodLiveness.lastActiveStatus(profile("1", "A", now - 3_600_000L), now)?.tier)
        assertEquals("Active today", PodLiveness.lastActiveStatus(profile("1", "A", now - 3_600_000L), now)?.label)
        assertEquals(LastActiveTier.YESTERDAY, PodLiveness.lastActiveStatus(profile("2", "B", now - 30 * 3_600_000L), now)?.tier)
        assertEquals("Active yesterday", PodLiveness.lastActiveStatus(profile("2", "B", now - 30 * 3_600_000L), now)?.label)
        val stale = PodLiveness.lastActiveStatus(profile("3", "C", now - 4 * PodLiveness.DAY_MS), now)
        assertEquals(LastActiveTier.STALE, stale?.tier)
        assertEquals("Last seen 4d ago", stale?.label)
    }

    @Test
    fun recentActivityTickerPicksTopThreeWithin24h() {
        val now = 10 * PodLiveness.DAY_MS
        val list = listOf(
            profile("1", "Arjun", now - 12 * 60_000L),
            profile("2", "Meera", now - 2 * 3_600_000L),
            profile("3", "Kabir", now - 5 * 3_600_000L),
            profile("4", "Dev", now - 10 * 3_600_000L),
            profile("5", "Old", now - 26 * 3_600_000L)
        )
        val ticker = PodLiveness.recentActivityTicker(list, now)
        assertEquals(3, ticker.size)
        assertTrue(ticker[0].startsWith("Arjun wrapped a session"))
        assertTrue(ticker[1].startsWith("Meera wrapped a session"))
        assertTrue(ticker[2].startsWith("Kabir wrapped a session"))
    }

    @Test
    fun weeklyGoalProgressAndPetMoodRespectGoalAndPace() {
        assertNull(PodLiveness.computeWeeklyGoalProgress(mapOf("a" to 120), emptyMap(), 0))
        assertEquals(PetMood.IDLE, PodLiveness.computePodPetMood(null))

        val progress = PodLiveness.computeWeeklyGoalProgress(
            memberFocusMinutesByUid = mapOf("a" to 750, "b" to 660),
            baselineMinutesByUid = mapOf("a" to 150, "b" to 150),
            goalMinutes = 1800
        )
        assertNotNull(progress)
        assertEquals(1110, progress!!.totalMinutes)
        assertEquals(61, progress.percent)
        assertEquals("18.5 / 30 hrs · 61%", progress.label)

        val zone = ZoneId.of("Asia/Kolkata")
        val window = FriendsLogic.computeCurrentWeekWindow(1_735_000_000_000L, zone)
        val midpoint = window.startMs + (window.endMs - window.startMs) / 2L
        assertEquals(PetMood.PROUD, PodLiveness.computePodPetMood(progress, midpoint, zone))
        val behind = progress.copy(totalMinutes = 540)
        assertEquals(PetMood.THINKING, PodLiveness.computePodPetMood(behind, midpoint, zone))
        val offTrack = progress.copy(totalMinutes = 180)
        assertEquals(PetMood.SAD, PodLiveness.computePodPetMood(offTrack, midpoint, zone))
    }

    @Test
    fun staleNudgeUrlEncodesDaysAndMessage() {
        val url = PodLiveness.buildStaleNudgeUrl("Riya", 5)
        assertTrue(url.startsWith("https://wa.me/?text="))
        assertTrue(url.contains("5d"))
        assertTrue(url.contains("Riya"))
    }
}
