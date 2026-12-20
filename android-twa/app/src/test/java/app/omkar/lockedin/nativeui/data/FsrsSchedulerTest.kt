package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsSchedulerTest {

    @Test
    fun newCardSchedulesOrderedIntervalsAcrossRatings() {
        val now = 1_700_000_000_000L
        val card = FlashcardItem(deckId = "d1", subject = "Physics", front = "F=?", back = "ma")
        val again = FsrsScheduler.schedule(card, ReviewGrade.AGAIN, now)
        val hard = FsrsScheduler.schedule(card, ReviewGrade.HARD, now)
        val good = FsrsScheduler.schedule(card, ReviewGrade.GOOD, now)
        val easy = FsrsScheduler.schedule(card, ReviewGrade.EASY, now)

        assertEquals(10L, again.intervalMinutes)
        assertTrue(hard.intervalMinutes > again.intervalMinutes)
        assertTrue(good.intervalMinutes >= hard.intervalMinutes)
        assertTrue(easy.intervalMinutes > good.intervalMinutes)
        assertTrue(good.stability > 0f)
        assertTrue(good.difficulty in 1f..10f)
    }

    @Test
    fun subsequentGoodReviewGrowsStabilityAndInterval() {
        val t0 = 1_700_000_000_000L
        val day = 86_400_000L
        val card = FlashcardItem(deckId = "d1", subject = "Maths", front = "d/dx x^2", back = "2x")
        val first = ReviewScheduler.grade(card, ReviewGrade.GOOD, t0)
        val second = ReviewScheduler.grade(first, ReviewGrade.GOOD, t0 + first.intervalMinutes * 60_000L)
        assertTrue(second.stability > first.stability)
        assertTrue(second.intervalMinutes > first.intervalMinutes)
        assertTrue(second.dueAtMs > t0 + day)
    }

    @Test
    fun migratesLegacySm2CardToFsrsState() {
        val legacy = FlashcardItem(
            deckId = "d1",
            subject = "Chemistry",
            front = "H2O",
            back = "Water",
            reps = 3,
            intervalMinutes = 6 * 1440L,
            easeFactor = 2.5,
            stability = 0f,
            difficulty = 0f
        )
        val (s, d) = FsrsScheduler.migrateFromSm2(legacy)
        assertEquals(6f, s, 0.01f)
        assertEquals(5f, d, 0.01f)
    }
}
