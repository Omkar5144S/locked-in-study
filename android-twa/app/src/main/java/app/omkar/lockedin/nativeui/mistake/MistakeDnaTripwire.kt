package app.omkar.lockedin.nativeui.mistake

import app.omkar.lockedin.data.db.DnaProfileLocalEntity

enum class TripwireBlockReason {
    TRIGGERED,
    NO_INTERSECTION,
    SILENCED_BY_STREAK,
    BELOW_THRESHOLD,
    COOLDOWN_ACTIVE
}

data class TripwireDecision(
    val shouldShow: Boolean,
    val failureMode: FailureMode? = null,
    val cueText: String? = null,
    val projectedScore: Float = 0f,
    val reason: TripwireBlockReason
) {
    init {
        if (cueText != null) {
            require(cueText.length <= FailureMode.MAX_TRIPWIRE_CUE_LENGTH) {
                "Tripwire cue exceeds ${FailureMode.MAX_TRIPWIRE_CUE_LENGTH} chars: ${cueText.length}"
            }
        }
    }
}

/**
 * v3.5.39 G4: Just-in-time if-then tripwire evaluator.
 *
 * Emits a non-modal micro-chip cue (<= 48 chars) beside the question stem ONLY when:
 * 1. The question's 16-bit [expectedTrapMask] intersects the student's 72-hour decay vector
 *    at or above [threshold].
 * 2. That failure mode has NOT been auto-silenced (`cleanSolveStreak < 2`).
 * 3. Hard cooldown is satisfied (minimum 5 questions between tripwires).
 */
object MistakeDnaTripwire {
    const val DEFAULT_COOLDOWN_QUESTIONS: Int = 5
    const val DEFAULT_THRESHOLD: Float = 0.25f
    const val AUTO_SILENCE_CLEAN_STREAK: Int = MistakeDnaEwma.AUTO_SILENCE_CLEAN_STREAK
    const val MAX_CUE_LENGTH: Int = FailureMode.MAX_TRIPWIRE_CUE_LENGTH

    fun evaluate(
        expectedTrapMask: Int,
        profiles: List<DnaProfileLocalEntity>,
        nowMs: Long,
        questionsSinceLastTripwire: Int,
        threshold: Float = DEFAULT_THRESHOLD,
        cooldownQuestions: Int = DEFAULT_COOLDOWN_QUESTIONS
    ): TripwireDecision {
        val cleanMask = FailureModeMask.sanitize(expectedTrapMask)
        if (cleanMask == 0 || profiles.isEmpty()) {
            return TripwireDecision(
                shouldShow = false,
                reason = TripwireBlockReason.NO_INTERSECTION
            )
        }

        val matchingModes = FailureModeMask.activeModes(cleanMask)
        val profileByBit = HashMap<Int, DnaProfileLocalEntity>(profiles.size)
        for (p in profiles) {
            profileByBit[p.failureMode] = p
        }

        var hadIntersection = false
        var hadSilencedMatch = false
        var bestMode: FailureMode? = null
        var bestScore = -1f

        for (mode in matchingModes) {
            val profile = profileByBit[mode.bit] ?: continue
            hadIntersection = true
            if (profile.cleanSolveStreak >= AUTO_SILENCE_CLEAN_STREAK) {
                hadSilencedMatch = true
                continue
            }
            val projected = MistakeDnaEwma.projectedScore(
                ewmaScore = profile.ewmaScore,
                lastUpdatedMs = profile.lastUpdatedMs,
                nowMs = nowMs
            )
            if (projected >= threshold && projected > bestScore) {
                bestScore = projected
                bestMode = mode
            }
        }

        if (bestMode == null) {
            val reason = when {
                !hadIntersection -> TripwireBlockReason.NO_INTERSECTION
                hadSilencedMatch -> TripwireBlockReason.SILENCED_BY_STREAK
                else -> TripwireBlockReason.BELOW_THRESHOLD
            }
            return TripwireDecision(shouldShow = false, reason = reason)
        }

        if (questionsSinceLastTripwire < cooldownQuestions) {
            return TripwireDecision(
                shouldShow = false,
                failureMode = bestMode,
                projectedScore = bestScore,
                reason = TripwireBlockReason.COOLDOWN_ACTIVE
            )
        }

        return TripwireDecision(
            shouldShow = true,
            failureMode = bestMode,
            cueText = formatCue(bestMode),
            projectedScore = bestScore,
            reason = TripwireBlockReason.TRIGGERED
        )
    }

    fun formatCue(mode: FailureMode): String {
        val raw = mode.tripwireCue
        return if (raw.length <= MAX_CUE_LENGTH) raw else raw.take(MAX_CUE_LENGTH)
    }
}

/**
 * Per-session stateful tracker enforcing the 5-question hard cooldown gap between tripwires.
 */
class TripwireSessionTracker(
    private val cooldownQuestions: Int = MistakeDnaTripwire.DEFAULT_COOLDOWN_QUESTIONS,
    private val threshold: Float = MistakeDnaTripwire.DEFAULT_THRESHOLD
) {
    private var questionIndex: Int = -1
    private var lastTripwireIndex: Int = -1

    /**
     * Advances to the next question and evaluates whether to show a tripwire micro-chip.
     *
     * Enforces `questionIndex - lastTripwireIndex >= cooldownQuestions` so at least
     * `cooldownQuestions` steps separate consecutive tripwires (e.g., triggered on 0,
     * suppressed on 1..4, eligible again on 5).
     */
    fun onQuestionPresented(
        expectedTrapMask: Int,
        profiles: List<DnaProfileLocalEntity>,
        nowMs: Long
    ): TripwireDecision {
        questionIndex++
        val sinceLast = if (lastTripwireIndex < 0) {
            cooldownQuestions
        } else {
            questionIndex - lastTripwireIndex
        }

        val decision = MistakeDnaTripwire.evaluate(
            expectedTrapMask = expectedTrapMask,
            profiles = profiles,
            nowMs = nowMs,
            questionsSinceLastTripwire = sinceLast,
            threshold = threshold,
            cooldownQuestions = cooldownQuestions
        )
        if (decision.shouldShow) {
            lastTripwireIndex = questionIndex
        }
        return decision
    }

    fun reset() {
        questionIndex = -1
        lastTripwireIndex = -1
    }
}
