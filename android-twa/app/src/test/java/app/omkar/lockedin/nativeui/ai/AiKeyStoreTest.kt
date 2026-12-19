package app.omkar.lockedin.nativeui.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Milestone C4: encrypted key store round-trip, prefs keys, wipe behaviour. */
class AiKeyStoreTest {

    /** Simulates an encrypted backing store (reversible transform at rest). */
    private class FlippingBackend : AiKeyBackend {
        val raw = mutableMapOf<String, String>()
        private fun enc(v: String): String = v.reversed().map { (it.code xor 0x5A).toChar() }.joinToString("")
        private fun dec(v: String): String = v.map { (it.code xor 0x5A).toChar() }.joinToString("").reversed()
        override fun getString(key: String): String? = raw[key]?.let(::dec)
        override fun putString(key: String, value: String) { raw[key] = enc(value) }
        override fun remove(key: String) { raw.remove(key) }
        override fun clear() = raw.clear()
    }

    @Test
    fun setKeyThenGetKeyRoundTripsAndStoresCipherTextAtRest() {
        val backend = FlippingBackend()
        val store = AiKeyStore(backend)
        assertTrue(store.setKey(ByokProvider.GEMINI, "  AIza-secret-123  "))
        assertEquals("AIza-secret-123", store.getKey(ByokProvider.GEMINI))
        assertNull(store.getKey(ByokProvider.OPENAI))
        assertEquals(AiKeyStore.PREF_KEY_GEMINI, ByokProvider.GEMINI.prefKey)
        // Raw backing value must not contain the plaintext key.
        assertFalse(backend.raw[ByokProvider.GEMINI.prefKey]!!.contains("AIza-secret-123"))
    }

    @Test
    fun selectedProviderTracksLastSavedKeyAndActiveProviderFallsBack() {
        val backend = FlippingBackend()
        val store = AiKeyStore(backend)
        assertFalse(store.hasAnyKey())
        assertNull(store.activeProvider())
        store.setKey(ByokProvider.OPENAI, "sk-openai-xyz")
        assertEquals(ByokProvider.OPENAI, store.getSelectedProvider())
        assertEquals(ByokProvider.OPENAI, store.activeProvider())
        assertTrue(store.hasAnyKey())
        store.setKey(ByokProvider.GEMINI, "AIza-gem")
        assertEquals(ByokProvider.GEMINI, store.activeProvider())
        assertEquals("ai_provider_selected", AiKeyStore.PREF_PROVIDER_SELECTED)
        assertEquals("ai_key_openai", ByokProvider.OPENAI.prefKey)
    }

    @Test
    fun blankKeyRejectedAndClearAllWipesEverything() {
        val store = AiKeyStore(FlippingBackend())
        assertFalse(store.setKey(ByokProvider.GEMINI, "   "))
        assertTrue(store.setKey(ByokProvider.GEMINI, "k1"))
        assertTrue(store.setKey(ByokProvider.OPENAI, "k2"))
        store.clearAll()
        assertNull(store.getKey(ByokProvider.GEMINI))
        assertNull(store.getKey(ByokProvider.OPENAI))
        assertNull(store.getSelectedProvider())
        assertFalse(store.hasAnyKey())
    }

    @Test
    fun removeKeyOnlyRemovesThatProviderAndSelection() {
        val store = AiKeyStore(FlippingBackend())
        store.setKey(ByokProvider.GEMINI, "g")
        store.setKey(ByokProvider.OPENAI, "o")
        store.removeKey(ByokProvider.OPENAI)
        assertNull(store.getKey(ByokProvider.OPENAI))
        assertEquals("g", store.getKey(ByokProvider.GEMINI))
        assertEquals(ByokProvider.GEMINI, store.activeProvider())
    }
}
