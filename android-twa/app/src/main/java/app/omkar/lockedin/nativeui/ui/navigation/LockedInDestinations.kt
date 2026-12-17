package app.omkar.lockedin.nativeui.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.ui.graphics.vector.ImageVector
import app.omkar.lockedin.R

enum class LockedInDestination(
    val route: String,
    val label: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
) {
    Focus("focus", "Focus", R.string.nav_focus, Icons.Rounded.Timer),
    Study("study", "Study", R.string.nav_study, Icons.Rounded.School),
    Notes("notes", "Notes", R.string.nav_notes, Icons.Rounded.MenuBook),
    Rooms("rooms", "Rooms", R.string.nav_rooms, Icons.Rounded.Groups),
    Insights("insights", "Insights", R.string.nav_insights, Icons.Rounded.QueryStats)
}

enum class HardwareShortcutAction {
    TOGGLE_FOCUS_TIMER,
    TOGGLE_VIDEO_PLAY_PAUSE,
    SWITCH_TAB,
    SWITCH_SPLIT_PANE,
    OPEN_TIMESTAMP_NOTE,
    OPEN_COMMAND_PALETTE,
    FOCUS_AI_DOUBT_INPUT
}

data class HardwareShortcutResolution(
    val action: HardwareShortcutAction,
    val destinationIndex: Int = -1
)

/**
 * Pure JVM-testable focus-aware hardware keyboard shortcut mapper for tablets & ARM laptops:
 * - Never fires while a text field/IME is focused or a modal/dialog is open.
 * - Space -> Toggle video play/pause in lecture player, or Focus timer otherwise
 * - 1..4 -> Switch Split View panes in lecture player, or 1..5 main destinations at shell level
 * - Alt+1..5 -> Switch across the 5 main destinations
 * - N -> Open/add timestamp note (auto-pauses lecture) or jump to Notes
 * - Ctrl+K -> Open the global search / command palette
 * - Ctrl+Shift+K -> Jump to Study -> AI Tutor and focus doubt input
 */
object HardwareShortcutLogic {
    fun resolve(
        keyDigit: Int? = null,
        isSpace: Boolean = false,
        isKeyK: Boolean = false,
        isKeyN: Boolean = false,
        isCtrlPressed: Boolean = false,
        isAltPressed: Boolean = false,
        isShiftPressed: Boolean = false,
        isTextFieldFocused: Boolean = false,
        isDialogOpen: Boolean = false,
        isVideoPlayerActive: Boolean = false
    ): HardwareShortcutResolution? {
        if (isTextFieldFocused || isDialogOpen) return null
        return when {
            isCtrlPressed && !isAltPressed && isShiftPressed && isKeyK ->
                HardwareShortcutResolution(
                    HardwareShortcutAction.FOCUS_AI_DOUBT_INPUT,
                    LockedInDestination.Study.ordinal
                )
            isCtrlPressed && !isAltPressed && !isShiftPressed && isKeyK ->
                HardwareShortcutResolution(HardwareShortcutAction.OPEN_COMMAND_PALETTE)
            !isCtrlPressed && !isAltPressed && !isShiftPressed && isKeyN ->
                HardwareShortcutResolution(HardwareShortcutAction.OPEN_TIMESTAMP_NOTE)
            isAltPressed && !isCtrlPressed && keyDigit != null && keyDigit in 1..LockedInDestination.entries.size ->
                HardwareShortcutResolution(HardwareShortcutAction.SWITCH_TAB, keyDigit - 1)
            !isCtrlPressed && !isAltPressed && !isShiftPressed && keyDigit != null -> {
                when {
                    isVideoPlayerActive && keyDigit in 1..4 ->
                        HardwareShortcutResolution(HardwareShortcutAction.SWITCH_SPLIT_PANE, keyDigit - 1)
                    keyDigit in 1..LockedInDestination.entries.size ->
                        HardwareShortcutResolution(HardwareShortcutAction.SWITCH_TAB, keyDigit - 1)
                    else -> null
                }
            }
            !isCtrlPressed && !isAltPressed && isSpace ->
                HardwareShortcutResolution(
                    if (isVideoPlayerActive) {
                        HardwareShortcutAction.TOGGLE_VIDEO_PLAY_PAUSE
                    } else {
                        HardwareShortcutAction.TOGGLE_FOCUS_TIMER
                    }
                )
            else -> null
        }
    }
}
