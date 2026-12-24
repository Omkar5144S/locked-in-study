package app.omkar.lockedin.nativeui.ai

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderError404Test {

    @Test
    fun geminiGenerateUrlUsesCleanPathWithoutKeyParam() {
        val url = AiRestClient.buildGeminiGenerateUrl(model = "gemini-2.5-flash", apiVersion = "v1beta")
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
            url
        )
        assertFalse("URL must not leak API key query param", url.contains("?key="))
    }

    @Test
    fun geminiStreamUrlUsesSseEndpointWithoutKeyParam() {
        val url = AiRestClient.buildGeminiGenerateUrl(model = "gemini-2.5-flash", apiVersion = "v1beta", stream = true)
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:streamGenerateContent?alt=sse",
            url
        )
        assertFalse(url.contains("key="))
    }

    @Test
    fun geminiHeadersPassApiKeyViaHeader() {
        val headers = AiRestClient.buildGeminiHeaders("test-key-123")
        assertEquals("test-key-123", headers["x-goog-api-key"])
        assertEquals("application/json; charset=UTF-8", headers["Content-Type"])
    }

    @Test
    fun geminiBodyContainsExpectedContentsAndGenerationConfig() {
        val body = AiRestClient.buildGeminiGenerateBody(
            systemPrompt = "You are Sensei",
            userParts = JSONArray().put(JSONObject().put("text", "OK")),
            maxOutputTokens = 1,
            model = "gemini-2.5-flash"
        )
        val root = JSONObject(body)
        assertTrue(root.has("systemInstruction"))
        assertTrue(root.has("contents"))
        assertTrue(root.has("generationConfig"))
        assertEquals(1, root.getJSONObject("generationConfig").getInt("maxOutputTokens"))
        val firstContent = root.getJSONArray("contents").getJSONObject(0)
        assertEquals("user", firstContent.getString("role"))
        assertEquals("OK", firstContent.getJSONArray("parts").getJSONObject(0).getString("text"))
    }
}
