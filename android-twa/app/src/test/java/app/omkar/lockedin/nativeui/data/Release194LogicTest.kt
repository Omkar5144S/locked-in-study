package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.audio.SoundThrottle
import app.omkar.lockedin.nativeui.ui.profile.AuthStateMachine
import app.omkar.lockedin.nativeui.ui.profile.AuthUiPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Release194LogicTest {

    @Test
    fun authStateMachineSuccessClosesSheetAndFailureKeepsItOpen() {
        val working = AuthStateMachine.startWorking()
        assertEquals(AuthUiPhase.WORKING, working)
        assertFalse(AuthStateMachine.shouldCloseSheet(working))

        val success = AuthStateMachine.onResult(success = true)
        assertEquals(AuthUiPhase.SUCCESS, success)
        assertTrue(AuthStateMachine.shouldCloseSheet(success))

        val failure = AuthStateMachine.onResult(success = false)
        assertEquals(AuthUiPhase.FAILURE, failure)
        assertFalse(AuthStateMachine.shouldCloseSheet(failure))
    }

    @Test
    fun soundThrottleBlocksSecondCallWithin200MsAndAllowsAfter() {
        assertTrue(SoundThrottle.shouldPlay(lastPlayedAtMs = 0L, nowMs = 1000L))
        assertFalse(SoundThrottle.shouldPlay(lastPlayedAtMs = 1000L, nowMs = 1150L))
        assertFalse(SoundThrottle.shouldPlay(lastPlayedAtMs = 1000L, nowMs = 1199L))
        assertTrue(SoundThrottle.shouldPlay(lastPlayedAtMs = 1000L, nowMs = 1200L))
    }
}
