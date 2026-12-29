package app.omkar.lockedin.nativeui.ai

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ByokVaultClearAllTest {

    private lateinit var encryptedStore: InMemorySharedPreferences
    private lateinit var fallbackStore: InMemorySharedPreferences
    private lateinit var context: Context

    @Before
    fun setUp() {
        encryptedStore = InMemorySharedPreferences()
        fallbackStore = InMemorySharedPreferences()
        context = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
        }
        ByokVault.resetForTest()
        ByokVault.encryptedPrefsFactory = { encryptedStore }
        ByokVault.fallbackPrefsFactory = { fallbackStore }
    }

    @After
    fun tearDown() {
        ByokVault.resetForTest()
    }

    @Test
    fun clearAllWipesEncryptedAndFallbackKeysAndAllowsFreshSave() {
        ByokVault.saveConfig(
            context = context,
            provider = AiProvider.GEMINI,
            apiKey = "secret-old-key",
            model = "gemini-2.5-flash"
        )
        // Also simulate a legacy plaintext fallback entry lingering on disk.
        fallbackStore.edit().putString("api_key_gemini", "legacy-plaintext-key").commit()

        assertTrue(ByokVault.getConfig(context).isConfigured)
        assertEquals("secret-old-key", ByokVault.getConfig(context).apiKey)
        assertTrue(ByokVault.hasUnencryptedLegacyKey(context))

        ByokVault.clearAll(context)

        val cleared = ByokVault.getConfig(context)
        assertFalse(cleared.isConfigured)
        assertEquals("", cleared.apiKey)
        assertTrue(encryptedStore.all.isEmpty())
        assertTrue(fallbackStore.all.isEmpty())
        assertFalse(ByokVault.isLegacyPlaintextPresent())
        assertFalse(ByokVault.hasUnencryptedLegacyKey(context))

        // Second session can save a brand-new key cleanly without reusing the old key.
        ByokVault.saveConfig(
            context = context,
            provider = AiProvider.OPENROUTER,
            apiKey = "fresh-new-key",
            model = "anthropic/claude-sonnet-4.6"
        )
        val updated = ByokVault.getConfig(context)
        assertTrue(updated.isConfigured)
        assertEquals(AiProvider.OPENROUTER, updated.provider)
        assertEquals("fresh-new-key", updated.apiKey)
        assertEquals("", ByokVault.getConfigForProvider(context, AiProvider.GEMINI).apiKey)
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = InMemoryEditor(data)
        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) {}
        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) {}
    }

    private class InMemoryEditor(
        private val backing: MutableMap<String, Any?>
    ) : SharedPreferences.Editor {
        private val staged = linkedMapOf<String, Any?>()
        private var clearRequested = false

        override fun putString(key: String?, value: String?) = apply { if (key != null) staged[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) =
            apply { if (key != null) staged[key] = values?.toSet() }
        override fun putInt(key: String?, value: Int) = apply { if (key != null) staged[key] = value }
        override fun putLong(key: String?, value: Long) = apply { if (key != null) staged[key] = value }
        override fun putFloat(key: String?, value: Float) = apply { if (key != null) staged[key] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) staged[key] = value }
        override fun remove(key: String?) = apply { if (key != null) staged[key] = REMOVED }
        override fun clear() = apply { clearRequested = true }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            if (clearRequested) {
                backing.clear()
                clearRequested = false
            }
            for ((k, v) in staged) {
                if (v === REMOVED) backing.remove(k) else backing[k] = v
            }
            staged.clear()
        }

        private companion object {
            val REMOVED = Any()
        }
    }
}
