package app.omkar.lockedin.nativeui.ui.home

import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure, unit-testable idle-action state machine for the companion pet.
 *
 * The pet performs one idle action at a time (blink, ear flick, look around, yawn, stretch,
 * weight shift), never two concurrently. Actions are chosen on a weighted random schedule so the
 * pet feels alive without repeating obviously. A yawn is rare and only after a minute of idleness;
 * a stretch happens on wake.
 */
internal object PetIdleLogic {
    enum class Action {
        NONE,
        BLINK,
        DOUBLE_BLINK,
        EAR_FLICK,
        LOOK_AROUND,
        YAWN,
        STRETCH,
        WEIGHT_SHIFT
    }

    data class State(
        val action: Action = Action.NONE,
        val actionStartMs: Long = 0L,
        val nextActionAtMs: Long = 0L
    )

    private val random = Random(System.currentTimeMillis() + System.nanoTime())

    /** Action durations in ms. */
    private fun duration(action: Action): Long = when (action) {
        Action.NONE -> 0L
        Action.BLINK -> 220L
        Action.DOUBLE_BLINK -> 460L
        Action.EAR_FLICK -> 350L
        Action.LOOK_AROUND -> 2200L
        Action.YAWN -> 1700L
        Action.STRETCH -> 1100L
        Action.WEIGHT_SHIFT -> 1400L
    }

    /** Advance the state machine by [nowMs]. [idleSeconds] is how long the pet has been idle. */
    fun update(nowMs: Long, state: State, idleSeconds: Long, wasSleeping: Boolean): State {
        val actionDuration = duration(state.action)
        if (state.action != Action.NONE && nowMs - state.actionStartMs >= actionDuration) {
            // Current action finished: enter a gap before the next action.
            return State(Action.NONE, nowMs, nowMs + gapMs())
        }
        if (state.action == Action.NONE && nowMs >= state.nextActionAtMs) {
            val action = pickAction(idleSeconds, wasSleeping)
            return if (action == Action.NONE) {
                State(Action.NONE, nowMs, nowMs + gapMs())
            } else {
                State(action, nowMs, nowMs + duration(action))
            }
        }
        return state
    }

    private fun gapMs(): Long = 1500L + random.nextLong(4000) // 1.5–5.5 s between actions

    private fun pickAction(idleSeconds: Long, wasSleeping: Boolean): Action {
        if (wasSleeping && idleSeconds < 5L) return Action.STRETCH // stretch on wake
        if (idleSeconds >= 60L && random.nextFloat() < 0.06f) return Action.YAWN // rare yawn
        val roll = random.nextInt(100)
        return when {
            roll in 0..50 -> Action.BLINK
            roll in 51..56 -> Action.DOUBLE_BLINK
            roll in 57..66 -> Action.EAR_FLICK
            roll in 67..80 -> Action.LOOK_AROUND
            roll in 81..90 -> Action.WEIGHT_SHIFT
            else -> Action.NONE
        }
    }

    /** Visual parameters derived from [state] for the current frame. [progress] is 0..1 within the action. */
    data class Visuals(
        val blinkProgress: Float = 0f,   // 0 = eyes open, 1 = closed
        val earFlickDeg: Float = 0f,     // ear angle override (degrees)
        val headTurnX: Float = 0f,       // look-around horizontal offset
        val headTurnY: Float = 0f,       // look-around vertical offset
        val mouthOpen: Float = 0f,       // yawn mouth opening 0..1
        val stretchScale: Float = 1f,    // idle stretch scale
        val weightShiftX: Float = 0f,
        val weightShiftY: Float = 0f
    )

    fun visuals(state: State, nowMs: Long): Visuals {
        val action = state.action
        val elapsed = if (action == Action.NONE) 0f else ((nowMs - state.actionStartMs).coerceAtLeast(0L).toFloat() / duration(action).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        return when (action) {
            Action.NONE -> Visuals()
            Action.BLINK -> Visuals(blinkProgress = blinkCurve(elapsed))
            Action.DOUBLE_BLINK -> Visuals(blinkProgress = doubleBlinkCurve(elapsed))
            Action.EAR_FLICK -> Visuals(earFlickDeg = sinWave(elapsed) * 14f)
            Action.LOOK_AROUND -> Visuals(headTurnX = sinWave(elapsed) * 6f, headTurnY = cosWave(elapsed) * 2f)
            Action.YAWN -> Visuals(mouthOpen = yawnCurve(elapsed))
            Action.STRETCH -> Visuals(stretchScale = 1f + (sinWave(elapsed) * 0.08f))
            Action.WEIGHT_SHIFT -> Visuals(weightShiftX = sinWave(elapsed) * 4f, weightShiftY = cosWave(elapsed) * 2f)
        }
    }

    private fun blinkCurve(t: Float): Float = sin(t * PI.toFloat()).coerceIn(0f, 1f) // open→closed→open
    private fun doubleBlinkCurve(t: Float): Float {
        val first = sin(t * 2f * PI.toFloat()).coerceIn(0f, 1f)
        return if (t < 0.45f) first else if (t > 0.55f) sin((t - 0.55f) * 2f * PI.toFloat()).coerceIn(0f, 1f) else 0f
    }
    private fun sinWave(t: Float): Float = kotlin.math.sin(t * 2f * PI.toFloat())
    private fun cosWave(t: Float): Float = kotlin.math.cos(t * 2f * PI.toFloat())
    private fun yawnCurve(t: Float): Float = when {
        t < 0.3f -> t / 0.3f            // open
        t < 0.7f -> 1f                  // hold
        else -> ((1f - t) / 0.3f).coerceIn(0f, 1f) // close
    }
}
