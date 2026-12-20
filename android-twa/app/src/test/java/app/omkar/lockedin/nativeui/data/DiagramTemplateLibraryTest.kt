package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagramTemplateLibraryTest {
    @Test
    fun parsesTemplateJsonWithStrokes() {
        val raw = """
            {"templates":[
              {"id":"fbd","name":"Free Body Diagram","description":"axes","strokes":[[[0.1,0.2],[0.9,0.2]]]}
            ]}
        """.trimIndent()
        val list = DiagramTemplateLibrary.parseJson(raw)
        assertEquals(1, list.size)
        assertEquals("fbd", list[0].id)
        assertEquals(1, list[0].strokes.size)
        assertEquals(2, list[0].strokes[0].size)
        assertTrue(DiagramTemplateLibrary.parseJson("").isEmpty())
    }
}
