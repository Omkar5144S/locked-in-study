package app.omkar.lockedin.nativeui.ai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Milestone C4: BYOK client request shape, cache, circuit breaker, no-key path. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class ByokClientTest {

    private class FakeTransport(
        private val responder: (url: String, headers: Map<String, String>, body: String) -> HttpResult
    ) : HttpTransport {
        val calls = mutableListOf<Triple<String, Map<String, String>, String>>()
        val timeouts = mutableListOf<Int>()
        override fun post(url: String, headers: Map<String, String>, body: String, timeoutMs: Int): HttpResult {
            calls += Triple(url, headers, body)
            timeouts += timeoutMs
            return responder(url, headers, body)
        }
    }

    private fun store(vararg keys: Pair<ByokProvider, String>): AiKeyStore {
        val backend = InMemoryKeyBackend()
        keys.forEach { (p, k) -> backend.putString(p.prefKey, k); backend.putString(AiKeyStore.PREF_PROVIDER_SELECTED, p.id) }
        return AiKeyStore(backend)
    }

    private fun geminiOk(text: String) = HttpResult(
        200,
        JSONObject().put(
            "candidates",
            org.json.JSONArray().put(
                JSONObject().put(
                    "content",
                    JSONObject().put(
                        "parts",
                        org.json.JSONArray().put(JSONObject().put("text", text))
                    )
                )
            )
        ).toString()
    )

    private fun openAiOk(text: String) = HttpResult(
        200,
        JSONObject().put(
            "choices",
            org.json.JSONArray().put(
                JSONObject().put("message", JSONObject().put("role", "assistant").put("content", text))
            )
        ).toString()
    )

    @Test
    fun noKeyReturnsFailureNoKeyWithoutNetwork() {
        val transport = FakeTransport { _, _, _ -> error("should not call") }
        val client = ByokClient(AiKeyStore(InMemoryKeyBackend()), transport)
        val result = client.callGemini("hi", "ctx")
        assertTrue(result.exceptionOrNull() is ByokFailure.NoKey)
        assertTrue(transport.calls.isEmpty())
    }

    @Test
    fun geminiRequestHasKeyInUrlBodyShapeAndParsesResponse() {
        val transport = FakeTransport { _, _, _ -> geminiOk("Try Lami's theorem") }
        val client = ByokClient(store(ByokProvider.GEMINI to "AIza-test"), transport)
        val result = client.callGemini("solve this", "weak: Kinematics")
        assertEquals("Try Lami's theorem", result.getOrNull())
        val (url, headers, body) = transport.calls.single()
        assertEquals(ByokClient.GEMINI_URL, url)
        assertTrue(!url.contains("?key="))
        assertEquals("AIza-test", headers["x-goog-api-key"])
        val json = JSONObject(body)
        val contents = json.getJSONArray("contents")
        assertEquals(2, contents.length())
        assertTrue(contents.getJSONObject(1).getJSONArray("parts").getJSONObject(0).getString("text").contains("solve this"))
        assertEquals(30_000, transport.timeouts.single())
    }

    @Test
    fun openAiRequestUsesBearerHeaderAndMessages() {
        val transport = FakeTransport { _, _, _ -> openAiOk("Hint: check units") }
        val client = ByokClient(store(ByokProvider.OPENAI to "sk-test"), transport)
        val result = client.callOpenAi("question", "context")
        assertEquals("Hint: check units", result.getOrNull())
        val (url, headers, body) = transport.calls.single()
        assertEquals(ByokClient.OPENAI_URL, url)
        assertEquals("Bearer sk-test", headers["Authorization"])
        val messages = JSONObject(body).getJSONArray("messages")
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertEquals("context", messages.getJSONObject(0).getString("content"))
        assertEquals("user", messages.getJSONObject(1).getString("role"))
    }

    @Test
    fun invalidKey401MapsToInvalidKeyAndNetworkThrowMapsToNetworkError() {
        val unauthorized = FakeTransport { _, _, _ -> HttpResult(401, "{}") }
        val client1 = ByokClient(store(ByokProvider.GEMINI to "bad"), unauthorized)
        assertTrue(client1.callGemini("p").exceptionOrNull() is ByokFailure.InvalidKey)

        val offline = FakeTransport { _, _, _ -> throw java.io.IOException("no network") }
        val client2 = ByokClient(store(ByokProvider.OPENAI to "k"), offline)
        assertTrue(client2.callOpenAi("p").exceptionOrNull() is ByokFailure.NetworkError)
    }

    @Test
    fun cacheReturnsSameResponseWithoutSecondNetworkCall() {
        val transport = FakeTransport { _, _, _ -> openAiOk("cached hint") }
        val client = ByokClient(store(ByokProvider.OPENAI to "k"), transport, cacheMax = 30)
        assertEquals("cached hint", client.callOpenAi("same prompt", "ctx").getOrNull())
        assertEquals("cached hint", client.callOpenAi("same prompt", "ctx").getOrNull())
        assertEquals(1, transport.calls.size)
        // Different prompt misses cache.
        assertEquals("cached hint", client.callOpenAi("other prompt", "ctx").getOrNull())
        assertEquals(2, transport.calls.size)
    }

    @Test
    fun lruCacheEvictsOldestBeyond30() {
        var n = 0
        val transport = FakeTransport { _, _, _ -> openAiOk("resp-${n++}") }
        val client = ByokClient(store(ByokProvider.OPENAI to "k"), transport, cacheMax = 30)
        repeat(30) { i -> client.callOpenAi("p$i") }
        assertEquals(30, transport.calls.size)
        client.callOpenAi("p30") // evicts oldest p0
        assertEquals(31, transport.calls.size)
        client.callOpenAi("p0") // evicted, refetched
        assertEquals(32, transport.calls.size)
        client.callOpenAi("p29") // still cached
        assertEquals(32, transport.calls.size)
    }

    @Test
    fun circuitBreakerOpensAfterThreeConsecutiveFailuresAndResetsAfter10Min() {
        var now = 1_000_000L
        val transport = FakeTransport { _, _, _ -> HttpResult(500, "err") }
        val client = ByokClient(store(ByokProvider.GEMINI to "k"), transport, nowMs = { now })
        repeat(3) { assertTrue(client.callGemini("p$it").isFailure) }
        assertEquals(3, transport.calls.size)
        assertTrue(client.isCircuitOpen())
        // Open circuit short-circuits without network call.
        val blocked = client.callGemini("p-new")
        assertTrue(blocked.exceptionOrNull() is ByokFailure.CircuitOpen)
        assertEquals(3, transport.calls.size)
        // Still open at 9m59s.
        now += 9 * 60_000L + 59_000L
        assertTrue(client.isCircuitOpen())
        // Closed after 10 minutes.
        now += 1_000L
        assertTrue(!client.isCircuitOpen())
    }

    @Test
    fun successResetsConsecutiveFailureCount() {
        var fail = true
        val transport = FakeTransport { _, _, _ ->
            if (fail) HttpResult(500, "err") else openAiOk("ok")
        }
        val client = ByokClient(store(ByokProvider.OPENAI to "k"), transport, cacheMax = 30)
        repeat(2) { assertTrue(client.callOpenAi("a$it").isFailure) }
        fail = false
        assertEquals("ok", client.callOpenAi("a-ok").getOrNull())
        fail = true
        repeat(2) { assertTrue(client.callOpenAi("b$it").isFailure) }
        assertTrue(!client.isCircuitOpen())
    }

    @Test
    fun validateKeyRejectsBlankAndUsesSingleTestRequest() {
        val transport = FakeTransport { _, _, _ -> geminiOk("OK") }
        val client = ByokClient(AiKeyStore(InMemoryKeyBackend()), transport)
        assertTrue(client.validateKey(ByokProvider.GEMINI, "  ").exceptionOrNull() is ByokFailure.InvalidKey)
        assertTrue(transport.calls.isEmpty())
        assertEquals("OK", client.validateKey(ByokProvider.GEMINI, "good-key").getOrNull())
        assertEquals(1, transport.calls.size)
    }
}
