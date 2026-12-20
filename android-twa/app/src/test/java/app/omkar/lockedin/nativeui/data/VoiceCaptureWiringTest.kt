package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCaptureWiringTest {

    @Test
    fun formatFileNameUsesM4aExtension() {
        assertEquals("voice_1700000000000.m4a", VoiceCaptureHelper.formatFileName(1700000000000L))
    }

    @Test
    fun permissionDeniedReturnsRationaleWithoutSaving() {
        val outcome = VoiceCaptureLogic.resolveCapture(
            hasPermission = false,
            transcript = "ignored",
            audioPath = "/tmp/a.m4a"
        )
        assertFalse(outcome.saved)
        assertEquals(VoiceCaptureLogic.PERMISSION_RATIONALE, outcome.message)
    }

    @Test
    fun transcriptionFailureFallsBackToPlaceholderWithAudioPath() {
        val outcome = VoiceCaptureLogic.resolveCapture(
            hasPermission = true,
            transcript = "   ",
            audioPath = "/files/voice_notes/voice_1.m4a"
        )
        assertTrue(outcome.saved)
        assertEquals(VoiceCaptureLogic.FALLBACK_TRANSCRIPT, outcome.note)
        assertEquals("/files/voice_notes/voice_1.m4a", outcome.audioPath)
        assertEquals(VoiceCaptureLogic.TOAST_SAVED, outcome.message)
    }
}
