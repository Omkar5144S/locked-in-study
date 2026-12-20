package app.omkar.lockedin.nativeui.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.core.content.edit

/** Milestone C4 BYOK providers. Pref keys are fixed: ai_key_gemini / ai_key_openai. */
enum class ByokProvider(val prefKey: String, val id: String, val displayName: String) {
    GEMINI("ai_key_gemini", "gemini", "Gemini"),
    OPENAI("ai_key_openai", "openai", "OpenAI");

    companion object {
        fun fromPrefValue(raw: String?): ByokProvider? =
            entries.firstOrNull { it.prefKey == raw || it.id == raw || it.name.equals(raw, true) }
    }
}

/** Minimal key-value abstraction so encryption logic is unit-testable off-device. */
interface AiKeyBackend {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
    fun clear()
}

/**
 * Encrypted storage for BYOK API keys (AES-256 via Android Keystore MasterKey).
 *
 * Security invariants:
 * - NEVER logs keys, NEVER exposes them in Crashlytics custom keys.
 * - No plaintext fallback: if EncryptedSharedPreferences cannot be created the
 *   store behaves as "no key" so callers hide AI entry points.
 */
class AiKeyStore internal constructor(private val backend: AiKeyBackend) {

    constructor(context: Context) : this(EncryptedBackend(context.applicationContext))

    fun setKey(provider: ByokProvider, key: String): Boolean {
        val clean = key.trim()
        if (clean.isEmpty()) return false
        return runCatching {
            backend.putString(provider.prefKey, clean)
            backend.putString(PREF_PROVIDER_SELECTED, provider.id)
            true
        }.getOrDefault(false)
    }

    fun getKey(provider: ByokProvider): String? = runCatching {
        backend.getString(provider.prefKey)?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    fun getSelectedProvider(): ByokProvider? = runCatching {
        ByokProvider.fromPrefValue(backend.getString(PREF_PROVIDER_SELECTED))
    }.getOrNull()

    fun clearAll() {
        runCatching { backend.clear() }
    }

    fun removeKey(provider: ByokProvider) {
        runCatching { backend.remove(provider.prefKey) }
        runCatching {
            if (backend.getString(PREF_PROVIDER_SELECTED) == provider.id) {
                backend.remove(PREF_PROVIDER_SELECTED)
            }
        }
    }

    fun hasAnyKey(): Boolean = ByokProvider.entries.any { getKey(it) != null }

    /** Active provider: selected if it has a key, else the first provider with a key. */
    fun activeProvider(): ByokProvider? {
        val selected = getSelectedProvider()
        if (selected != null && getKey(selected) != null) return selected
        return ByokProvider.entries.firstOrNull { getKey(it) != null }
    }

    private class EncryptedBackend(context: Context) : AiKeyBackend {
        private val appContext = context
        @Volatile
        private var prefs: SharedPreferences? = null
        @Volatile
        private var failed = false

        private fun prefs(): SharedPreferences? {
            prefs?.let { return it }
            if (failed) return null
            synchronized(this) {
                prefs?.let { return it }
                if (failed) return null
                val created = runCatching {
                    val masterKey = MasterKey.Builder(appContext)
                        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                        .build()
                    EncryptedSharedPreferences.create(
                        appContext,
                        PREFS_NAME,
                        masterKey,
                        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                    )
                }.getOrNull()
                if (created == null) failed = true
                prefs = created
                return created
            }
        }

        override fun getString(key: String): String? = prefs()?.getString(key, null)

        override fun putString(key: String, value: String) {
            val p = prefs() ?: error("encrypted prefs unavailable")
            p.edit { putString(key, value) }
        }

        override fun remove(key: String) {
            prefs()?.edit()?.remove(key)?.apply()
        }

        override fun clear() {
            prefs()?.edit()?.clear()?.apply()
        }
    }

    companion object {
        internal const val PREFS_NAME = "ai_keys"
        const val PREF_KEY_GEMINI = "ai_key_gemini"
        const val PREF_KEY_OPENAI = "ai_key_openai"
        const val PREF_PROVIDER_SELECTED = "ai_provider_selected"
    }
}
