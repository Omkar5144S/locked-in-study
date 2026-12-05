package app.omkar.lockedin.nativeui.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

enum class AiProvider(
    val id: String,
    val displayName: String,
    val shortName: String,
    val defaultModel: String,
    val suggestedModels: List<String>
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini (AI Studio)",
        shortName = "Gemini",
        defaultModel = "gemini-2.5-flash",
        suggestedModels = listOf("gemini-2.5-flash", "gemini-2.5-pro")
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        shortName = "OpenRouter",
        defaultModel = "deepseek/deepseek-r1",
        suggestedModels = listOf("deepseek/deepseek-r1", "google/gemini-2.5-flash", "openai/gpt-4o-mini")
    ),
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        shortName = "DeepSeek",
        defaultModel = "deepseek-chat",
        suggestedModels = listOf("deepseek-chat", "deepseek-reasoner")
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        shortName = "OpenAI",
        defaultModel = "gpt-4o-mini",
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "o3-mini")
    );

    companion object {
        fun fromId(id: String?): AiProvider {
            return entries.firstOrNull { it.id == id } ?: GEMINI
        }
    }
}

data class ByokConfig(
    val provider: AiProvider = AiProvider.GEMINI,
    val apiKey: String = "",
    val model: String = AiProvider.GEMINI.defaultModel,
    val isEncrypted: Boolean = true
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && model.isNotBlank()
}

object ByokVault {
    private const val ENCRYPTED_PREFS_NAME = "lockedin_byok_encrypted_vault"
    private const val FALLBACK_PREFS_NAME = "lockedin_byok_fallback_vault"
    private const val KEY_ACTIVE_PROVIDER = "active_provider"
    private const val KEY_API_PREFIX = "api_key_"
    private const val KEY_MODEL_PREFIX = "model_"

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    @Volatile
    private var encryptedBacking: Boolean = true

    private fun prefs(context: Context): SharedPreferences {
        cachedPrefs?.let { return it }
        synchronized(this) {
            cachedPrefs?.let { return it }
            val appCtx = context.applicationContext
            val created = try {
                val masterKey = MasterKey.Builder(appCtx)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                encryptedBacking = true
                EncryptedSharedPreferences.create(
                    appCtx,
                    ENCRYPTED_PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (_: Exception) {
                encryptedBacking = false
                appCtx.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
            }
            cachedPrefs = created
            return created
        }
    }

    fun getConfig(context: Context): ByokConfig {
        val p = prefs(context)
        val provider = AiProvider.fromId(p.getString(KEY_ACTIVE_PROVIDER, AiProvider.GEMINI.id))
        val key = p.getString("$KEY_API_PREFIX${provider.id}", "")?.trim() ?: ""
        val model = p.getString("$KEY_MODEL_PREFIX${provider.id}", provider.defaultModel)
            ?.trim()
            ?.ifBlank { provider.defaultModel }
            ?: provider.defaultModel
        return ByokConfig(
            provider = provider,
            apiKey = key,
            model = model,
            isEncrypted = encryptedBacking
        )
    }

    fun getConfigForProvider(context: Context, provider: AiProvider): ByokConfig {
        val p = prefs(context)
        val key = p.getString("$KEY_API_PREFIX${provider.id}", "")?.trim() ?: ""
        val model = p.getString("$KEY_MODEL_PREFIX${provider.id}", provider.defaultModel)
            ?.trim()
            ?.ifBlank { provider.defaultModel }
            ?: provider.defaultModel
        return ByokConfig(
            provider = provider,
            apiKey = key,
            model = model,
            isEncrypted = encryptedBacking
        )
    }

    fun saveConfig(context: Context, provider: AiProvider, apiKey: String, model: String) {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().ifBlank { provider.defaultModel }
        prefs(context).edit()
            .putString(KEY_ACTIVE_PROVIDER, provider.id)
            .putString("$KEY_API_PREFIX${provider.id}", cleanKey)
            .putString("$KEY_MODEL_PREFIX${provider.id}", cleanModel)
            .apply()
    }

    fun clearKey(context: Context, provider: AiProvider) {
        prefs(context).edit()
            .remove("$KEY_API_PREFIX${provider.id}")
            .apply()
    }
}
