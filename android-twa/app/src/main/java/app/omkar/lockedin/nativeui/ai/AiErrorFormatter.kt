package app.omkar.lockedin.nativeui.ai

/**
 * M8: Consistent user-facing error handling for all Sensei AI actions.
 */
object AiErrorFormatter {
    const val EMPTY_PROMPT = "Ask a question first"
    const val NETWORK_FAIL = "Connection failed. Retry?"
    const val TRUNCATED_SUFFIX = "\n\n[truncated]"

    fun validatePrompt(prompt: String): String? =
        if (prompt.trim().isEmpty()) EMPTY_PROMPT else null

    fun formatHttpError(code: Int, rawBody: String = "", retryAfterSeconds: Int? = null): String = when {
        code == 0 -> NETWORK_FAIL
        code == 429 -> {
            val waitSec = retryAfterSeconds?.takeIf { it > 0 } ?: extractRetryAfterSeconds(rawBody) ?: 15
            "Slow down — try again in ${waitSec}s"
        }
        code in 500..599 -> NETWORK_FAIL
        else -> {
            val trimmed = rawBody.trim().take(120)
            if (trimmed.isNotBlank()) "Error ($code): $trimmed" else NETWORK_FAIL
        }
    }

    fun applyTruncationNotice(text: String, finishReason: String?): String {
        val truncated = finishReason.equals("MAX_TOKENS", ignoreCase = true) ||
            finishReason.equals("length", ignoreCase = true)
        return if (truncated && !text.endsWith("[truncated]")) {
            text.trimEnd() + TRUNCATED_SUFFIX
        } else {
            text
        }
    }

    fun fallbackPlainTextOnJsonError(raw: String): String =
        raw.replace("```json", "")
            .replace("```", "")
            .trim()

    private val RETRY_SECONDS_REGEX = Regex("""(\d+)\s*s""", RegexOption.IGNORE_CASE)

    private fun extractRetryAfterSeconds(body: String): Int? =
        RETRY_SECONDS_REGEX.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()
}
