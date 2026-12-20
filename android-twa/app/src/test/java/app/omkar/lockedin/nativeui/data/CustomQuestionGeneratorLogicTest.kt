package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomQuestionGeneratorLogicTest {
    @Test
    fun parsesGeneratedQuestionsFromJsonArray() {
        val spec = CustomQuestionGeneratorLogic.Spec("Physics", "Kinematics", count = 2)
        val raw = """
            [{"q":"SI unit of velocity?","opts":["m/s","m/s^2","N","J"],"ans":0,"solution":"Velocity is distance over time."}]
        """.trimIndent()
        val parsed = CustomQuestionGeneratorLogic.parseAiResponse(raw, spec)
        assertEquals(1, parsed.size)
        assertEquals("m/s", parsed[0].opts[parsed[0].ans])
        assertTrue(CustomQuestionGeneratorLogic.prompt(spec).contains("Kinematics"))
    }
}
