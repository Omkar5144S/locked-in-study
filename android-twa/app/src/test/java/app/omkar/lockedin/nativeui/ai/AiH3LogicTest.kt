package app.omkar.lockedin.nativeui.ai

import app.omkar.lockedin.nativeui.ui.ai.PromptContextFormatter
import app.omkar.lockedin.nativeui.ui.ai.VideoContextMetadata
import app.omkar.lockedin.nativeui.ui.ai.companion.MindMapParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.StringReader
import kotlin.io.path.createTempDirectory

class AiH3LogicTest {

    @Test
    fun artifactCache_putGetAndTtlExpiry() {
        val dir = createTempDirectory("ai_cache_ttl").toFile()
        try {
            val cache = AiArtifactCache(dir, maxBytes = 1024 * 1024, ttlMs = 1_000L)
            val key = "vid1|Rotational Motion"
            cache.put(key, AiArtifactFeature.MIND_MAP, """{"nodes":[{"id":"n1","label":"Torque"}]}""", nowMs = 10_000L)
            assertNotNull(cache.get(key, AiArtifactFeature.MIND_MAP, nowMs = 10_500L))
            // Expired after TTL
            assertNull(cache.get(key, AiArtifactFeature.MIND_MAP, nowMs = 12_000L))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun artifactCache_evictsOldestWhenSizeCapExceeded() {
        val dir = createTempDirectory("ai_cache_cap").toFile()
        try {
            val cache = AiArtifactCache(dir, maxBytes = 350L, ttlMs = 60_000L)
            cache.put("v1", AiArtifactFeature.ROADMAP, "A".repeat(120), nowMs = 1_000L)
            cache.put("v2", AiArtifactFeature.ROADMAP, "B".repeat(120), nowMs = 2_000L)
            cache.put("v3", AiArtifactFeature.ROADMAP, "C".repeat(120), nowMs = 3_000L)
            assertTrue("Cache should stay near/under cap", cache.totalBytes() <= 350L)
            assertNotNull("Most recent entry should remain", cache.get("v3", AiArtifactFeature.ROADMAP, nowMs = 3_100L))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun aiUiState_transitionsAreHonest() {
        val initialNoKey = AiUiStateLogic.resolveInitial<String>(hasKey = false, cached = null)
        assertTrue(initialNoKey is AiUiState.Unconfigured)

        val initialCached = AiUiStateLogic.resolveInitial(hasKey = false, cached = "cached-data")
        assertTrue(initialCached is AiUiState.Ready && initialCached.fromCache)

        val generating = AiUiStateLogic.onStartGenerating(initialCached)
        assertTrue(generating is AiUiState.Generating && generating.cached == "cached-data")

        val offlineFail = AiUiStateLogic.onFailure(generating, AiRestResponse(ok = false, httpCode = 0), "err")
        assertTrue(offlineFail is AiUiState.Offline && offlineFail.cached == "cached-data")

        val httpFail = AiUiStateLogic.onFailure(generating, AiRestResponse(ok = false, httpCode = 401, errorMessage = "Bad key"), "err")
        assertTrue(httpFail is AiUiState.Error && httpFail.message == "Bad key")
    }

    @Test
    fun geminiSseParser_extractsDeltasAndIgnoresDone() = runBlocking {
        val ssePayload = """
            data: {"candidates":[{"content":{"parts":[{"text":"Torque "}]}}]}
            
            data: {"candidates":[{"content":{"parts":[{"text":"is r x F."}]}}]}
            data: [DONE]
        """.trimIndent()
        val deltas = mutableListOf<String>()
        val full = GeminiSseParser.parseStream(BufferedReader(StringReader(ssePayload))) { delta ->
            deltas += delta
        }
        assertEquals(listOf("Torque ", "is r x F."), deltas)
        assertEquals("Torque is r x F.", full)
        assertNull(GeminiSseParser.parseSseLine("data: [DONE]"))
        assertNull(GeminiSseParser.parseSseLine("event: ping"))
    }

    @Test
    fun mindMapParser_parsesNodesEdgesAndFiltersDangling() {
        val raw = """
            ```json
            {
              "title": "Rotational Dynamics",
              "subject": "Physics",
              "nodes": [
                {"id": "n1", "label": "Torque", "summary": "r x F", "timestampSec": 120, "x": 0.2, "y": 0.3},
                {"id": "n2", "label": "Angular Momentum", "summary": "L = I omega", "timestampSec": 450}
              ],
              "edges": [
                {"fromId": "n1", "toId": "n2", "label": "rate of change"},
                {"fromId": "n1", "toId": "missing", "label": "dangling"}
              ]
            }
            ```
        """.trimIndent()
        val graph = MindMapParser.parseDynamicMindMapJson(raw, "Fallback", "Physics")
        assertNotNull(graph)
        assertEquals(2, graph!!.nodes.size)
        assertEquals(120, graph.nodes[0].timestampSec)
        assertEquals(1, graph.edges.size)
        assertEquals("rate of change", graph.edges[0].label)
        assertNull(MindMapParser.parseDynamicMindMapJson("""{"nodes":[]}""", "T", "S"))
    }

    @Test
    fun promptContextFormatter_injectsHiddenContextWithoutVisiblePrefill() {
        val ctx = VideoContextMetadata(
            videoTitle = "Rotational Motion L3",
            channelName = "Physics Wallah",
            subject = "Physics",
            chapter = "Rotational Motion",
            timestampSec = 185f
        )
        val formatted = PromptContextFormatter.formatWithContext("Why is friction zero?", ctx, hasAttachment = true)
        assertTrue(formatted.contains("Rotational Motion L3"))
        assertTrue(formatted.contains("3:05"))
        assertTrue(formatted.contains("Attachment:"))
        assertTrue(formatted.endsWith("Student Question: Why is friction zero?"))
        assertFalse(PromptContextFormatter.explainMomentPrompt(ctx).isBlank())
    }
}
