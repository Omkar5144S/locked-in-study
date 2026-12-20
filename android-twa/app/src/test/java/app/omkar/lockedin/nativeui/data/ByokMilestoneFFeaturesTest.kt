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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class ByokMilestoneFFeaturesTest {

    private fun clientWithResponse(key: String?, text: String): ByokClient {
        val backend = InMemoryKeyBackend()
        if (key != null) {
            backend.putString(ByokProvider.OPENAI.prefKey, key)
            backend.putString(AiKeyStore.PREF_PROVIDER_SELECTED, ByokProvider.OPENAI.id)
        }
        val store = AiKeyStore(backend)
        val openAiJson = JSONObject().put(
            "choices",
            JSONArray().put(
                JSONObject().put("message", JSONObject().put("role", "assistant").put("content", text))
            )
        ).toString()
        val transport = object : HttpTransport {
            override fun post(url: String, headers: Map<String, String>, body: String, timeoutMs: Int) =
                HttpResult(200, openAiJson)
        }
        return ByokClient(store, transport)
    }

    @Test
    fun f7SyllabusGapAiAndFallback() {
        val client = clientWithResponse(
            "sk-test",
            """[{"subject":"Physics","chapter":"Optics","topic":"Brewster Law"}]"""
        )
        val res = client.callSyllabusGap("Brewster Law\nInterference", listOf("Ray Optics"))
        assertTrue(res.isSuccess)
        assertEquals("Brewster Law", res.getOrNull()?.first()?.topic)

        val fallback = SyllabusGapLogic.keywordFallback(
            "Quantum Tunneling\nRay Optics",
            listOf("Ray Optics")
        )
        assertTrue(fallback.any { it.topic == "Quantum Tunneling" })
    }

    @Test
    fun f8NoteStructuringAndNoKeyGate() {
        assertFalse(NoteStructuringLogic.isAvailable(false))
        val noKey = clientWithResponse(null, "# Outline")
        assertTrue(noKey.callStructureNote("raw").exceptionOrNull() is ByokFailure.NoKey)

        val client = clientWithResponse("sk-test", "# Kinematics\n- v = u + at")
        val res = client.callStructureNote("v is u plus at")
        assertEquals("Kinematics", res.getOrNull()?.title)
    }

    @Test
    fun f10ConceptMapAiAndStaticFallback() {
        val json = """{"title":"Optics","nodes":[{"id":"ray","label":"Ray"},{"id":"wave","label":"Wave"}],"edges":[{"from":"ray","to":"wave","relationship":"extends"}]}"""
        val client = clientWithResponse("sk-test", json)
        val res = client.callConceptMap("Optics")
        assertEquals(2, res.getOrNull()?.nodes?.size)

        val fallback = ConceptMapLogic.fallbackFromGraph(
            "rotational_motion",
            listOf(ConceptGraphLogic.Edge("centre_of_mass_collisions", "rotational_motion"))
        )
        assertEquals(2, fallback.nodes.size)
        assertEquals(1, fallback.edges.size)
    }
}
