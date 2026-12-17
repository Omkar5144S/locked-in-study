package app.omkar.lockedin.nativeui.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HardwareShortcutGuardTest {

    @Test
    fun neverFiresWhenTextFieldFocusedOrDialogOpen() {
        assertNull(
            HardwareShortcutLogic.resolve(
                isSpace = true,
                isTextFieldFocused = true
            )
        )
        assertNull(
            HardwareShortcutLogic.resolve(
                keyDigit = 2,
                isTextFieldFocused = true
            )
        )
        assertNull(
            HardwareShortcutLogic.resolve(
                isKeyN = true,
                isTextFieldFocused = true
            )
        )
        assertNull(
            HardwareShortcutLogic.resolve(
                isSpace = true,
                isDialogOpen = true
            )
        )
        assertNull(
            HardwareShortcutLogic.resolve(
                isKeyN = true,
                isDialogOpen = true
            )
        )
    }

    @Test
    fun spaceTogglesVideoInPlayerAndFocusTimerOnShell() {
        val shellSpace = HardwareShortcutLogic.resolve(isSpace = true, isVideoPlayerActive = false)
        assertEquals(HardwareShortcutAction.TOGGLE_FOCUS_TIMER, shellSpace?.action)

        val videoSpace = HardwareShortcutLogic.resolve(isSpace = true, isVideoPlayerActive = true)
        assertEquals(HardwareShortcutAction.TOGGLE_VIDEO_PLAY_PAUSE, videoSpace?.action)
    }

    @Test
    fun digitsSwitchSplitPanesInVideoAndTabsOnShell() {
        val splitTwo = HardwareShortcutLogic.resolve(keyDigit = 2, isVideoPlayerActive = true)
        assertEquals(HardwareShortcutAction.SWITCH_SPLIT_PANE, splitTwo?.action)
        assertEquals(1, splitTwo?.destinationIndex)

        val shellFour = HardwareShortcutLogic.resolve(keyDigit = 4, isVideoPlayerActive = false)
        assertEquals(HardwareShortcutAction.SWITCH_TAB, shellFour?.action)
        assertEquals(3, shellFour?.destinationIndex)

        val altThree = HardwareShortcutLogic.resolve(
            keyDigit = 3,
            isAltPressed = true,
            isVideoPlayerActive = true
        )
        assertEquals(HardwareShortcutAction.SWITCH_TAB, altThree?.action)
        assertEquals(2, altThree?.destinationIndex)
    }

    @Test
    fun nOpensTimestampNoteAndCtrlKOpensPalette() {
        val nAction = HardwareShortcutLogic.resolve(isKeyN = true)
        assertEquals(HardwareShortcutAction.OPEN_TIMESTAMP_NOTE, nAction?.action)

        val ctrlK = HardwareShortcutLogic.resolve(isKeyK = true, isCtrlPressed = true)
        assertEquals(HardwareShortcutAction.OPEN_COMMAND_PALETTE, ctrlK?.action)

        val ctrlShiftK = HardwareShortcutLogic.resolve(
            isKeyK = true,
            isCtrlPressed = true,
            isShiftPressed = true
        )
        assertEquals(HardwareShortcutAction.FOCUS_AI_DOUBT_INPUT, ctrlShiftK?.action)
        assertEquals(LockedInDestination.Study.ordinal, ctrlShiftK?.destinationIndex)

        val blocked = HardwareShortcutLogic.resolve(
            isKeyK = true,
            isCtrlPressed = true,
            isTextFieldFocused = true
        )
        assertNull(blocked)
    }
}
