package app.omkar.lockedin.nativeui.ui.ai.lesson

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Atomic, offline lesson persistence: filesDir/ai-lessons/{sessionId}.json.gz */
object LessonSessionStore {
    private val SAFE_ID = Regex("[A-Za-z0-9_-]{1,64}")

    fun safeId(sessionId: String): Boolean = SAFE_ID.matches(sessionId)

    fun encode(session: LessonSession): String = MiniJson.stringify(sessionMap(session))

    fun decode(raw: String): LessonSession? {
        val root = MiniJson.obj(MiniJson.parse(raw)) ?: return null
        if (MiniJson.str(root["sessionId"]).isNullOrBlank()) return null
        val mode = LessonMode.from(MiniJson.str(root["mode"]))
        val phase = runCatching { GenerationPhase.valueOf(MiniJson.text(root["phase"], "IDLE")) }
            .getOrDefault(GenerationPhase.IDLE)
        val steps = MiniJson.arr(root["steps"])?.mapNotNull { rawStep ->
            val o = MiniJson.obj(rawStep) ?: return@mapNotNull null
            val id = MiniJson.text(o["id"]).take(32).ifBlank { return@mapNotNull null }
            LessonStep(
                id = id,
                title = MiniJson.text(o["title"]),
                goal = MiniJson.text(o["goal"]),
                visualId = MiniJson.text(o["visual_id"]),
                teacherNotePrivate = MiniJson.text(o["teacher_note_private"]),
                studentPrompt = MiniJson.text(o["student_prompt"]),
                revealPolicy = MiniJson.text(o["reveal_policy"], "normal"),
                isBranch = MiniJson.bool(o["is_branch"]) == true
            )
        }?.take(LessonCanvasBounds.MAX_STEPS) ?: emptyList()
        val visuals = MiniJson.arr(root["visuals"])?.mapNotNull(LessonSchema::sanitizeVisual)
            ?.take(LessonCanvasBounds.MAX_VISUALS_PER_LESSON) ?: emptyList()
        val messages = MiniJson.arr(root["messages"])?.mapNotNull { rawMsg ->
            val o = MiniJson.obj(rawMsg) ?: return@mapNotNull null
            LessonMessage(
                role = MiniJson.text(o["role"]),
                text = MiniJson.text(o["text"]),
                stepId = MiniJson.text(o["step_id"])
            )
        }?.takeLast(40) ?: emptyList()
        return LessonSession(
            sessionId = MiniJson.text(root["sessionId"], "lesson").take(64),
            mode = mode,
            subject = MiniJson.text(root["subject"]),
            question = MiniJson.text(root["question"]),
            studentContext = MiniJson.text(root["studentContext"]),
            plan = MiniJson.obj(root["plan"])?.let { p -> LessonSchema.parsePlan(MiniJson.stringify(p)) },
            steps = steps,
            visuals = visuals,
            activeStepId = MiniJson.text(root["activeStepId"]),
            completedStepIds = MiniJson.arr(root["completedStepIds"])?.map { MiniJson.text(it) }?.toSet() ?: emptySet(),
            hintLevel = MiniJson.number(root["hintLevel"]).toInt().coerceIn(0, 3),
            boardLocked = MiniJson.bool(root["boardLocked"]) != false,
            phase = phase,
            revealFinalAnswer = MiniJson.bool(root["revealFinalAnswer"]) == true,
            attemptMade = MiniJson.bool(root["attemptMade"]) == true,
            messages = messages,
            error = MiniJson.text(root["error"])
        )
    }

    fun save(dir: File, session: LessonSession): Boolean {
        if (!safeId(session.sessionId)) return false
        return runCatching {
            if (!dir.exists() && !dir.mkdirs()) throw IllegalStateException("cannot create lesson dir")
            val target = File(dir, "${session.sessionId}.json.gz")
            val tmp = File(dir, "${session.sessionId}.json.gz.tmp")
            val bak = File(dir, "${session.sessionId}.json.gz.bak")
            FileOutputStream(tmp).use { fout ->
                GZIPOutputStream(fout).use { gz ->
                    gz.write(encode(session).toByteArray(Charsets.UTF_8))
                    gz.finish()
                    gz.flush()
                }
                // Durability sync is best-effort: some filesystems reject fd.sync().
                runCatching { fout.fd.sync() }
            }
            if (target.exists()) {
                target.copyTo(bak, overwrite = true)
                runCatching { FileOutputStream(bak, true).use { it.fd.sync() } }
                if (!target.delete()) throw IllegalStateException("cannot replace lesson file")
            }
            if (!tmp.renameTo(target)) throw IllegalStateException("cannot commit lesson file")
            true
        }.getOrDefault(false)
    }

    fun load(dir: File, sessionId: String): LessonSession? {
        if (!safeId(sessionId)) return null
        val file = File(dir, "$sessionId.json.gz")
        if (!file.exists()) return null
        return runCatching {
            GZIPInputStream(FileInputStream(file)).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()?.let(::decode)
    }

    fun listIds(dir: File): List<String> = runCatching {
        dir.listFiles { f -> f.isFile && SAFE_ID.matches(f.name.removeSuffix(".json.gz")) && f.name.endsWith(".json.gz") }
            ?.map { it.name.removeSuffix(".json.gz") }
            ?.sorted()
            ?: emptyList()
    }.getOrDefault(emptyList())

    private fun opMap(op: VisualOp): Map<String, Any?> = when (op) {
        is AxesOp -> linkedMapOf(
            "op" to "axes", "xMin" to op.xMin, "xMax" to op.xMax, "yMin" to op.yMin, "yMax" to op.yMax,
            "xLabel" to op.xLabel, "yLabel" to op.yLabel, "grid" to op.grid
        )
        is PlotOp -> linkedMapOf(
            "op" to "plot", "expr" to op.expr, "xMin" to op.xMin, "xMax" to op.xMax,
            "samples" to op.samples, "label" to op.label, "style" to op.style
        )
        is LineOp -> linkedMapOf(
            "op" to "line", "x1" to op.x1, "y1" to op.y1, "x2" to op.x2, "y2" to op.y2,
            "label" to op.label, "style" to op.style, "arrow" to op.arrow
        )
        is ArrowOp -> linkedMapOf(
            "op" to "arrow", "x1" to op.x1, "y1" to op.y1, "x2" to op.x2, "y2" to op.y2, "label" to op.label
        )
        is PointOp -> linkedMapOf("op" to "point", "x" to op.x, "y" to op.y, "label" to op.label)
        is LabelOp -> linkedMapOf("op" to "label", "x" to op.x, "y" to op.y, "text" to op.text, "align" to op.align)
    }

    private fun sessionMap(s: LessonSession): Map<String, Any?> = linkedMapOf(
        "sessionId" to s.sessionId,
        "mode" to s.mode.wire,
        "subject" to s.subject,
        "question" to s.question,
        "studentContext" to s.studentContext,
        "plan" to s.plan?.let { p -> linkedMapOf(
            "schemaVersion" to 1, "mode" to p.mode.wire, "subject" to p.subject, "topic" to p.topic,
            "assumptions" to p.assumptions, "worked_solution" to p.workedSolution,
            "likely_mistakes" to p.likelyMistakes.map { linkedMapOf("trap" to it.trap, "why" to it.why, "fix" to it.fix) },
            "teaching_order" to p.teachingOrder,
            "steps" to p.steps.map { stepMap(it) },
            "visuals" to p.visuals.map { visualMap(it) },
            "quiz_seeds" to p.quizSeeds.map { q -> linkedMapOf(
                "id" to q.id, "prompt" to q.prompt, "options" to q.options, "answer_index" to q.answerIndex,
                "explanation" to q.explanation, "mistake_tag" to q.mistakeTag, "step_id" to q.stepId
            ) }
        ) },
        "steps" to s.steps.map(::stepMap),
        "visuals" to s.visuals.map(::visualMap),
        "activeStepId" to s.activeStepId,
        "completedStepIds" to s.completedStepIds.toList(),
        "hintLevel" to s.hintLevel,
        "boardLocked" to s.boardLocked,
        "phase" to s.phase.name,
        "revealFinalAnswer" to s.revealFinalAnswer,
        "attemptMade" to s.attemptMade,
        "messages" to s.messages.map { linkedMapOf("role" to it.role, "text" to it.text, "step_id" to it.stepId) },
        "error" to s.error
    )

    private fun stepMap(step: LessonStep) = linkedMapOf(
        "id" to step.id, "title" to step.title, "goal" to step.goal, "visual_id" to step.visualId,
        "teacher_note_private" to step.teacherNotePrivate, "student_prompt" to step.studentPrompt,
        "reveal_policy" to step.revealPolicy, "is_branch" to step.isBranch
    )

    private fun visualMap(v: LessonVisual) = linkedMapOf(
        "id" to v.id, "title" to v.title, "width" to v.width, "height" to v.height,
        "ops" to v.ops.map(::opMap)
    )
}
