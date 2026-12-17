package app.omkar.lockedin.nativeui.ui.ai.lesson

enum class GenerationPhase {
    IDLE, PLANNING, TEACHING, AWAITING_ATTEMPT, BRANCHED, COMPLETE, ERROR
}

data class LessonMessage(val role: String, val text: String, val stepId: String = "")

/** Immutable session snapshot: interrupts append, never wipe steps or visuals. */
data class LessonSession(
    val sessionId: String,
    val mode: LessonMode,
    val subject: String = "",
    val question: String = "",
    val studentContext: String = "",
    val plan: LessonPlan? = null,
    val steps: List<LessonStep> = emptyList(),
    val visuals: List<LessonVisual> = emptyList(),
    val activeStepId: String = "",
    val completedStepIds: Set<String> = emptySet(),
    val hintLevel: Int = 0,
    val boardLocked: Boolean = true,
    val phase: GenerationPhase = GenerationPhase.IDLE,
    val revealFinalAnswer: Boolean = false,
    val attemptMade: Boolean = false,
    val messages: List<LessonMessage> = emptyList(),
    val error: String = ""
)

object LessonPolicy {
    /** Homework Hint blocks the final answer until the student tries or explicitly reveals. */
    fun mayReveal(mode: LessonMode, attemptMade: Boolean, explicitReveal: Boolean): Boolean =
        mode != LessonMode.HOMEWORK_HINT || attemptMade || explicitReveal
}

object LessonStateMachine {
    fun start(
        sessionId: String,
        mode: LessonMode,
        question: String,
        subject: String = "",
        studentContext: String = ""
    ): LessonSession = LessonSession(
        sessionId = sessionId.take(64).ifBlank { "lesson" },
        mode = mode,
        subject = subject.take(80),
        question = question.take(2_000),
        studentContext = studentContext.take(1_000),
        phase = GenerationPhase.PLANNING
    )

    fun applyPlan(session: LessonSession, rawPlan: String): LessonSession {
        val plan = runCatching { LessonSchema.parsePlan(rawPlan) }.getOrNull()
        if (plan == null) return session.copy(phase = GenerationPhase.ERROR, error = "Invalid lesson plan")
        val visuals = plan.visuals
        val steps = plan.steps
        return session.copy(
            plan = plan,
            steps = steps,
            visuals = visuals,
            activeStepId = steps.firstOrNull()?.id ?: "",
            phase = GenerationPhase.TEACHING,
            error = ""
        )
    }

    fun applyTeach(session: LessonSession, rawTeach: String): LessonSession {
        val teach = runCatching { LessonSchema.parseTeach(rawTeach) }.getOrNull()
        if (teach == null) return session.copy(phase = GenerationPhase.ERROR, error = "Invalid lesson step")

        var steps = session.steps // existing states kept verbatim: no canvas wipe
        val visuals = session.visuals
        var active = teach.nextStepId.ifBlank { session.activeStepId }

        if (teach.branch.created && teach.branch.newStep != null && steps.size < LessonCanvasBounds.MAX_STEPS) {
            val baseId = teach.branch.newStep.id.take(32).ifBlank { "${teach.stepId}b" }
            val id = if (steps.any { it.id == baseId }) "$baseId-b" else baseId
            steps = steps + teach.branch.newStep.copy(id = id, isBranch = true)
            active = id
        }

        val phase = when {
            teach.status == TeachStatus.COMPLETE -> GenerationPhase.COMPLETE
            teach.branch.created -> GenerationPhase.BRANCHED
            teach.status == TeachStatus.AWAITING_ATTEMPT -> GenerationPhase.AWAITING_ATTEMPT
            else -> GenerationPhase.TEACHING
        }
        val canReveal = LessonPolicy.mayReveal(session.mode, session.attemptMade, explicitReveal = false)
        val reveal = teach.revealFinalAnswer && canReveal && session.mode != LessonMode.HOMEWORK_HINT
        val message = LessonMessage("tutor", teach.studentText, teach.stepId.ifBlank { session.activeStepId })
        return session.copy(
            steps = steps,
            visuals = visuals,
            activeStepId = active,
            hintLevel = teach.hintLevel.coerceIn(0, 3),
            phase = phase,
            revealFinalAnswer = reveal,
            messages = (session.messages + message).takeLast(40),
            error = ""
        )
    }

    fun recordAttempt(session: LessonSession, attempt: String): LessonSession = session.copy(
        attemptMade = true,
        phase = GenerationPhase.TEACHING,
        messages = (session.messages + LessonMessage("student", attempt.take(2_000), session.activeStepId)).takeLast(40)
    )

    fun completeStep(session: LessonSession, stepId: String): LessonSession = session.copy(
        completedStepIds = session.completedStepIds + stepId.take(32),
        activeStepId = if (stepId == session.activeStepId) "" else session.activeStepId
    )

    /** Explicit reveal is the only path to a Homework Hint final answer without an attempt. */
    fun revealAnswer(session: LessonSession, explicitReveal: Boolean): LessonSession = session.copy(
        revealFinalAnswer = LessonPolicy.mayReveal(session.mode, session.attemptMade, explicitReveal)
    )

    fun fail(session: LessonSession, message: String): LessonSession = session.copy(
        phase = GenerationPhase.ERROR,
        error = message.take(300)
    )
}
