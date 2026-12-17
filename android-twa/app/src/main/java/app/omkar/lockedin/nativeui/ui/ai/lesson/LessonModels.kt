package app.omkar.lockedin.nativeui.ui.ai.lesson

/** Hard bounds enforced by the validator. Never throw on bad model output. */
object LessonCanvasBounds {
    const val MAX_STEPS = 5
    const val MAX_VISUALS_PER_LESSON = 3
    const val MAX_OPS_PER_VISUAL = 20
    const val MAX_LABEL_CHARS = 48
    const val MAX_NOTE_CHARS = 120
    const val MAX_PLOT_SAMPLES = 96
    const val MAX_ABS_COORD = 1000f
    const val MIN_ABS_COORD = -1000f
    const val MAX_PLOTS_PER_VISUAL = 2
    const val MAX_QUIZ_SEEDS = 12
}

sealed class VisualOp {
    abstract fun isFiniteAndSafe(): Boolean
}

data class AxesOp(
    val xMin: Float, val xMax: Float, val yMin: Float, val yMax: Float,
    val xLabel: String = "", val yLabel: String = "", val grid: Boolean = true
) : VisualOp() {
    override fun isFiniteAndSafe() = coord(xMin) && coord(xMax) && coord(yMin) && coord(yMax) &&
        xMax > xMin && yMax > yMin && xLabel.length <= LessonCanvasBounds.MAX_LABEL_CHARS &&
        yLabel.length <= LessonCanvasBounds.MAX_LABEL_CHARS
}

data class PlotOp(
    val expr: String,
    val xMin: Float? = null, val xMax: Float? = null,
    val samples: Int = 64, val label: String = "", val style: String = "solid"
) : VisualOp() {
    override fun isFiniteAndSafe(): Boolean {
        if (expr.length > 64 || expr.isBlank()) return false
        if (label.length > LessonCanvasBounds.MAX_LABEL_CHARS) return false
        if (style !in setOf("solid", "dashed")) return false
        if (xMin != null && !coord(xMin)) return false
        if (xMax != null && !coord(xMax)) return false
        if (xMin != null && xMax != null && xMax <= xMin) return false
        return SafePlotExpression.compile(expr) != null
    }
}

data class LineOp(
    val x1: Float, val y1: Float, val x2: Float, val y2: Float,
    val label: String = "", val style: String = "solid", val arrow: Boolean = false
) : VisualOp() {
    override fun isFiniteAndSafe() = coord(x1) && coord(y1) && coord(x2) && coord(y2) &&
        label.length <= LessonCanvasBounds.MAX_LABEL_CHARS && style in setOf("solid", "dashed")
}

data class ArrowOp(
    val x1: Float, val y1: Float, val x2: Float, val y2: Float, val label: String = ""
) : VisualOp() {
    override fun isFiniteAndSafe() = coord(x1) && coord(y1) && coord(x2) && coord(y2) &&
        label.length <= LessonCanvasBounds.MAX_LABEL_CHARS
}

data class PointOp(val x: Float, val y: Float, val label: String = "") : VisualOp() {
    override fun isFiniteAndSafe() = coord(x) && coord(y) && label.length <= LessonCanvasBounds.MAX_LABEL_CHARS
}

data class LabelOp(val x: Float, val y: Float, val text: String, val align: String = "start") : VisualOp() {
    override fun isFiniteAndSafe() = coord(x) && coord(y) &&
        text.length <= LessonCanvasBounds.MAX_LABEL_CHARS && align in setOf("start", "center", "end")
}

private fun coord(value: Float): Boolean =
    value.isFinite() && value in LessonCanvasBounds.MIN_ABS_COORD..LessonCanvasBounds.MAX_ABS_COORD

data class LessonVisual(
    val id: String,
    val title: String = "",
    val width: Int = 360,
    val height: Int = 220,
    val ops: List<VisualOp> = emptyList()
)

enum class LessonMode(val wire: String) {
    CONCEPT("concept"),
    EXAM_DRILL("exam_drill"),
    HOMEWORK_HINT("homework_hint");

    companion object {
        fun from(value: String?): LessonMode = values().firstOrNull { it.wire == value?.trim()?.lowercase() } ?: CONCEPT
    }
}

data class LessonStep(
    val id: String,
    val title: String,
    val goal: String = "",
    val visualId: String = "",
    val teacherNotePrivate: String = "",
    val studentPrompt: String = "",
    val revealPolicy: String = "normal",
    val isBranch: Boolean = false
)

data class LikelyMistake(val trap: String, val why: String, val fix: String)

data class QuizSeed(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String,
    val mistakeTag: String,
    val stepId: String
)

data class LessonPlan(
    val schemaVersion: Int = 1,
    val mode: LessonMode = LessonMode.CONCEPT,
    val subject: String = "",
    val topic: String = "",
    val assumptions: List<String> = emptyList(),
    val workedSolution: List<String> = emptyList(),
    val likelyMistakes: List<LikelyMistake> = emptyList(),
    val teachingOrder: List<String> = emptyList(),
    val steps: List<LessonStep> = emptyList(),
    val visuals: List<LessonVisual> = emptyList(),
    val quizSeeds: List<QuizSeed> = emptyList()
)

enum class TeachStatus(val wire: String) {
    TEACH("teach"), AWAITING_ATTEMPT("awaiting_attempt"), BRANCH("branch"), COMPLETE("complete");

    companion object {
        fun from(value: String?): TeachStatus = values().firstOrNull { it.wire == value?.trim()?.lowercase() } ?: TEACH
    }
}

data class LessonBranch(
    val created: Boolean = false,
    val fromStepId: String = "",
    val newStep: LessonStep? = null
)

data class TeachResult(
    val schemaVersion: Int = 1,
    val stepId: String = "",
    val status: TeachStatus = TeachStatus.TEACH,
    val studentText: String = "",
    val hintLevel: Int = 0,
    val revealFinalAnswer: Boolean = false,
    val visualId: String = "",
    val nextStepId: String = "",
    val branch: LessonBranch = LessonBranch()
)

object LessonSchema {
    private fun coord(v: Double?): Float? =
        v?.takeIf { it.isFinite() }?.toFloat()?.coerceIn(LessonCanvasBounds.MIN_ABS_COORD, LessonCanvasBounds.MAX_ABS_COORD)

    private fun label(v: Any?): String = MiniJson.text(v).take(LessonCanvasBounds.MAX_LABEL_CHARS)

    fun sanitizeOp(raw: Any?): VisualOp? {
        val o = MiniJson.obj(raw) ?: return null
        return when (MiniJson.text(o["op"]).lowercase()) {
            "axes" -> {
                val x0 = coord(MiniJson.num(o["xMin"])); val x1 = coord(MiniJson.num(o["xMax"]))
                val y0 = coord(MiniJson.num(o["yMin"])); val y1 = coord(MiniJson.num(o["yMax"]))
                if (x0 == null || x1 == null || y0 == null || y1 == null || x1 <= x0 || y1 <= y0) null
                else AxesOp(x0, x1, y0, y1, label(o["xLabel"]), label(o["yLabel"]), MiniJson.bool(o["grid"]) != false)
            }
            "plot" -> {
                val expr = MiniJson.text(o["expr"])
                if (expr.length > 64 || expr.isBlank() || SafePlotExpression.compile(expr) == null) null
                else PlotOp(
                    expr = expr,
                    xMin = coord(MiniJson.num(o["xMin"])),
                    xMax = coord(MiniJson.num(o["xMax"])),
                    samples = MiniJson.number(o["samples"], 64.0).toInt().coerceIn(16, LessonCanvasBounds.MAX_PLOT_SAMPLES),
                    label = label(o["label"]),
                    style = if (MiniJson.text(o["style"], "solid") == "dashed") "dashed" else "solid"
                )
            }
            "line" -> {
                val x1 = coord(MiniJson.num(o["x1"])); val y1 = coord(MiniJson.num(o["y1"]))
                val x2 = coord(MiniJson.num(o["x2"])); val y2 = coord(MiniJson.num(o["y2"]))
                if (x1 == null || y1 == null || x2 == null || y2 == null) null
                else LineOp(
                    x1, y1, x2, y2, label(o["label"]),
                    if (MiniJson.text(o["style"], "solid") == "dashed") "dashed" else "solid",
                    MiniJson.bool(o["arrow"]) == true
                )
            }
            "arrow" -> {
                val x1 = coord(MiniJson.num(o["x1"])); val y1 = coord(MiniJson.num(o["y1"]))
                val x2 = coord(MiniJson.num(o["x2"])); val y2 = coord(MiniJson.num(o["y2"]))
                if (x1 == null || y1 == null || x2 == null || y2 == null) null
                else ArrowOp(x1, y1, x2, y2, label(o["label"]))
            }
            "point" -> {
                val x = coord(MiniJson.num(o["x"])); val y = coord(MiniJson.num(o["y"]))
                if (x == null || y == null) null else PointOp(x, y, label(o["label"]))
            }
            "label" -> {
                val x = coord(MiniJson.num(o["x"])); val y = coord(MiniJson.num(o["y"]))
                if (x == null || y == null) null else LabelOp(x, y, label(o["text"]), label(o["align"]).ifBlank { "start" })
            }
            else -> null // unknown op skipped, never thrown
        }
    }

    fun sanitizeVisual(raw: Any?): LessonVisual? {
        val o = MiniJson.obj(raw) ?: return null
        val ops = MiniJson.arr(o["ops"])
            ?.mapNotNull(::sanitizeOp)
            ?.take(LessonCanvasBounds.MAX_OPS_PER_VISUAL)
            ?: emptyList()
        var plots = 0
        val bounded = ops.filter { op ->
            if (op is PlotOp) {
                plots++
                plots <= LessonCanvasBounds.MAX_PLOTS_PER_VISUAL
            } else true
        }
        if (bounded.isEmpty()) return null
        val id = MiniJson.text(o["id"]).ifBlank { "v1" }.take(32)
        return LessonVisual(
            id = id,
            title = MiniJson.text(o["title"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
            width = MiniJson.number(o["width"], 360.0).toInt().coerceIn(120, 1200),
            height = MiniJson.number(o["height"], 220.0).toInt().coerceIn(80, 800),
            ops = bounded
        )
    }

    private fun parseStep(raw: Any?): LessonStep? {
        val o = MiniJson.obj(raw) ?: return null
        val id = MiniJson.text(o["id"]).take(32).ifBlank { return null }
        return LessonStep(
            id = id,
            title = MiniJson.text(o["title"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
            goal = MiniJson.text(o["goal"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
            visualId = MiniJson.text(o["visual_id"]).take(32),
            teacherNotePrivate = MiniJson.text(o["teacher_note_private"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
            studentPrompt = MiniJson.text(o["student_prompt"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
            revealPolicy = if (MiniJson.text(o["reveal_policy"]) == "hint_only") "hint_only" else "normal"
        )
    }

    private fun parseQuiz(raw: Any?): QuizSeed? {
        val o = MiniJson.obj(raw) ?: return null
        val options = MiniJson.arr(o["options"])?.map { MiniJson.text(it).take(120) }?.take(6) ?: emptyList()
        if (options.size < 2) return null
        return QuizSeed(
            id = MiniJson.text(o["id"]).take(32).ifBlank { return null },
            prompt = MiniJson.text(o["prompt"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
            options = options,
            answerIndex = MiniJson.number(o["answer_index"]).toInt().coerceIn(0, options.lastIndex),
            explanation = MiniJson.text(o["explanation"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
            mistakeTag = MiniJson.text(o["mistake_tag"]).take(48),
            stepId = MiniJson.text(o["step_id"]).take(32)
        )
    }

    private fun parseMistake(raw: Any?): LikelyMistake? {
        val o = MiniJson.obj(raw) ?: return null
        return LikelyMistake(
            MiniJson.text(o["trap"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
            MiniJson.text(o["why"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
            MiniJson.text(o["fix"]).take(LessonCanvasBounds.MAX_NOTE_CHARS)
        )
    }

    fun parsePlan(raw: String): LessonPlan? {
        val root = MiniJson.obj(MiniJson.parse(raw)) ?: return null
        if (MiniJson.number(root["schemaVersion"], 1.0).toInt() != 1) return null
        val mode = LessonMode.from(MiniJson.str(root["mode"]))
        val steps = MiniJson.arr(root["steps"])?.mapNotNull(::parseStep)?.take(LessonCanvasBounds.MAX_STEPS) ?: emptyList()
        if (steps.isEmpty()) return null
        val visuals = MiniJson.arr(root["visuals"])?.mapNotNull(::sanitizeVisual)
            ?.take(LessonCanvasBounds.MAX_VISUALS_PER_LESSON) ?: emptyList()
        val base = LessonPlan(
            mode = mode,
            subject = MiniJson.text(root["subject"]).take(80),
            topic = MiniJson.text(root["topic"]).take(120),
            assumptions = MiniJson.arr(root["assumptions"])?.map { MiniJson.text(it).take(LessonCanvasBounds.MAX_NOTE_CHARS) }?.take(6) ?: emptyList(),
            workedSolution = MiniJson.arr(root["worked_solution"])?.map { MiniJson.text(it).take(LessonCanvasBounds.MAX_NOTE_CHARS) }?.take(8) ?: emptyList(),
            likelyMistakes = MiniJson.arr(root["likely_mistakes"])?.mapNotNull(::parseMistake)?.take(5) ?: emptyList(),
            teachingOrder = MiniJson.arr(root["teaching_order"])?.map { MiniJson.text(it).take(120) }?.take(LessonCanvasBounds.MAX_STEPS) ?: emptyList(),
            steps = steps,
            visuals = visuals,
            quizSeeds = MiniJson.arr(root["quiz_seeds"])?.mapNotNull(::parseQuiz)?.take(LessonCanvasBounds.MAX_QUIZ_SEEDS) ?: emptyList()
        )
        // Homework Hint never ships a worked final answer; only the UI reveal can expose it.
        return if (mode == LessonMode.HOMEWORK_HINT) base.copy(workedSolution = emptyList()) else base
    }

    fun parseTeach(raw: String): TeachResult? {
        val o = MiniJson.obj(MiniJson.parse(raw)) ?: return null
        if (MiniJson.number(o["schemaVersion"], 1.0).toInt() != 1) return null
        val branchRaw = MiniJson.obj(o["branch"])
        val branch = LessonBranch(
            created = MiniJson.bool(branchRaw?.get("created")) == true,
            fromStepId = MiniJson.text(branchRaw?.get("from_step_id")).take(32),
            newStep = branchRaw?.get("new_step")?.let { rawStep ->
                val stepObj = MiniJson.obj(rawStep)
                if (stepObj == null) null else LessonStep(
                    id = MiniJson.text(stepObj["id"]).take(32).ifBlank { return@let null },
                    title = MiniJson.text(stepObj["title"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
                    goal = MiniJson.text(stepObj["goal"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
                    visualId = MiniJson.text(stepObj["visual_id"]).take(32),
                    studentPrompt = MiniJson.text(stepObj["student_prompt"]).take(LessonCanvasBounds.MAX_NOTE_CHARS),
                    isBranch = true
                )
            }
        )
        return TeachResult(
            stepId = MiniJson.text(o["step_id"]).take(32),
            status = TeachStatus.from(MiniJson.str(o["status"])),
            studentText = MiniJson.text(o["student_text"]).take(4_000),
            hintLevel = MiniJson.number(o["hint_level"]).toInt().coerceIn(0, 3),
            revealFinalAnswer = MiniJson.bool(o["reveal_final_answer"]) == true,
            visualId = MiniJson.text(o["visual_id"]).take(32),
            nextStepId = MiniJson.text(o["next_step_id"]).take(32),
            branch = branch
        )
    }
}
