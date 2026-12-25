package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.FormulaBankEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormulaSprintTest {

    @Test
    fun maskFormulaHidesRightHandSide() {
        val (prompt, answer) = FormulaSprintLogic.maskFormula("F = ma")
        assertEquals("F = ?", prompt)
        assertEquals("F = ma", answer)
    }

    @Test
    fun buildSprintPrioritizesCurrentChapterAndCapsAtFive() {
        val formulas = (1..6).map { i ->
            FormulaBankEntryEntity(
                id = "f$i",
                subject = "Physics",
                chapter = if (i == 6) "Rotation" else "Kinematics",
                formulaText = "x$i = y$i",
                sourceId = "s$i",
                createdAt = i.toLong()
            )
        }
        val sprint = FormulaSprintLogic.buildSprintCards(formulas, chapterFilter = "Rotation", limit = 5)
        assertEquals(5, sprint.size)
        assertEquals("Rotation", sprint.first().chapter)
        assertEquals("f6", sprint.first().id)
    }

    @Test
    fun sessionTracksRevealGotItAndMissed() {
        val cards = listOf(
            FormulaSprintCard("1", "Physics", "Rotation", "L = ?", "L = r x p"),
            FormulaSprintCard("2", "Physics", "Rotation", "I = ?", "I = mr^2")
        )
        var s = FormulaSprintLogic.startSession(cards)
        assertFalse(s.revealed)
        s = FormulaSprintLogic.reveal(s)
        assertTrue(s.revealed)
        s = FormulaSprintLogic.markGotIt(s)
        assertFalse(s.revealed)
        assertEquals(1, s.gotItIds.size)
        s = FormulaSprintLogic.markMissed(s)
        assertTrue(s.isComplete)
        assertEquals(50, s.accuracyPercent)
    }
}
