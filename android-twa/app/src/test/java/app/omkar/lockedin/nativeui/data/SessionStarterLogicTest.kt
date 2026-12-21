package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ai.AiKeyStore
import app.omkar.lockedin.nativeui.ai.ByokClient
import app.omkar.lockedin.nativeui.ai.ByokFailure
import app.omkar.lockedin.nativeui.ai.ByokProvider
import app.omkar.lockedin.nativeui.ai.HttpResult
import app.omkar.lockedin.nativeui.ai.HttpTransport
import app.omkar.lockedin.nativeui.ai.InMemoryKeyBackend
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Milestone D8: local fallback determinism, AI parse, no-key path. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class SessionStarterLogicTest {

    @Before
    fun setUp() {
        OfflineStateManager.setOfflineForTest(false)
    }

    @After
    fun tearDown() {
        OfflineStateManager.setOfflineForTest(false)
    }

    private class FakeTransport(
        private val responder: (url: String, headers: Map<String, String>, body: String) -> HttpResult
    ) : HttpTransport {
        val calls = mutableListOf<String>()
        override fun post(url: String, headers: Map<String, String>, body: String, timeoutMs: Int): HttpResult {
            calls += body
            return responder(url, headers, body)
        }
    }

    private fun store(withKey: Boolean): AiKeyStore {
        val backend = InMemoryKeyBackend()
        if (withKey) {
            backend.putString(ByokProvider.GEMINI.prefKey, "test-key")
            backend.putString(AiKeyStore.PREF_PROVIDER_SELECTED, ByokProvider.GEMINI.id)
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

    private val weak = listOf(
        ChapterWeakness("Optics", "Physics", 40),
        ChapterWeakness("Calculus", "Maths", 25),
        ChapterWeakness("Thermodynamics", "Chemistry", 55)
    )

    @Test
    fun localFallbackPicksWeakest() {
        val suggestion = SessionStarterLogic.localFallback(weak, mapOf("Physics" to 3, "Maths" to 1))
        assertEquals("Calculus", suggestion.focusChapter)
        assertEquals("Maths", suggestion.focusSubject)
        assertEquals("Optics", suggestion.avoidChapter)
        assertTrue(suggestion.reasoning.isNotBlank())
    }

    @Test
    fun localFallbackDeterministic() {
        val a = SessionStarterLogic.localFallback(weak, emptyMap())
        val b = SessionStarterLogic.localFallback(weak, emptyMap())
        assertEquals(a, b)
    }

    @Test
    fun localFallbackEmptyIsSafe() {
        val suggestion = SessionStarterLogic.localFallback(emptyList())
        assertEquals("", suggestion.focusChapter)
        assertEquals("General", suggestion.focusSubject)
    }

    @Test
    fun parsesAiSuggestion() {
        val parsed = SessionStarterLogic.parse(
            "FOCUS_SUBJECT: Physics\nFOCUS_CHAPTER: Rotational Motion\nAVOID_CHAPTER: Kinematics\nREASONING: Recent mock lost marks here."
        )
        assertEquals("Physics", parsed!!.focusSubject)
        assertEquals("Rotational Motion", parsed.focusChapter)
        assertEquals("Kinematics", parsed.avoidChapter)
        assertEquals("Recent mock lost marks here.", parsed.reasoning)
    }

    @Test
    fun unparseableAiReturnsNull() {
        assertNull(SessionStarterLogic.parse("Sure! Study something."))
    }

    @Test
    fun noKeyFails() {
        val transport = FakeTransport { _, _, _ -> error("should not call") }
        val client = ByokClient(store(false), transport)
        val result = client.callSessionStarter("ctx")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ByokFailure.NoKey)
    }

    @Test
    fun aiCallReturnsTypedSuggestion() {
        val transport = FakeTransport { _, _, _ ->
            geminiOk(
                "FOCUS_SUBJECT: Maths\nFOCUS_CHAPTER: Calculus\nAVOID_CHAPTER: Optics\nREASONING: Weakest accuracy."
            )
        }
        val client = ByokClient(store(true), transport, nowMs = { 1_000_000L })
        val result = client.callSessionStarter("Student weak in Calculus")
        assertTrue("Expected success, got: ${result.exceptionOrNull()}", result.isSuccess)
        assertEquals("Calculus", result.getOrNull()!!.focusChapter)
        assertTrue(transport.calls.single().contains("Student weak in Calculus"))
    }
}
