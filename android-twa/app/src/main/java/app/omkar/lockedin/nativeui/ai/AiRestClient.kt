package app.omkar.lockedin.nativeui.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class TutorMode(
    val id: String,
    val label: String,
    val shortHint: String
) {
    STEP_BY_STEP(
        id = "step_by_step",
        label = "Step-by-Step Tutor",
        shortHint = "Structured breakdown from first principles"
    ),
    QUICK_FORMULA(
        id = "quick_formula",
        label = "Quick Formula/Hint",
        shortHint = "Core formula, identity, or 2-line nudge"
    ),
    EXAM_TRAP(
        id = "exam_trap",
        label = "Exam Trap Check",
        shortHint = "Common pitfalls, edge cases & sign errors"
    )
}

data class ChatTurn(
    val role: String,
    val content: String
)

data class AiRestResponse(
    val ok: Boolean,
    val text: String = "",
    val httpCode: Int = 0,
    val errorMessage: String = "",
    val finishReason: String? = null
)

object AiRestClient {

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 45_000
    const val PLAIN_CONNECTION_ERROR = "AI couldn't reach the model — check your provider key or try again in a minute."

    internal fun inferTierForModel(
        provider: AiProvider,
        model: String,
        fallback: ModelTier = ModelTier.EFFICIENT
    ): ModelTier {
        val clean = model.trim()
        if (clean.isEmpty()) return fallback
        val capableSpec = ModelTierConfig.specFor(provider, ModelTier.CAPABLE)
        if (clean.equals(capableSpec.model, ignoreCase = true) ||
            clean.contains("pro", ignoreCase = true) ||
            clean.contains("reasoner", ignoreCase = true) ||
            clean.contains("helium", ignoreCase = true)
        ) {
            return ModelTier.CAPABLE
        }
        return fallback
    }

    internal fun formatDiagnosticError(
        httpCode: Int,
        rawBody: String,
        formattedMessage: String
    ): String {
        val trimmed = formattedMessage.trim()
        if (trimmed.isNotEmpty() &&
            AiDiagnostics.isInvalidKeyError(httpCode, rawBody) &&
            !AiDiagnostics.isInvalidKeyError(httpCode, trimmed)
        ) {
            return "Invalid API key ($httpCode): $trimmed"
        }
        return trimmed.ifBlank { rawBody }
    }

    internal fun recordAttemptOutcome(
        provider: AiProvider,
        tier: ModelTier,
        model: String,
        response: AiRestResponse,
        rawBody: String = ""
    ): AiRestResponse {
        if (response.ok) {
            AiDiagnostics.recordTierOk(provider, tier, model, response.httpCode)
        } else {
            val diagError = formatDiagnosticError(response.httpCode, rawBody, response.errorMessage)
            AiDiagnostics.recordTierError(provider, tier, model, response.httpCode, diagError)
        }
        return response
    }

    internal fun recordTierResult(
        provider: AiProvider,
        tier: ModelTier,
        model: String,
        httpCode: Int,
        rawBody: String = ""
    ) {
        if (httpCode in 200..299) {
            AiDiagnostics.recordTierOk(provider, tier, model, httpCode)
        } else {
            AiDiagnostics.recordTierError(provider, tier, model, httpCode, rawBody)
        }
    }

    internal fun buildGeminiGenerateUrl(
        model: String,
        apiVersion: String = "v1beta",
        stream: Boolean = false
    ): String {
        val encodedModel = URLEncoder.encode(model.trim(), "UTF-8")
        val suffix = if (stream) ":streamGenerateContent?alt=sse" else ":generateContent"
        return "https://generativelanguage.googleapis.com/$apiVersion/models/$encodedModel$suffix"
    }

    internal fun buildGeminiHeaders(apiKey: String, stream: Boolean = false): Map<String, String> = buildMap {
        put("x-goog-api-key", apiKey.trim())
        put("Content-Type", "application/json; charset=UTF-8")
        if (stream) put("Accept", "text/event-stream")
    }

    internal fun buildGeminiGenerateBody(
        systemPrompt: String,
        userParts: JSONArray,
        maxOutputTokens: Int = 2048,
        thinkingBudget: Int = 0,
        model: String = "",
        responseMimeType: String? = null,
        history: List<ChatTurn> = emptyList()
    ): String {
        val genConfig = JSONObject()
            .put("temperature", 0.3)
            .put("maxOutputTokens", maxOutputTokens)
        if (!responseMimeType.isNullOrBlank()) {
            genConfig.put("responseMimeType", responseMimeType)
        }
        if (thinkingBudget > 0 && model.contains("2.5", ignoreCase = true)) {
            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", thinkingBudget))
        }
        val contents = JSONArray()
        for (turn in history.takeLast(10)) {
            val role = if (turn.role.equals("assistant", ignoreCase = true) || turn.role.equals("model", ignoreCase = true)) "model" else "user"
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.content)))
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", userParts)
        )
        return JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            }
            put("contents", contents)
            put("generationConfig", genConfig)
        }.toString()
    }

    suspend fun testKey(
        provider: AiProvider,
        apiKey: String,
        model: String,
        baseUrl: String = ""
    ): AiRestResponse = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cheapSpec = ModelTierConfig.specFor(provider, ModelTier.CHEAP)
        val cleanModel = model.trim().ifBlank { cheapSpec.model }
        if (cleanKey.isBlank()) {
            return@withContext AiRestResponse(ok = false, errorMessage = "Enter a provider key first.")
        }

        when (provider) {
            AiProvider.GEMINI -> {
                val url = buildGeminiGenerateUrl(cleanModel, cheapSpec.apiVersion, stream = false)
                val payload = buildGeminiGenerateBody(
                    systemPrompt = "Reply with OK.",
                    userParts = JSONArray().put(JSONObject().put("text", "Classify: OK")),
                    maxOutputTokens = 8,
                    model = cleanModel
                )
                val (code, body) = executeHttp("POST", url, buildGeminiHeaders(cleanKey), payload)
                if (code in 200..299) {
                    AiDiagnostics.recordTierOk(provider, ModelTier.CHEAP, cleanModel, code)
                    AiRestResponse(ok = true, text = "Connected", httpCode = code)
                } else {
                    AiDiagnostics.recordTierError(provider, ModelTier.CHEAP, cleanModel, code, body)
                    val msg = if (AiDiagnostics.isInvalidKeyError(code, body)) {
                        "Invalid API key ($code) — check Settings → AI"
                    } else {
                        PLAIN_CONNECTION_ERROR
                    }
                    AiRestResponse(
                        ok = false,
                        httpCode = code,
                        errorMessage = msg
                    )
                }
            }
            AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM -> {
                val endpoint = chatCompletionsUrl(provider, baseUrl)
                if (endpoint.isBlank()) {
                    return@withContext AiRestResponse(ok = false, errorMessage = "Enter a valid Base URL first.")
                }
                val payload = JSONObject().apply {
                    put("model", cleanModel)
                    put("max_tokens", 8)
                    put("temperature", 0.0)
                    put(
                        "messages",
                        JSONArray().put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", "Classify: OK")
                        )
                    )
                }.toString()
                val headers = buildOpenAiHeaders(provider, cleanKey)
                val (code, body) = executeHttp("POST", endpoint, headers, payload)
                if (code in 200..299) {
                    AiDiagnostics.recordTierOk(provider, ModelTier.CHEAP, cleanModel, code)
                    AiRestResponse(ok = true, text = "Connected", httpCode = code)
                } else {
                    AiDiagnostics.recordTierError(provider, ModelTier.CHEAP, cleanModel, code, body)
                    val msg = if (AiDiagnostics.isInvalidKeyError(code, body)) {
                        "Invalid API key ($code) — check Settings → AI"
                    } else {
                        PLAIN_CONNECTION_ERROR
                    }
                    AiRestResponse(
                        ok = false,
                        httpCode = code,
                        errorMessage = msg
                    )
                }
            }
        }
    }

    suspend fun solveDoubt(
        config: ByokConfig,
        streamName: String,
        subject: String,
        mode: TutorMode,
        question: String,
        history: List<ChatTurn> = emptyList(),
        studentContextSummary: String? = null,
        taskHint: TaskHint = SenseiRouter.taskHintForMode(mode)
    ): AiRestResponse = withContext(Dispatchers.IO) {
        AiErrorFormatter.validatePrompt(question)?.let { msg ->
            return@withContext AiRestResponse(ok = false, errorMessage = msg)
        }
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext AiRestResponse(
                ok = false,
                errorMessage = "Add a provider key in Settings to use AI."
            )
        }

        val task = SenseiPrompts.taskForTutorMode(mode)
        val tuning = SenseiPrompts.resolveTuning(config, task)
        val baseSystemPrompt = SenseiPrompts.buildSystemPrompt(streamName, subject, task, null)
        val systemPrompt = SenseiContextAssembler.appendToSystemPrompt(baseSystemPrompt, studentContextSummary.orEmpty())
        val userPrompt = question.trim()

        val startTier = SenseiRouter.selectTier(taskHint)
        val chain = ModelTierConfig.fallbackChain(startTier)
        var lastResponse = AiRestResponse(ok = false, errorMessage = PLAIN_CONNECTION_ERROR)
        for (tier in chain) {
            val spec = ModelTierConfig.specFor(config.provider, tier)
            val modelToUse = if (tier == startTier && config.model.isNotBlank() && config.provider != AiProvider.GEMINI) {
                config.model.trim()
            } else {
                spec.model
            }
            val resp = when (config.provider) {
                AiProvider.GEMINI -> callGemini(
                    apiKey = cleanKey,
                    model = modelToUse,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    maxOutputTokens = minOf(tuning.maxOutputTokens, spec.maxTokens),
                    thinkingBudget = if (tier == ModelTier.CAPABLE) tuning.thinkingBudget else 0,
                    history = history,
                    apiVersion = spec.apiVersion,
                    tier = tier
                )
                AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM ->
                    callOpenAiCompatible(config.provider, cleanKey, modelToUse, config.baseUrl, systemPrompt, userPrompt, tier = tier)
            }
            if (resp.ok) {
                return@withContext resp
            }
            lastResponse = resp
            if (resp.httpCode != 404) {
                return@withContext resp
            }
        }
        lastResponse
    }

    suspend fun generateJarvisCheckIn(
        config: ByokConfig,
        subject: String,
        distractingApp: String,
        tier: ModelTier = ModelTier.FAST
    ): AiRestResponse =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext AiRestResponse(ok = false, errorMessage = "No BYOK key configured")
            val system = "You are Jarvis, a calm study check-in for a student. Return one short, kind question under 22 words, no markdown, tailored to the app and subject. Invite a quick doubt or return to focus."
            val user = "The student opened $distractingApp during their $subject study session. Write the check-in question."
            when (config.provider) {
                AiProvider.GEMINI -> callGemini(config.apiKey, config.model, system, user, tier = tier)
                AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM ->
                    callOpenAiCompatible(config.provider, config.apiKey, config.model, config.baseUrl, system, user, tier = tier)
            }
        }

    suspend fun generateWeeklyPlan(
        config: ByokConfig,
        aggregateSummary: String,
        tier: ModelTier = inferTierForModel(config.provider, config.model.trim().ifBlank { config.provider.defaultModel })
    ): AiRestResponse =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) {
                return@withContext AiRestResponse(ok = false, errorMessage = "No BYOK key configured")
            }
            val system = """
                You are an exam study coach. Given ONLY aggregate study numbers (14-day minutes, subject split, days since last studied, PYQ accuracy %, streak), output a 7-day study plan for Mon through Sun.
                Format exactly 7 lines, one per day:
                Mon | Subject | Topic or Focus (reason) | XX min
                Tue | ...
                Keep each line concise, actionable, and grounded in the numbers provided. Prioritize weak accuracy (<60%) and neglected subjects.
            """.trimIndent()
            val model = config.model.trim().ifBlank { config.provider.defaultModel }
            when (config.provider) {
                AiProvider.GEMINI -> callGemini(config.apiKey.trim(), model, system, aggregateSummary, tier = tier)
                AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM ->
                    callOpenAiCompatible(config.provider, config.apiKey.trim(), model, config.baseUrl, system, aggregateSummary, tier = tier)
            }
        }

    suspend fun generateStructuredJson(
        config: ByokConfig,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int = 2048,
        tier: ModelTier = inferTierForModel(config.provider, config.model.trim().ifBlank { config.provider.defaultModel })
    ): AiRestResponse = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext AiRestResponse(ok = false, errorMessage = "No BYOK key configured")
        }
        val model = config.model.trim().ifBlank { config.provider.defaultModel }
        when (config.provider) {
            AiProvider.GEMINI -> callGemini(
                apiKey = config.apiKey.trim(),
                model = model,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                responseMimeType = "application/json",
                maxOutputTokens = maxOutputTokens,
                tier = tier
            )
            AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM ->
                callOpenAiCompatible(config.provider, config.apiKey.trim(), model, config.baseUrl, systemPrompt, userPrompt, tier = tier)
        }
    }

    /**
     * User-approved Gemini Vision fallback when on-device ML Kit OCR is unavailable.
     * Never called without explicit user consent in the UI.
     */
    suspend fun generateStructuredJsonWithImage(
        config: ByokConfig,
        systemPrompt: String,
        userPrompt: String,
        jpegBytes: ByteArray,
        maxOutputTokens: Int = 2048,
        tier: ModelTier = inferTierForModel(config.provider, config.model.trim().ifBlank { config.provider.defaultModel })
    ): AiRestResponse = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext AiRestResponse(ok = false, errorMessage = "No BYOK key configured")
        }
        if (config.provider != AiProvider.GEMINI) {
            return@withContext AiRestResponse(
                ok = false,
                errorMessage = "Direct image vision fallback requires a Gemini BYOK key."
            )
        }
        val model = config.model.trim().ifBlank { config.provider.defaultModel }
        val base64 = java.util.Base64.getEncoder().encodeToString(jpegBytes)
        val userParts = JSONArray()
            .put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", base64)
                )
            )
            .put(JSONObject().put("text", userPrompt))
        callGeminiParts(
            apiKey = config.apiKey.trim(),
            model = model,
            systemPrompt = systemPrompt,
            userParts = userParts,
            responseMimeType = "application/json",
            maxOutputTokens = maxOutputTokens,
            tier = tier
        )
    }

    private fun buildSystemPrompt(
        streamName: String,
        subject: String,
        mode: TutorMode
    ): String {
        val modeInstruction = when (mode) {
            TutorMode.STEP_BY_STEP ->
                "Provide a clear, numbered step-by-step solution. State the core concept/formula first, show each algebraic or logical step cleanly, and end with a concise Final Answer."
            TutorMode.QUICK_FORMULA ->
                "Provide only the key formula(s), theorem, or a crisp 2-4 line hint so the student can solve the problem themselves without spoiling every step."
            TutorMode.EXAM_TRAP ->
                "Analyze the question for common exam traps, unit/sign mistakes, boundary conditions, and tricky distractors. Then summarize the safe verification check."
        }
        return "You are LOCKED-IN Study AI Tutor for a student in the \"$streamName\" stream, studying \"$subject\". " +
            "$modeInstruction Format clearly using Markdown headings (###), bold key terms (**...**), and code/formula blocks where helpful."
    }

    private fun callGemini(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        responseMimeType: String? = null,
        maxOutputTokens: Int = 2048,
        thinkingBudget: Int = 0,
        history: List<ChatTurn> = emptyList(),
        apiVersion: String = "v1beta",
        tier: ModelTier = inferTierForModel(AiProvider.GEMINI, model)
    ): AiRestResponse = callGeminiParts(
        apiKey = apiKey,
        model = model,
        systemPrompt = systemPrompt,
        userParts = JSONArray().put(JSONObject().put("text", userPrompt)),
        responseMimeType = responseMimeType,
        maxOutputTokens = maxOutputTokens,
        thinkingBudget = thinkingBudget,
        history = history,
        apiVersion = apiVersion,
        tier = tier
    )

    private fun callGeminiParts(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userParts: JSONArray,
        responseMimeType: String? = null,
        maxOutputTokens: Int = 2048,
        thinkingBudget: Int = 0,
        history: List<ChatTurn> = emptyList(),
        apiVersion: String = "v1beta",
        tier: ModelTier = inferTierForModel(AiProvider.GEMINI, model)
    ): AiRestResponse {
        val url = buildGeminiGenerateUrl(model, apiVersion, stream = false)
        val payload = buildGeminiGenerateBody(
            systemPrompt = systemPrompt,
            userParts = userParts,
            maxOutputTokens = maxOutputTokens,
            thinkingBudget = thinkingBudget,
            model = model,
            responseMimeType = responseMimeType,
            history = history
        )

        val (code, body) = executeHttp("POST", url, buildGeminiHeaders(apiKey), payload)
        if (code !in 200..299) {
            val resp = AiRestResponse(ok = false, httpCode = code, errorMessage = AiErrorFormatter.formatHttpError(code, body))
            return recordAttemptOutcome(AiProvider.GEMINI, tier, model, resp, body)
        }
        val response = try {
            val json = JSONObject(body)
            val candidates = json.optJSONArray("candidates")
            val first = candidates?.optJSONObject(0)
            val finishReason = first?.optString("finishReason", "")?.takeIf { it.isNotBlank() }
            val parts = first?.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    if (part.optBoolean("thought", false)) continue
                    val t = part.optString("text", "")
                    if (t.isNotBlank()) {
                        if (sb.isNotEmpty()) sb.append("\n")
                        sb.append(t)
                    }
                }
            }
            val answer = AiErrorFormatter.applyTruncationNotice(sb.toString().trim(), finishReason)
            if (answer.isBlank()) {
                AiRestResponse(ok = false, httpCode = code, errorMessage = "Empty response from Gemini.")
            } else {
                AiRestResponse(ok = true, text = answer, httpCode = code, finishReason = finishReason)
            }
        } catch (e: Exception) {
            AiRestResponse(ok = false, httpCode = code, errorMessage = "Parse error: ${e.message}")
        }
        return recordAttemptOutcome(AiProvider.GEMINI, tier, model, response, body)
    }

    private fun callOpenAiCompatible(
        provider: AiProvider,
        apiKey: String,
        model: String,
        baseUrl: String,
        systemPrompt: String,
        userPrompt: String,
        tier: ModelTier = inferTierForModel(provider, model)
    ): AiRestResponse {
        val url = chatCompletionsUrl(provider, baseUrl)
        if (url.isBlank()) {
            return AiRestResponse(ok = false, errorMessage = "Custom provider Base URL is missing.")
        }
        val payload = JSONObject().apply {
            put("model", model)
            put("temperature", 0.3)
            put("max_tokens", 2048)
            put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt))
            )
        }.toString()

        val headers = buildOpenAiHeaders(provider, apiKey)
        val (code, body) = executeHttp("POST", url, headers, payload)
        if (code !in 200..299) {
            val resp = AiRestResponse(ok = false, httpCode = code, errorMessage = formatHttpError(code, body))
            return recordAttemptOutcome(provider, tier, model, resp, body)
        }
        val response = try {
            val json = JSONObject(body)
            val choices = json.optJSONArray("choices")
            val msg = choices?.optJSONObject(0)?.optJSONObject("message")
            val content = msg?.optString("content", "")?.trim() ?: ""
            if (content.isBlank()) {
                AiRestResponse(ok = false, httpCode = code, errorMessage = "Empty response from ${provider.shortName}.")
            } else {
                AiRestResponse(ok = true, text = content, httpCode = code)
            }
        } catch (e: Exception) {
            AiRestResponse(ok = false, httpCode = code, errorMessage = "Parse error: ${e.message}")
        }
        return recordAttemptOutcome(provider, tier, model, response, body)
    }

    private fun chatCompletionsUrl(provider: AiProvider, customBaseUrl: String = ""): String = when (provider) {
        AiProvider.OPENROUTER -> "https://openrouter.ai/api/v1/chat/completions"
        AiProvider.DEEPSEEK -> "https://api.deepseek.com/v1/chat/completions"
        AiProvider.OPENAI -> "https://api.openai.com/v1/chat/completions"
        AiProvider.CUSTOM -> {
            val clean = customBaseUrl.trim().trimEnd('/')
            when {
                clean.isBlank() -> ""
                clean.endsWith("/chat/completions") -> clean
                else -> "$clean/chat/completions"
            }
        }
        AiProvider.GEMINI -> ""
    }

    private fun buildOpenAiHeaders(provider: AiProvider, apiKey: String): Map<String, String> {
        val headers = mutableMapOf("Authorization" to "Bearer $apiKey")
        if (provider == AiProvider.OPENROUTER) {
            headers["HTTP-Referer"] = "https://omkar5144s.github.io/locked-in-study/"
            headers["X-Title"] = "LOCKED-IN Study"
        }
        return headers
    }

    private fun executeHttp(
        method: String,
        urlString: String,
        headers: Map<String, String>,
        body: String?
    ): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    val bytes = body.toByteArray(StandardCharsets.UTF_8)
                    setFixedLengthStreamingMode(bytes.size)
                    val os: OutputStream = outputStream
                    os.write(bytes)
                    os.close()
                }
            }
            val code = conn.responseCode
            val stream: InputStream? = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = readStream(stream)
            code to text
        } catch (e: Exception) {
            0 to (e.message ?: e.javaClass.simpleName)
        } finally {
            conn?.disconnect()
        }
    }

    private fun readStream(stream: InputStream?): String {
        if (stream == null) return ""
        return try {
            val bos = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var n: Int
            while (stream.read(buf).also { n = it } != -1) {
                bos.write(buf, 0, n)
            }
            stream.close()
            bos.toString("UTF-8")
        } catch (_: Exception) {
            ""
        }
    }

    private fun formatHttpError(code: Int, rawBody: String): String {
        if (code == 0) {
            return "Network error: ${rawBody.ifBlank { "Unable to reach provider" }}"
        }
        val detail = try {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message", "")
                ?.ifBlank { obj.optString("message", "") }
                ?: rawBody
        } catch (_: Exception) {
            rawBody
        }.trim().take(160)
        return if (detail.isNotBlank()) "HTTP $code: $detail" else "HTTP $code"
    }

    /**
     * M3: True SSE streaming via Flow<String> for both Gemini (`streamGenerateContent?alt=sse`)
     * and OpenAI-compatible providers (`stream: true`). Cancelling collection aborts the HTTP
     * connection immediately. Falls back to non-streaming automatically if SSE fails.
     */
    internal fun streamFlowWithRunner(
        activeConn: AtomicReference<HttpURLConnection?>,
        runner: (emit: (String) -> Unit) -> Unit
    ): Flow<String> = callbackFlow {
        val job = launch(Dispatchers.IO) {
            val err = runCatching {
                runner { delta -> trySend(delta) }
            }.exceptionOrNull()
            if (err != null) close(err) else close()
        }
        awaitClose {
            job.cancel()
            runCatching { activeConn.getAndSet(null)?.disconnect() }
        }
    }.flowOn(Dispatchers.IO)

    fun streamFlow(
        config: ByokConfig,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int = 900,
        thinkingBudget: Int = 0,
        history: List<ChatTurn> = emptyList(),
        tier: ModelTier = inferTierForModel(config.provider, config.model.trim().ifBlank { config.provider.defaultModel })
    ): Flow<String> {
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isBlank()) {
            return callbackFlow { close(IllegalStateException("No API key configured.")) }
        }
        val model = config.model.trim().ifBlank { config.provider.defaultModel }
        val activeConn = AtomicReference<HttpURLConnection?>(null)
        return streamFlowWithRunner(activeConn) { emit ->
            val emitted = when (config.provider) {
                AiProvider.GEMINI -> streamGeminiSseRaw(
                    cleanKey, model, systemPrompt, userPrompt, maxOutputTokens, thinkingBudget, history, activeConn, tier, emit
                )
                AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM -> streamOpenAiSseRaw(
                    config.provider, cleanKey, model, config.baseUrl, systemPrompt, userPrompt, maxOutputTokens, history, activeConn, tier, emit
                )
            }
            if (!emitted) {
                // Fallback to non-streaming when SSE yields no chunks.
                val fallback = when (config.provider) {
                    AiProvider.GEMINI -> callGemini(cleanKey, model, systemPrompt, userPrompt, null, maxOutputTokens, thinkingBudget, history, tier = tier)
                    else -> callOpenAiCompatible(config.provider, cleanKey, model, config.baseUrl, systemPrompt, userPrompt, tier = tier)
                }
                if (fallback.ok && fallback.text.isNotBlank()) {
                    emit(fallback.text)
                } else {
                    error(fallback.errorMessage.ifBlank { AiErrorFormatter.NETWORK_FAIL })
                }
            }
        }
    }

    private fun streamGeminiSseRaw(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int,
        thinkingBudget: Int,
        history: List<ChatTurn>,
        activeConn: AtomicReference<HttpURLConnection?>,
        tier: ModelTier = inferTierForModel(AiProvider.GEMINI, model),
        onDelta: (String) -> Unit
    ): Boolean {
        val url = buildGeminiGenerateUrl(model, "v1beta", stream = true)
        val genConfig = JSONObject()
            .put("temperature", 0.3)
            .put("maxOutputTokens", maxOutputTokens)
        if (thinkingBudget > 0 && model.contains("2.5", ignoreCase = true)) {
            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", thinkingBudget))
        }
        val contents = JSONArray()
        for (turn in history.takeLast(10)) {
            val role = if (turn.role.equals("assistant", ignoreCase = true) || turn.role.equals("model", ignoreCase = true)) "model" else "user"
            contents.put(JSONObject().put("role", role).put("parts", JSONArray().put(JSONObject().put("text", turn.content))))
        }
        contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", userPrompt))))
        val payload = JSONObject().apply {
            put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            put("contents", contents)
            put("generationConfig", genConfig)
        }.toString()

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            buildGeminiHeaders(apiKey, stream = true).forEach { (k, v) -> setRequestProperty(k, v) }
            val bytes = payload.toByteArray(StandardCharsets.UTF_8)
            setFixedLengthStreamingMode(bytes.size)
            outputStream.use { it.write(bytes) }
        }
        activeConn.set(conn)
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = readStream(conn.errorStream)
                val errMsg = AiErrorFormatter.formatHttpError(code, errBody)
                recordTierResult(AiProvider.GEMINI, tier, model, code, formatDiagnosticError(code, errBody, errMsg))
                error(errMsg)
            }
            recordTierResult(AiProvider.GEMINI, tier, model, code)
            var any = false
            BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { reader ->
                val parser = GeminiSseChunkBuffer()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val delta = parser.feedLine(line ?: continue) ?: continue
                    any = true
                    onDelta(delta)
                }
                parser.flush()?.let { delta ->
                    any = true
                    onDelta(delta)
                }
            }
            any
        } finally {
            activeConn.compareAndSet(conn, null)
            conn.disconnect()
        }
    }

    private fun streamOpenAiSseRaw(
        provider: AiProvider,
        apiKey: String,
        model: String,
        baseUrl: String,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int,
        history: List<ChatTurn>,
        activeConn: AtomicReference<HttpURLConnection?>,
        tier: ModelTier = inferTierForModel(provider, model),
        onDelta: (String) -> Unit
    ): Boolean {
        val endpoint = chatCompletionsUrl(provider, baseUrl)
        if (endpoint.isBlank()) error("Enter a valid Base URL first.")
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", systemPrompt))
        for (turn in history.takeLast(10)) {
            val role = if (turn.role.equals("model", ignoreCase = true) || turn.role.equals("assistant", ignoreCase = true)) "assistant" else "user"
            messages.put(JSONObject().put("role", role).put("content", turn.content))
        }
        messages.put(JSONObject().put("role", "user").put("content", userPrompt))
        val payload = JSONObject().apply {
            put("model", model)
            put("stream", true)
            put("max_tokens", maxOutputTokens)
            put("temperature", 0.3)
            put("messages", messages)
        }.toString()

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            buildOpenAiHeaders(provider, apiKey).forEach { (k, v) -> setRequestProperty(k, v) }
            val bytes = payload.toByteArray(StandardCharsets.UTF_8)
            setFixedLengthStreamingMode(bytes.size)
            outputStream.use { it.write(bytes) }
        }
        activeConn.set(conn)
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = readStream(conn.errorStream)
                val errMsg = AiErrorFormatter.formatHttpError(code, errBody)
                recordTierResult(provider, tier, model, code, formatDiagnosticError(code, errBody, errMsg))
                error(errMsg)
            }
            recordTierResult(provider, tier, model, code)
            var any = false
            var consecutiveMalformed = 0
            BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val result = OpenAiSseParser.parseSseLineResult(line ?: continue)
                    when (result) {
                        is OpenAiSseResult.Delta -> {
                            consecutiveMalformed = 0
                            any = true
                            onDelta(result.text)
                        }
                        OpenAiSseResult.Malformed -> {
                            consecutiveMalformed += 1
                            runCatching { android.util.Log.w("AiRestClient", "Malformed OpenAI SSE chunk ($consecutiveMalformed)") }
                            if (consecutiveMalformed > OpenAiSseParser.MAX_CONSECUTIVE_MALFORMED) {
                                error("Stream aborted: too many malformed SSE chunks.")
                            }
                        }
                        OpenAiSseResult.Ignore -> {
                            // Keep-alive, [DONE], or non-text event.
                        }
                    }
                }
            }
            any
        } finally {
            activeConn.compareAndSet(conn, null)
            conn.disconnect()
        }
    }

    /**
     * Streams an explanation using real Gemini or OpenAI SSE.
     */
    suspend fun streamExplanation(
        config: ByokConfig,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int = 1024,
        thinkingBudget: Int = 0,
        activeConn: AtomicReference<HttpURLConnection?> = AtomicReference(null),
        tier: ModelTier = inferTierForModel(config.provider, config.model.trim().ifBlank { config.provider.defaultModel }),
        onDelta: suspend (String) -> Unit
    ): AiRestResponse = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext AiRestResponse(ok = false, errorMessage = "No BYOK key configured")
        }
        val cleanKey = config.apiKey.trim()
        val model = config.model.trim().ifBlank { config.provider.defaultModel }
        when (config.provider) {
            AiProvider.GEMINI -> streamGeminiSse(
                apiKey = cleanKey,
                model = model,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                maxOutputTokens = maxOutputTokens,
                thinkingBudget = thinkingBudget,
                activeConn = activeConn,
                tier = tier,
                onDelta = onDelta
            )
            AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM -> {
                val acc = StringBuilder()
                val err = runCatching {
                    streamOpenAiSseRaw(
                        config.provider,
                        cleanKey,
                        model,
                        config.baseUrl,
                        systemPrompt,
                        userPrompt,
                        maxOutputTokens,
                        emptyList(),
                        activeConn,
                        tier
                    ) { d ->
                        acc.append(d)
                        runBlocking { withContext(Dispatchers.Main) { onDelta(d) } }
                    }
                }.exceptionOrNull()
                if (err == null && acc.isNotEmpty()) {
                    AiRestResponse(ok = true, text = acc.toString().trim(), httpCode = 200)
                } else {
                    callOpenAiCompatible(config.provider, cleanKey, model, config.baseUrl, systemPrompt, userPrompt, tier = tier)
                }
            }
        }
    }

    private suspend fun streamGeminiSse(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int,
        thinkingBudget: Int = 0,
        activeConn: AtomicReference<HttpURLConnection?> = AtomicReference(null),
        tier: ModelTier = inferTierForModel(AiProvider.GEMINI, model),
        onDelta: suspend (String) -> Unit
    ): AiRestResponse {
        val url = buildGeminiGenerateUrl(model, "v1beta", stream = true)

        val genConfig = JSONObject()
            .put("temperature", 0.3)
            .put("maxOutputTokens", maxOutputTokens)
        if (thinkingBudget > 0 && model.contains("2.5", ignoreCase = true)) {
            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", thinkingBudget))
        }
        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                )
            )
            put("generationConfig", genConfig)
        }.toString()

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                buildGeminiHeaders(apiKey, stream = true).forEach { (k, v) -> setRequestProperty(k, v) }
                val bytes = payload.toByteArray(StandardCharsets.UTF_8)
                setFixedLengthStreamingMode(bytes.size)
                outputStream.use { it.write(bytes) }
            }
            activeConn.set(conn)
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = readStream(conn.errorStream)
                val errMsg = formatHttpError(code, errBody)
                recordTierResult(AiProvider.GEMINI, tier, model, code, formatDiagnosticError(code, errBody, errMsg))
                return AiRestResponse(ok = false, httpCode = code, errorMessage = errMsg)
            }
            recordTierResult(AiProvider.GEMINI, tier, model, code)
            val reader = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8))
            val fullText = GeminiSseParser.parseStream(reader) { delta ->
                withContext(Dispatchers.Main) { onDelta(delta) }
            }
            if (fullText.isBlank()) {
                AiRestResponse(ok = false, httpCode = code, errorMessage = "Empty streaming response from Gemini.")
            } else {
                AiRestResponse(ok = true, text = fullText.trim(), httpCode = code)
            }
        } catch (e: Exception) {
            AiRestResponse(ok = false, httpCode = 0, errorMessage = e.message ?: e.javaClass.simpleName)
        } finally {
            conn?.let { activeConn.compareAndSet(it, null) }
            conn?.disconnect()
        }
    }
}

/**
 * Buffers split JSON SSE lines until a complete JSON object can be parsed.
 */
class GeminiSseChunkBuffer {
    private val pending = StringBuilder()

    fun feedLine(line: String): String? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) {
            return flush()
        }
        if (trimmed.startsWith("data:")) {
            val jsonPart = trimmed.removePrefix("data:").trim()
            if (jsonPart.isBlank() || jsonPart == "[DONE]") return null
            if (pending.isNotEmpty()) pending.setLength(0)
            val parsed = GeminiSseParser.parseJsonPayload(jsonPart)
            if (parsed != null) return parsed
            // Incomplete JSON split across lines; buffer until complete.
            pending.append(jsonPart)
            return null
        }
        if (pending.isNotEmpty()) {
            pending.append(trimmed)
            val parsed = GeminiSseParser.parseJsonPayload(pending.toString())
            if (parsed != null) {
                pending.setLength(0)
                return parsed
            }
        }
        return null
    }

    fun flush(): String? {
        if (pending.isEmpty()) return null
        val text = GeminiSseParser.parseJsonPayload(pending.toString())
        pending.setLength(0)
        return text
    }
}

/**
 * Pure-JVM SSE parser for Gemini `streamGenerateContent?alt=sse` responses.
 * Uses org.json.JSONObject so `\uXXXX` and all standard JSON escapes decode accurately.
 */
object GeminiSseParser {
    fun parseSseLine(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) return null
        val jsonPart = trimmed.removePrefix("data:").trim()
        if (jsonPart.isBlank() || jsonPart == "[DONE]") return null
        return parseJsonPayload(jsonPart)
    }

    internal fun parseJsonPayload(jsonPart: String): String? {
        val obj = runCatching { JSONObject(jsonPart) }.getOrNull() ?: return null
        val candidates = obj.optJSONArray("candidates") ?: return null
        val sb = StringBuilder()
        for (cIdx in 0 until candidates.length()) {
            val candidate = candidates.optJSONObject(cIdx) ?: continue
            val content = candidate.optJSONObject("content") ?: continue
            val parts = content.optJSONArray("parts") ?: continue
            for (pIdx in 0 until parts.length()) {
                val part = parts.optJSONObject(pIdx) ?: continue
                if (part.optBoolean("thought", false)) continue
                val text = part.optString("text", "")
                if (text.isNotEmpty()) sb.append(text)
            }
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }

    suspend fun parseStream(reader: BufferedReader, onDelta: suspend (String) -> Unit): String {
        val acc = StringBuilder()
        val buffer = GeminiSseChunkBuffer()
        var line: String?
        while (reader.readLine().also { line = it } != null) {
            val delta = buffer.feedLine(line ?: continue) ?: continue
            acc.append(delta)
            onDelta(delta)
        }
        buffer.flush()?.let { delta ->
            acc.append(delta)
            onDelta(delta)
        }
        return acc.toString()
    }
}

sealed interface OpenAiSseResult {
    data class Delta(val text: String) : OpenAiSseResult
    data object Malformed : OpenAiSseResult
    data object Ignore : OpenAiSseResult
}

/**
 * Pure-JVM SSE parser for OpenAI-compatible `chat/completions` (`stream: true`) responses.
 */
object OpenAiSseParser {
    const val MAX_CONSECUTIVE_MALFORMED = 3

    fun parseSseLineResult(line: String): OpenAiSseResult {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) return OpenAiSseResult.Ignore
        val jsonPart = trimmed.removePrefix("data:").trim()
        if (jsonPart.isBlank() || jsonPart == "[DONE]") return OpenAiSseResult.Ignore
        return try {
            val obj = JSONObject(jsonPart)
            val choices = obj.optJSONArray("choices") ?: return OpenAiSseResult.Ignore
            val first = choices.optJSONObject(0) ?: return OpenAiSseResult.Ignore
            val delta = first.optJSONObject("delta") ?: return OpenAiSseResult.Ignore
            val content = delta.optString("content", "")
            if (content.isNotEmpty()) OpenAiSseResult.Delta(content) else OpenAiSseResult.Ignore
        } catch (_: Exception) {
            OpenAiSseResult.Malformed
        }
    }

    fun parseSseLine(line: String): String? =
        (parseSseLineResult(line) as? OpenAiSseResult.Delta)?.text
}
