package app.omkar.lockedin.nativeui.ai

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader
import java.util.concurrent.atomic.AtomicReference

class StreamingDeadlockTest {

    @Test
    fun streamFlowEmitsThreeChunksWithoutDeadlocking() = runBlocking {
        val activeConn = AtomicReference<java.net.HttpURLConnection?>(null)
        val emitted = withTimeout(2_000L) {
            AiRestClient.streamFlowWithRunner(activeConn) { emit ->
                emit("chunk-1 ")
                emit("chunk-2 ")
                emit("chunk-3")
            }.toList()
        }
        assertEquals(listOf("chunk-1 ", "chunk-2 ", "chunk-3"), emitted)
    }

    @Test
    fun geminiSseParserDecodesUnicodeEscapes() {
        val line = """data: {"candidates":[{"content":{"parts":[{"text":"E = mc\u00b2 \u2192 9\u00d710\u00b9\u2076"}]}}]}"""
        val parsed = GeminiSseParser.parseSseLine(line)
        assertEquals("E = mc² → 9×10¹⁶", parsed)
    }

    @Test
    fun geminiSseChunkBufferHandlesSplitJsonAcrossLines() = runBlocking {
        val sse = buildString {
            appendLine("""data: {"candidates":[{"content":{"parts":[""")
            appendLine("""{"text":"split-ok"}]}}]}""")
            appendLine()
            appendLine("""data: {"candidates":[{"content":{"parts":[{"text":" done"}]}}]}""")
        }
        val chunks = mutableListOf<String>()
        val full = GeminiSseParser.parseStream(BufferedReader(StringReader(sse))) { d ->
            chunks.add(d)
        }
        assertEquals("split-ok done", full)
        assertEquals(2, chunks.size)
    }

    @Test
    fun openAiSseParserFlagsMalformedAndParsesValid() {
        val bad = OpenAiSseParser.parseSseLineResult("data: {not-valid-json")
        assertTrue(bad is OpenAiSseResult.Malformed)

        val done = OpenAiSseParser.parseSseLineResult("data: [DONE]")
        assertTrue(done is OpenAiSseResult.Ignore)

        val good = OpenAiSseParser.parseSseLineResult("""data: {"choices":[{"delta":{"content":"hello"}}]}""")
        assertEquals(OpenAiSseResult.Delta("hello"), good)
        assertNull(OpenAiSseParser.parseSseLine("data: {broken"))
    }
}
