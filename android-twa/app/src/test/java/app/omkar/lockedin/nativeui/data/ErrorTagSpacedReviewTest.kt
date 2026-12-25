package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorTagSpacedReviewTest {

    @Test
    fun retryLadderFollows3d7d21d() {
        val dayMs = 24L * 60L * 60L * 1000L
        val t0 = 1_000_000L
        val card0 = FlashcardItem(
            id = "c1",
            deckId = "d1",
            subject = "Physics",
            front = "Torque formula",
            back = "tau = r x F"
        )

        val after1 = ErrorTagSpacedReview.scheduleWrongCard(card0, ErrorReasonTag.FORGOT_FORMULA, t0)
        assertEquals("FORGOT_FORMULA", after1.errorTag)
        assertEquals(1, after1.errorRetryStage)
        assertEquals(t0 + 3 * dayMs, after1.dueAtMs)

        val after2 = ErrorTagSpacedReview.scheduleWrongCard(after1, ErrorReasonTag.CONCEPT_GAP, t0)
        assertEquals("CONCEPT_GAP", after2.errorTag)
        assertEquals(2, after2.errorRetryStage)
        assertEquals(t0 + 7 * dayMs, after2.dueAtMs)

        val after3 = ErrorTagSpacedReview.scheduleWrongCard(after2, ErrorReasonTag.TIME_PRESSURE, t0)
        assertEquals(3, after3.errorRetryStage)
        assertEquals(t0 + 21 * dayMs, after3.dueAtMs)

        val after4 = ErrorTagSpacedReview.scheduleWrongCard(after3, ErrorReasonTag.SILLY_ERROR, t0)
        assertEquals(3, after4.errorRetryStage)
        assertEquals(t0 + 21 * dayMs, after4.dueAtMs)
    }

    @Test
    fun legacyNullAndUnknownTagsAreSafe() {
        assertNull(ErrorReasonTag.fromWire(null))
        assertNull(ErrorReasonTag.fromWire(""))
        assertNull(ErrorReasonTag.fromWire("UNKNOWN"))
        assertEquals(ErrorReasonTag.SILLY_ERROR, ErrorReasonTag.fromWire("silly_error"))

        val legacy = FlashcardItem(
            id = "legacy",
            deckId = "d1",
            subject = "Maths",
            front = "Q",
            back = "A",
            dueAtMs = 100L
        )
        assertTrue(ErrorTagSpacedReview.dueTaggedCards(listOf(legacy), nowMs = 500L).isEmpty())
    }
}
