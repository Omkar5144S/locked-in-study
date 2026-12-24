package app.omkar.lockedin.nativeui.focus

import app.omkar.lockedin.nativeui.ui.home.FocusMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class FocusSessionSnapshot(
    val mode: FocusMode = FocusMode.Pomodoro,
    val totalDurationMs: Long = 25 * 60 * 1000L,
    val remainingMs: Long = 25 * 60 * 1000L,
    val elapsedMs: Long = 0L,
    val progress: Float = 0f,
    val formattedTime: String = "25:00",
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val subjectTag: String = "",
    val sessionQuestionsSolved: Int = 0,
    val questionLapElapsedMs: Long = 0L,
    val sessionMistakeNotesCount: Int = 0,
    val isAppInForeground: Boolean = true,
    val floatingHudEnabled: Boolean = true,
    val overlayHiddenUntilNotificationTap: Boolean = false,
    val strictModeEnabled: Boolean = false,
    val isPowerBreak: Boolean = false,
    val powerBreakRemainingMs: Long = 0L
) {
    val isActiveSession: Boolean
        get() = isRunning || isPaused || isPowerBreak
}

sealed interface FocusRemoteAction {
    data object TogglePauseResume : FocusRemoteAction
    data object IncrementQuestionLap : FocusRemoteAction
    data class FlagMistake(val note: String) : FocusRemoteAction
    data object ToggleSoundscape : FocusRemoteAction
    data object ShowOverlayBubble : FocusRemoteAction
    data object HideOverlayBubble : FocusRemoteAction
    data object AddFiveMinutes : FocusRemoteAction
    data object ToggleStrictBlocker : FocusRemoteAction
    data object EndSession : FocusRemoteAction
}

/**
 * Bidirectional state and action bridge connecting FocusViewModel with
 * FocusTimerService (foreground notification) and FocusOverlayService (Radial HUD).
 */
object FocusSessionBridge {
    private val _snapshot = MutableStateFlow(FocusSessionSnapshot())
    val snapshot: StateFlow<FocusSessionSnapshot> = _snapshot.asStateFlow()

    private val _actions = MutableSharedFlow<FocusRemoteAction>(extraBufferCapacity = 32)
    val actions: SharedFlow<FocusRemoteAction> = _actions.asSharedFlow()

    fun updateFromFocusState(
        mode: FocusMode,
        totalDurationMs: Long,
        remainingMs: Long,
        elapsedMs: Long,
        progress: Float,
        formattedTime: String,
        isRunning: Boolean,
        isPaused: Boolean,
        subjectTag: String,
        sessionQuestionsSolved: Int,
        questionLapElapsedMs: Long,
        sessionMistakeNotesCount: Int,
        floatingHudEnabled: Boolean,
        strictModeEnabled: Boolean = false,
        isPowerBreak: Boolean = false,
        powerBreakRemainingMs: Long = 0L
    ) {
        _snapshot.update { current ->
            val wasActive = current.isActiveSession
            val nowActive = isRunning || isPaused || isPowerBreak
            current.copy(
                mode = mode,
                totalDurationMs = totalDurationMs,
                remainingMs = remainingMs,
                elapsedMs = elapsedMs,
                progress = progress,
                formattedTime = formattedTime,
                isRunning = isRunning,
                isPaused = isPaused,
                subjectTag = subjectTag,
                sessionQuestionsSolved = sessionQuestionsSolved,
                questionLapElapsedMs = questionLapElapsedMs,
                sessionMistakeNotesCount = sessionMistakeNotesCount,
                floatingHudEnabled = floatingHudEnabled,
                strictModeEnabled = strictModeEnabled,
                isPowerBreak = isPowerBreak,
                powerBreakRemainingMs = powerBreakRemainingMs,
                // Reset hidden flag when a brand new session starts or ends
                overlayHiddenUntilNotificationTap = if (!wasActive && nowActive || !nowActive) {
                    false
                } else {
                    current.overlayHiddenUntilNotificationTap
                }
            )
        }
    }

    fun setAppForeground(inForeground: Boolean) {
        _snapshot.update { it.copy(isAppInForeground = inForeground) }
    }

    fun setFloatingHudEnabled(enabled: Boolean) {
        _snapshot.update { it.copy(floatingHudEnabled = enabled) }
    }

    fun setOverlayHidden(hidden: Boolean) {
        _snapshot.update { it.copy(overlayHiddenUntilNotificationTap = hidden) }
    }

    fun dispatchAction(action: FocusRemoteAction) {
        if (action is FocusRemoteAction.HideOverlayBubble) {
            setOverlayHidden(true)
        } else if (action is FocusRemoteAction.ShowOverlayBubble) {
            setOverlayHidden(false)
        }
        _actions.tryEmit(action)
    }
}
