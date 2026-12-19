package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MockTestEngineTest {

    private fun samplePool(): List<PyqQuestion> = listOf(
        PyqQuestion("q1", "Physics", "Kinematics", "JEE Main", "Medium", "Q1?", listOf("A", "B", "C", "D"), 1, "S1", "", emptyList(), "bank"),
        PyqQuestion("q2", "Physics", "Kinematics", "JEE Main", "Hard", "Q2?", listOf("A", "B", "C", "D"), 0, "S2", "", emptyList(), "bank"),
        PyqQuestion("q3", "Physics", "Optics", "JEE Main", "Easy", "Q3?", listOf("A", "B", "C", "D"), 2, "S3", "", emptyList(), "bank"),
        PyqQuestion("q4", "Chemistry", "Thermodynamics", "JEE Main", "Medium", "Q4?", listOf("A", "B", "C", "D"), 3, "S4", "", emptyList(), "bank"),
        PyqQuestion("q5", "Chemistry", "Electrochemistry", "JEE Main", "Medium", "Q5?", listOf("A", "B", "C", "D"), 0, "S5", "", emptyList(), "bank"),
        PyqQuestion("q6", "Maths", "Calculus", "JEE Main", "Hard", "Q6?", listOf("A", "B", "C", "D"), 2, "S6", "", emptyList(), "bank")
    )

    @Test
    fun mockTestStartTest_createsEntityWithNQuestionsAndSeededSelection() {
        val pool = samplePool()
        val config = MockTestConfig(
            examType = "JEE Main",
            durationMin = 120,
            questionCount = 4,
            subjectFilter = null,
            seed = 42L
        )
        val picked1 = MockTestEngine.selectQuestions(pool, config)
        val picked2 = MockTestEngine.selectQuestions(pool, config)
        assertEquals(4, picked1.size)
        assertEquals(picked1.map { it.id }, picked2.map { it.id })

        val entity = MockTestEngine.createMockTestEntity(config, picked1, startedAtMs = 1_000L, id = "mock-1")
        assertEquals("mock-1", entity.id)
        assertEquals("JEE Main", entity.examType)
        assertEquals(120, entity.durationMin)
        assertEquals(4, entity.questionIds.size)
        assertEquals(1_000L, entity.startedAt)
        assertNull(entity.submittedAt)
    }

    @Test
    fun mockTestStartTest_respectsSubjectFilter() {
        val pool = samplePool()
        val config = MockTestConfig(
            examType = "JEE Main",
            durationMin = 60,
            questionCount = 10,
            subjectFilter = "Physics",
            seed = 7L
        )
        val picked = MockTestEngine.selectQuestions(pool, config)
        assertEquals(3, picked.size)
        assertTrue(picked.all { it.subject == "Physics" })
    }

    @Test
    fun mockTestGradeTest_scoresAndPopulatesPerChapterJson() {
        val pool = samplePool()
        val answers = mapOf(
            "q1" to 1, // Physics/Kinematics correct
            "q2" to 2, // Physics/Kinematics wrong
            "q3" to 2, // Physics/Optics correct
            "q4" to 0, // Chemistry/Thermodynamics wrong
            "q5" to 0  // Chemistry/Electrochemistry correct
            // q6 unanswered -> wrong
        )
        val times = mapOf("q1" to 4500L, "q2" to 8200L)
        val graded = MockTestEngine.grade("mock-1", pool, answers, times, resultId = "res-1")

        assertEquals(3, graded.totalScore)
        assertEquals(6, graded.maxScore)
        assertEquals(50, graded.accuracyPct)
        assertEquals(listOf("q2", "q4", "q6"), graded.wrongQuestionIds)

        val parsedChapters = MockTestEngine.parsePerChapterJson(graded.resultEntity.perChapterJson)
        assertEquals(5, parsedChapters.size)
        val kinematics = parsedChapters.first { it.chapter == "Kinematics" }
        assertEquals(1, kinematics.correct)
        assertEquals(2, kinematics.total)
        assertEquals(50, kinematics.accuracyPct)

        val physics = graded.perSubject.first { it.subject == "Physics" }
        assertEquals(2, physics.correct)
        assertEquals(3, physics.total)
        assertEquals(66, physics.accuracyPct)

        val weakest = MockTestEngine.weakestChapters(parsedChapters, 2)
        assertEquals(2, weakest.size)
        assertEquals(0, weakest.first().accuracyPct)
    }

    @Test
    fun parsePerChapterJson_handlesBlankOrMalformed() {
        assertTrue(MockTestEngine.parsePerChapterJson("").isEmpty())
        assertTrue(MockTestEngine.parsePerChapterJson("not-json").isEmpty())
    }
}
