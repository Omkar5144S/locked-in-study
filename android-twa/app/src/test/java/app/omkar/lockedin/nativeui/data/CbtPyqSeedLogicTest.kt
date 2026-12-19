package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CbtPyqSeedLogicTest {

    private fun pyq(id: String, chapter: String = "Kinematics") = PyqQuestion(
        id = id,
        subject = "Physics",
        chapter = chapter,
        exam = "JEE Main",
        difficulty = "medium",
        q = "Question $id",
        opts = listOf("a", "b", "c", "d"),
        ans = 0,
        solution = "solution",
        trap = "",
        tags = emptyList(),
        source = "test"
    )

    private fun cbt(
        number: Int,
        questionId: String?,
        selected: String? = "b",
        correct: Boolean? = false,
        chapter: String = "Kinematics",
        seconds: Int = 30
    ) = CbtQuestionState(
        number = number,
        questionId = questionId,
        selectedOption = selected,
        isCorrect = correct,
        chapter = chapter,
        activeSeconds = seconds
    )

    private val bank = mapOf(
        "q1" to pyq("q1"),
        "q2" to pyq("q2"),
        "q3" to pyq("q3")
    )

    @Test
    fun wrongAnsweredQuestionsBecomePairs() {
        val pairs = CbtPyqSeedLogic.wrongPairs(
            listOf(cbt(1, "q1"), cbt(2, "q2", correct = true), cbt(3, "q3", selected = null)),
            bank
        )
        assertEquals(listOf("q1"), pairs.map { it.first.id })
        assertEquals(CbtPyqSeedLogic.SOURCE_SCREEN, pairs.single().second.sourceScreen)
        assertEquals(30_000L, pairs.single().second.timeMs)
    }

    @Test
    fun paddedOmrAndGeneralSkipped() {
        val pairs = CbtPyqSeedLogic.wrongPairs(
            listOf(
                cbt(1, "q1", chapter = "External / OMR"),
                cbt(2, "q2", chapter = "General"),
                cbt(3, "q3", chapter = "Optics")
            ),
            bank
        )
        assertEquals(listOf("q3"), pairs.map { it.first.id })
    }

    @Test
    fun unknownQuestionIdSkipped() {
        assertTrue(CbtPyqSeedLogic.wrongPairs(listOf(cbt(1, "missing")), bank).isEmpty())
    }

    @Test
    fun duplicateWrongQuestionDedups() {
        val pairs = CbtPyqSeedLogic.wrongPairs(
            listOf(cbt(1, "q1", seconds = 10), cbt(2, "q1", seconds = 50)),
            bank
        )
        assertEquals(1, pairs.size)
        assertEquals(10_000L, pairs.single().second.timeMs)
    }

    @Test
    fun unmeasuredTimeStaysMinusOne() {
        val pairs = CbtPyqSeedLogic.wrongPairs(listOf(cbt(1, "q1", seconds = 0)), bank)
        assertEquals(-1L, pairs.single().second.timeMs)
    }
}
