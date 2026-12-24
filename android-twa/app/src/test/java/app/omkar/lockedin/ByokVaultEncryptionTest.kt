package app.omkar.lockedin

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import app.omkar.lockedin.nativeui.ai.AiProvider
import app.omkar.lockedin.nativeui.ai.ByokEncryptionUnavailableException
import app.omkar.lockedin.nativeui.ai.ByokVault
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.security.GeneralSecurityException

class ByokVaultEncryptionTest {

    private lateinit var encryptedStore: InMemorySharedPreferences
    private lateinit var plaintextStore: InMemorySharedPreferences
    private lateinit var fakeContext: Context

    @Before
    fun setUp() {
        encryptedStore = InMemorySharedPreferences()
        plaintextStore = InMemorySharedPreferences()
        fakeContext = FakeAppContext()
        ByokVault.resetForTest()
        ByokVault.encryptedPrefsFactory = { encryptedStore }
        ByokVault.fallbackPrefsFactory = { plaintextStore }
    }

    @After
    fun tearDown() {
        ByokVault.resetForTest()
    }

    @Test
    fun saveConfigThrowsTypedExceptionAndDoesNotWritePlaintextWhenEncryptionFails() {
        ByokVault.encryptedPrefsFactory = { throw GeneralSecurityException("keystore unavailable") }

        try {
            ByokVault.saveConfig(fakeContext, AiProvider.GEMINI, "sk-test-secret", "gemini-2.5-flash")
            fail("Expected ByokEncryptionUnavailableException")
        } catch (expected: ByokEncryptionUnavailableException) {
            assertEquals("Encrypted storage unavailable — key not saved", expected.message)
        }

        assertTrue("Plaintext fallback must remain empty on encryption failure", plaintextStore.all.isEmpty())
    }

    @Test
    fun migrationCopiesLegacyPlaintextKeyToEncryptedStoreAndDeletesPlaintext() {
        plaintextStore.edit()
            .putString("active_provider", "gemini")
            .putString("api_key_gemini", "legacy-secret-123")
            .putString("model_gemini", "gemini-2.5-flash")
            .commit()

        val cfg = ByokVault.getConfig(fakeContext)

        assertEquals("legacy-secret-123", cfg.apiKey)
        assertTrue(cfg.isEncrypted)
        assertEquals("legacy-secret-123", encryptedStore.getString("api_key_gemini", ""))
        assertTrue("Plaintext fallback must be cleared after migration", plaintextStore.all.isEmpty())
        assertFalse(ByokVault.isLegacyPlaintextPresent())
    }

    @Test
    fun migrationKeepsPlaintextAndMarksUnencryptedWhenEncryptedCommitFails() {
        val failingEncrypted = InMemorySharedPreferences(commitSucceeds = false)
        ByokVault.encryptedPrefsFactory = { failingEncrypted }
        plaintextStore.edit()
            .putString("active_provider", "gemini")
            .putString("api_key_gemini", "legacy-secret-456")
            .commit()

        val cfg = ByokVault.getConfig(fakeContext)

        assertFalse(cfg.isEncrypted)
        assertTrue(ByokVault.isLegacyPlaintextPresent())
        assertEquals("legacy-secret-456", plaintextStore.getString("api_key_gemini", ""))
    }

    private class FakeAppContext : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
    }

    private class InMemorySharedPreferences(
        private val commitSucceeds: Boolean = true
    ) : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = InMemoryEditor()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private inner class InMemoryEditor : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = REMOVE_SENTINEL }
            override fun clear() = apply { clearAll = true }

            override fun commit(): Boolean {
                if (!commitSucceeds) return false
                if (clearAll) data.clear()
                for ((k, v) in pending) {
                    if (v === REMOVE_SENTINEL) data.remove(k) else data[k] = v
                }
                pending.clear()
                clearAll = false
                return true
            }

            override fun apply() {
                commit()
            }
        }

        private companion object {
            val REMOVE_SENTINEL = Any()
        }
    }
}
