package app.omkar.lockedin.nativeui.data

import android.content.Context

/**
 * Milestone C7: 10s background grace period / auto-pause logic.
 *
 * - Backgrounding records `lastBackgroundMs` in SP (survives process death).
 * - Gap < 10s on return: no-op.
 * - Gap >= 10s: session pauses; if return gap < 30s auto-resume, else prompt "Resume?".
 * - Pausing never ends the session, so today's streak is preserved when resumed same day.
 */
object GracePeriodLogic {
    const val PREFS_NAME = StudyHistoryStore.PREFS_NAME
    const val KEY_LAST_BACKGROUND_MS = "last_background_ms"
    const val KEY_PAUSED_AT_MS = "grace_paused_at_ms"
    const val KEY_PAUSED_BY_GRACE = "grace_paused_flag"
    const val GRACE_THRESHOLD_MS = 10_000L
    const val AUTO_RESUME_WINDOW_MS = 30_000L

    enum class ForegroundAction {
        NO_OP,
        AUTO_RESUME,
        PROMPT_RESUME
    }

    data class State(
        val isRunning: Boolean = false,
        val isPaused: Boolean = false,
        val lastBackgroundMs: Long = 0L,
        val pausedAtMs: Long = 0L,
        val pausedByGrace: Boolean = false
    )

    /** Action on background start: record timestamp (only meaningful while running). */
    fun onBackground(state: State, nowMs: Long): State =
        if (state.isRunning) state.copy(lastBackgroundMs = nowMs) else state

    /** Decide what happens after 10s in background. */
    fun afterGraceDelay(state: State, nowMs: Long): State {
        if (!state.isRunning || state.lastBackgroundMs <= 0L) return state
        if (nowMs - state.lastBackgroundMs < GRACE_THRESHOLD_MS) return state
        return state.copy(isRunning = false, isPaused = true, pausedAtMs = nowMs, pausedByGrace = true)
    }

    fun classifyGap(gapMs: Long): ForegroundAction = when {
        gapMs < GRACE_THRESHOLD_MS -> ForegroundAction.NO_OP
        gapMs < AUTO_RESUME_WINDOW_MS -> ForegroundAction.AUTO_RESUME
        else -> ForegroundAction.PROMPT_RESUME
    }

    /** Resolve return-to-foreground action from persisted/state timestamps. */
    fun onForeground(state: State, nowMs: Long): ForegroundAction {
        val bg = state.lastBackgroundMs
        if (bg <= 0L) return ForegroundAction.NO_OP
        val gap = nowMs - bg
        return classifyGap(gap)
    }

    /** Clear transient grace markers once resolved (no-op, auto-resumed, prompted). */
    fun clear(state: State): State = state.copy(
        lastBackgroundMs = 0L,
        pausedAtMs = 0L,
        pausedByGrace = false
    )

    fun loadState(context: Context, isRunning: Boolean, isPaused: Boolean): State {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return State(
            isRunning = isRunning,
            isPaused = isPaused,
            lastBackgroundMs = p.getLong(KEY_LAST_BACKGROUND_MS, 0L),
            pausedAtMs = p.getLong(KEY_PAUSED_AT_MS, 0L),
            pausedByGrace = p.getBoolean(KEY_PAUSED_BY_GRACE, false)
        )
    }

    fun saveState(context: Context, state: State) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_BACKGROUND_MS, state.lastBackgroundMs)
            .putLong(KEY_PAUSED_AT_MS, state.pausedAtMs)
            .putBoolean(KEY_PAUSED_BY_GRACE, state.pausedByGrace)
            .apply()
    }
}
