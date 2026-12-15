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
    SWITCH_TAB,
    FOCUS_AI_DOUBT_INPUT
}

data class HardwareShortcutResolution(
    val action: HardwareShortcutAction,
    val destinationIndex: Int = -1
)

/**
 * Pure JVM-testable hardware keyboard shortcut mapper for tablets & ARM laptops:
 * - Space -> Toggle Focus timer
 * - Alt+1..5 -> Switch across the 5 main destinations
 * - Ctrl+K -> Jump to Study -> AI Tutor and focus doubt input
 */
object HardwareShortcutLogic {
    fun resolve(
        keyDigit: Int? = null,
        isSpace: Boolean = false,
        isKeyK: Boolean = false,
        isCtrlPressed: Boolean = false,
        isAltPressed: Boolean = false,
        isShiftPressed: Boolean = false
    ): HardwareShortcutResolution? = when {
        isCtrlPressed && !isAltPressed && !isShiftPressed && isKeyK ->
            HardwareShortcutResolution(HardwareShortcutAction.FOCUS_AI_DOUBT_INPUT, LockedInDestination.Study.ordinal)
        isAltPressed && !isCtrlPressed && keyDigit != null && keyDigit in 1..LockedInDestination.entries.size ->
            HardwareShortcutResolution(HardwareShortcutAction.SWITCH_TAB, keyDigit - 1)
        !isCtrlPressed && !isAltPressed && isSpace ->
            HardwareShortcutResolution(HardwareShortcutAction.TOGGLE_FOCUS_TIMER)
        else -> null
    }
}
