package app.omkar.lockedin.nativeui.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiOfflinePolicyTest {
    @Test
    fun nullResponseIsOffline() {
        assertTrue(AiOfflinePolicy.isOffline(null))
        assertEquals(AiOfflinePolicy.NEEDS_INTERNET, AiOfflinePolicy.messageFor(null))
    }

    @Test
    fun transportFailureIsOffline() {
        val response = AiRestResponse(ok = false, httpCode = 0, errorMessage = "Network error: failed")
        assertTrue(AiOfflinePolicy.isOffline(response))
        assertEquals(AiOfflinePolicy.NEEDS_INTERNET, AiOfflinePolicy.messageFor(response))
    }

    @Test
    fun httpErrorIsNotOffline() {
        val response = AiRestResponse(ok = false, httpCode = 429, errorMessage = "Rate limited")
        assertFalse(AiOfflinePolicy.isOffline(response))
        assertEquals("Rate limited", AiOfflinePolicy.messageFor(response, fallback = "Request failed."))
    }

    @Test
    fun successfulResponseIsNotOffline() {
        val response = AiRestResponse(ok = true, httpCode = 200, text = "answer")
        assertFalse(AiOfflinePolicy.isOffline(response))
    }

    @Test
    fun blankErrorUsesFallback() {
        val response = AiRestResponse(ok = false, httpCode = 500, errorMessage = "")
        assertFalse(AiOfflinePolicy.isOffline(response))
        assertEquals("Request failed.", AiOfflinePolicy.messageFor(response, fallback = "Request failed."))
    }
}
