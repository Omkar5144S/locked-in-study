package app.omkar.lockedin.nativeui.mistake

import app.omkar.lockedin.data.db.DnaProfileLocalEntity
import app.omkar.lockedin.data.db.MistakeDnaDao
import app.omkar.lockedin.data.db.MistakeEventEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * v3.5.45 G1: End-to-end Mistake DNA wiring connecting CBT/PYQ submissions,
 * immutable UUIDv7 `mistake_events` logs, 72h EWMA decay derivation,
 * and Just-in-Time tripwire evaluation (1-in-5 cooldown + 2-clean-solve auto-silence).
 */
object MistakeDnaPipeline {

    private val OPTION_LETTERS = listOf("A", "B", "C", "D")

    fun optionLetterToIndex(letter: String?): Int {
        if (letter.isNullOrBlank()) return -1
        return OPTION_LETTERS.indexOfFirst { it.equals(letter.trim(), ignoreCase = true) }
    }

    /**
     * Classifies an MCQ attempt, persists immutable UUIDv7 failure events, and updates
     * local derived profile caches atomically on [Dispatchers.IO].
     */
    suspend fun recordMcqOutcome(
        dao: MistakeDnaDao,
        questionId: String,
        conceptId: String,
        stemText: String,
        selectedOptionIndex: Int,
        correctOptionIndex: Int,
        distractorFailureMasks: List<Int>,
        expectedTrapMask: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ): ClassificationOutcome = withContext(Dispatchers.IO) {
        val outcome = MistakeDnaClassifier.classifyMcq(
            questionId = questionId,
            conceptId = conceptId,
            stemText = stemText,
            selectedOptionIndex = selectedOptionIndex,
            correctOptionIndex = correctOptionIndex,
            distractorFailureMasks = distractorFailureMasks,
            expectedTrapMask = expectedTrapMask,
            nowMs = nowMs
        )
        persistOutcome(dao, outcome, nowMs)
        outcome
    }

    /**
     * Persists a [ClassificationOutcome] strictly appending immutable UUIDv7 failure events
     * and recomputing derived EWMA / clean-solve streak profile projections.
     */
    suspend fun persistOutcome(
        dao: MistakeDnaDao,
        outcome: ClassificationOutcome,
        nowMs: Long = when (outcome) {
            is ClassificationOutcome.Failure -> outcome.timestampMs
            is ClassificationOutcome.Correct -> outcome.timestampMs
        }
    ) {
        when (outcome) {
            is ClassificationOutcome.Failure -> {
                val events = outcome.events.map { it.toEntity() }
                val updatedProfiles = ArrayList<DnaProfileLocalEntity>(outcome.events.size)
                val touchedBits = LinkedHashMap<Int, Float>()
                for (ev in outcome.events) {
                    val bit = ev.failureMode.bit
                    val prev = touchedBits[bit]
                    if (prev == null || ev.weight > prev) {
                        touchedBits[bit] = ev.weight
                    }
                }
                for ((bit, weight) in touchedBits) {
                    val existing = dao.getProfile(bit)
                    updatedProfiles.add(
                        MistakeDnaEwma.applyFailure(
                            existing = existing,
                            failureModeBit = bit,
                            weight = weight,
                            nowMs = nowMs
                        )
                    )
                }
                dao.recordFailureEventsAndProfiles(events = events, updatedProfiles = updatedProfiles)
            }
            is ClassificationOutcome.Correct -> {
                val activeModes = FailureModeMask.activeModes(outcome.expectedTrapMask)
                if (activeModes.isEmpty()) return
                val updatedProfiles = activeModes.map { mode ->
                    val existing = dao.getProfile(mode.bit)
                    MistakeDnaEwma.applyCleanSolve(
                        existing = existing,
                        failureModeBit = mode.bit,
                        nowMs = nowMs
                    )
                }
                dao.upsertProfiles(updatedProfiles)
            }
        }
    }

    /**
     * Evaluates a tripwire micro-chip cue using the immutable `mistake_events` log for
     * 72h EWMA decay scores combined with `cleanSolveStreak` auto-silence tracking.
     */
    suspend fun evaluateTripwireFromLog(
        dao: MistakeDnaDao,
        tracker: TripwireSessionTracker,
        expectedTrapMask: Int,
        nowMs: Long = System.currentTimeMillis()
    ): TripwireDecision = withContext(Dispatchers.IO) {
        val cleanMask = FailureModeMask.sanitize(expectedTrapMask)
        if (cleanMask == 0) {
            return@withContext tracker.onQuestionPresented(0, emptyList(), nowMs)
        }
        val storedProfiles = dao.getAllProfiles().associateBy { it.failureMode }
        val activeModes = FailureModeMask.activeModes(cleanMask)
        val derivedProfiles = ArrayList<DnaProfileLocalEntity>(activeModes.size)
        for (mode in activeModes) {
            val events = dao.getEventsByModeSince(mode.bit, 0L)
            val stored = storedProfiles[mode.bit]
            val fromLog = MistakeDnaEwma.deriveProfileFromEventLog(
                events = events,
                failureModeBit = mode.bit,
                nowMs = nowMs
            )
            // Preserve cleanSolveStreak & lastTriggeredMs from profile table; score always derived from log.
            if (fromLog.ewmaScore > 0f || stored != null) {
                derivedProfiles.add(
                    fromLog.copy(
                        cleanSolveStreak = stored?.cleanSolveStreak ?: 0,
                        lastTriggeredMs = stored?.lastTriggeredMs ?: 0L
                    )
                )
            }
        }
        val decision = tracker.onQuestionPresented(
            expectedTrapMask = cleanMask,
            profiles = derivedProfiles,
            nowMs = nowMs
        )
        if (decision.shouldShow && decision.failureMode != null) {
            dao.markTripwireTriggered(decision.failureMode.bit, nowMs)
        }
        decision
    }
}
