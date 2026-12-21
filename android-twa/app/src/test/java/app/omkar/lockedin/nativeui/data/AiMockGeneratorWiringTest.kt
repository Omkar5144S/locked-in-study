package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiMockGeneratorWiringTest {

    @Test
    fun generatePipelineParsesQuestionsAndMarksAiGenerated() {
        val req = AiMockRequest(
            subject = "Physics",
            chapter = "Electrostatics",
            questionCount = 15,
            difficulty = "Medium",
            durationMin = 30,
            examLabel = "NEET"
        )
        val prompt = AiMockGenerator.buildPrompt(req)
        assertTrue(prompt.contains("15"))
        assertTrue(prompt.contains("NEET"))
        assertTrue(prompt.contains("Electrostatics"))

        val fakeResponse = """
            ```json
            [
              {
                "subject": "Physics",
                "chapter": "Electrostatics",
                "difficulty": "Medium",
                "q": "Unit of electric flux is?",
                "opts": ["N m^2/C", "N/C", "J/C", "V/m"],
                "ans": 0,
                "solution": "Phi = E * A so unit is N m^2/C."
              }
            ]
            ```
        """.trimIndent()

        val questions = AiMockGenerator.parseGeneratedQuestions(fakeResponse)
        assertEquals(1, questions.size)
        assertEquals(AiMockGenerator.SOURCE_AI_GENERATED, questions.first().source)

        val entity = AiMockGenerator.toMockTestEntity(req, questions)
        assertTrue(entity.examType.contains(AiMockGenerator.SOURCE_AI_GENERATED))
        assertEquals(30, entity.durationMin)
        assertEquals(listOf(questions.first().id), entity.questionIds)
        assertEquals("AI-generated — review answers", AiMockGenerator.REVIEW_DISCLAIMER)
    }
}
