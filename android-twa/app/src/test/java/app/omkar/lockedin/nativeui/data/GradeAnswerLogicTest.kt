package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeAnswerLogicTest {

    @Test
    fun localFallbackScoresInRangeOneToFive() {
        val sol = "By Newton second law force equals mass times acceleration vector."
        val high = GradeAnswerLogic.localFallbackGrade(sol, "Newton second law force equals mass times acceleration vector")
        val low = GradeAnswerLogic.localFallbackGrade(sol, "idk maybe gravity")
        assertEquals(5, high.score)
        assertTrue(low.score in 1..2)
        assertTrue(low.usedFallback)
        assertTrue(low.feedback.contains("Missing:"))
    }

    @Test
    fun promptIncludesRubricAndInputs() {
        val p = GradeAnswerLogic.prompt("What is F?", "F = ma", "F = mv")
        assertTrue(p.contains("What is F?"))
        assertTrue(p.contains("F = ma"))
        assertTrue(p.contains("F = mv"))
        assertTrue(p.contains("Grade 1-5"))
    }
}
