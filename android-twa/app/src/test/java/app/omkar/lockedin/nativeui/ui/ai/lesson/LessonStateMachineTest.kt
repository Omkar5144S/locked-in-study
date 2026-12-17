package app.omkar.lockedin.nativeui.ui.ai.lesson

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonStateMachineTest {

    private fun planJson(steps: Int = 2, mode: String = "concept"): String {
        val stepItems = (1..steps).joinToString(",") { """{"id":"s$it","title":"Step $it","visual_id":"v1"}""" }
        return """{"schemaVersion":1,"mode":"$mode","subject":"Physics","topic":"T","worked_solution":["a"],"steps":[$stepItems],"visuals":[{"id":"v1","ops":[{"op":"point","x":1,"y":1}]}]}"""
    }

    private fun teachJson(
        status: String = "teach",
        reveal: Boolean = false,
        branch: String = """{"created":false}""",
        next: String = "s2"
    ) = """{"schemaVersion":1,"step_id":"s1","status":"$status","student_text":"Look here","hint_level":1,"reveal_final_answer":$reveal,"visual_id":"v1","next_step_id":"$next","branch":$branch}"""

    private fun plannedSession(mode: LessonMode = LessonMode.CONCEPT, steps: Int = 2): LessonSession {
        val s = LessonStateMachine.start("lesson_test", mode, "q?", "Physics")
        return LessonStateMachine.applyPlan(s, planJson(steps, mode.wire))
    }

    @Test fun startAndPlanTransitions() {
        val s = LessonStateMachine.start("lesson_a", LessonMode.CONCEPT, "q", "Physics")
        assertEquals(GenerationPhase.PLANNING, s.phase)
        val planned = LessonStateMachine.applyPlan(s, planJson())
        assertEquals(GenerationPhase.TEACHING, planned.phase)
        assertEquals("s1", planned.activeStepId)
        assertEquals(2, planned.steps.size)
        assertEquals(1, planned.visuals.size)
    }

    @Test fun invalidPlanGoesToError() {
        val s = LessonStateMachine.start("lesson_b", LessonMode.CONCEPT, "q")
        val failed = LessonStateMachine.applyPlan(s, "garbage")
        assertEquals(GenerationPhase.ERROR, failed.phase)
        assertTrue(failed.error.isNotBlank())
    }

    @Test fun branchAppendsWithoutWipingCanvas() {
        val planned = plannedSession()
        val beforeVisuals = planned.visuals
        val beforeSteps = planned.steps
        val branch = """{"created":true,"from_step_id":"s1","new_step":{"id":"s1b","title":"Another way","visual_id":"v1","student_prompt":"?"}}"""
        val after = LessonStateMachine.applyTeach(planned, teachJson(status = "branch", branch = branch, next = "s1b"))
        assertEquals(beforeVisuals, after.visuals)
        assertEquals(beforeSteps.size + 1, after.steps.size)
        assertEquals(beforeSteps, after.steps.subList(0, beforeSteps.size))
        assertTrue(after.steps.last().isBranch)
        assertEquals("s1b", after.activeStepId)
        assertEquals(GenerationPhase.BRANCHED, after.phase)
    }

    @Test fun branchRespectsStepCapAndUniqueIds() {
        val planned = plannedSession(steps = 5)
        val branch = """{"created":true,"from_step_id":"s1","new_step":{"id":"s1b","title":"B","visual_id":"v1"}}"""
        val after = LessonStateMachine.applyTeach(planned, teachJson(status = "branch", branch = branch))
        assertEquals(5, after.steps.size)

        val two = plannedSession(steps = 2)
        val withBranch = LessonStateMachine.applyTeach(
            two, teachJson(status = "branch", branch = """{"created":true,"from_step_id":"s1","new_step":{"id":"s1b","title":"B","visual_id":"v1"}}""", next = "s1b")
        )
        val again = LessonStateMachine.applyTeach(
            withBranch, teachJson(status = "branch", branch = """{"created":true,"from_step_id":"s1","new_step":{"id":"s1b","title":"B2","visual_id":"v1"}}""", next = "s1b")
        )
        assertEquals(again.steps.map { it.id }.toSet().size, again.steps.size)
    }

    @Test fun homeworkHintBlocksRevealUntilAttemptOrExplicit() {
        assertFalse(LessonPolicy.mayReveal(LessonMode.HOMEWORK_HINT, attemptMade = false, explicitReveal = false))
        assertTrue(LessonPolicy.mayReveal(LessonMode.HOMEWORK_HINT, attemptMade = true, explicitReveal = false))
        assertTrue(LessonPolicy.mayReveal(LessonMode.HOMEWORK_HINT, attemptMade = false, explicitReveal = true))
        assertTrue(LessonPolicy.mayReveal(LessonMode.CONCEPT, attemptMade = false, explicitReveal = false))

        val hintSession = plannedSession(mode = LessonMode.HOMEWORK_HINT)
        val taught = LessonStateMachine.applyTeach(hintSession, teachJson(reveal = true))
        assertFalse(taught.revealFinalAnswer)
        val revealed = LessonStateMachine.revealAnswer(taught, explicitReveal = true)
        assertTrue(revealed.revealFinalAnswer)
    }

    @Test fun conceptTeachMayRevealAndRecordsMessage() {
        val planned = plannedSession()
        val taught = LessonStateMachine.applyTeach(planned, teachJson(reveal = true))
        assertTrue(taught.revealFinalAnswer)
        assertEquals(1, taught.hintLevel)
        assertEquals("Look here", taught.messages.last().text)
        assertEquals(GenerationPhase.TEACHING, taught.phase)
    }

    @Test fun attemptAndComplete() {
        val planned = plannedSession()
        val attempted = LessonStateMachine.recordAttempt(planned, "my try")
        assertTrue(attempted.attemptMade)
        assertEquals("my try", attempted.messages.last().text)
        val completed = LessonStateMachine.completeStep(attempted, "s1")
        assertTrue("s1" in completed.completedStepIds)
        assertEquals("", completed.activeStepId)
    }

    @Test fun invalidTeachGoesToErrorKeepingState() {
        val planned = plannedSession()
        val failed = LessonStateMachine.applyTeach(planned, "junk")
        assertEquals(GenerationPhase.ERROR, failed.phase)
        assertEquals(planned.steps, failed.steps)
        assertEquals(planned.visuals, failed.visuals)
    }
}
