package app.omkar.lockedin.nativeui.ai

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.core.content.edit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ByokEncryptionUnavailableException(
    message: String = "Encrypted storage unavailable — key not saved",
    cause: Throwable? = null
) : IllegalStateException(message, cause)

enum class AiProvider(
    val id: String,
    val displayName: String,
    val shortName: String,
    val defaultModel: String,
    val suggestedModels: List<String>
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini",
        shortName = "Gemini",
        defaultModel = "gemini-2.5-flash",
        suggestedModels = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        shortName = "OpenRouter",
        defaultModel = "anthropic/claude-sonnet-4.6",
        suggestedModels = listOf("anthropic/claude-sonnet-4.6", "google/gemini-3.1-pro-preview", "deepseek/deepseek-reasoner")
    ),
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        shortName = "DeepSeek",
        defaultModel = "deepseek-reasoner",
        suggestedModels = listOf("deepseek-chat", "deepseek-reasoner")
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        shortName = "OpenAI",
        defaultModel = "gpt-5.4-mini",
        suggestedModels = listOf("gpt-5.4", "gpt-5.4-mini", "o3", "gpt-4.1")
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom (OpenAI)",
        shortName = "Custom",
        defaultModel = "gpt-5.4-mini",
        suggestedModels = listOf("gpt-5.4", "gpt-5.4-mini", "o3", "gpt-4.1")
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
    val baseUrl: String = "",
    val isEncrypted: Boolean = true
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && model.isNotBlank() &&
            (provider != AiProvider.CUSTOM || baseUrl.isNotBlank())
}

object ByokVault {
    private const val TAG = "ByokVault"
    private const val ENCRYPTED_PREFS_NAME = "lockedin_byok_encrypted_vault"
    internal const val FALLBACK_PREFS_NAME = "lockedin_byok_fallback_vault"
    private const val KEY_ACTIVE_PROVIDER = "active_provider"
    private const val KEY_API_PREFIX = "api_key_"
    private const val KEY_MODEL_PREFIX = "model_"
    private const val KEY_BASE_URL_PREFIX = "base_url_"

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    @Volatile
    private var encryptedBacking: Boolean = true

    @Volatile
    private var legacyPlaintextDetected: Boolean = false

    private val cachedConfigRef = AtomicReference<ByokConfig?>(null)
    private val _configFlow = MutableStateFlow<ByokConfig?>(null)
    /** Observable cached BYOK configuration loaded off the main thread. */
    val configFlow: StateFlow<ByokConfig?> = _configFlow.asStateFlow()
    private val preloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    @Volatile
    internal var encryptedPrefsFactory: (Context) -> SharedPreferences = { appCtx ->
        val masterKey = MasterKey.Builder(appCtx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appCtx,
            ENCRYPTED_PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    @Volatile
    internal var fallbackPrefsFactory: (Context) -> SharedPreferences = { appCtx ->
        appCtx.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
    }

    internal fun resetForTest() {
        cachedPrefs = null
        encryptedBacking = true
        legacyPlaintextDetected = false
        cachedConfigRef.set(null)
        _configFlow.value = null
        ioDispatcher = Dispatchers.IO
    }

    /** Returns the last loaded BYOK config without touching EncryptedSharedPreferences. */
    fun cachedConfig(): ByokConfig? = cachedConfigRef.get()

    /** Loads BYOK config off the main thread and updates [configFlow] and in-memory cache. */
    suspend fun getConfigAsync(context: Context): ByokConfig = withContext(ioDispatcher) {
        val cfg = getConfig(context.applicationContext)
        cachedConfigRef.set(cfg)
        _configFlow.value = cfg
        cfg
    }

    /** Cold-start preload triggered from Application.onCreate on a background IO thread. */
    fun preloadAsync(context: Context) {
        val appCtx = context.applicationContext
        preloadScope.launch(ioDispatcher) {
            runCatching { getConfigAsync(appCtx) }
        }
    }

    fun isLegacyPlaintextPresent(): Boolean = legacyPlaintextDetected

    fun hasUnencryptedLegacyKey(context: Context): Boolean {
        if (legacyPlaintextDetected) return true
        val fallback = runCatching { fallbackPrefsFactory(context.applicationContext) }.getOrNull()
            ?: return false
        return fallback.all.keys.any { it.startsWith(KEY_API_PREFIX) }
    }

    /** Manually retries migrating legacy plaintext keys to EncryptedSharedPreferences. */
    fun retryLegacyMigration(context: Context): Boolean {
        val appCtx = context.applicationContext
        val encrypted = try {
            encryptedPrefsFactory(appCtx)
        } catch (e: Exception) {
            encryptedBacking = false
            legacyPlaintextDetected = runCatching {
                fallbackPrefsFactory(appCtx).all.keys.any { it.startsWith(KEY_API_PREFIX) }
            }.getOrDefault(legacyPlaintextDetected)
            logWarn("Retry migration failed: encrypted storage unavailable", e)
            return false
        }
        synchronized(this) {
            migrateLegacyFallbackIfPresent(appCtx, encrypted)
            cachedPrefs = encrypted
        }
        return !hasUnencryptedLegacyKey(appCtx)
    }

    private fun logWarn(msg: String, t: Throwable? = null) {
        runCatching {
            if (t != null) Log.w(TAG, msg, t) else Log.w(TAG, msg)
        }
    }

    private fun migrateLegacyFallbackIfPresent(appCtx: Context, encrypted: SharedPreferences) {
        val fallback = try {
            fallbackPrefsFactory(appCtx)
        } catch (_: Exception) {
            return
        }
        val legacyEntries = try {
            fallback.all
        } catch (_: Exception) {
            return
        }
        if (legacyEntries.isEmpty()) {
            legacyPlaintextDetected = false
            return
        }
        try {
            val editor = encrypted.edit()
            for ((k, v) in legacyEntries) {
                if (v is String) {
                    editor.putString(k, v)
                }
            }
            val committed = editor.commit()
            if (!committed) {
                legacyPlaintextDetected = true
                encryptedBacking = false
                logWarn("Legacy BYOK migration commit returned false; keeping plaintext fallback")
                return
            }
            fallback.edit().clear().commit()
            legacyPlaintextDetected = false
            encryptedBacking = true
        } catch (e: Exception) {
            legacyPlaintextDetected = true
            encryptedBacking = false
            logWarn("Legacy BYOK migration failed; keeping plaintext fallback", e)
        }
    }

    private fun encryptedPrefs(context: Context): SharedPreferences {
        cachedPrefs?.let { return it }
        synchronized(this) {
            cachedPrefs?.let { return it }
            val appCtx = context.applicationContext
            val created = try {
                encryptedPrefsFactory(appCtx)
            } catch (e: Exception) {
                encryptedBacking = false
                val hasLegacy = runCatching { fallbackPrefsFactory(appCtx).all.isNotEmpty() }.getOrDefault(false)
                if (hasLegacy) {
                    legacyPlaintextDetected = true
                }
                logWarn("EncryptedSharedPreferences unavailable", e)
                throw ByokEncryptionUnavailableException(cause = e)
            }
            encryptedBacking = true
            migrateLegacyFallbackIfPresent(appCtx, created)
            cachedPrefs = created
            return created
        }
    }

    private fun readablePrefs(context: Context): SharedPreferences? {
        return try {
            encryptedPrefs(context)
        } catch (_: ByokEncryptionUnavailableException) {
            val appCtx = context.applicationContext
            val fallback = runCatching { fallbackPrefsFactory(appCtx) }.getOrNull()
            if (fallback != null && fallback.all.isNotEmpty()) {
                legacyPlaintextDetected = true
                encryptedBacking = false
                fallback
            } else {
                null
            }
        }
    }

    fun getConfig(context: Context): ByokConfig {
        val p = readablePrefs(context) ?: return ByokConfig(isEncrypted = false)
        val provider = AiProvider.fromId(p.getString(KEY_ACTIVE_PROVIDER, AiProvider.GEMINI.id))
        return getConfigForProvider(context, provider)
    }

    fun getConfigForProvider(context: Context, provider: AiProvider): ByokConfig {
        val p = readablePrefs(context) ?: return ByokConfig(provider = provider, isEncrypted = false)
        val key = p.getString("$KEY_API_PREFIX${provider.id}", "")?.trim() ?: ""
        val model = p.getString("$KEY_MODEL_PREFIX${provider.id}", provider.defaultModel)
            ?.trim()
            ?.ifBlank { provider.defaultModel }
            ?: provider.defaultModel
        val baseUrl = p.getString("$KEY_BASE_URL_PREFIX${provider.id}", "")?.trim() ?: ""
        val cfg = ByokConfig(
            provider = provider,
            apiKey = key,
            model = model,
            baseUrl = baseUrl,
            isEncrypted = encryptedBacking && !legacyPlaintextDetected
        )
        return cfg
    }

    @Throws(ByokEncryptionUnavailableException::class)
    fun saveConfig(
        context: Context,
        provider: AiProvider,
        apiKey: String,
        model: String,
        baseUrl: String = ""
    ) {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().ifBlank { provider.defaultModel }
        val cleanBaseUrl = baseUrl.trim().trimEnd('/')
        encryptedPrefs(context).edit {
            putString(KEY_ACTIVE_PROVIDER, provider.id)
            putString("$KEY_API_PREFIX${provider.id}", cleanKey)
            putString("$KEY_MODEL_PREFIX${provider.id}", cleanModel)
            putString("$KEY_BASE_URL_PREFIX${provider.id}", cleanBaseUrl)
        }
        val updated = ByokConfig(
            provider = provider,
            apiKey = cleanKey,
            model = cleanModel,
            baseUrl = cleanBaseUrl,
            isEncrypted = encryptedBacking && !legacyPlaintextDetected
        )
        cachedConfigRef.set(updated)
        _configFlow.value = updated
        AiDiagnostics.clearInvalidKey()
    }

    fun clearKey(context: Context, provider: AiProvider) {
        val enc = runCatching { encryptedPrefs(context) }.getOrNull()
        enc?.edit { remove("$KEY_API_PREFIX${provider.id}") }
        val fallback = runCatching { fallbackPrefsFactory(context.applicationContext) }.getOrNull()
        if (fallback != null && fallback.contains("$KEY_API_PREFIX${provider.id}")) {
            fallback.edit { remove("$KEY_API_PREFIX${provider.id}") }
        }
        val refreshed = runCatching { getConfig(context.applicationContext) }.getOrNull()
        cachedConfigRef.set(refreshed)
        _configFlow.value = refreshed
    }

    /** H-04: Wipes all encrypted + plaintext fallback BYOK keys and resets in-memory caches. */
    fun clearAll(context: Context) {
        val appCtx = context.applicationContext
        synchronized(this) {
            val enc = runCatching { cachedPrefs ?: encryptedPrefsFactory(appCtx) }.getOrNull()
            runCatching { enc?.edit()?.clear()?.commit() }
            val fallback = runCatching { fallbackPrefsFactory(appCtx) }.getOrNull()
            runCatching { fallback?.edit()?.clear()?.commit() }
            cachedPrefs = null
            encryptedBacking = true
            legacyPlaintextDetected = false
            val cleared = ByokConfig(isEncrypted = true)
            cachedConfigRef.set(cleared)
            _configFlow.value = cleared
            AiDiagnostics.clearInvalidKey()
        }
    }
}
