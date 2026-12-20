package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class WeakTopicPathLogicTest {
    @Test
    fun parsesAiJsonAndFallbackProducesSevenDays() {
        val raw = """
            {"days":[{"day":1,"subTopics":["Vectors","Graphs"],"estimatedMinutes":40,"practiceCount":8}]}
        """.trimIndent()
        val parsed = WeakTopicPathLogic.parseAiResponse(raw, "Kinematics", "Physics")
        assertNotNull(parsed)
        assertEquals(1, parsed!!.days.size)
        assertEquals("Vectors", parsed.days[0].subTopics[0])

        val fallback = WeakTopicPathLogic.fallbackPlan("Rotation", "Physics", listOf("Vectors"))
        assertEquals(7, fallback.days.size)
        assertNotNull(WeakTopicPathLogic.parseAiResponse(WeakTopicPathLogic.serialize(fallback), "Rotation", "Physics"))
    }
}
