package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CbtArenaAndAutopsyTest {

    private fun samplePyqs(): List<PyqQuestion> = listOf(
        PyqQuestion("p1", "Physics", "Kinematics", "JEE Main", "easy", "Q1", listOf("A1", "B1", "C1", "D1"), 0, "Sol1", "Trap1", listOf("motion"), "original"),
        PyqQuestion("p2", "Physics", "Optics", "JEE Main", "hard", "Q2", listOf("A2", "B2", "C2", "D2"), 1, "Sol2", "Trap2", listOf("lens"), "original"),
        PyqQuestion("c1", "Chemistry", "GOC", "JEE Main", "medium", "Q3", listOf("A3", "B3", "C3", "D3"), 2, "Sol3", "Trap3", listOf("resonance"), "original"),
        PyqQuestion("m1", "Maths", "Calculus", "JEE Main", "medium", "Q4", listOf("A4", "B4", "C4", "D4"), 3, "Sol4", "Trap4", listOf("limits"), "original"),
        PyqQuestion("u1", "Physics", "Electrostatics", "DPP", "medium", "Q5", listOf("A5", "B5", "C5", "D5"), 0, "", "", listOf("ocr-imported"), "imported_unconfirmed")
    )

    @Test
    fun `blueprints build exact slot counts and never invent keys for OMR fallback`() {
        val pyqs = samplePyqs()
        val jee = CbtSessionStore.buildSessionFromQuestions(CbtBlueprintId.JEE_MAIN_75, pyqs, seed = 1L, nowElapsedMs = 1000L)
        assertEquals(75, jee.questions.size)
        assertEquals(180, jee.durationMinutes)
        assertEquals(25, jee.questions.count { it.sectionName == "Physics" })
        assertEquals(25, jee.questions.count { it.sectionName == "Chemistry" })
        assertEquals(25, jee.questions.count { it.sectionName == "Maths" })
        assertNull(jee.questions.firstOrNull { !it.hasRichQuestion }?.correctOption)

        val neet = CbtSessionStore.buildSessionFromQuestions(CbtBlueprintId.NEET_200, pyqs, seed = 1L, nowElapsedMs = 1000L)
        assertEquals(200, neet.questions.size)
        assertEquals(200, neet.durationMinutes)
        assertEquals(50, neet.questions.count { it.sectionName == "Botany" })
        assertEquals(50, neet.questions.count { it.sectionName == "Zoology" })
    }

    @Test
    fun `auto grade scores keyed questions and leaves unconfirmed key null`() {
        val pyqs = samplePyqs()
        var session = CbtSessionStore.buildSessionFromQuestions(CbtBlueprintId.DRILL_15, pyqs, seed = 7L, nowElapsedMs = 0L)
        val keyedQ = session.questions.first { it.questionId == "p1" }
        val unkeyedQ = session.questions.first { it.questionId == "u1" }

        session = CbtSessionStore.selectOption(session, keyedQ.number, "A")
        session = CbtSessionStore.selectOption(session, unkeyedQ.number, "B")
        val graded = CbtSessionStore.applyAutoGrade(session)

        assertEquals(true, graded.questions.first { it.number == keyedQ.number }.isCorrect)
        assertNull(graded.questions.first { it.number == unkeyedQ.number }.isCorrect)

        val report = CbtAutopsyLogic.analyze(graded)
        assertEquals(1, report.correct)
        assertEquals(0, report.wrong)
        assertEquals(1, report.ungraded)
        assertEquals(100, report.accuracyPercent)
        assertEquals(4, report.score)
    }

    @Test
    fun `autopsy computes time sinks, silly mistakes, and 3-session repair plan`() {
        val pyqs = samplePyqs()
        var session = CbtSessionStore.buildSessionFromQuestions(CbtBlueprintId.DRILL_15, pyqs, seed = 3L, nowElapsedMs = 0L)
        val q1 = session.questions.first { it.questionId == "p1" }
        val q2 = session.questions.first { it.questionId == "p2" }

        session = CbtSessionStore.selectOption(session, q1.number, "A") // correct
        session = CbtSessionStore.selectOption(session, q2.number, "A") // wrong (key is B)
        session = CbtSessionStore.selectQuestion(session, q2.number)
        session = CbtSessionStore.tickActiveQuestion(session, 140)
        session = CbtSessionStore.toggleSillyMistake(session, q2.number)
        session = CbtSessionStore.toggleConfident(session, q1.number)
        session = CbtSessionStore.applyAutoGrade(session)

        val report = CbtAutopsyLogic.analyze(session)
        assertEquals(1, report.correct)
        assertEquals(1, report.wrong)
        assertEquals(50, report.accuracyPercent)
        assertEquals(3, report.score)
        assertEquals(1, report.sillyMistakeCount)
        assertEquals(1, report.confidentCount)
        assertTrue(report.timeSinks.any { it.questionNumber == q2.number && it.activeSeconds == 140 })
        assertEquals(3, report.repairPlan.size)
        assertEquals("Optics", report.weakestChapter)
    }

    @Test
    fun `session and history serialization round-trip for process-death resume`() {
        val pyqs = samplePyqs()
        var session = CbtSessionStore.buildSessionFromQuestions(CbtBlueprintId.DRILL_30, pyqs, seed = 5L, nowElapsedMs = 10_000L)
        session = CbtSessionStore.selectOption(session, 1, "B")
        session = CbtSessionStore.toggleMarkForReview(session, 1)
        session = CbtSessionStore.tickActiveQuestion(session, 25)

        val json = CbtSessionStore.serializeSession(session, nowElapsedMs = 35_000L).toString()
        val restored = CbtSessionStore.deserializeSession(json, nowElapsedMs = 500_000L)

        assertEquals(session.sessionId, restored.sessionId)
        assertEquals(session.blueprintId, restored.blueprintId)
        assertEquals("B", restored.questions[0].selectedOption)
        assertTrue(restored.questions[0].markedForReview)
        assertEquals(25, restored.questions[0].activeSeconds)
        assertFalse(restored.isSubmitted)
        assertEquals(session.remainingSeconds(35_000L), restored.remainingSeconds(500_000L))

        val hist = listOf(
            CbtHistoryEntry("s1", "JEE Main", "jee_main_75", 123456L, 75, 50, 40, 10, 25, 0, 80, 150, 200, 95, "Optics")
        )
        val histRestored = CbtSessionStore.deserializeHistory(CbtSessionStore.serializeHistory(hist).toString())
        assertEquals(hist, histRestored)
    }
}
