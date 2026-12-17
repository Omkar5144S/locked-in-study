package app.omkar.lockedin.nativeui.ui.ai.lesson

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonSchemaBoundsTest {

    private fun planJson(
        steps: String = """[{"id":"s1","title":"One","visual_id":"v1"}]""",
        visuals: String = """[{"id":"v1","title":"Fig","ops":[{"op":"axes","xMin":0,"xMax":4,"yMin":0,"yMax":6},{"op":"point","x":1,"y":2,"label":"p"}]}]""",
        mode: String = "concept",
        worked: String = """["ans"]"""
    ) = """{"schemaVersion":1,"mode":"$mode","subject":"Physics","topic":"Kinematics","worked_solution":$worked,"steps":$steps,"visuals":$visuals,"quiz_seeds":[]}"""

    @Test fun parsesSpecExampleShape() {
        val plan = LessonSchema.parsePlan(planJson())!!
        assertEquals(1, plan.steps.size)
        assertEquals(1, plan.visuals.size)
        assertEquals(2, plan.visuals[0].ops.size)
        assertEquals(listOf("ans"), plan.workedSolution)
    }

    @Test fun homeworkHintStripsWorkedSolution() {
        val plan = LessonSchema.parsePlan(planJson(mode = "homework_hint"))!!
        assertEquals(LessonMode.HOMEWORK_HINT, plan.mode)
        assertTrue(plan.workedSolution.isEmpty())
    }

    @Test fun unknownOpSkippedAndInvalidVisualDropped() {
        val raw = """{"id":"vx","ops":[{"op":"scribble","x":1,"y":1},{"op":"point","x":1,"y":1}]}"""
        val visual = LessonSchema.sanitizeVisual(MiniJson.parse(raw))!!
        assertEquals(1, visual.ops.size)
        val emptyRaw = """{"id":"vy","ops":[{"op":"scribble"}]}"""
        assertNull(LessonSchema.sanitizeVisual(MiniJson.parse(emptyRaw)))
    }

    @Test fun nonFiniteCoordsSkippedAndOutOfRangeClamped() {
        assertNull(LessonSchema.sanitizeOp(MiniJson.parse("""{"op":"point","x":"NaN","y":1}""")))
        assertNull(LessonSchema.sanitizeOp(MiniJson.parse("""{"op":"point","x":"Infinity","y":1}""")))
        assertNull(LessonSchema.sanitizeOp(MiniJson.parse("""{"op":"point","x":1}""")))
        val clamped = LessonSchema.sanitizeOp(MiniJson.parse("""{"op":"point","x":5000,"y":-5000}""")) as PointOp
        assertEquals(1000f, clamped.x, 0.001f)
        assertEquals(-1000f, clamped.y, 0.001f)
    }

    @Test fun capsOpsVisualsStepsAndPlots() {
        val manyOps = (1..25).joinToString(",") { """{"op":"label","x":1,"y":1,"text":"L$it"}""" }
        val visual = LessonSchema.sanitizeVisual(MiniJson.parse("""{"id":"v","ops":[$manyOps]}"""))!!
        assertEquals(LessonCanvasBounds.MAX_OPS_PER_VISUAL, visual.ops.size)

        val manyVisuals = (1..4).joinToString(",") { """{"id":"v$it","ops":[{"op":"point","x":1,"y":1}]}""" }
        val plan = LessonSchema.parsePlan(planJson(visuals = "[$manyVisuals]"))!!
        assertEquals(LessonCanvasBounds.MAX_VISUALS_PER_LESSON, plan.visuals.size)

        val manySteps = (1..6).joinToString(",") { """{"id":"s$it","title":"T$it","visual_id":"v1"}""" }
        val plan2 = LessonSchema.parsePlan(planJson(steps = "[$manySteps]"))!!
        assertEquals(LessonCanvasBounds.MAX_STEPS, plan2.steps.size)

        val plots = (1..3).joinToString(",") { """{"op":"plot","expr":"x+$it"}""" }
        val plotVisual = LessonSchema.sanitizeVisual(MiniJson.parse("""{"id":"vp","ops":[$plots]}"""))!!
        assertEquals(LessonCanvasBounds.MAX_PLOTS_PER_VISUAL, plotVisual.ops.count { it is PlotOp })
    }

    @Test fun labelTruncatedTo48() {
        val long = "a".repeat(60)
        val op = LessonSchema.sanitizeOp(MiniJson.parse("""{"op":"label","x":1,"y":1,"text":"$long"}""")) as LabelOp
        assertEquals(LessonCanvasBounds.MAX_LABEL_CHARS, op.text.length)
    }

    @Test fun invalidPlansReturnNull() {
        assertNull(LessonSchema.parsePlan("not json"))
        assertNull(LessonSchema.parsePlan("""{"schemaVersion":2,"steps":[{"id":"s1"}]}"""))
        assertNull(LessonSchema.parsePlan(planJson(steps = "[]")))
        assertNotNull(LessonSchema.parsePlan(planJson()))
    }

    @Test fun teachBranchParsing() {
        val raw = """{"schemaVersion":1,"step_id":"s1","status":"branch","student_text":"Try this","hint_level":1,"reveal_final_answer":false,"visual_id":"v1","next_step_id":"s1b","branch":{"created":true,"from_step_id":"s1","new_step":{"id":"s1b","title":"Another way","visual_id":"v1","student_prompt":"?"}}}"""
        val teach = LessonSchema.parseTeach(raw)!!
        assertEquals(TeachStatus.BRANCH, teach.status)
        assertTrue(teach.branch.created)
        assertEquals("s1b", teach.branch.newStep!!.id)
        assertNull(LessonSchema.parseTeach("[]"))
    }
}
