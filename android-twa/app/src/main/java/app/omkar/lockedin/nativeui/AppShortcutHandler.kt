package app.omkar.lockedin.nativeui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import app.omkar.lockedin.core.model.AdaptiveShellResolver
import app.omkar.lockedin.core.model.CopilotShortcutAction
import app.omkar.lockedin.nativeui.ui.ai.SplitTab
import app.omkar.lockedin.nativeui.ui.navigation.HardwareShortcutAction
import app.omkar.lockedin.nativeui.ui.navigation.HardwareShortcutLogic
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination

internal object AppShortcutHandler {
    fun handleKeyEvent(
        keyEvent: KeyEvent,
        currentDestination: LockedInDestination,
        isTextFieldFocused: Boolean,
        isDialogOpen: Boolean,
        isVideoPlayerActive: Boolean,
        isCopilotOpen: Boolean,
        onUndoStroke: () -> Unit,
        onRedoStroke: () -> Unit,
        onToggleCopilot: () -> Unit,
        onDismissCopilot: () -> Unit,
        onOpenCommandPalette: () -> Unit,
        onFocusAiDoubt: () -> Unit,
        onSwitchDestination: (LockedInDestination) -> Unit,
        onSwitchSplitTab: (SplitTab) -> Unit,
        onToggleVideoPlayPause: () -> Unit,
        onOpenTimestampNote: () -> Unit,
        onToggleFocusTimer: () -> Unit
    ): Boolean {
        if (keyEvent.type != KeyEventType.KeyDown) return false

        if (keyEvent.isCtrlPressed && keyEvent.key == Key.Z && keyEvent.isShiftPressed) {
            return if (currentDestination == LockedInDestination.Notes) {
                onRedoStroke()
                true
            } else {
                false
            }
        }
        if (keyEvent.isCtrlPressed && keyEvent.key == Key.Z) {
            return if (currentDestination == LockedInDestination.Notes) {
                onUndoStroke()
                true
            } else {
                false
            }
        }
        if (keyEvent.isCtrlPressed && keyEvent.key == Key.Y) {
            return if (currentDestination == LockedInDestination.Notes) {
                onRedoStroke()
                true
            } else {
                false
            }
        }

        val copilotAction = AdaptiveShellResolver.resolveCopilotShortcut(
            isCtrlPressed = keyEvent.isCtrlPressed,
            isShiftPressed = keyEvent.isShiftPressed,
            isAltPressed = keyEvent.isAltPressed,
            isSlashOrQuestionKey = keyEvent.key == Key.Slash,
            isKeyA = keyEvent.key == Key.A,
            isEscape = keyEvent.key == Key.Escape,
            isCopilotOpen = isCopilotOpen,
            isTextFieldFocused = isTextFieldFocused
        )
        when (copilotAction) {
            CopilotShortcutAction.TOGGLE_COPILOT_OVERLAY -> {
                onToggleCopilot()
                return true
            }
            CopilotShortcutAction.DISMISS_COPILOT_OVERLAY -> {
                onDismissCopilot()
                return true
            }
            null -> Unit
        }

        val digit = when (keyEvent.key) {
            Key.One -> 1
            Key.Two -> 2
            Key.Three -> 3
            Key.Four -> 4
            Key.Five -> 5
            else -> null
        }
        val resolved = HardwareShortcutLogic.resolve(
            keyDigit = digit,
            isSpace = keyEvent.key == Key.Spacebar,
            isKeyK = keyEvent.key == Key.K,
            isKeyN = keyEvent.key == Key.N,
            isCtrlPressed = keyEvent.isCtrlPressed,
            isAltPressed = keyEvent.isAltPressed,
            isShiftPressed = keyEvent.isShiftPressed,
            isTextFieldFocused = isTextFieldFocused,
            isDialogOpen = isDialogOpen,
            isVideoPlayerActive = isVideoPlayerActive
        )
        return when (resolved?.action) {
            HardwareShortcutAction.OPEN_COMMAND_PALETTE -> {
                onOpenCommandPalette()
                true
            }
            HardwareShortcutAction.FOCUS_AI_DOUBT_INPUT -> {
                onFocusAiDoubt()
                true
            }
            HardwareShortcutAction.SWITCH_TAB -> {
                LockedInDestination.entries.getOrNull(resolved.destinationIndex)?.let(onSwitchDestination)
                true
            }
            HardwareShortcutAction.SWITCH_SPLIT_PANE -> {
                SplitTab.entries.getOrNull(resolved.destinationIndex)?.let(onSwitchSplitTab)
                true
            }
            HardwareShortcutAction.TOGGLE_VIDEO_PLAY_PAUSE -> {
                onToggleVideoPlayPause()
                true
            }
            HardwareShortcutAction.OPEN_TIMESTAMP_NOTE -> {
                onOpenTimestampNote()
                true
            }
            HardwareShortcutAction.TOGGLE_FOCUS_TIMER -> {
                onToggleFocusTimer()
                true
            }
            null -> false
        }
    }
}
