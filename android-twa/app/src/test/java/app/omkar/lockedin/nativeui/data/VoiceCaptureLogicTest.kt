package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCaptureLogicTest {

    @Test
    fun savesTranscriptWithInferredErrorClass() {
        val outcome = VoiceCaptureLogic.resolveCapture(
            hasPermission = true,
            transcript = "Forgot formula for torque",
            audioPath = "/files/voice_notes/1.m4a"
        )
        assertTrue(outcome.saved)
        assertEquals("Forgot formula for torque", outcome.note)
        assertEquals("/files/voice_notes/1.m4a", outcome.audioPath)
        assertEquals(MistakeErrorClass.FORGOT_FORMULA, outcome.errorClass)
        assertEquals(VoiceCaptureLogic.TOAST_SAVED, outcome.message)
    }

    @Test
    fun permissionDeniedReturnsRationaleWithoutSaving() {
        val outcome = VoiceCaptureLogic.resolveCapture(
            hasPermission = false,
            transcript = "ignored",
            audioPath = null
        )
        assertFalse(outcome.saved)
        assertTrue(outcome.message.contains("Microphone"))
    }

    @Test
    fun transcriptionFailureSavesAudioOnlyWithFallbackNote() {
        val outcome = VoiceCaptureLogic.resolveCapture(
            hasPermission = true,
            transcript = "  ",
            audioPath = "/files/voice_notes/2.m4a"
        )
        assertTrue(outcome.saved)
        assertEquals(VoiceCaptureLogic.FALLBACK_TRANSCRIPT, outcome.note)
        assertEquals("/files/voice_notes/2.m4a", outcome.audioPath)
    }
}
