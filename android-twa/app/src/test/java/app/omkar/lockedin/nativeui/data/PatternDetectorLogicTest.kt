package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternDetectorLogicTest {

    @Test
    fun detectHighestPriority_picksStreakLostOverLowerPriorityPatterns() {
        val detected = PatternDetectorLogic.detectHighestPriority(
            PatternDetectorInput(
                subjectDaysSinceLastStudy = mapOf("Chemistry" to 5),
                recentMockScoresPct = listOf(72, 60),
                unchangedWeakChapter = "Thermodynamics",
                unchangedWeakDays = 9,
                streakLostDaysAgo = 3
            )
        )
        assertNotNull(detected)
        assertEquals(100, detected!!.priority)
        assertTrue(detected.message.contains("3 days ago"))
    }

    @Test
    fun detectHighestPriority_detectsMockDropAndNeglectedSubject() {
        val mockDrop = PatternDetectorLogic.detectHighestPriority(
            PatternDetectorInput(recentMockScoresPct = listOf(80, 68))
        )
        assertNotNull(mockDrop)
        assertEquals("Mock scores dropped 12% over last 2 mocks", mockDrop!!.message)

        val neglected = PatternDetectorLogic.detectHighestPriority(
            PatternDetectorInput(subjectDaysSinceLastStudy = mapOf("Maths" to 4, "Physics" to 1))
        )
        assertNotNull(neglected)
        assertEquals("Haven't studied Maths in 4 days", neglected!!.message)

        assertNull(PatternDetectorLogic.detectHighestPriority(PatternDetectorInput()))
    }
}
