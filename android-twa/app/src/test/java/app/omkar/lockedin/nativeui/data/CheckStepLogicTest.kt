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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Milestone D7: OCR gate, prompt shape, no-key path. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class CheckStepLogicTest {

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

    @Test
    fun garbledOcrRejected() {
        assertFalse(CheckStepLogic.isUsableOcr(""))
        assertFalse(CheckStepLogic.isUsableOcr("  ~ ` ..."))
        assertFalse(CheckStepLogic.isUsableOcr("a"))
        assertTrue(CheckStepLogic.isUsableOcr("x = 12"))
        assertTrue(CheckStepLogic.isUsableOcr("F = ma"))
    }

    @Test
    fun garbledTextNeverReachesAi() {
        val transport = FakeTransport { _, _, _ -> error("should not call") }
        val client = ByokClient(store(true), transport)
        val result = client.callCheckStep("~ ~~", "ctx")
        assertTrue(result.isFailure)
        assertTrue(transport.calls.isEmpty())
    }

    @Test
    fun noKeyFails() {
        val transport = FakeTransport { _, _, _ -> error("should not call") }
        val client = ByokClient(store(false), transport)
        val result = client.callCheckStep("v = u + at", "ctx")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ByokFailure.NoKey)
    }

    @Test
    fun aiCallIncludesRoughWorkAndContext() {
        val transport = FakeTransport { _, _, _ -> geminiOk("Line 2: sign error. Hint: check direction.") }
        val client = ByokClient(store(true), transport)
        val result = client.callCheckStep("F = -ma", "Student is weak in Newton's laws")
        assertEquals("Line 2: sign error. Hint: check direction.", result.getOrNull())
        val body = transport.calls.single()
        assertTrue(body.contains("F = -ma"))
        assertTrue(body.contains("Student is weak in Newton's laws"))
        assertTrue(body.contains("hint first"))
    }
}
