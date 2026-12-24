package app.omkar.lockedin.nativeui.capture

/**
 * Pure intent parsing and mode selection for Quick Capture (ACTION_SEND text/plain).
 */
enum class QuickCaptureMode(val label: String) {
    DOUBT_SENSEI("Doubt → Sensei"),
    TASK_REVISION("Task → Revision")
}

data class QuickCapturePayload(
    val text: String,
    val mode: QuickCaptureMode = QuickCaptureMode.DOUBT_SENSEI
)

object QuickCaptureLogic {
    const val MAX_CAPTURE_CHARS = 2000

    fun extractSharedText(
        action: String?,
        mimeType: String?,
        sharedText: String?
    ): String? {
        if (action != "android.intent.action.SEND") return null
        if (mimeType == null || !mimeType.startsWith("text/")) return null
        val trimmed = sharedText?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return trimmed.take(MAX_CAPTURE_CHARS)
    }

    fun confirmMessage(mode: QuickCaptureMode): String = when (mode) {
        QuickCaptureMode.DOUBT_SENSEI -> "Sent to Sensei"
        QuickCaptureMode.TASK_REVISION -> "Saved to revision tasks"
    }
}
