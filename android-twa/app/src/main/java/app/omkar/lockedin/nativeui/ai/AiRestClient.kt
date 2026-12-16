package app.omkar.lockedin.nativeui.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

data class AiRestResponse(
    val ok: Boolean,
    val text: String = "",
    val httpCode: Int = 0,
    val errorMessage: String = ""
)

object AiRestClient {

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 45_000

    suspend fun testKey(
        provider: AiProvider,
        apiKey: String,
        model: String,
        baseUrl: String = ""
    ): AiRestResponse = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().ifBlank { provider.defaultModel }
        if (cleanKey.isBlank()) {
            return@withContext AiRestResponse(ok = false, errorMessage = "Enter an API key first.")
        }

        when (provider) {
            AiProvider.GEMINI -> {
                val encodedModel = URLEncoder.encode(cleanModel, "UTF-8")
                val encodedKey = URLEncoder.encode(cleanKey, "UTF-8")
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel?key=$encodedKey"
                val (code, body) = executeHttp("GET", url, emptyMap(), null)
                if (code in 200..299) {
                    AiRestResponse(ok = true, text = "Connected", httpCode = code)
                } else {
                    AiRestResponse(
                        ok = false,
                        httpCode = code,
                        errorMessage = formatHttpError(code, body)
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
                                .put("content", "Reply with OK.")
                        )
                    )
                }.toString()
                val headers = buildOpenAiHeaders(provider, cleanKey)
                val (code, body) = executeHttp("POST", endpoint, headers, payload)
                if (code in 200..299) {
                    AiRestResponse(ok = true, text = "Connected", httpCode = code)
                } else {
                    AiRestResponse(
                        ok = false,
                        httpCode = code,
                        errorMessage = formatHttpError(code, body)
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
        question: String
    ): AiRestResponse = withContext(Dispatchers.IO) {
        val cleanKey = config.apiKey.trim()
        val cleanModel = config.model.trim().ifBlank { config.provider.defaultModel }
        if (cleanKey.isBlank()) {
            return@withContext AiRestResponse(
                ok = false,
                errorMessage = "No API key configured. Open Settings -> AI Key / BYOK to add one."
            )
        }

        val systemPrompt = buildSystemPrompt(streamName, subject, mode)
        val userPrompt = question.trim()

        when (config.provider) {
            AiProvider.GEMINI -> callGemini(cleanKey, cleanModel, systemPrompt, userPrompt)
            AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM ->
                callOpenAiCompatible(config.provider, cleanKey, cleanModel, config.baseUrl, systemPrompt, userPrompt)
        }
    }

    suspend fun generateJarvisCheckIn(config: ByokConfig, subject: String, distractingApp: String): AiRestResponse =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext AiRestResponse(ok = false, errorMessage = "No BYOK key configured")
            val system = "You are Jarvis, a calm study check-in for a student. Return one short, kind question under 22 words, no markdown, tailored to the app and subject. Invite a quick doubt or return to focus."
            val user = "The student opened $distractingApp during their $subject study session. Write the check-in question."
            when (config.provider) {
                AiProvider.GEMINI -> callGemini(config.apiKey, config.model, system, user)
                AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM ->
                    callOpenAiCompatible(config.provider, config.apiKey, config.model, config.baseUrl, system, user)
            }
        }

    suspend fun generateWeeklyPlan(config: ByokConfig, aggregateSummary: String): AiRestResponse =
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
            when (config.provider) {
                AiProvider.GEMINI -> callGemini(config.apiKey.trim(), config.model.trim().ifBlank { config.provider.defaultModel }, system, aggregateSummary)
                AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM ->
                    callOpenAiCompatible(config.provider, config.apiKey.trim(), config.model.trim().ifBlank { config.provider.defaultModel }, config.baseUrl, system, aggregateSummary)
            }
        }

    suspend fun generateStructuredJson(
        config: ByokConfig,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int = 2048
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
                maxOutputTokens = maxOutputTokens
            )
            AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM ->
                callOpenAiCompatible(config.provider, config.apiKey.trim(), model, config.baseUrl, systemPrompt, userPrompt)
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
        maxOutputTokens: Int = 2048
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
            maxOutputTokens = maxOutputTokens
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
        maxOutputTokens: Int = 2048
    ): AiRestResponse = callGeminiParts(
        apiKey = apiKey,
        model = model,
        systemPrompt = systemPrompt,
        userParts = JSONArray().put(JSONObject().put("text", userPrompt)),
        responseMimeType = responseMimeType,
        maxOutputTokens = maxOutputTokens
    )

    private fun callGeminiParts(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userParts: JSONArray,
        responseMimeType: String? = null,
        maxOutputTokens: Int = 2048
    ): AiRestResponse {
        val encodedModel = URLEncoder.encode(model, "UTF-8")
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent?key=$encodedKey"

        val genConfig = JSONObject()
            .put("temperature", 0.3)
            .put("maxOutputTokens", maxOutputTokens)
        if (!responseMimeType.isNullOrBlank()) {
            genConfig.put("responseMimeType", responseMimeType)
        }

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", userParts)
                )
            )
            put("generationConfig", genConfig)
        }.toString()

        val (code, body) = executeHttp("POST", url, emptyMap(), payload)
        if (code !in 200..299) {
            return AiRestResponse(ok = false, httpCode = code, errorMessage = formatHttpError(code, body))
        }
        return try {
            val json = JSONObject(body)
            val candidates = json.optJSONArray("candidates")
            val first = candidates?.optJSONObject(0)
            val parts = first?.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val t = parts.optJSONObject(i)?.optString("text", "") ?: ""
                    if (t.isNotBlank()) {
                        if (sb.isNotEmpty()) sb.append("\n")
                        sb.append(t)
                    }
                }
            }
            val answer = sb.toString().trim()
            if (answer.isBlank()) {
                AiRestResponse(ok = false, httpCode = code, errorMessage = "Empty response from Gemini.")
            } else {
                AiRestResponse(ok = true, text = answer, httpCode = code)
            }
        } catch (e: Exception) {
            AiRestResponse(ok = false, httpCode = code, errorMessage = "Parse error: ${e.message}")
        }
    }

    private fun callOpenAiCompatible(
        provider: AiProvider,
        apiKey: String,
        model: String,
        baseUrl: String,
        systemPrompt: String,
        userPrompt: String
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
            return AiRestResponse(ok = false, httpCode = code, errorMessage = formatHttpError(code, body))
        }
        return try {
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
     * Streams an explanation using real Gemini SSE (`streamGenerateContent?alt=sse`).
     * Providers without SSE streaming here use a single non-streaming request (never fake streaming).
     */
    suspend fun streamExplanation(
        config: ByokConfig,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int = 1024,
        onDelta: suspend (String) -> Unit
    ): AiRestResponse = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext AiRestResponse(ok = false, errorMessage = "No BYOK key configured")
        }
        val cleanKey = config.apiKey.trim()
        val model = config.model.trim().ifBlank { config.provider.defaultModel }
        when (config.provider) {
            AiProvider.GEMINI -> streamGeminiSse(cleanKey, model, systemPrompt, userPrompt, maxOutputTokens, onDelta)
            AiProvider.OPENROUTER, AiProvider.DEEPSEEK, AiProvider.OPENAI, AiProvider.CUSTOM ->
                callOpenAiCompatible(config.provider, cleanKey, model, config.baseUrl, systemPrompt, userPrompt)
        }
    }

    private suspend fun streamGeminiSse(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int,
        onDelta: suspend (String) -> Unit
    ): AiRestResponse {
        val encodedModel = URLEncoder.encode(model, "UTF-8")
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:streamGenerateContent?alt=sse&key=$encodedKey"

        val genConfig = JSONObject()
            .put("temperature", 0.3)
            .put("maxOutputTokens", maxOutputTokens)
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
                setRequestProperty("Accept", "text/event-stream")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                val bytes = payload.toByteArray(StandardCharsets.UTF_8)
                setFixedLengthStreamingMode(bytes.size)
                outputStream.use { it.write(bytes) }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = readStream(conn.errorStream)
                return AiRestResponse(ok = false, httpCode = code, errorMessage = formatHttpError(code, errBody))
            }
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
            conn?.disconnect()
        }
    }
}

/**
 * Pure-JVM SSE parser for Gemini `streamGenerateContent?alt=sse` responses.
 */
object GeminiSseParser {
    private val TEXT_FIELD_REGEX = Regex(""""text"\s*:\s*"((?:[^"\\]|\\.)*)"""")

    fun parseSseLine(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) return null
        val jsonPart = trimmed.removePrefix("data:").trim()
        if (jsonPart.isBlank() || jsonPart == "[DONE]") return null
        val sb = StringBuilder()
        for (match in TEXT_FIELD_REGEX.findAll(jsonPart)) {
            val raw = match.groupValues[1]
            if (raw.isNotEmpty()) sb.append(unescapeJsonString(raw))
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }

    private fun unescapeJsonString(raw: String): String {
        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                when (val next = raw[i + 1]) {
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    't' -> out.append('\t')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    '/' -> out.append('/')
                    else -> out.append(next)
                }
                i += 2
            } else {
                out.append(c)
                i += 1
            }
        }
        return out.toString()
    }

    suspend fun parseStream(reader: BufferedReader, onDelta: suspend (String) -> Unit): String {
        val acc = StringBuilder()
        var line: String?
        while (reader.readLine().also { line = it } != null) {
            val delta = parseSseLine(line ?: continue) ?: continue
            acc.append(delta)
            onDelta(delta)
        }
        return acc.toString()
    }
}
