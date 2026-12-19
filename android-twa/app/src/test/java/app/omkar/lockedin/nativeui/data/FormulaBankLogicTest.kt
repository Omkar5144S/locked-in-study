package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.FormulaBankEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormulaBankLogicTest {

    private fun question(solution: String = "v = u + at") = PyqQuestion(
        id = "q42",
        subject = "Physics",
        chapter = "Kinematics",
        exam = "JEE Main",
        difficulty = "medium",
        q = "A body accelerates uniformly. Find its velocity.",
        opts = listOf("1", "2", "3", "4"),
        ans = 0,
        solution = solution,
        trap = "Forgetting sign",
        tags = emptyList(),
        source = "test"
    )

    @Test
    fun forgotFormulaWithSolutionBanks() {
        val entry = FormulaBankLogic.draftFor(
            question(),
            MistakeErrorClass.FORGOT_FORMULA,
            1_000L
        )
        assertNotNull(entry)
        assertEquals("Physics", entry!!.subject)
        assertEquals("Kinematics", entry.chapter)
        assertEquals("v = u + at", entry.formulaText)
        assertEquals("q42", entry.sourceId)
        assertEquals(1_000L, entry.createdAt)
    }

    @Test
    fun otherTagsDoNotBank() {
        assertNull(FormulaBankLogic.draftFor(question(), MistakeErrorClass.SILLY_MISTAKE, 1L))
        assertNull(FormulaBankLogic.draftFor(question(), MistakeErrorClass.CONCEPT, 1L))
    }

    @Test
    fun blankSolutionDoesNotBank() {
        assertNull(FormulaBankLogic.draftFor(question("   "), MistakeErrorClass.FORGOT_FORMULA, 1L))
    }

    @Test
    fun idIsStableSoSameQuestionDedups() {
        val first = FormulaBankLogic.draftFor(question(), MistakeErrorClass.FORGOT_FORMULA, 1L)!!
        val second = FormulaBankLogic.draftFor(question(), MistakeErrorClass.FORGOT_FORMULA, 99L)!!
        assertEquals(first.id, second.id)
    }

    @Test
    fun groupsBySubjectNewestFirst() {
        val entries = listOf(
            FormulaBankEntryEntity("1", "Maths", "Calculus", "d/dx x^n = n x^(n-1)", "m1", 10L),
            FormulaBankEntryEntity("2", "Physics", "Optics", "1/f = 1/v - 1/u", "p1", 20L),
            FormulaBankEntryEntity("3", "Physics", "Kinematics", "v = u + at", "p2", 30L)
        )
        val grouped = FormulaBankLogic.groupBySubject(entries)
        assertEquals(listOf("Maths", "Physics"), grouped.keys.toList())
        assertEquals(listOf("v = u + at", "1/f = 1/v - 1/u"), grouped.getValue("Physics").map { it.formulaText })
    }

    @Test
    fun searchMatchesFormulaChapterSubject() {
        val entries = listOf(
            FormulaBankEntryEntity("1", "Physics", "Optics", "1/f = 1/v - 1/u", "p1", 1L),
            FormulaBankEntryEntity("2", "Maths", "Calculus", "d/dx x^n", "m1", 2L)
        )
        assertEquals(1, FormulaBankLogic.search(entries, "optics").size)
        assertEquals(1, FormulaBankLogic.search(entries, "x^n").size)
        assertEquals(2, FormulaBankLogic.search(entries, "  ").size)
        assertTrue(FormulaBankLogic.search(entries, "chemistry").isEmpty())
    }
}
