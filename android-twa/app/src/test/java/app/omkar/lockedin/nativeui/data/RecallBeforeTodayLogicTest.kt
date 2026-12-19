package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecallBeforeTodayLogicTest {

    private val sampleCard = FlashcardItem(
        id = "c1",
        deckId = "pyq_wrong",
        subject = "Physics",
        front = "State Ohm's law",
        back = "V = IR"
    )

    @Test
    fun toggleRespectsSetting() {
        assertFalse(RecallBeforeTodayLogic.shouldShowPrompt(false, 5, false, sampleCard))
        assertTrue(RecallBeforeTodayLogic.shouldShowPrompt(true, 5, false, sampleCard))
    }

    @Test
    fun cardShownOnlyWhenDueCardsPositive() {
        assertFalse(RecallBeforeTodayLogic.shouldShowPrompt(true, 0, false, sampleCard))
        assertFalse(RecallBeforeTodayLogic.shouldShowPrompt(true, 3, false, null))
        assertFalse(RecallBeforeTodayLogic.shouldShowPrompt(true, 3, true, sampleCard))
        assertTrue(RecallBeforeTodayLogic.shouldShowPrompt(true, 1, false, sampleCard))
    }

    @Test
    fun revealAndDismissTransitionsWorkWithoutMutatingCard() {
        val initial = RecallBeforeTodayLogic.initialState(true, 2, sampleCard)
        assertTrue(initial.visible)
        assertFalse(initial.revealed)
        assertEquals(0, initial.card?.reps)

        val revealed = RecallBeforeTodayLogic.reveal(initial)
        assertTrue(revealed.visible)
        assertTrue(revealed.revealed)
        assertEquals(0, revealed.card?.reps) // never auto-graded

        val closed = RecallBeforeTodayLogic.dismiss(revealed)
        assertFalse(closed.visible)
        assertFalse(closed.revealed)
    }
}
