package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class CbtQuestionStatus(val label: String) {
    NOT_VISITED("Not Visited"),
    NOT_ANSWERED("Not Answered"),
    ANSWERED("Answered"),
    MARKED_FOR_REVIEW("Marked for Review"),
    ANSWERED_AND_MARKED("Answered & Marked")
}

enum class CbtSubject(val label: String, val startQ: Int, val endQ: Int) {
    PHYSICS("Physics", 1, 25),
    CHEMISTRY("Chemistry", 26, 50),
    MATHS("Maths", 51, 75);

    companion object {
        fun forQuestion(number: Int): CbtSubject = when {
            number <= 25 -> PHYSICS
            number <= 50 -> CHEMISTRY
            else -> MATHS
        }
    }
}

data class CbtQuestionState(
    val number: Int,
    val subject: CbtSubject = CbtSubject.forQuestion(number),
    val visited: Boolean = false,
    val selectedOption: String? = null,
    val markedForReview: Boolean = false,
    val activeSeconds: Int = 0,
    val isCorrect: Boolean? = null
) {
    val status: CbtQuestionStatus
        get() = when {
            !visited -> CbtQuestionStatus.NOT_VISITED
            selectedOption != null && markedForReview -> CbtQuestionStatus.ANSWERED_AND_MARKED
            markedForReview -> CbtQuestionStatus.MARKED_FOR_REVIEW
            selectedOption != null -> CbtQuestionStatus.ANSWERED
            else -> CbtQuestionStatus.NOT_ANSWERED
        }
}

data class CbtSummary(
    val totalQuestions: Int,
    val attempted: Int,
    val marked: Int,
    val totalActiveSeconds: Int,
    val avgSecondsPerQuestion: Int,
    val physicsAttempted: Int,
    val chemistryAttempted: Int,
    val mathsAttempted: Int,
    val elapsedMinutes: Int,
    val gradedCount: Int,
    val correctCount: Int,
    val accuracyPercent: Int?,
    val estimatedScore: Int?
)

data class CbtSessionState(
    val sessionId: String = UUID.randomUUID().toString(),
    val title: String = "JEE Main 180-Min CBT Mock",
    val startedElapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
    val deadlineElapsedRealtimeMs: Long = SystemClock.elapsedRealtime() + CbtSessionStore.DURATION_MS,
    val currentQuestion: Int = 1,
    val questions: List<CbtQuestionState> = (1..CbtSessionStore.TOTAL_QUESTIONS).map { q ->
        CbtQuestionState(number = q, visited = (q == 1))
    },
    val isSubmitted: Boolean = false,
    val submittedAtMs: Long = 0L
) {
    fun remainingSeconds(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Int =
        ((deadlineElapsedRealtimeMs - nowElapsedMs).coerceAtLeast(0L) / 1000L).toInt()

    fun isExpired(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Boolean =
        nowElapsedMs >= deadlineElapsedRealtimeMs
}

/**
 * JEE Main NTA 180-minute CBT Simulator state store with monotonic deadline countdown,
 * 1-75 palette state machine, per-question active time tracking, and idempotent submission
 * logged to [StudyHistoryStore].
 */
object CbtSessionStore {
    const val TOTAL_QUESTIONS = 75
    const val DURATION_MINUTES = 180
    const val DURATION_MS = DURATION_MINUTES * 60_000L
    private const val PREFS_NAME = "lockedin_cbt_prefs"
    private const val KEY_LAST_SUMMARY_JSON = "last_cbt_summary"

    fun startNewSession(
        title: String = "JEE Main 180-Min CBT Mock",
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): CbtSessionState = CbtSessionState(
        title = title,
        startedElapsedRealtimeMs = nowElapsedMs,
        deadlineElapsedRealtimeMs = nowElapsedMs + DURATION_MS,
        currentQuestion = 1,
        questions = (1..TOTAL_QUESTIONS).map { q -> CbtQuestionState(number = q, visited = (q == 1)) }
    )

    fun selectQuestion(session: CbtSessionState, questionNumber: Int): CbtSessionState {
        val safeNum = questionNumber.coerceIn(1, TOTAL_QUESTIONS)
        return session.copy(
            currentQuestion = safeNum,
            questions = session.questions.map { q ->
                if (q.number == safeNum && !q.visited) q.copy(visited = true) else q
            }
        )
    }

    fun selectOption(session: CbtSessionState, questionNumber: Int, option: String?): CbtSessionState {
        if (session.isSubmitted) return session
        return session.copy(
            questions = session.questions.map { q ->
                if (q.number == questionNumber) q.copy(visited = true, selectedOption = option) else q
            }
        )
    }

    fun toggleMarkForReview(session: CbtSessionState, questionNumber: Int): CbtSessionState {
        if (session.isSubmitted) return session
        return session.copy(
            questions = session.questions.map { q ->
                if (q.number == questionNumber) q.copy(visited = true, markedForReview = !q.markedForReview) else q
            }
        )
    }

    fun tickActiveQuestion(session: CbtSessionState, deltaSeconds: Int = 1): CbtSessionState {
        if (session.isSubmitted || deltaSeconds <= 0) return session
        val cur = session.currentQuestion
        return session.copy(
            questions = session.questions.map { q ->
                if (q.number == cur) q.copy(visited = true, activeSeconds = q.activeSeconds + deltaSeconds) else q
            }
        )
    }

    fun setSelfGrade(session: CbtSessionState, questionNumber: Int, isCorrect: Boolean?): CbtSessionState {
        return session.copy(
            questions = session.questions.map { q ->
                if (q.number == questionNumber) q.copy(isCorrect = isCorrect) else q
            }
        )
    }

    fun computeSummary(
        session: CbtSessionState,
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): CbtSummary {
        val attempted = session.questions.count { it.selectedOption != null }
        val marked = session.questions.count { it.markedForReview }
        val totalActiveSec = session.questions.sumOf { it.activeSeconds }
        val visitedOrAttempted = session.questions.count { it.visited || it.selectedOption != null }.coerceAtLeast(1)
        val avgSec = if (attempted > 0) totalActiveSec / attempted else totalActiveSec / visitedOrAttempted
        val phy = session.questions.count { it.subject == CbtSubject.PHYSICS && it.selectedOption != null }
        val chem = session.questions.count { it.subject == CbtSubject.CHEMISTRY && it.selectedOption != null }
        val math = session.questions.count { it.subject == CbtSubject.MATHS && it.selectedOption != null }
        val elapsedMin = ((nowElapsedMs - session.startedElapsedRealtimeMs).coerceAtLeast(0L) / 60_000L)
            .toInt()
            .coerceIn(1, DURATION_MINUTES)

        val graded = session.questions.filter { it.selectedOption != null && it.isCorrect != null }
        val correct = graded.count { it.isCorrect == true }
        val wrong = graded.count { it.isCorrect == false }
        val accuracy = if (graded.isNotEmpty()) (correct * 100) / graded.size else null
        val score = if (graded.isNotEmpty()) (correct * 4) - wrong else null

        return CbtSummary(
            totalQuestions = session.questions.size,
            attempted = attempted,
            marked = marked,
            totalActiveSeconds = totalActiveSec,
            avgSecondsPerQuestion = avgSec,
            physicsAttempted = phy,
            chemistryAttempted = chem,
            mathsAttempted = math,
            elapsedMinutes = elapsedMin,
            gradedCount = graded.size,
            correctCount = correct,
            accuracyPercent = accuracy,
            estimatedScore = score
        )
    }

    /**
     * Idempotent manual/auto-submit: logs the completed CBT mock to [StudyHistoryStore]
     * at most once per [CbtSessionState.sessionId].
     */
    fun submitSessionIdempotent(
        context: Context,
        session: CbtSessionState,
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): Pair<CbtSessionState, CbtSummary> {
        val summary = computeSummary(session, nowElapsedMs)
        if (session.isSubmitted) {
            return session to summary
        }
        val submitted = session.copy(
            isSubmitted = true,
            submittedAtMs = System.currentTimeMillis()
        )
        StudyHistoryStore.recordSession(
            ctx = context,
            minutes = summary.elapsedMinutes.coerceAtLeast(1),
            subject = "JEE CBT Mock",
            mode = "CBT 180m",
            questionsSolved = summary.attempted
        )
        saveLastSummary(context, submitted, summary)
        return submitted to summary
    }

    private fun saveLastSummary(context: Context, session: CbtSessionState, summary: CbtSummary) {
        val obj = JSONObject().apply {
            put("sessionId", session.sessionId)
            put("title", session.title)
            put("attempted", summary.attempted)
            put("totalQuestions", summary.totalQuestions)
            put("elapsedMinutes", summary.elapsedMinutes)
            put("avgSecondsPerQuestion", summary.avgSecondsPerQuestion)
            put("submittedAtMs", session.submittedAtMs)
            put("subjects", JSONArray(listOf(summary.physicsAttempted, summary.chemistryAttempted, summary.mathsAttempted)))
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_SUMMARY_JSON, obj.toString())
            .apply()
    }
}
