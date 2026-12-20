package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MakeBlanksLogicTest {

    @Test
    fun parsesThreeMcqBlankQuestions() {
        val sample = """
            Q1: Acceleration is rate of change of ____. A) mass B) velocity C) force D) work Answer: B
            Q2: SI unit of force is ____. A) Joule B) Watt C) Newton D) Pascal Answer: C
            Q3: F = m * ____. A) a B) v C) t D) x Answer: A
        """.trimIndent()
        val parsed = MakeBlanksLogic.parseResponse(sample)
        assertEquals(3, parsed.size)
        assertEquals("B", parsed[0].answer)
        assertEquals("C", parsed[1].answer)
        assertEquals("A", parsed[2].answer)
        assertEquals(4, parsed[0].options.size)
    }

    @Test
    fun blankResponseReturnsEmptyAndFallbackMessageExists() {
        assertTrue(MakeBlanksLogic.parseResponse("   ").isEmpty())
        assertTrue(MakeBlanksLogic.FALLBACK_OCR.contains("Couldn't read"))
    }
}
