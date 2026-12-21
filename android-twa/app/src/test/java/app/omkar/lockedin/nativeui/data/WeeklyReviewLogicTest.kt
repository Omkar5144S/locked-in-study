package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WeeklyReviewLogicTest {
    private val zone = ZoneId.of("UTC")

    private fun msAt(year: Int, month: Int, day: Int, hour: Int = 10): Long =
        ZonedDateTime.of(year, month, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun showsOnSundayWhenNotAlreadyShownToday() {
        // 2026-12-20 is a Sunday
        val sunday = msAt(2026, 12, 20)
        assertTrue(WeeklyReviewLogic.isSunday(sunday, zone))
        assertTrue(
            WeeklyReviewLogic.shouldShow(
                nowMs = sunday,
                alreadyShownToday = false,
                lastPromptAtMs = msAt(2026, 12, 19),
                zone = zone
            )
        )
        assertFalse(
            WeeklyReviewLogic.shouldShow(
                nowMs = sunday,
                alreadyShownToday = true,
                lastPromptAtMs = 0L,
                zone = zone
            )
        )
    }

    @Test
    fun nonSundayRequiresSevenDaysSinceLastPromptOrReview() {
        // Monday 2026-12-21
        val monday = msAt(2026, 12, 21)
        // Prompted yesterday (Sunday) -> wait 7 days.
        assertFalse(
            WeeklyReviewLogic.shouldShow(
                nowMs = monday,
                alreadyShownToday = false,
                lastPromptAtMs = msAt(2026, 12, 20),
                zone = zone
            )
        )
        // Last review 8 days ago -> show.
        assertTrue(
            WeeklyReviewLogic.shouldShow(
                nowMs = monday,
                alreadyShownToday = false,
                lastPromptAtMs = 0L,
                lastReviewAtMs = msAt(2026, 12, 13),
                zone = zone
            )
        )
        // First install (no history) -> show.
        assertTrue(
            WeeklyReviewLogic.shouldShow(
                nowMs = monday,
                alreadyShownToday = false,
                lastPromptAtMs = 0L,
                lastReviewAtMs = 0L,
                zone = zone
            )
        )
    }

    @Test
    fun dateKeysAndFlags() {
        val t = msAt(2026, 12, 21)
        assertEquals("2026-12-21", WeeklyReviewLogic.dateKey(t, zone))
        assertEquals("weekly_review_last_2026-12-21", WeeklyReviewLogic.shownKey("2026-12-21"))
        assertEquals("weekly_review_submitted_2026-12-21", WeeklyReviewLogic.submittedKey("2026-12-21"))
        assertEquals(LocalDate.of(2026, 12, 28), WeeklyReviewLogic.nextPromptDate(t, zone))
    }

    @Test
    fun validationAndSanitize() {
        assertTrue(WeeklyReviewLogic.isValidSubmission(5, "Great app"))
        assertTrue(WeeklyReviewLogic.isValidSubmission(1, ""))
        assertFalse(WeeklyReviewLogic.isValidSubmission(0, "x"))
        assertFalse(WeeklyReviewLogic.isValidSubmission(6, "x"))
        assertFalse(WeeklyReviewLogic.isValidSubmission(4, "a".repeat(301)))
        assertEquals(300, WeeklyReviewLogic.sanitizeComment("b".repeat(500)).length)
        assertEquals("trimmed", WeeklyReviewLogic.sanitizeComment("  trimmed  "))
    }

    @Test
    fun offlineQueueRoundTrips() {
        var queue = "[]"
        val first = FeedbackEntry("uid1", 4, "Nice", 1000L, "3.2.10")
        val second = FeedbackEntry("uid2", 5, "Love it", 2000L, "3.2.10")
        queue = WeeklyReviewLogic.enqueue(queue, first)
        queue = WeeklyReviewLogic.enqueue(queue, second)
        val all = WeeklyReviewLogic.peekAll(queue)
        assertEquals(2, all.size)
        assertEquals("uid1", all[0].uid)
        assertEquals(4, all[0].rating)
        assertEquals("Nice", all[0].comment)
        queue = WeeklyReviewLogic.removeFirst(queue)
        val remaining = WeeklyReviewLogic.peekAll(queue)
        assertEquals(1, remaining.size)
        assertEquals("uid2", remaining[0].uid)
        assertEquals(5, remaining[0].rating)
        queue = WeeklyReviewLogic.removeFirst(queue)
        assertTrue(WeeklyReviewLogic.peekAll(queue).isEmpty())
    }
}
