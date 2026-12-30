package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.os.SystemClock
import app.omkar.lockedin.Application as LockedInApplication
import app.omkar.lockedin.nativeui.mistake.MistakeDnaPipeline
import app.omkar.lockedin.nativeui.ui.ai.lesson.MiniJson
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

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

enum class CbtBlueprintId(
    val id: String,
    val label: String,
    val shortLabel: String,
    val totalQuestions: Int,
    val durationMinutes: Int,
    val sections: List<Pair<String, Int>>
) {
    JEE_MAIN_75(
        id = "jee_main_75",
        label = "JEE Main (75Q • 180m)",
        shortLabel = "JEE 75Q",
        totalQuestions = 75,
        durationMinutes = 180,
        sections = listOf("Physics" to 25, "Chemistry" to 25, "Maths" to 25)
    ),
    NEET_200(
        id = "neet_200",
        label = "NEET UG (200Q • 200m)",
        shortLabel = "NEET 200Q",
        totalQuestions = 200,
        durationMinutes = 200,
        sections = listOf("Physics" to 50, "Chemistry" to 50, "Botany" to 50, "Zoology" to 50)
    ),
    DRILL_15(
        id = "drill_15",
        label = "Quick Drill (15Q • 15m)",
        shortLabel = "15m Drill",
        totalQuestions = 15,
        durationMinutes = 15,
        sections = listOf("Drill" to 15)
    ),
    DRILL_30(
        id = "drill_30",
        label = "Sprint Drill (25Q • 30m)",
        shortLabel = "30m Drill",
        totalQuestions = 25,
        durationMinutes = 30,
        sections = listOf("Drill" to 25)
    ),
    DRILL_60(
        id = "drill_60",
        label = "Deep Drill (45Q • 60m)",
        shortLabel = "60m Drill",
        totalQuestions = 45,
        durationMinutes = 60,
        sections = listOf("Drill" to 45)
    );

    val durationMs: Long get() = durationMinutes * 60_000L

    companion object {
        fun fromId(id: String?): CbtBlueprintId =
            entries.firstOrNull { it.id == id } ?: JEE_MAIN_75

        fun defaultForStream(streamId: String?): CbtBlueprintId = when (streamId) {
            AcademicStreamId.SCIENCE_JEE_NEET.id -> JEE_MAIN_75
            else -> DRILL_30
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
    val isCorrect: Boolean? = null,
    val sectionName: String = subject.label,
    val questionId: String? = null,
    val subjectName: String = subject.label,
    val chapter: String = "General",
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctOption: String? = null,
    val solution: String = "",
    val trap: String = "",
    val tags: List<String> = emptyList(),
    val sillyMistake: Boolean = false,
    val confident: Boolean = false,
    val distractorMasks: List<Int> = emptyList(),
    val expectedTrapMask: Int = 0
) {
    val hasAnswerKey: Boolean get() = correctOption != null
    val hasRichQuestion: Boolean get() = prompt.isNotBlank() && options.size >= 2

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
    val title: String = "JEE Main (75Q • 180m)",
    val blueprintId: CbtBlueprintId = CbtBlueprintId.JEE_MAIN_75,
    val durationMinutes: Int = CbtBlueprintId.JEE_MAIN_75.durationMinutes,
    val startedElapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
    val deadlineElapsedRealtimeMs: Long = SystemClock.elapsedRealtime() + CbtSessionStore.DURATION_MS,
    val currentQuestion: Int = 1,
    val questions: List<CbtQuestionState> = (1..CbtSessionStore.TOTAL_QUESTIONS).map { q ->
        CbtQuestionState(number = q, visited = (q == 1))
    },
    val sectionActiveSeconds: Map<String, Int> = emptyMap(),
    val isSubmitted: Boolean = false,
    val submittedAtMs: Long = 0L,
    val mistakesLogged: Boolean = false
) {
    fun remainingSeconds(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Int =
        ((deadlineElapsedRealtimeMs - nowElapsedMs).coerceAtLeast(0L) / 1000L).toInt()

    fun isExpired(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Boolean =
        nowElapsedMs >= deadlineElapsedRealtimeMs
}

/**
 * CBT 2.0 Simulator state store with stream-aware blueprints (JEE Main 75Q/180m, NEET 200Q/200m,
 * custom 15/30/60m drills), PYQ/imported question backing, auto-grade + explicit self-grade fallback,
 * section timers, atomic GZIP process-death resume, and test history.
 */
object CbtSessionStore {
    const val TOTAL_QUESTIONS = 75
    const val DURATION_MINUTES = 180
    const val DURATION_MS = DURATION_MINUTES * 60_000L
    private const val PREFS_NAME = "lockedin_cbt_prefs"
    private const val KEY_LAST_SUMMARY_JSON = "last_cbt_summary"
    private const val ACTIVE_FILE = "cbt-active.json.gz"
    private const val HISTORY_FILE = "cbt-history.json.gz"
    private const val MAX_HISTORY = 50
    private val OPTION_LABELS = listOf("A", "B", "C", "D")

    fun startNewSession(
        title: String = "JEE Main 180-Min CBT Mock",
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): CbtSessionState = CbtSessionState(
        title = title,
        blueprintId = CbtBlueprintId.JEE_MAIN_75,
        durationMinutes = DURATION_MINUTES,
        startedElapsedRealtimeMs = nowElapsedMs,
        deadlineElapsedRealtimeMs = nowElapsedMs + DURATION_MS,
        currentQuestion = 1,
        questions = (1..TOTAL_QUESTIONS).map { q -> CbtQuestionState(number = q, visited = (q == 1)) }
    )

    fun buildSessionFromQuestions(
        blueprint: CbtBlueprintId,
        questions: List<PyqQuestion>,
        subjectFilter: String? = null,
        chapterFilter: String? = null,
        seed: Long = 42L,
        nowElapsedMs: Long = 0L
    ): CbtSessionState {
        val rng = java.util.Random(seed)
        val filteredPool = questions.filter { q ->
            val okSubj = subjectFilter.isNullOrBlank() || subjectFilter == "All" ||
                q.subject.equals(subjectFilter, ignoreCase = true)
            val okChap = chapterFilter.isNullOrBlank() || chapterFilter == "All" ||
                q.chapter.equals(chapterFilter, ignoreCase = true)
            okSubj && okChap
        }

        val usedIds = HashSet<String>()
        val built = ArrayList<CbtQuestionState>(blueprint.totalQuestions)
        var qNum = 1

        for ((sectionName, sectionCount) in blueprint.sections) {
            val sectionPool = matchSectionPool(filteredPool, sectionName, usedIds).shuffled(rng)
            val picked = sectionPool.take(sectionCount)
            picked.forEach { pyq ->
                usedIds.add(pyq.id)
                built.add(toCbtQuestion(qNum++, sectionName, pyq))
            }
            // If bank has fewer questions than blueprint slot count, pad with OMR-only slots (no invented Q/key).
            val missing = sectionCount - picked.size
            repeat(missing) {
                val fallbackSubj = when {
                    sectionName.equals("Physics", true) -> CbtSubject.PHYSICS
                    sectionName.equals("Chemistry", true) -> CbtSubject.CHEMISTRY
                    else -> CbtSubject.MATHS
                }
                built.add(
                    CbtQuestionState(
                        number = qNum++,
                        subject = fallbackSubj,
                        visited = (qNum - 1 == 1),
                        sectionName = sectionName,
                        subjectName = sectionName,
                        chapter = chapterFilter?.takeIf { it.isNotBlank() && it != "All" } ?: "External / OMR",
                        correctOption = null
                    )
                )
            }
        }

        val finalQuestions = built.mapIndexed { index, q ->
            if (index == 0) q.copy(visited = true) else q
        }
        val titleSuffix = when {
            !chapterFilter.isNullOrBlank() && chapterFilter != "All" -> " • $chapterFilter"
            !subjectFilter.isNullOrBlank() && subjectFilter != "All" -> " • $subjectFilter"
            else -> ""
        }
        return CbtSessionState(
            title = "${blueprint.label}$titleSuffix",
            blueprintId = blueprint,
            durationMinutes = blueprint.durationMinutes,
            startedElapsedRealtimeMs = nowElapsedMs,
            deadlineElapsedRealtimeMs = nowElapsedMs + blueprint.durationMs,
            currentQuestion = 1,
            questions = finalQuestions
        )
    }

    private fun matchSectionPool(
        pool: List<PyqQuestion>,
        sectionName: String,
        usedIds: Set<String>
    ): List<PyqQuestion> {
        val unused = pool.filterNot { it.id in usedIds }
        if (sectionName.equals("Drill", ignoreCase = true)) return unused
        val direct = unused.filter { it.subject.equals(sectionName, ignoreCase = true) }
        if (direct.isNotEmpty()) return direct
        if (sectionName.equals("Botany", ignoreCase = true) || sectionName.equals("Zoology", ignoreCase = true)) {
            return unused.filter {
                it.subject.equals("Biology", ignoreCase = true) ||
                    it.subject.equals(sectionName, ignoreCase = true)
            }
        }
        return emptyList()
    }

    private fun toCbtQuestion(number: Int, sectionName: String, pyq: PyqQuestion): CbtQuestionState {
        val subjEnum = when {
            pyq.subject.equals("Physics", true) -> CbtSubject.PHYSICS
            pyq.subject.equals("Chemistry", true) -> CbtSubject.CHEMISTRY
            else -> CbtSubject.MATHS
        }
        val hasValidKey = pyq.ans in pyq.opts.indices &&
            pyq.source != "imported_unconfirmed" &&
            OPTION_LABELS.getOrNull(pyq.ans) != null
        return CbtQuestionState(
            number = number,
            subject = subjEnum,
            visited = (number == 1),
            sectionName = sectionName,
            questionId = pyq.id,
            subjectName = pyq.subject,
            chapter = pyq.chapter,
            prompt = pyq.q,
            options = pyq.opts.take(4),
            correctOption = if (hasValidKey) OPTION_LABELS.getOrNull(pyq.ans) else null,
            solution = pyq.solution,
            trap = pyq.trap,
            tags = pyq.tags,
            distractorMasks = pyq.distractorMasks.map { it and 0xFFFF },
            expectedTrapMask = pyq.expectedTrapMask and 0xFFFF
        )
    }

    fun selectQuestion(session: CbtSessionState, questionNumber: Int): CbtSessionState {
        val total = session.questions.size.coerceAtLeast(1)
        val safeNum = questionNumber.coerceIn(1, total)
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
        val activeSection = session.questions.firstOrNull { it.number == cur }?.sectionName
        val updatedSectionTimers = if (activeSection != null) {
            session.sectionActiveSeconds.toMutableMap().apply {
                put(activeSection, (get(activeSection) ?: 0) + deltaSeconds)
            }
        } else {
            session.sectionActiveSeconds
        }
        return session.copy(
            questions = session.questions.map { q ->
                if (q.number == cur) q.copy(visited = true, activeSeconds = q.activeSeconds + deltaSeconds) else q
            },
            sectionActiveSeconds = updatedSectionTimers
        )
    }

    fun setSelfGrade(session: CbtSessionState, questionNumber: Int, isCorrect: Boolean?): CbtSessionState {
        return session.copy(
            questions = session.questions.map { q ->
                if (q.number == questionNumber && !q.hasAnswerKey) q.copy(isCorrect = isCorrect) else q
            }
        )
    }

    fun toggleSillyMistake(session: CbtSessionState, questionNumber: Int): CbtSessionState {
        return session.copy(
            questions = session.questions.map { q ->
                if (q.number == questionNumber) q.copy(sillyMistake = !q.sillyMistake) else q
            }
        )
    }

    fun toggleConfident(session: CbtSessionState, questionNumber: Int): CbtSessionState {
        return session.copy(
            questions = session.questions.map { q ->
                if (q.number == questionNumber) q.copy(confident = !q.confident) else q
            }
        )
    }

    /**
     * Pure-JVM auto-grade transition: grades every attempted question that has a [CbtQuestionState.correctOption].
     * Questions without an answer key stay `isCorrect = null` for explicit self-grading.
     */
    fun applyAutoGrade(session: CbtSessionState): CbtSessionState {
        val gradedQuestions = session.questions.map { q ->
            if (q.selectedOption != null && q.correctOption != null) {
                q.copy(isCorrect = (q.selectedOption == q.correctOption))
            } else {
                q
            }
        }
        return session.copy(questions = gradedQuestions)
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
        val phy = session.questions.count { it.subjectName.equals("Physics", true) && it.selectedOption != null }
        val chem = session.questions.count { it.subjectName.equals("Chemistry", true) && it.selectedOption != null }
        val math = session.questions.count { it.subjectName.equals("Maths", true) && it.selectedOption != null }
        val maxMin = session.durationMinutes.coerceAtLeast(1)
        val elapsedMin = ((nowElapsedMs - session.startedElapsedRealtimeMs).coerceAtLeast(0L) / 60_000L)
            .toInt()
            .coerceIn(1, maxMin)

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
     * Idempotent manual/auto-submit: auto-grades keyed questions, logs to [StudyHistoryStore],
     * records history, and logs wrong answers to Mistake Log + Revision Deck (idempotent per sessionId).
     */
    suspend fun submitSessionIdempotent(
        context: Context,
        session: CbtSessionState,
        nowElapsedMs: Long = SystemClock.elapsedRealtime(),
        nowWallMs: Long = System.currentTimeMillis()
    ): Pair<CbtSessionState, CbtSummary> {
        val autoGraded = applyAutoGrade(session)
        val summary = computeSummary(autoGraded, nowElapsedMs)
        if (session.isSubmitted) {
            return autoGraded to summary
        }
        val app = context.applicationContext as? LockedInApplication
        val attemptRepository = app?.getContainer()?.pyqAttemptRepository
        if (attemptRepository != null) {
            autoGraded.questions.filter { q ->
                q.questionId != null && q.selectedOption != null && q.isCorrect != null &&
                    !q.chapter.equals("External / OMR", true) && !q.chapter.equals("General", true)
            }.forEach { q ->
                val qId = q.questionId ?: return@forEach
                attemptRepository.recordAttempt(
                    questionId = qId,
                    subject = q.subjectName,
                    chapter = q.chapter,
                    correct = q.isCorrect == true,
                    timeMs = if (q.activeSeconds > 0) q.activeSeconds * 1000L else -1L,
                    timestampMs = nowWallMs,
                    errorClass = if (q.isCorrect == false) "CONCEPT" else null,
                    sourceScreen = "CbtArena"
                )
                // v3.5.45 G1: Record 16-bit distractor failureModeMask outcome into Mistake DNA.
                runCatching {
                    val dnaDao = app.getContainer().database.mistakeDnaDao()
                    val selIdx = MistakeDnaPipeline.optionLetterToIndex(q.selectedOption)
                    val corIdx = MistakeDnaPipeline.optionLetterToIndex(q.correctOption)
                    if (selIdx >= 0 && corIdx >= 0) {
                        MistakeDnaPipeline.recordMcqOutcome(
                            dao = dnaDao,
                            questionId = qId,
                            conceptId = q.chapter,
                            stemText = q.prompt,
                            selectedOptionIndex = selIdx,
                            correctOptionIndex = corIdx,
                            distractorFailureMasks = q.distractorMasks,
                            expectedTrapMask = q.expectedTrapMask,
                            nowMs = nowWallMs
                        )
                    }
                }
            }
        }
        // Milestone D9: CBT wrong answers also seed the pyq_wrong deck (batched, deduped).
        runCatching {
            val bankById = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                (PyqBankStore.loadBundled(context) +
                    PyqBankStore.loadImported(context) +
                    PyqBankStore.loadCachedCustom(context)).associateBy { it.id }
            }
            val wrongPairs = CbtPyqSeedLogic.wrongPairs(autoGraded.questions, bankById)
            if (wrongPairs.isNotEmpty()) {
                PyqWrongCardSeeder.seedWrongPyqs(context, wrongPairs)
            }
        }
        val submitted = autoGraded.copy(
            isSubmitted = true,
            submittedAtMs = nowWallMs
        )
        StudyHistoryStore.recordSession(
            ctx = context,
            minutes = summary.elapsedMinutes.coerceAtLeast(1),
            subject = submitted.blueprintId.shortLabel,
            mode = "CBT ${submitted.durationMinutes}m",
            questionsSolved = summary.attempted
        )
        saveLastSummary(context, submitted, summary)
        val loggedSession = logWrongsToMistakeAndRevision(context, submitted)
        val autopsy = CbtAutopsyLogic.analyze(loggedSession)
        appendHistoryEntry(
            context,
            CbtHistoryEntry(
                sessionId = loggedSession.sessionId,
                title = loggedSession.title,
                blueprintId = loggedSession.blueprintId.id,
                timestampMs = loggedSession.submittedAtMs,
                totalQuestions = autopsy.totalQuestions,
                attempted = autopsy.attempted,
                correct = autopsy.correct,
                wrong = autopsy.wrong,
                skipped = autopsy.skipped,
                ungraded = autopsy.ungraded,
                accuracyPercent = autopsy.accuracyPercent,
                score = autopsy.score,
                maxScore = autopsy.maxGradedScore,
                avgSecondsPerQuestion = autopsy.avgSecondsPerQuestion,
                weakestChapter = autopsy.weakestChapter
            )
        )
        clearActiveSession(context)
        return loggedSession to summary
    }

    fun logWrongsToMistakeAndRevision(context: Context, session: CbtSessionState): CbtSessionState {
        if (session.mistakesLogged) return session
        val wrongs = session.questions.filter { it.selectedOption != null && it.isCorrect == false }
        if (wrongs.isEmpty()) return session.copy(mistakesLogged = true)
        wrongs.forEach { q ->
            val errClass = if (q.sillyMistake) MistakeErrorClass.MISREAD else MistakeErrorClass.CONCEPT
            val promptSnippet = q.prompt.ifBlank { "CBT Q${q.number}" }.take(64)
            val ansText = q.correctOption ?: "Check key"
            val note = "${q.chapter}: $promptSnippet -> Ans: $ansText"
            StudyHistoryStore.logNotebookMistake(
                ctx = context,
                subject = q.subjectName.ifBlank { q.subject.label },
                errorClass = errClass,
                note = note
            )
        }
        RevisionDeckStore.syncMistakeRevisionDeck(context)
        return session.copy(mistakesLogged = true)
    }

    // --- Atomic GZIP Process-Death Resume & History ---

    fun saveActiveSession(context: Context, session: CbtSessionState, nowElapsedMs: Long = SystemClock.elapsedRealtime()) {
        if (session.isSubmitted) {
            clearActiveSession(context)
            return
        }
        val file = File(context.filesDir, ACTIVE_FILE)
        val payload = serializeSession(session, nowElapsedMs)
        writeGzipText(file, payload)
    }

    fun loadActiveSession(context: Context, nowElapsedMs: Long = SystemClock.elapsedRealtime()): CbtSessionState? {
        val file = File(context.filesDir, ACTIVE_FILE)
        if (!file.exists()) {
            val bak = File(file.parentFile, "${file.name}.bak")
            if (!bak.exists()) return null
        }
        return runCatching { deserializeSession(readGzipText(file), nowElapsedMs) }.getOrNull()
    }

    fun clearActiveSession(context: Context) {
        val file = File(context.filesDir, ACTIVE_FILE)
        val bak = File(file.parentFile, "${file.name}.bak")
        runCatching { if (file.exists()) file.delete() }
        runCatching { if (bak.exists()) bak.delete() }
    }

    fun loadHistory(context: Context): List<CbtHistoryEntry> {
        val file = File(context.filesDir, HISTORY_FILE)
        if (!file.exists()) {
            val bak = File(file.parentFile, "${file.name}.bak")
            if (!bak.exists()) return emptyList()
        }
        return runCatching { deserializeHistory(readGzipText(file)) }.getOrDefault(emptyList())
    }

    fun appendHistoryEntry(context: Context, entry: CbtHistoryEntry) {
        val existing = loadHistory(context).filterNot { it.sessionId == entry.sessionId }
        val updated = (listOf(entry) + existing).take(MAX_HISTORY)
        val file = File(context.filesDir, HISTORY_FILE)
        writeGzipText(file, serializeHistory(updated))
    }

    fun serializeSession(session: CbtSessionState, nowElapsedMs: Long): String {
        val remainingMs = (session.deadlineElapsedRealtimeMs - nowElapsedMs).coerceAtLeast(0L)
        val elapsedSoFarMs = (nowElapsedMs - session.startedElapsedRealtimeMs).coerceAtLeast(0L)
        val qArr = session.questions.map { q ->
            buildMap<String, Any?> {
                put("number", q.number)
                put("subject", q.subject.name)
                put("visited", q.visited)
                if (q.selectedOption != null) put("selectedOption", q.selectedOption)
                put("markedForReview", q.markedForReview)
                put("activeSeconds", q.activeSeconds)
                if (q.isCorrect != null) put("isCorrect", q.isCorrect)
                put("sectionName", q.sectionName)
                if (q.questionId != null) put("questionId", q.questionId)
                put("subjectName", q.subjectName)
                put("chapter", q.chapter)
                put("prompt", q.prompt)
                put("options", q.options)
                if (q.correctOption != null) put("correctOption", q.correctOption)
                put("solution", q.solution)
                put("trap", q.trap)
                put("tags", q.tags)
                put("sillyMistake", q.sillyMistake)
                put("confident", q.confident)
                if (q.distractorMasks.isNotEmpty()) put("distractorMasks", q.distractorMasks.map { it and 0xFFFF })
                if (q.expectedTrapMask != 0) put("expectedTrapMask", q.expectedTrapMask and 0xFFFF)
            }
        }
        val root = linkedMapOf<String, Any?>(
            "sessionId" to session.sessionId,
            "title" to session.title,
            "blueprintId" to session.blueprintId.id,
            "durationMinutes" to session.durationMinutes,
            "remainingMs" to remainingMs,
            "elapsedSoFarMs" to elapsedSoFarMs,
            "currentQuestion" to session.currentQuestion,
            "questions" to qArr,
            "sectionActiveSeconds" to session.sectionActiveSeconds,
            "isSubmitted" to session.isSubmitted,
            "submittedAtMs" to session.submittedAtMs,
            "mistakesLogged" to session.mistakesLogged
        )
        return MiniJson.stringify(root)
    }

    fun deserializeSession(jsonStr: String, nowElapsedMs: Long): CbtSessionState {
        val obj = MiniJson.obj(MiniJson.parse(jsonStr)) ?: return startNewSession(nowElapsedMs = nowElapsedMs)
        val blueprint = CbtBlueprintId.fromId(MiniJson.str(obj["blueprintId"]))
        val remainingMs = MiniJson.number(obj["remainingMs"], blueprint.durationMs.toDouble()).toLong().coerceAtLeast(0L)
        val elapsedSoFarMs = MiniJson.number(obj["elapsedSoFarMs"], 0.0).toLong().coerceAtLeast(0L)
        val qArr = MiniJson.arr(obj["questions"]).orEmpty()
        val questions = qArr.mapIndexedNotNull { i, item ->
            val qo = MiniJson.obj(item) ?: return@mapIndexedNotNull null
            val num = MiniJson.number(qo["number"], (i + 1).toDouble()).toInt()
            val subj = runCatching { CbtSubject.valueOf(MiniJson.text(qo["subject"])) }
                .getOrElse { CbtSubject.forQuestion(num) }
            val opts = MiniJson.arr(qo["options"]).orEmpty().map { MiniJson.text(it) }
            val tags = MiniJson.arr(qo["tags"]).orEmpty().map { MiniJson.text(it) }.filter { it.isNotBlank() }
            val isCorrectVal = MiniJson.bool(qo["isCorrect"])
            CbtQuestionState(
                number = num,
                subject = subj,
                visited = MiniJson.bool(qo["visited"]) ?: false,
                selectedOption = MiniJson.str(qo["selectedOption"])?.ifBlank { null },
                markedForReview = MiniJson.bool(qo["markedForReview"]) ?: false,
                activeSeconds = MiniJson.number(qo["activeSeconds"], 0.0).toInt(),
                isCorrect = isCorrectVal,
                sectionName = MiniJson.text(qo["sectionName"], subj.label),
                questionId = MiniJson.str(qo["questionId"])?.ifBlank { null },
                subjectName = MiniJson.text(qo["subjectName"], subj.label),
                chapter = MiniJson.text(qo["chapter"], "General"),
                prompt = MiniJson.text(qo["prompt"]),
                options = opts,
                correctOption = MiniJson.str(qo["correctOption"])?.ifBlank { null },
                solution = MiniJson.text(qo["solution"]),
                trap = MiniJson.text(qo["trap"]),
                tags = tags,
                sillyMistake = MiniJson.bool(qo["sillyMistake"]) ?: false,
                confident = MiniJson.bool(qo["confident"]) ?: false,
                distractorMasks = MiniJson.arr(qo["distractorMasks"]).orEmpty().map { MiniJson.number(it, 0.0).toInt() and 0xFFFF },
                expectedTrapMask = MiniJson.number(qo["expectedTrapMask"], 0.0).toInt() and 0xFFFF
            )
        }
        val secObj = MiniJson.obj(obj["sectionActiveSeconds"])
        val secMap = HashMap<String, Int>()
        secObj?.forEach { (k, v) ->
            secMap[k] = MiniJson.number(v, 0.0).toInt()
        }
        return CbtSessionState(
            sessionId = MiniJson.text(obj["sessionId"], UUID.randomUUID().toString()),
            title = MiniJson.text(obj["title"], blueprint.label),
            blueprintId = blueprint,
            durationMinutes = MiniJson.number(obj["durationMinutes"], blueprint.durationMinutes.toDouble()).toInt(),
            startedElapsedRealtimeMs = nowElapsedMs - elapsedSoFarMs,
            deadlineElapsedRealtimeMs = nowElapsedMs + remainingMs,
            currentQuestion = MiniJson.number(obj["currentQuestion"], 1.0).toInt().coerceIn(1, questions.size.coerceAtLeast(1)),
            questions = questions,
            sectionActiveSeconds = secMap,
            isSubmitted = MiniJson.bool(obj["isSubmitted"]) ?: false,
            submittedAtMs = MiniJson.number(obj["submittedAtMs"], 0.0).toLong(),
            mistakesLogged = MiniJson.bool(obj["mistakesLogged"]) ?: false
        )
    }

    fun serializeHistory(entries: List<CbtHistoryEntry>): String {
        val list = entries.map { e ->
            buildMap<String, Any?> {
                put("sessionId", e.sessionId)
                put("title", e.title)
                put("blueprintId", e.blueprintId)
                put("timestampMs", e.timestampMs)
                put("totalQuestions", e.totalQuestions)
                put("attempted", e.attempted)
                put("correct", e.correct)
                put("wrong", e.wrong)
                put("skipped", e.skipped)
                put("ungraded", e.ungraded)
                if (e.accuracyPercent != null) put("accuracyPercent", e.accuracyPercent)
                if (e.score != null) put("score", e.score)
                if (e.maxScore != null) put("maxScore", e.maxScore)
                put("avgSecondsPerQuestion", e.avgSecondsPerQuestion)
                if (e.weakestChapter != null) put("weakestChapter", e.weakestChapter)
            }
        }
        return MiniJson.stringify(list)
    }

    fun deserializeHistory(jsonStr: String): List<CbtHistoryEntry> {
        if (jsonStr.isBlank()) return emptyList()
        val arr = MiniJson.arr(MiniJson.parse(jsonStr)) ?: return emptyList()
        return arr.mapNotNull { item ->
            val o = MiniJson.obj(item) ?: return@mapNotNull null
            CbtHistoryEntry(
                sessionId = MiniJson.text(o["sessionId"]),
                title = MiniJson.text(o["title"], "CBT Mock"),
                blueprintId = MiniJson.text(o["blueprintId"], CbtBlueprintId.JEE_MAIN_75.id),
                timestampMs = MiniJson.number(o["timestampMs"], 0.0).toLong(),
                totalQuestions = MiniJson.number(o["totalQuestions"], 0.0).toInt(),
                attempted = MiniJson.number(o["attempted"], 0.0).toInt(),
                correct = MiniJson.number(o["correct"], 0.0).toInt(),
                wrong = MiniJson.number(o["wrong"], 0.0).toInt(),
                skipped = MiniJson.number(o["skipped"], 0.0).toInt(),
                ungraded = MiniJson.number(o["ungraded"], 0.0).toInt(),
                accuracyPercent = MiniJson.num(o["accuracyPercent"])?.toInt(),
                score = MiniJson.num(o["score"])?.toInt(),
                maxScore = MiniJson.num(o["maxScore"])?.toInt(),
                avgSecondsPerQuestion = MiniJson.number(o["avgSecondsPerQuestion"], 0.0).toInt(),
                weakestChapter = MiniJson.str(o["weakestChapter"])?.ifBlank { null }
            )
        }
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

    private fun writeGzipText(file: File, text: String) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmpFile = File(parent, "${file.name}.tmp")
        val bakFile = File(parent, "${file.name}.bak")
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        tmpFile.outputStream().use { fos ->
            fos.write(bos.toByteArray())
            fos.flush()
            runCatching { fos.fd.sync() }
        }
        if (file.exists() && file.length() > 0L) {
            runCatching { file.copyTo(bakFile, overwrite = true) }
        }
        if (!tmpFile.renameTo(file)) {
            tmpFile.copyTo(file, overwrite = true)
            tmpFile.delete()
        }
    }

    private fun readGzipText(file: File): String {
        return try {
            GZIPInputStream(ByteArrayInputStream(file.readBytes())).use {
                it.bufferedReader(Charsets.UTF_8).readText()
            }
        } catch (primaryErr: Throwable) {
            val bakFile = File(file.parentFile, "${file.name}.bak")
            if (bakFile.exists() && bakFile.length() > 0L) {
                GZIPInputStream(ByteArrayInputStream(bakFile.readBytes())).use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                }
            } else {
                throw primaryErr
            }
        }
    }
}
