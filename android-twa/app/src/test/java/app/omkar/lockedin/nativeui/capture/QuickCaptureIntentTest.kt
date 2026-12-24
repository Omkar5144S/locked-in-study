package app.omkar.lockedin.nativeui.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickCaptureIntentTest {

    @Test
    fun extractsPlainTextFromActionSend() {
        val result = QuickCaptureLogic.extractSharedText(
            action = "android.intent.action.SEND",
            mimeType = "text/plain",
            sharedText = "  Derive Bernoulli equation  "
        )
        assertEquals("Derive Bernoulli equation", result)
    }

    @Test
    fun rejectsNonSendOrNonTextOrBlank() {
        assertNull(QuickCaptureLogic.extractSharedText("android.intent.action.VIEW", "text/plain", "hi"))
        assertNull(QuickCaptureLogic.extractSharedText("android.intent.action.SEND", "image/png", "hi"))
        assertNull(QuickCaptureLogic.extractSharedText("android.intent.action.SEND", "text/plain", "   "))
    }

    @Test
    fun confirmMessagesMatchBothModes() {
        assertEquals("Sent to Sensei", QuickCaptureLogic.confirmMessage(QuickCaptureMode.DOUBT_SENSEI))
        assertEquals("Saved to revision tasks", QuickCaptureLogic.confirmMessage(QuickCaptureMode.TASK_REVISION))
    }
}
