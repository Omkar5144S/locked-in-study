package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProactiveSenseiLogicTest {

    @Test
    fun generateWeeklyPlan_prioritizesWeakChapterUncoveredAndExamCountdown() {
        val input = StudentContextLogic.Input(
            weakChapters = listOf(
                StudentContextLogic.WeakChapter("Electrostatics", "Physics", accuracyPercent = 38, attempted = 20),
                StudentContextLogic.WeakChapter("Optics", "Physics", accuracyPercent = 55, attempted = 12)
            ),
            syllabusCompletion = StudentContextLogic.SyllabusCompletion(
                percent = 60,
                nextChapter = "Coordination Compounds",
                nextSubject = "Chemistry"
            ),
            daysToExam = 28,
            streak = StudentContextLogic.Streak(current = 6, longest = 10)
        )

        val plan = ProactiveSenseiLogic.generateWeeklyPlan(input, nowMs = 1_700_000_000_000L, dueCardsCount = 9)
        assertEquals(3, plan.items.size)
        assertFalse(plan.usedAI)
        assertEquals("weak_chapter", plan.items[0].type)
        assertEquals("Electrostatics", plan.items[0].title)
        assertEquals("uncovered", plan.items[1].type)
        assertEquals("Coordination Compounds", plan.items[1].title)
        assertEquals("exam_countdown", plan.items[2].type)
    }

    @Test
    fun parseAiPlanJson_stripsFencesAndMarksUsedAi() {
        val raw = """
            ```json
            {"items":[{"type":"weak_chapter","title":"Rotational Motion","reason":"35% accuracy","cta":"Start"}]}
            ```
        """.trimIndent()
        val parsed = ProactiveSenseiLogic.parseAiPlanJson(raw, nowMs = 1_700_000_000_000L)
        assertNotNull(parsed)
        assertTrue(parsed!!.usedAI)
        assertEquals(1, parsed.items.size)
        assertEquals("Rotational Motion", parsed.items[0].title)
    }

    @Test
    fun examNudgeLogic_returnsExactMilestoneCopy() {
        assertTrue(ExamNudgeLogic.buildNudge(30, readinessPct = 64, weakestChapter = "Optics")!!.body.contains("64%"))
        assertTrue(ExamNudgeLogic.buildNudge(14)!!.body.contains("Exam Mode active"))
        assertTrue(ExamNudgeLogic.buildNudge(7)!!.body.contains("1 week"))
        assertTrue(ExamNudgeLogic.buildNudge(1)!!.body.contains("Formula Bank"))
        assertNull(ExamNudgeLogic.buildNudge(10))
    }
}
