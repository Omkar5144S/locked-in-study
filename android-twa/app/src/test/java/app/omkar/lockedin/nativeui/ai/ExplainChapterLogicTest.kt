package app.omkar.lockedin.nativeui.ai

import app.omkar.lockedin.nativeui.data.ExplainChapterLogic
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Milestone D6: chapter explain prompt, 24h cache rule, no-key path. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class ExplainChapterLogicTest {

    private class FakeTransport(
        private val responder: (url: String, headers: Map<String, String>, body: String) -> HttpResult
    ) : HttpTransport {
        val calls = mutableListOf<String>()
        override fun post(url: String, headers: Map<String, String>, body: String, timeoutMs: Int): HttpResult {
            calls += body
            return responder(url, headers, body)
        }
    }

    private fun store(provider: ByokProvider? = ByokProvider.GEMINI): AiKeyStore {
        val backend = InMemoryKeyBackend()
        if (provider != null) {
            backend.putString(provider.prefKey, "test-key")
            backend.putString(AiKeyStore.PREF_PROVIDER_SELECTED, provider.id)
        }
        return AiKeyStore(backend)
    }

    private fun geminiOk(text: String) = HttpResult(
        200,
        JSONObject().put(
            "candidates",
            JSONArray().put(
                JSONObject().put(
                    "content",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", text)))
                )
            )
        ).toString()
    )

    @Test
    fun noKeyFailsWithoutNetwork() {
        val transport = FakeTransport { _, _, _ -> error("should not call") }
        val client = ByokClient(store(null), transport)
        val result = client.callExplainChapter("Kinematics", "Physics", "weak")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ByokFailure.NoKey)
        assertTrue(transport.calls.isEmpty())
    }

    @Test
    fun secondCallHitsCache() {
        val transport = FakeTransport { _, _, _ -> geminiOk("1. Use v = u + at") }
        val client = ByokClient(store(), transport)
        val first = client.callExplainChapter("Kinematics", "Physics", "ctx")
        val second = client.callExplainChapter("Kinematics", "Physics", "ctx")
        assertEquals(first.getOrNull(), second.getOrNull())
        assertEquals(1, transport.calls.size)
    }

    @Test
    fun differentChapterMissesCache() {
        val transport = FakeTransport { _, _, _ -> geminiOk("explanation") }
        val client = ByokClient(store(), transport)
        client.callExplainChapter("Kinematics", "Physics", "ctx")
        client.callExplainChapter("Optics", "Physics", "ctx")
        assertEquals(2, transport.calls.size)
    }

    @Test
    fun promptAndContextShape() {
        val transport = FakeTransport { _, _, _ -> geminiOk("ok") }
        val client = ByokClient(store(), transport)
        client.callExplainChapter("Thermodynamics", "Chemistry", "Student is weak in entropy")
        val body = transport.calls.single()
        assertTrue(body.contains("Thermodynamics"))
        assertTrue(body.contains("Chemistry"))
        assertTrue(body.contains("5 bullet points"))
        assertTrue(body.contains("Student is weak in entropy"))
    }

    @Test
    fun cacheFreshForTwentyFourHoursOnly() {
        val now = 1_000_000_000_000L
        assertTrue(ExplainChapterLogic.isCacheFresh(now - 60_000L, now))
        assertTrue(ExplainChapterLogic.isCacheFresh(now, now))
        assertFalse(ExplainChapterLogic.isCacheFresh(now - ExplainChapterLogic.CACHE_TTL_MS, now))
        assertFalse(ExplainChapterLogic.isCacheFresh(0L, now))
        assertFalse(ExplainChapterLogic.isCacheFresh(now + 1L, now))
    }
}
