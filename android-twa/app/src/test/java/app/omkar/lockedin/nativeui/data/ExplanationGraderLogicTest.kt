package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ExplanationGraderLogicTest {
    @Test
    fun parsesGradeAndClampsScore() {
        val raw = """{"clarityScore":8,"missingPoints":["units","direction"],"suggestion":"Mention vector direction."}"""
        val grade = ExplanationGraderLogic.parseAiResponse(raw)
        assertNotNull(grade)
        assertEquals(5, grade!!.clarityScore)
        assertEquals(2, grade.missingPoints.size)
        assertEquals("Mention vector direction.", grade.suggestion)
    }
}
