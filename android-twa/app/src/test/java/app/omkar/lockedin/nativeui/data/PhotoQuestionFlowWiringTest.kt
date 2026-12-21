package app.omkar.lockedin.nativeui.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoQuestionFlowWiringTest {

    @Test
    fun ocrTextClassifiesDraftAndSavesRoundTrip() {
        val ocrText = """
            A body starts from rest with uniform acceleration of 2 m/s^2. Velocity after 5 s is:
            A) 5 m/s
            B) 10 m/s
            C) 15 m/s
            D) 20 m/s
        """.trimIndent()

        val draft = PhotoQuestionFlow.draftFromOcrText(ocrText, examLabel = "JEE Main")
        assertTrue(draft.question.contains("uniform acceleration"))
        assertEquals(4, draft.options.size)
        assertEquals("5 m/s", draft.options[0])
        assertEquals("10 m/s", draft.options[1])

        val edited = draft.copy(correctIndex = 1, subject = "Physics", chapter = "Kinematics")
        val updatedJson = PhotoQuestionFlow.appendToCustomPyqJson("[]", edited)
        val arr = JSONArray(updatedJson)
        assertEquals(1, arr.length())
        val saved = arr.getJSONObject(0)
        assertEquals("Physics", saved.getString("subject"))
        assertEquals("Kinematics", saved.getString("chapter"))
        assertEquals(1, saved.getInt("ans"))
        assertEquals("PHOTO_OCR", saved.getString("source"))
    }
}
