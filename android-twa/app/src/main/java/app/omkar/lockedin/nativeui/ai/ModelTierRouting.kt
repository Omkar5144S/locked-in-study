package app.omkar.lockedin.nativeui.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

enum class ModelTier(val userLabel: String) {
    CHEAP("Light"),
    FAST("Fast"),
    EFFICIENT("Balanced"),
    CAPABLE("Best quality");

    fun lowerTier(): ModelTier? = when (this) {
        CAPABLE -> EFFICIENT
        EFFICIENT -> FAST
        FAST -> CHEAP
        CHEAP -> null
    }
}

enum class TaskHint {
    CLASSIFY,
    SHORT_REPLY,
    DEFAULT_CHAT,
    COMPLEX_REASONING
}

data class TierModelSpec(
    val model: String,
    val apiVersion: String,
    val maxTokens: Int
)

/**
 * Single source of truth for per-provider, per-tier model config.
 * Future model swaps are one-line edits here.
 */
object ModelTierConfig {

    private val matrix: Map<AiProvider, Map<ModelTier, TierModelSpec>> = mapOf(
        AiProvider.GEMINI to mapOf(
            ModelTier.CHEAP to TierModelSpec("gemini-3.5-flash-lite", "v1beta", 256),
            ModelTier.FAST to TierModelSpec("gemini-3.5-flash-lite", "v1beta", 512),
            ModelTier.EFFICIENT to TierModelSpec("gemini-3.5-flash-lite", "v1beta", 1024),
            ModelTier.CAPABLE to TierModelSpec("gemini-helium", "v1beta", 2048)
        ),
        AiProvider.OPENROUTER to mapOf(
            ModelTier.CHEAP to TierModelSpec("google/gemini-3.5-flash-lite", "v1", 256),
            ModelTier.FAST to TierModelSpec("google/gemini-3.5-flash-lite", "v1", 512),
            ModelTier.EFFICIENT to TierModelSpec("google/gemini-3.5-flash-lite", "v1", 1024),
            ModelTier.CAPABLE to TierModelSpec("google/gemini-helium", "v1", 2048)
        ),
        AiProvider.DEEPSEEK to mapOf(
            ModelTier.CHEAP to TierModelSpec("deepseek-chat", "v1", 256),
            ModelTier.FAST to TierModelSpec("deepseek-chat", "v1", 512),
            ModelTier.EFFICIENT to TierModelSpec("deepseek-chat", "v1", 1024),
            ModelTier.CAPABLE to TierModelSpec("deepseek-reasoner", "v1", 2048)
        ),
        AiProvider.OPENAI to mapOf(
            ModelTier.CHEAP to TierModelSpec("gpt-5.4-mini", "v1", 256),
            ModelTier.FAST to TierModelSpec("gpt-5.4-mini", "v1", 512),
            ModelTier.EFFICIENT to TierModelSpec("gpt-5.4-mini", "v1", 1024),
            ModelTier.CAPABLE to TierModelSpec("gpt-5.4", "v1", 2048)
        ),
        AiProvider.CUSTOM to mapOf(
            ModelTier.CHEAP to TierModelSpec("gpt-5.4-mini", "v1", 256),
            ModelTier.FAST to TierModelSpec("gpt-5.4-mini", "v1", 512),
            ModelTier.EFFICIENT to TierModelSpec("gpt-5.4-mini", "v1", 1024),
            ModelTier.CAPABLE to TierModelSpec("gpt-5.4", "v1", 2048)
        )
    )

    fun specFor(provider: AiProvider, tier: ModelTier): TierModelSpec {
        return matrix[provider]?.get(tier)
            ?: TierModelSpec(provider.defaultModel, if (provider == AiProvider.GEMINI) "v1beta" else "v1", 1024)
    }

    /**
     * Resolves fallback chain starting at [startTier] down through CHEAP.
     */
    fun fallbackChain(startTier: ModelTier): List<ModelTier> {
        val out = mutableListOf<ModelTier>()
        var cur: ModelTier? = startTier
        while (cur != null) {
            out.add(cur)
            cur = cur.lowerTier()
        }
        return out
    }
}

data class TierStatusEntry(
    val provider: AiProvider,
    val tier: ModelTier,
    val ok: Boolean,
    val httpCode: Int = 0,
    val model: String = "",
    val shortError: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

object AiDiagnostics {
    private val tierStatuses = ConcurrentHashMap<String, TierStatusEntry>()

    @Volatile
    var lastTierError: TierStatusEntry? = null
        private set

    private val _invalidKeyBannerVisible = MutableStateFlow(false)
    val invalidKeyBannerVisible: StateFlow<Boolean> = _invalidKeyBannerVisible.asStateFlow()

    private fun key(provider: AiProvider, tier: ModelTier): String = "${provider.id}:${tier.name}"

    fun isInvalidKeyError(httpCode: Int, shortError: String): Boolean {
        if (httpCode == 401) return true
        if (httpCode != 400) return false
        val lower = shortError.lowercase()
        return lower.contains("api_key_invalid") ||
            lower.contains("api key not valid") ||
            lower.contains("invalid api key") ||
            lower.contains("invalid_key") ||
            lower.contains("invalid key")
    }

    fun dismissInvalidKey() {
        _invalidKeyBannerVisible.value = false
    }

    fun clearInvalidKey() {
        _invalidKeyBannerVisible.value = false
    }

    fun recordTierOk(provider: AiProvider, tier: ModelTier, model: String, httpCode: Int = 200) {
        tierStatuses[key(provider, tier)] = TierStatusEntry(
            provider = provider,
            tier = tier,
            ok = true,
            httpCode = httpCode,
            model = model
        )
        _invalidKeyBannerVisible.value = false
    }

    fun recordTierError(
        provider: AiProvider,
        tier: ModelTier,
        model: String,
        httpCode: Int,
        shortError: String
    ) {
        val entry = TierStatusEntry(
            provider = provider,
            tier = tier,
            ok = false,
            httpCode = httpCode,
            model = model,
            shortError = shortError.take(180)
        )
        tierStatuses[key(provider, tier)] = entry
        lastTierError = entry
        if (isInvalidKeyError(httpCode, shortError)) {
            _invalidKeyBannerVisible.value = true
        }
    }

    fun statusesFor(provider: AiProvider): List<TierStatusEntry> =
        ModelTier.entries.mapNotNull { tier -> tierStatuses[key(provider, tier)] }

    fun allStatuses(): List<TierStatusEntry> =
        tierStatuses.values.sortedWith(compareBy({ it.provider.name }, { it.tier.ordinal }))

    fun clear() {
        tierStatuses.clear()
        lastTierError = null
        _invalidKeyBannerVisible.value = false
    }
}
