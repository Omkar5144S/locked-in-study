package app.omkar.lockedin

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

class PresenceAuthEncryptionTest {

    private lateinit var plaintextStore: InMemorySharedPreferences
    private lateinit var encryptedStore: InMemorySharedPreferences
    private lateinit var fakeContext: Context

    @Before
    fun setUp() {
        plaintextStore = InMemorySharedPreferences()
        encryptedStore = InMemorySharedPreferences()
        fakeContext = FakeAppContext()
        PresenceAuth.resetForTest()
        PresenceAuth.plaintextPrefsFactory = PresenceAuth.PrefsFactory { plaintextStore }
        PresenceAuth.encryptedTokenPrefsFactory = PresenceAuth.PrefsFactory { encryptedStore }
    }

    @After
    fun tearDown() {
        PresenceAuth.resetForTest()
    }

    @Test
    fun legacyPlaintextTokensMigrateToEncryptedStoreAndAreRemovedFromPlaintext() {
        plaintextStore.edit()
            .putString("api_key", "web-api-key")
            .putString("id_token", "legacy-id-token")
            .putString("refresh_token", "legacy-refresh-token")
            .putLong("expires_at_ms", System.currentTimeMillis() + 3_600_000L)
            .commit()

        val idToken = PresenceAuth.getIdToken(fakeContext)

        assertEquals("legacy-id-token", idToken)
        assertEquals("legacy-id-token", encryptedStore.getString("id_token", ""))
        assertEquals("legacy-refresh-token", encryptedStore.getString("refresh_token", ""))
        assertFalse("Plaintext store must not retain id_token", plaintextStore.contains("id_token"))
        assertFalse("Plaintext store must not retain refresh_token", plaintextStore.contains("refresh_token"))
    }

    @Test
    fun storeSessionWritesTokensOnlyToEncryptedStore() {
        val payload = JSONObject()
            .put("idToken", "fresh-id-token")
            .put("refreshToken", "fresh-refresh-token")
            .put("localId", "uid-123")
            .put("expiresIn", "3600")

        PresenceAuth.storeSession(fakeContext, payload)

        assertEquals("fresh-id-token", encryptedStore.getString("id_token", ""))
        assertEquals("fresh-refresh-token", encryptedStore.getString("refresh_token", ""))
        assertFalse(plaintextStore.contains("id_token"))
        assertFalse(plaintextStore.contains("refresh_token"))
    }

    private class FakeAppContext : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
    }

    private class InMemorySharedPreferences : SharedPreferences {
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
