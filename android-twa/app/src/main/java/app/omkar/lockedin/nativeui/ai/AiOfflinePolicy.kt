package app.omkar.lockedin.nativeui.ai

/**
 * Shared offline/error mapping for AI calls. Pure JVM logic: no Android types,
 * so the offline path is unit-testable without a device.
 */
object AiOfflinePolicy {
    const val NEEDS_INTERNET = "Needs internet"
    const val RETRY = "Retry"

    /** HTTP code 0 is AiRestClient's transport-failure sentinel. Null is treated as offline. */
    fun isOffline(response: AiRestResponse?): Boolean =
        response == null || (!response.ok && response.httpCode == 0)

    fun messageFor(response: AiRestResponse?, fallback: String = NEEDS_INTERNET): String =
        if (isOffline(response)) NEEDS_INTERNET
        else response?.errorMessage?.takeIf { it.isNotBlank() } ?: fallback
}
