package app.omkar.lockedin.nativeui.data

/**
 * Milestone E10: Voice-to-Note — 5s capture into the Error Bank (`FlaggedMistakeEntry`).
 */
object VoiceCaptureLogic {
    const val MAX_DURATION_MS = 5_000L
    const val FALLBACK_TRANSCRIPT = "[Voice note — tap to review]"
    const val TOAST_SAVED = "Saved to mistake log"
    const val PERMISSION_RATIONALE = "Microphone access is needed to record a 5-second voice mistake note."

    data class CaptureOutcome(
        val saved: Boolean,
        val note: String,
        val audioPath: String?,
        val errorClass: MistakeErrorClass,
        val message: String
    )

    fun resolveCapture(
        hasPermission: Boolean,
        transcript: String?,
        audioPath: String?
    ): CaptureOutcome {
        if (!hasPermission) {
            return CaptureOutcome(
                saved = false,
                note = "",
                audioPath = null,
                errorClass = MistakeErrorClass.CONCEPT,
                message = PERMISSION_RATIONALE
            )
        }
        val cleanTranscript = transcript?.trim()?.takeIf { it.isNotEmpty() }
        val note = cleanTranscript ?: FALLBACK_TRANSCRIPT
        return CaptureOutcome(
            saved = true,
            note = note,
            audioPath = audioPath,
            errorClass = inferErrorClass(note),
            message = TOAST_SAVED
        )
    }

    fun inferErrorClass(text: String): MistakeErrorClass {
        val lower = text.lowercase()
        return when {
            lower.contains("sign") || lower.contains("silly") || lower.contains("typo") || lower.contains("arithmetic") -> MistakeErrorClass.SILLY_MISTAKE
            lower.contains("formula") || lower.contains("equation") -> MistakeErrorClass.FORGOT_FORMULA
            lower.contains("time") || lower.contains("slow") -> MistakeErrorClass.TIME_PRESSURE
            else -> MistakeErrorClass.CONCEPT
        }
    }
}
