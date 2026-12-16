package app.omkar.lockedin.nativeui.ai

/**
 * Shared sealed UI state for all dynamic AI Guide & Tutor surfaces.
 * Enforces honest Unconfigured / Offline / Generating / Ready / Error states.
 */
sealed interface AiUiState<out T> {
    data object Unconfigured : AiUiState<Nothing>
    data class Offline<out T>(
        val cached: T? = null,
        val message: String = AiOfflinePolicy.NEEDS_INTERNET
    ) : AiUiState<T>
    data class Generating<out T>(
        val cached: T? = null,
        val status: String = "Generating with Gemini..."
    ) : AiUiState<T>
    data class Ready<out T>(
        val data: T,
        val fromCache: Boolean = false
    ) : AiUiState<T>
    data class Error<out T>(
        val message: String,
        val cached: T? = null
    ) : AiUiState<T>
}

object AiUiStateLogic {
    fun <T> resolveInitial(hasKey: Boolean, cached: T?): AiUiState<T> = when {
        cached != null -> AiUiState.Ready(data = cached, fromCache = true)
        !hasKey -> AiUiState.Unconfigured
        else -> AiUiState.Offline(cached = null, message = "Tap Generate to build with AI.")
    }

    fun <T> onStartGenerating(current: AiUiState<T>, status: String = "Generating with Gemini..."): AiUiState<T> {
        val cached = extractCached(current)
        return AiUiState.Generating(cached = cached, status = status)
    }

    fun <T> onSuccess(data: T): AiUiState<T> = AiUiState.Ready(data = data, fromCache = false)

    fun <T> onFailure(current: AiUiState<T>, response: AiRestResponse?, fallbackMessage: String): AiUiState<T> {
        val cached = extractCached(current)
        return if (AiOfflinePolicy.isOffline(response)) {
            AiUiState.Offline(cached = cached, message = AiOfflinePolicy.NEEDS_INTERNET)
        } else {
            AiUiState.Error(
                message = AiOfflinePolicy.messageFor(response, fallbackMessage),
                cached = cached
            )
        }
    }

    fun <T> extractCached(state: AiUiState<T>): T? = when (state) {
        is AiUiState.Ready -> state.data
        is AiUiState.Offline -> state.cached
        is AiUiState.Generating -> state.cached
        is AiUiState.Error -> state.cached
        AiUiState.Unconfigured -> null
    }
}
