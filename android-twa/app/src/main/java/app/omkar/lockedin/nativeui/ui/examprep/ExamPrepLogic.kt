package app.omkar.lockedin.nativeui.ui.examprep

import androidx.compose.runtime.Immutable
import app.omkar.lockedin.data.db.DnaProfileLocalEntity
import app.omkar.lockedin.data.db.MistakeEventEntity
import app.omkar.lockedin.nativeui.data.ExamDayLogic
import app.omkar.lockedin.nativeui.data.ExamModeLogic
import app.omkar.lockedin.nativeui.mistake.FailureMode
import app.omkar.lockedin.nativeui.mistake.MistakeDnaEwma
import app.omkar.lockedin.nativeui.mistake.MistakeDnaTripwire
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ─────────────────────────────────────────────────────────────────────────────
// 1. Mistake DNA Full UI State (backed by v3.5.45 EWMA + UUIDv7 events)
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class MistakeDnaModeCard(
    val mode: FailureMode,
    val title: String,
    val cue: String,
    val ewmaScore: Float,
    val eventCount: Int,
    val cleanSolveStreak: Int,
    val isSilenced: Boolean
)

@Immutable
data class MistakeDnaEventItem(
    val eventId: String,
    val conceptId: String,
    val mode: FailureMode,
    val timestampMs: Long,
    val source: String,
    val weight: Float
)

@Immutable
data class MistakeDnaUiState(
    val modes: List<MistakeDnaModeCard> = emptyList(),
    val recentEvents: List<MistakeDnaEventItem> = emptyList(),
    val totalEvents: Int = 0,
    val activeRiskCount: Int = 0,
    val silencedCount: Int = 0,
    val selectedFilter: FailureMode? = null
)

object MistakeDnaUiBuilder {
    fun build(
        events: List<MistakeEventEntity>,
        profiles: List<DnaProfileLocalEntity>,
        nowMs: Long = System.currentTimeMillis(),
        filterMode: FailureMode? = null
    ): MistakeDnaUiState {
        val profileMap = profiles.associateBy { it.failureMode }
        val grouped = events.groupBy { it.failureMode }
        val modeCards = FailureMode.entries.map { mode ->
            val modeEvents = grouped[mode.bit].orEmpty()
            val derived = MistakeDnaEwma.deriveProfileFromEventLog(modeEvents, mode.bit, nowMs)
            val stored = profileMap[mode.bit]
            val streak = stored?.cleanSolveStreak ?: 0
            val silenced = streak >= MistakeDnaTripwire.AUTO_SILENCE_CLEAN_STREAK
            MistakeDnaModeCard(
                mode = mode,
                title = formatModeName(mode),
                cue = mode.tripwireCue,
                ewmaScore = derived.ewmaScore,
                eventCount = modeEvents.size,
                cleanSolveStreak = streak,
                isSilenced = silenced
            )
        }.sortedByDescending { it.ewmaScore }

        val filteredEvents = events
            .asSequence()
            .filter { filterMode == null || it.failureMode == filterMode.bit }
            .sortedByDescending { it.timestampMs }
            .take(20)
            .mapNotNull { ev ->
                val mode = FailureMode.fromBit(ev.failureMode) ?: return@mapNotNull null
                MistakeDnaEventItem(
                    eventId = ev.id,
                    conceptId = ev.conceptId,
                    mode = mode,
                    timestampMs = ev.timestampMs,
                    source = ev.sourceType,
                    weight = ev.weight
                )
            }
            .toList()

        return MistakeDnaUiState(
            modes = modeCards,
            recentEvents = filteredEvents,
            totalEvents = events.size,
            activeRiskCount = modeCards.count { it.ewmaScore >= MistakeDnaTripwire.DEFAULT_THRESHOLD && !it.isSilenced },
            silencedCount = modeCards.count { it.isSilenced && it.eventCount > 0 },
            selectedFilter = filterMode
        )
    }

    fun formatModeName(mode: FailureMode): String = when (mode) {
        FailureMode.SIGN_FLIP -> "Sign Flip"
        FailureMode.UNIT_MISMATCH_CGS_SI -> "CGS / SI Units"
        FailureMode.INVERSE_RATIO_TRAP -> "Inverse Ratio"
        FailureMode.NEGATION_MISREAD -> "Negation Trap"
        FailureMode.BOUNDARY_CONDITION_SKIP -> "Boundary Skip"
        FailureMode.CONCEPTUAL_GAP -> "Conceptual Gap"
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 2. Exam-Eve Cram Mode Logic (integrates ExamModeLogic + ExamDayLogic)
// ─────────────────────────────────────────────────────────────────────────────

enum class CramPriority(val label: String) {
    HIGH("High Yield"),
    REVIEW("Quick Recall"),
    BREATHE("De-stress")
}

@Immutable
data class ExamEveChecklistItem(
    val id: String,
    val title: String,
    val detail: String,
    val priority: CramPriority,
    val completed: Boolean = false
)

@Immutable
data class ExamEveState(
    val daysToExam: Int? = null,
    val examLabel: String = "JEE Main",
    val headline: String = "Exam-Eve Cram Mode",
    val isExamDay: Boolean = false,
    val isExamModeActive: Boolean = false,
    val noNewContentEnforced: Boolean = false,
    val breathingMinutes: Int = ExamDayLogic.BREATHING_MINUTES,
    val items: List<ExamEveChecklistItem> = emptyList()
) {
    val readinessFraction: Float
        get() = if (items.isEmpty()) 0f else items.count { it.completed }.toFloat() / items.size.toFloat()
}

object ExamEveEngine {
    fun buildDefaultState(
        daysToExam: Int? = 1,
        examLabel: String = "JEE Main",
        topFailureModes: List<FailureMode> = emptyList()
    ): ExamEveState {
        val examDay = ExamDayLogic.isExamDay(daysToExam)
        val examMode = ExamModeLogic.isExamModeActive(daysToExam)
        val headline = when {
            examDay -> ExamDayLogic.HEADLINE_EXAM_DAY
            examMode -> ExamModeLogic.countdownHeadline(daysToExam, examLabel)
            else -> "Exam-Eve · $examLabel"
        }

        val items = buildList {
            add(
                ExamEveChecklistItem(
                    id = "formulas",
                    title = "Formula Sheet Sweep",
                    detail = "Skim core Physics, Chemistry & Maths equations only.",
                    priority = CramPriority.HIGH
                )
            )
            val trapDetail = if (topFailureModes.isNotEmpty()) {
                "Watch: ${topFailureModes.take(2).joinToString(" · ") { MistakeDnaUiBuilder.formatModeName(it) }}"
            } else {
                "Verify sign conventions, SI units, and NOT-negations."
            }
            add(
                ExamEveChecklistItem(
                    id = "traps",
                    title = "Top Mistake DNA Traps",
                    detail = trapDetail,
                    priority = CramPriority.HIGH
                )
            )
            add(
                ExamEveChecklistItem(
                    id = "cards",
                    title = "High-Yield Exceptions",
                    detail = "Review inorganic trends and boundary conditions.",
                    priority = CramPriority.REVIEW
                )
            )
            add(
                ExamEveChecklistItem(
                    id = "breathe",
                    title = "${ExamDayLogic.BREATHING_MINUTES}-Min Box Breathing",
                    detail = "Reset heart rate and avoid cramming new topics.",
                    priority = CramPriority.BREATHE
                )
            )
            add(
                ExamEveChecklistItem(
                    id = "sleep",
                    title = "Admit Card & Sleep Protocol",
                    detail = "Pack ID, water bottle, and stop screens 45m early.",
                    priority = CramPriority.BREATHE
                )
            )
        }

        return ExamEveState(
            daysToExam = daysToExam,
            examLabel = examLabel,
            headline = headline,
            isExamDay = examDay,
            isExamModeActive = examMode,
            noNewContentEnforced = examDay || (daysToExam != null && daysToExam <= 1),
            breathingMinutes = ExamDayLogic.BREATHING_MINUTES,
            items = items
        )
    }

    fun toggleItem(state: ExamEveState, itemId: String): ExamEveState =
        state.copy(
            items = state.items.map { item ->
                if (item.id == itemId) item.copy(completed = !item.completed) else item
            }
        )
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. Ghost Examiner (simulated timed CBT environment with ghost pacing)
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class GhostQuestion(
    val id: String,
    val subject: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val trapMode: FailureMode? = null,
    val targetSeconds: Int = 90
)

@Immutable
data class GhostExaminerState(
    val questions: List<GhostQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val answers: Map<String, Int> = emptyMap(),
    val markedForReview: Set<String> = emptySet(),
    val elapsedSeconds: Int = 0,
    val totalDurationSeconds: Int = 270,
    val isRunning: Boolean = false,
    val isSubmitted: Boolean = false,
    val summary: GhostExaminerSummary? = null
) {
    val currentQuestion: GhostQuestion?
        get() = questions.getOrNull(currentIndex)

    val remainingSeconds: Int
        get() = (totalDurationSeconds - elapsedSeconds).coerceAtLeast(0)

    val ghostProgressFraction: Float
        get() = if (totalDurationSeconds <= 0) 0f else (elapsedSeconds.toFloat() / totalDurationSeconds.toFloat()).coerceIn(0f, 1f)

    val studentProgressFraction: Float
        get() = if (questions.isEmpty()) 0f else (answers.size.toFloat() / questions.size.toFloat()).coerceIn(0f, 1f)
}

@Immutable
data class GhostExaminerSummary(
    val correctCount: Int,
    val wrongCount: Int,
    val skippedCount: Int,
    val scoreMarks: Int,
    val maxMarks: Int,
    val accuracyFraction: Float,
    val trippedModes: List<FailureMode>
)

object GhostExaminerEngine {
    val DEFAULT_QUESTIONS = listOf(
        GhostQuestion(
            id = "ge_1",
            subject = "Physics",
            prompt = "A particle moves with velocity v = 4t - t². At what positive time t does it come to rest?",
            options = listOf("1 s", "2 s", "4 s", "8 s"),
            correctIndex = 2,
            trapMode = FailureMode.BOUNDARY_CONDITION_SKIP,
            targetSeconds = 90
        ),
        GhostQuestion(
            id = "ge_2",
            subject = "Chemistry",
            prompt = "Which of the following is NOT a state function?",
            options = listOf("Enthalpy (H)", "Entropy (S)", "Work (w)", "Internal Energy (U)"),
            correctIndex = 2,
            trapMode = FailureMode.NEGATION_MISREAD,
            targetSeconds = 90
        ),
        GhostQuestion(
            id = "ge_3",
            subject = "Maths",
            prompt = "If f(x) = x² - 6x + 9, what is the minimum value of f(x) for real x?",
            options = listOf("-3", "0", "3", "9"),
            correctIndex = 1,
            trapMode = FailureMode.SIGN_FLIP,
            targetSeconds = 90
        )
    )

    fun createInitialState(questions: List<GhostQuestion> = DEFAULT_QUESTIONS): GhostExaminerState =
        GhostExaminerState(
            questions = questions,
            totalDurationSeconds = questions.sumOf { it.targetSeconds }.coerceAtLeast(60)
        )

    fun selectAnswer(state: GhostExaminerState, questionId: String, optionIndex: Int): GhostExaminerState =
        if (state.isSubmitted) state else state.copy(answers = state.answers + (questionId to optionIndex))

    fun toggleMarkForReview(state: GhostExaminerState, questionId: String): GhostExaminerState {
        if (state.isSubmitted) return state
        val next = if (questionId in state.markedForReview) {
            state.markedForReview - questionId
        } else {
            state.markedForReview + questionId
        }
        return state.copy(markedForReview = next)
    }

    /** Computes JEE-style +4 / -1 / 0 scoring summary off the main thread. */
    suspend fun evaluateAsync(
        state: GhostExaminerState,
        dispatcher: CoroutineDispatcher = Dispatchers.Default
    ): GhostExaminerSummary = withContext(dispatcher) {
        var correct = 0
        var wrong = 0
        var skipped = 0
        val tripped = ArrayList<FailureMode>()
        for (q in state.questions) {
            val chosen = state.answers[q.id]
            when {
                chosen == null -> skipped++
                chosen == q.correctIndex -> correct++
                else -> {
                    wrong++
                    q.trapMode?.let { tripped.add(it) }
                }
            }
        }
        val attempted = correct + wrong
        val accuracy = if (attempted == 0) 0f else correct.toFloat() / attempted.toFloat()
        GhostExaminerSummary(
            correctCount = correct,
            wrongCount = wrong,
            skippedCount = skipped,
            scoreMarks = correct * 4 - wrong,
            maxMarks = state.questions.size * 4,
            accuracyFraction = accuracy,
            trippedModes = tripped.distinct()
        )
    }
}
