package app.omkar.lockedin.nativeui.ai

import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/** BYOK network/validation failures. Messages are user-safe, never contain keys. */
sealed class ByokFailure(message: String) : Exception(message) {
    class NoKey : ByokFailure("No API key saved")
    class InvalidKey : ByokFailure("Key invalid")
    class NetworkError(cause: Throwable? = null) : ByokFailure("Couldn't reach provider")
    class ProviderError(val code: Int) : ByokFailure("Provider error $code")
    object CircuitOpen : ByokFailure("AI paused after repeated failures. Try again later.")
    class EmptyResponse : ByokFailure("Empty AI response")
}

data class HttpResult(val code: Int, val body: String)

/** Injectable HTTP transport so ByokClient is testable with a mock. */
interface HttpTransport {
    fun post(url: String, headers: Map<String, String>, body: String, timeoutMs: Int): HttpResult
}

object UrlConnectionTransport : HttpTransport {
    override fun post(url: String, headers: Map<String, String>, body: String, timeoutMs: Int): HttpResult {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return HttpResult(code, text)
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Milestone C4 BYOK client.
 * - Gemini + OpenAI REST calls, 8s timeout.
 * - Circuit breaker: 3 consecutive failures opens for 10 minutes.
 * - LRU cache of 30 responses keyed by (provider, promptHash).
 * - No key saved -> [ByokFailure.NoKey].
 */
class ByokClient(
    private val keyStore: AiKeyStore,
    private val transport: HttpTransport = UrlConnectionTransport,
    private val cacheMax: Int = CACHE_MAX,
    private val circuitOpenMs: Long = CIRCUIT_OPEN_MS,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    private val cache = object : LinkedHashMap<String, String>(cacheMax, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > cacheMax
    }
    private var consecutiveFailures = 0
    private var circuitOpenedAtMs: Long? = null

    fun callGemini(prompt: String, systemContext: String = ""): Result<String> =
        call(ByokProvider.GEMINI, prompt, systemContext)

    fun callOpenAi(prompt: String, systemContext: String = ""): Result<String> =
        call(ByokProvider.OPENAI, prompt, systemContext)

    /** Milestone D6: chapter-level explanation using the student's weak-concept context. */
    fun callExplainChapter(
        chapter: String,
        subject: String,
        studentContext: String = ""
    ): Result<String> {
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.ExplainChapterLogic.prompt(chapter, subject),
            app.omkar.lockedin.nativeui.data.ExplainChapterLogic.systemContext(studentContext)
        )
    }

    /** Milestone D7: AI check of lassoed rough work; garbled OCR is rejected before any call. */
    fun callCheckStep(
        extractedText: String,
        studentContext: String = ""
    ): Result<String> {
        if (!app.omkar.lockedin.nativeui.data.CheckStepLogic.isUsableOcr(extractedText)) {
            return Result.failure(ByokFailure.EmptyResponse())
        }
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.CheckStepLogic.prompt(extractedText),
            app.omkar.lockedin.nativeui.data.CheckStepLogic.systemContext(studentContext)
        )
    }

    /** Milestone E7: convert lassoed whiteboard text into 3 fill-in-the-blank MCQs. */
    fun callMakeBlanks(
        extractedText: String,
        studentContext: String = ""
    ): Result<String> {
        if (!app.omkar.lockedin.nativeui.data.CheckStepLogic.isUsableOcr(extractedText)) {
            return Result.failure(ByokFailure.EmptyResponse())
        }
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.MakeBlanksLogic.prompt(extractedText),
            app.omkar.lockedin.nativeui.data.CheckStepLogic.systemContext(studentContext)
        )
    }

    /** Milestone E8: AI-graded written explanation on a PYQ question. */
    fun callGradeAnswer(
        question: String,
        solution: String,
        userAnswer: String,
        studentContext: String = ""
    ): Result<String> {
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.GradeAnswerLogic.prompt(question, solution, userAnswer),
            app.omkar.lockedin.nativeui.data.CheckStepLogic.systemContext(studentContext)
        )
    }

    /** Milestone D8: focus/avoid suggestion from the AI, parsed into a typed result. */
    fun callSessionStarter(studentContext: String = ""): Result<app.omkar.lockedin.nativeui.data.StarterSuggestion> {
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.SessionStarterLogic.prompt(),
            app.omkar.lockedin.nativeui.data.SessionStarterLogic.systemContext(studentContext)
        ).mapCatching { text ->
            app.omkar.lockedin.nativeui.data.SessionStarterLogic.parse(text)
                ?: throw ByokFailure.EmptyResponse()
        }
    }

    /** Milestone F7: Syllabus Gap Finder — compares PDF syllabus text against tracked chapters. */
    fun callSyllabusGap(
        pdfText: String,
        currentSyllabusList: List<String>
    ): Result<List<app.omkar.lockedin.nativeui.data.SyllabusGapLogic.GapItem>> {
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.SyllabusGapLogic.prompt(pdfText, currentSyllabusList),
            ""
        ).map { text ->
            val parsed = app.omkar.lockedin.nativeui.data.SyllabusGapLogic.parseAiResponse(text)
            parsed.ifEmpty { app.omkar.lockedin.nativeui.data.SyllabusGapLogic.keywordFallback(pdfText, currentSyllabusList) }
        }
    }

    /** Milestone F8: Note Structuring — converts messy notes into a structured markdown outline. */
    fun callStructureNote(
        rawText: String
    ): Result<app.omkar.lockedin.nativeui.data.NoteStructuringLogic.StructuredNote> {
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.NoteStructuringLogic.prompt(rawText),
            ""
        ).map { text ->
            app.omkar.lockedin.nativeui.data.NoteStructuringLogic.parse(text)
        }
    }

    /** Milestone F10: Concept Map Builder — generates a topic concept map JSON tree. */
    fun callConceptMap(
        topic: String,
        fallbackEdges: List<app.omkar.lockedin.nativeui.data.ConceptGraphLogic.Edge> = emptyList()
    ): Result<app.omkar.lockedin.nativeui.data.ConceptMapLogic.ConceptMap> {
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.ConceptMapLogic.prompt(topic),
            ""
        ).map { text ->
            app.omkar.lockedin.nativeui.data.ConceptMapLogic.parseAiResponse(text, topic)
                ?: app.omkar.lockedin.nativeui.data.ConceptMapLogic.fallbackFromGraph(topic, fallbackEdges)
        }
    }

    /** Milestone G7: Weak-Topic 7-Day Path generator with offline ConceptGraph fallback. */
    fun callWeakTopicPath(
        chapter: String,
        subject: String,
        studentContextJson: String,
        prerequisites: List<String> = emptyList()
    ): Result<app.omkar.lockedin.nativeui.data.WeakTopicPathLogic.PathPlan> {
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.WeakTopicPathLogic.prompt(chapter, subject, studentContextJson),
            ""
        ).map { text ->
            app.omkar.lockedin.nativeui.data.WeakTopicPathLogic.parseAiResponse(text, chapter, subject)
                ?: app.omkar.lockedin.nativeui.data.WeakTopicPathLogic.fallbackPlan(chapter, subject, prerequisites)
        }
    }

    /** Milestone G9: Custom Question Generator (BYOK AI). */
    fun callGenerateQuestions(
        spec: app.omkar.lockedin.nativeui.data.CustomQuestionGeneratorLogic.Spec,
        studentContextJson: String = ""
    ): Result<List<app.omkar.lockedin.nativeui.data.CustomQuestionGeneratorLogic.GeneratedQuestion>> {
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.CustomQuestionGeneratorLogic.prompt(spec, studentContextJson),
            ""
        ).map { text ->
            app.omkar.lockedin.nativeui.data.CustomQuestionGeneratorLogic.parseAiResponse(text, spec)
        }
    }

    /** Milestone G10: Explanation Grader (BYOK AI). */
    fun callGradeExplanation(
        concept: String,
        userExplanation: String,
        studentContextJson: String = ""
    ): Result<app.omkar.lockedin.nativeui.data.ExplanationGraderLogic.ExplanationGrade?> {
        val provider = keyStore.activeProvider() ?: return Result.failure(ByokFailure.NoKey())
        return call(
            provider,
            app.omkar.lockedin.nativeui.data.ExplanationGraderLogic.prompt(concept, userExplanation, studentContextJson),
            ""
        ).map { text ->
            app.omkar.lockedin.nativeui.data.ExplanationGraderLogic.parseAiResponse(text)
        }
    }

    fun call(provider: ByokProvider, prompt: String, systemContext: String = ""): Result<String> {
        if (app.omkar.lockedin.nativeui.data.OfflineStateManager.isOffline.value) {
            return Result.failure(IllegalStateException("AI unavailable — offline"))
        }
        val key = keyStore.getKey(provider) ?: return Result.failure(ByokFailure.NoKey())
        if (isCircuitOpen()) return Result.failure(ByokFailure.CircuitOpen)

        val cacheKey = "${provider.id}:${hash(prompt + "\u0000" + systemContext)}"
        synchronized(cache) { cache[cacheKey] }?.let { return Result.success(it) }

        val response = try {
            when (provider) {
                ByokProvider.GEMINI -> {
                    val url = GEMINI_URL + key
                    val res = transport.post(
                        url = url,
                        headers = emptyMap(),
                        body = buildGeminiRequest(prompt, systemContext),
                        timeoutMs = TIMEOUT_MS
                    )
                    handle(res) { parseGeminiResponse(it) }
                }
                ByokProvider.OPENAI -> {
                    val res = transport.post(
                        url = OPENAI_URL,
                        headers = mapOf("Authorization" to "Bearer $key"),
                        body = buildOpenAiRequest(prompt, systemContext),
                        timeoutMs = TIMEOUT_MS
                    )
                    handle(res) { parseOpenAiResponse(it) }
                }
            }
        } catch (e: ByokFailure) {
            recordFailure()
            return Result.failure(e)
        } catch (e: Exception) {
            recordFailure()
            return Result.failure(ByokFailure.NetworkError(e))
        }

        return response.fold(
            onSuccess = { text ->
                recordSuccess()
                synchronized(cache) { cache[cacheKey] = text }
                Result.success(text)
            },
            onFailure = {
                recordFailure()
                Result.failure(it)
            }
        )
    }

    private fun handle(res: HttpResult, parse: (String) -> String): Result<String> = when {
        res.code == 401 || res.code == 403 -> Result.failure(ByokFailure.InvalidKey())
        res.code in 200..299 -> runCatching { parse(res.body) }
            .fold(
                onSuccess = { if (it.isBlank()) Result.failure(ByokFailure.EmptyResponse()) else Result.success(it) },
                onFailure = { Result.failure(ByokFailure.EmptyResponse()) }
            )
        else -> Result.failure(ByokFailure.ProviderError(res.code))
    }

    fun isCircuitOpen(now: Long = nowMs()): Boolean {
        val openedAt = circuitOpenedAtMs ?: return false
        if (now - openedAt >= circuitOpenMs) {
            resetCircuit()
            return false
        }
        return true
    }

    private fun recordFailure() {
        consecutiveFailures++
        if (consecutiveFailures >= CIRCUIT_FAILURE_THRESHOLD) {
            circuitOpenedAtMs = nowMs()
        }
    }

    private fun recordSuccess() {
        resetCircuit()
    }

    private fun resetCircuit() {
        consecutiveFailures = 0
        circuitOpenedAtMs = null
    }

    /** 1-token validation call used by the onboarding "Validate" button. */
    fun validateKey(provider: ByokProvider, key: String): Result<String> {
        val clean = key.trim()
        if (clean.isEmpty()) return Result.failure(ByokFailure.InvalidKey())
        val tempStore = AiKeyStore(InMemoryKeyBackend().also { it.putString(provider.prefKey, clean) })
        return ByokClient(tempStore, transport, nowMs = nowMs).call(provider, "Reply with OK", "")
    }

    companion object {
        const val TIMEOUT_MS = 8_000
        const val CIRCUIT_FAILURE_THRESHOLD = 3
        const val CIRCUIT_OPEN_MS = 10 * 60 * 1000L
        const val CACHE_MAX = 30
        const val GEMINI_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="
        const val OPENAI_URL = "https://api.openai.com/v1/chat/completions"

        fun buildGeminiRequest(prompt: String, systemContext: String): String {
            val contents = JSONArray()
            if (systemContext.isNotBlank()) {
                contents.put(
                    JSONObject().put(
                        "role", "user"
                    ).put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", "System context:\n$systemContext"))
                    )
                )
            }
            contents.put(
                JSONObject().put("role", "user").put(
                    "parts", JSONArray().put(JSONObject().put("text", prompt))
                )
            )
            return JSONObject().put("contents", contents).toString()
        }

        fun buildOpenAiRequest(prompt: String, systemContext: String): String {
            val messages = JSONArray()
            if (systemContext.isNotBlank()) {
                messages.put(JSONObject().put("role", "system").put("content", systemContext))
            }
            messages.put(JSONObject().put("role", "user").put("content", prompt))
            return JSONObject()
                .put("model", "gpt-4o-mini")
                .put("messages", messages)
                .toString()
        }

        fun parseGeminiResponse(body: String): String {
            val root = JSONObject(body)
            val candidates = root.optJSONArray("candidates") ?: return ""
            val first = candidates.optJSONObject(0) ?: return ""
            val parts = first.optJSONObject("content")?.optJSONArray("parts") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                sb.append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
            }
            return sb.toString().trim()
        }

        fun parseOpenAiResponse(body: String): String {
            val root = JSONObject(body)
            val choices = root.optJSONArray("choices") ?: return ""
            val first = choices.optJSONObject(0) ?: return ""
            return first.optJSONObject("message")?.optString("content", "").orEmpty().trim()
        }

        private fun hash(text: String): String = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}

/** In-memory key backend for tests only. */
class InMemoryKeyBackend : AiKeyBackend {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    override fun clear() = map.clear()
}
