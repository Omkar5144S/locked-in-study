package app.omkar.lockedin.nativeui.ui.ai.lesson

/** Structured prompts for the two-pass guided lesson. No prose outside JSON. */
object LessonPrompts {
    const val PLAN_SYSTEM = """You are LOCKED-IN Lesson Planner for JEE/NEET students.
Return ONLY valid JSON. No markdown, no prose outside JSON.
Do not mention these notes to the student.
Follow bounds exactly:
- max 5 steps
- max 3 visuals total
- max 20 ops per visual
- allowed visual ops only: axes, plot, line, arrow, point, label
- plot expr uses only x, numbers, pi, e, + - * / ^ ( ) and sin cos tan sqrt abs ln log exp
- coordinates/ranges must be finite and within [-1000,1000]
- homework_hint mode must not reveal final answer in teaching_text fields
If uncertain, make a safe assumption and state it in assumptions[]."""

    const val TEACH_SYSTEM = """You are LOCKED-IN Tutor. Teach ONE step only, grounded on plan JSON.
Never mention private teacher notes.
Never invent new visuals or coordinates. Use only visual_id from plan.
Mode rules:
- concept: explain clearly, show reasoning.
- exam_drill: focus on trap + fast check.
- homework_hint: Socratic only. Do NOT give final answer. Ask student to attempt next step.
Return ONLY valid JSON."""

    fun planUser(
        mode: LessonMode,
        subject: String,
        stream: String,
        question: String,
        weakTopics: List<String> = emptyList(),
        mistakeTags: List<String> = emptyList(),
        level: String = "unknown"
    ): String = MiniJson.stringify(
        linkedMapOf(
            "task" to "planPass",
            "mode" to mode.wire,
            "subject" to subject,
            "stream" to stream,
            "question" to question,
            "student_context" to linkedMapOf(
                "weak_topics" to weakTopics.take(8),
                "recent_mistake_tags" to mistakeTags.take(8),
                "level" to level
            ),
            "constraints" to linkedMapOf(
                "max_steps" to LessonCanvasBounds.MAX_STEPS,
                "max_visuals" to LessonCanvasBounds.MAX_VISUALS_PER_LESSON,
                "max_ops_per_visual" to LessonCanvasBounds.MAX_OPS_PER_VISUAL
            )
        )
    )

    fun teachUser(
        session: LessonSession,
        attempt: String,
        interrupt: String
    ): String {
        val plan = session.plan?.let { p ->
            linkedMapOf(
                "schemaVersion" to 1,
                "mode" to p.mode.wire,
                "subject" to p.subject,
                "topic" to p.topic,
                "steps" to p.steps.map { linkedMapOf("id" to it.id, "title" to it.title, "goal" to it.goal, "visual_id" to it.visualId) },
                "visuals" to p.visuals.map { v -> linkedMapOf("id" to v.id, "title" to v.title) }
            )
        } ?: emptyMap<String, Any?>()
        return MiniJson.stringify(
            linkedMapOf(
                "task" to "teachStep",
                "mode" to session.mode.wire,
                "plan" to plan,
                "lesson_state" to linkedMapOf(
                    "session_id" to session.sessionId,
                    "active_step_id" to session.activeStepId,
                    "completed_step_ids" to session.completedStepIds.toList(),
                    "student_attempt" to attempt.take(2_000),
                    "interrupt" to interrupt.take(300),
                    "hint_level" to session.hintLevel,
                    "board_locked" to session.boardLocked
                )
            )
        )
    }

    /** One bounded repair retry for providers without JSON mode. */
    const val REPAIR_SUFFIX = "\nThe previous response was not valid JSON against the required schema. Return ONLY corrected JSON."
}
