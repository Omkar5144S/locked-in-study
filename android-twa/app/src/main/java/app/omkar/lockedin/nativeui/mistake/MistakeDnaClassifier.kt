package app.omkar.lockedin.nativeui.mistake

import app.omkar.lockedin.data.db.MistakeEventEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max

enum class MistakeSourceType(val wireName: String) {
    MCQ("MCQ"),
    SECTION_B("SECTION_B")
}

data class ClassifiedFailureEvent(
    val id: String,
    val questionId: String,
    val conceptId: String,
    val failureMode: FailureMode,
    val failureMask: Int,
    val weight: Float,
    val sourceType: MistakeSourceType,
    val timestampMs: Long
) {
    fun toEntity(syncState: Int = SYNC_STATE_LOCAL_PENDING): MistakeEventEntity =
        MistakeEventEntity(
            id = id,
            questionId = questionId,
            conceptId = conceptId,
            failureMode = failureMode.bit,
            failureMask = FailureModeMask.sanitize(failureMask),
            weight = weight.coerceIn(0f, 1f),
            sourceType = sourceType.wireName,
            timestampMs = timestampMs,
            syncState = syncState
        )

    companion object {
        const val SYNC_STATE_LOCAL_PENDING = 0
        const val SYNC_STATE_SYNCED = 1
    }
}

sealed class ClassificationOutcome {
    data class Correct(
        val questionId: String,
        val conceptId: String,
        val expectedTrapMask: Int,
        val timestampMs: Long
    ) : ClassificationOutcome()

    data class Failure(
        val questionId: String,
        val conceptId: String,
        val failureMask: Int,
        val events: List<ClassifiedFailureEvent>,
        val timestampMs: Long
    ) : ClassificationOutcome()
}

/**
 * v3.5.39 G2: Pure-Kotlin heuristic cognitive failure classifier.
 *
 * Classifies wrong MCQ options via compact 16-bit content-side distractor masks and
 * wrong Section B integer/numeric submissions via deterministic trap transforms
 * (`ans == -expected`, `ans == expected * 1000`, `ans == expected / 1000`, inverse ratio, etc.)
 * with zero user tapping.
 */
object MistakeDnaClassifier {
    private val NEGATION_STEM_REGEX = Regex(
        pattern = "\\b(not|incorrect(ly)?|except|false|wrong|cannot|never|least)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private const val DEFAULT_TOLERANCE = 1e-3

    fun stemHasNegation(stemText: String): Boolean =
        stemText.isNotBlank() && NEGATION_STEM_REGEX.containsMatchIn(stemText)

    /**
     * Classifies an MCQ submission synchronously (pure CPU, no I/O).
     */
    fun classifyMcq(
        questionId: String,
        conceptId: String,
        stemText: String,
        selectedOptionIndex: Int,
        correctOptionIndex: Int,
        distractorFailureMasks: List<Int>,
        expectedTrapMask: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
        idGenerator: (Long) -> String = { UuidV7.generate(it) }
    ): ClassificationOutcome {
        if (selectedOptionIndex == correctOptionIndex) {
            return ClassificationOutcome.Correct(
                questionId = questionId,
                conceptId = conceptId,
                expectedTrapMask = FailureModeMask.sanitize(expectedTrapMask),
                timestampMs = nowMs
            )
        }

        val rawMask = FailureModeMask.sanitize(
            distractorFailureMasks.getOrNull(selectedOptionIndex) ?: 0
        )
        val resolvedMask = if (rawMask != 0) {
            rawMask
        } else if (stemHasNegation(stemText)) {
            FailureMode.NEGATION_MISREAD.mask
        } else {
            FailureMode.CONCEPTUAL_GAP.mask
        }

        val modes = FailureModeMask.activeModes(resolvedMask)
            .ifEmpty { listOf(FailureMode.CONCEPTUAL_GAP) }
        val perModeWeight = if (modes.size == 1) 1.0f else (1.0f / modes.size.toFloat()).coerceIn(0.25f, 1.0f)

        val events = modes.map { mode ->
            ClassifiedFailureEvent(
                id = idGenerator(nowMs),
                questionId = questionId,
                conceptId = conceptId,
                failureMode = mode,
                failureMask = resolvedMask,
                weight = perModeWeight,
                sourceType = MistakeSourceType.MCQ,
                timestampMs = nowMs
            )
        }

        return ClassificationOutcome.Failure(
            questionId = questionId,
            conceptId = conceptId,
            failureMask = resolvedMask,
            events = events,
            timestampMs = nowMs
        )
    }

    /**
     * Classifies a Section B integer/numeric submission synchronously via deterministic
     * trap transforms.
     */
    fun classifySectionB(
        questionId: String,
        conceptId: String,
        stemText: String,
        submittedAnswer: Double,
        expectedAnswer: Double,
        expectedTrapMask: Int = 0,
        tolerance: Double = DEFAULT_TOLERANCE,
        nowMs: Long = System.currentTimeMillis(),
        idGenerator: (Long) -> String = { UuidV7.generate(it) }
    ): ClassificationOutcome {
        val tol = max(tolerance, 1e-9)
        if (abs(submittedAnswer - expectedAnswer) <= tol) {
            return ClassificationOutcome.Correct(
                questionId = questionId,
                conceptId = conceptId,
                expectedTrapMask = FailureModeMask.sanitize(expectedTrapMask),
                timestampMs = nowMs
            )
        }

        val weightedModes = LinkedHashMap<FailureMode, Float>()
        val nonZeroExpected = abs(expectedAnswer) > tol

        if (nonZeroExpected) {
            // Exact sign flip: ans == -expected
            if (isClose(submittedAnswer, -expectedAnswer, tol)) {
                weightedModes[FailureMode.SIGN_FLIP] = 1.0f
            }

            // CGS <-> SI scaling traps (explicitly prioritizing x1000 / /1000).
            when {
                isClose(submittedAnswer, expectedAnswer * 1000.0, tol) ||
                    isClose(submittedAnswer, expectedAnswer / 1000.0, tol) -> {
                    weightedModes[FailureMode.UNIT_MISMATCH_CGS_SI] = 1.0f
                }
                isClose(submittedAnswer, -expectedAnswer * 1000.0, tol) ||
                    isClose(submittedAnswer, -expectedAnswer / 1000.0, tol) -> {
                    weightedModes[FailureMode.SIGN_FLIP] = 0.85f
                    weightedModes[FailureMode.UNIT_MISMATCH_CGS_SI] = 0.85f
                }
                isClose(submittedAnswer, expectedAnswer * 100.0, tol) ||
                    isClose(submittedAnswer, expectedAnswer / 100.0, tol) -> {
                    weightedModes[FailureMode.UNIT_MISMATCH_CGS_SI] = 0.95f
                }
                isClose(submittedAnswer, expectedAnswer * 10_000.0, tol) ||
                    isClose(submittedAnswer, expectedAnswer / 10_000.0, tol) -> {
                    weightedModes[FailureMode.UNIT_MISMATCH_CGS_SI] = 0.90f
                }
                isClose(submittedAnswer, expectedAnswer * 10.0, tol) ||
                    isClose(submittedAnswer, expectedAnswer / 10.0, tol) -> {
                    if (weightedModes.isEmpty()) {
                        weightedModes[FailureMode.UNIT_MISMATCH_CGS_SI] = 0.80f
                    }
                }
            }

            // Inverse ratio trap: ans == 1 / expected
            if (abs(expectedAnswer) > 1e-6 &&
                abs(submittedAnswer) > 1e-6 &&
                !isClose(abs(expectedAnswer), 1.0, tol) &&
                abs(submittedAnswer * expectedAnswer - 1.0) <= max(tol, 0.01)
            ) {
                weightedModes.putIfAbsent(FailureMode.INVERSE_RATIO_TRAP, 0.95f)
            }
        }

        // Boundary / endpoint off-by-one skip when tagged on question.
        if (weightedModes.isEmpty() &&
            FailureModeMask.contains(expectedTrapMask, FailureMode.BOUNDARY_CONDITION_SKIP) &&
            isClose(abs(submittedAnswer - expectedAnswer), 1.0, max(tol, 1e-3))
        ) {
            weightedModes[FailureMode.BOUNDARY_CONDITION_SKIP] = 0.90f
        }

        // Negation misread in stem when no numeric transform matched.
        if (weightedModes.isEmpty() && stemHasNegation(stemText)) {
            weightedModes[FailureMode.NEGATION_MISREAD] = 0.85f
        }

        // Fallback: conceptual gap.
        if (weightedModes.isEmpty()) {
            weightedModes[FailureMode.CONCEPTUAL_GAP] = 1.0f
        }

        var combinedMask = 0
        for (mode in weightedModes.keys) {
            combinedMask = combinedMask or mode.mask
        }

        val events = weightedModes.map { (mode, weight) ->
            ClassifiedFailureEvent(
                id = idGenerator(nowMs),
                questionId = questionId,
                conceptId = conceptId,
                failureMode = mode,
                failureMask = combinedMask,
                weight = weight,
                sourceType = MistakeSourceType.SECTION_B,
                timestampMs = nowMs
            )
        }

        return ClassificationOutcome.Failure(
            questionId = questionId,
            conceptId = conceptId,
            failureMask = combinedMask,
            events = events,
            timestampMs = nowMs
        )
    }

    /**
     * Runs MCQ classification on [dispatcher] (`Dispatchers.Default` by default) and emits
     * the outcome to [onClassified] with zero main-thread blocking.
     */
    suspend fun classifyMcqAsync(
        questionId: String,
        conceptId: String,
        stemText: String,
        selectedOptionIndex: Int,
        correctOptionIndex: Int,
        distractorFailureMasks: List<Int>,
        expectedTrapMask: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
        onClassified: suspend (ClassificationOutcome) -> Unit = {}
    ): ClassificationOutcome = withContext(dispatcher) {
        val outcome = classifyMcq(
            questionId = questionId,
            conceptId = conceptId,
            stemText = stemText,
            selectedOptionIndex = selectedOptionIndex,
            correctOptionIndex = correctOptionIndex,
            distractorFailureMasks = distractorFailureMasks,
            expectedTrapMask = expectedTrapMask,
            nowMs = nowMs
        )
        onClassified(outcome)
        outcome
    }

    /**
     * Runs Section B classification on [dispatcher] (`Dispatchers.Default` by default) and emits
     * the outcome to [onClassified] with zero main-thread blocking.
     */
    suspend fun classifySectionBAsync(
        questionId: String,
        conceptId: String,
        stemText: String,
        submittedAnswer: Double,
        expectedAnswer: Double,
        expectedTrapMask: Int = 0,
        tolerance: Double = DEFAULT_TOLERANCE,
        nowMs: Long = System.currentTimeMillis(),
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
        onClassified: suspend (ClassificationOutcome) -> Unit = {}
    ): ClassificationOutcome = withContext(dispatcher) {
        val outcome = classifySectionB(
            questionId = questionId,
            conceptId = conceptId,
            stemText = stemText,
            submittedAnswer = submittedAnswer,
            expectedAnswer = expectedAnswer,
            expectedTrapMask = expectedTrapMask,
            tolerance = tolerance,
            nowMs = nowMs
        )
        onClassified(outcome)
        outcome
    }

    private fun isClose(a: Double, b: Double, absTol: Double): Boolean {
        val relTol = max(absTol, abs(b) * 1e-4)
        return abs(a - b) <= relTol
    }
}
