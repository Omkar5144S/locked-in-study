package app.omkar.lockedin.nativeui.ai.local

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArraySet

/**
 * v3.5.40 G4: LiteRT-LM v0.21.0 backend options.
 *
 * Defaults to [CPU_XNNPACK] to avoid Mali-G715 GPU JSON corruption (GitHub issue #2202).
 */
enum class LiteRtBackend {
    CPU_XNNPACK,
    GPU_DELEGATE
}

/**
 * Clean backend engine boundary matching LiteRT-LM v0.21.0 session semantics without adding
 * heavyweight native AAR bloat to the base APK.
 */
interface LiteRtBackendEngine {
    val backend: LiteRtBackend
    val isLoaded: Boolean
    suspend fun loadModel(spec: LocalModelSpec, budget: ThermalBudget): Boolean
    suspend fun generateJsonStream(
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
        maxOutputTokens: Int,
        onToken: (String) -> Boolean
    ): String
    fun unload()
}

data class StructuredJsonResult(
    val ok: Boolean,
    val json: String? = null,
    val backendUsed: LiteRtBackend,
    val attempts: Int,
    val abortedInvalidPrefix: Boolean = false,
    val fellBackToCpu: Boolean = false,
    val thermalThrottled: Boolean = false,
    val thermalPaused: Boolean = false,
    val error: String? = null
)

/**
 * Strict structured-output prompt builder and streaming JSON prefix validator.
 */
object LiteRtJsonValidator {
    fun buildSchemaSystemPrompt(basePrompt: String, jsonSchema: String): String =
        buildString {
            append(basePrompt.trim())
            append("\n\nRespond ONLY with a single valid JSON object matching this exact schema. ")
            append("Do not emit markdown code fences, prose, or extra keys.\nSchema:\n")
            append(jsonSchema.trim())
        }

    /**
     * Fast single-pass streaming JSON object prefix validator.
     * Returns `false` as soon as the emitted prefix cannot possibly complete as a valid JSON object.
     */
    fun isValidJsonPrefix(prefix: String): Boolean {
        var i = 0
        val n = prefix.length
        while (i < n && prefix[i].isWhitespace()) i++
        if (i >= n) return true
        if (prefix[i] != '{') return false

        val stack = ArrayDeque<Char>()
        var inString = false
        var escaped = false
        var sawRootClose = false

        while (i < n) {
            val ch = prefix[i]
            if (sawRootClose) {
                if (!ch.isWhitespace()) return false
                i++
                continue
            }
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                } else if (ch.code < 0x20) {
                    return false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> stack.addLast('}')
                    '[' -> stack.addLast(']')
                    '}', ']' -> {
                        if (stack.isEmpty() || stack.removeLast() != ch) return false
                        if (stack.isEmpty()) sawRootClose = true
                    }
                    '`' -> return false
                    else -> {
                        if (ch.isLetter()) {
                            // Allow only literal prefixes: true, false, null.
                            val rem = prefix.substring(i).takeWhile { it.isLetter() }
                            val validLiteralPrefix = "true".startsWith(rem) ||
                                "false".startsWith(rem) ||
                                "null".startsWith(rem)
                            if (!validLiteralPrefix) return false
                            i += rem.length - 1
                        }
                    }
                }
            }
            i++
        }
        return true
    }

    fun isValidCompleteJsonObject(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.length < 2 || !trimmed.startsWith('{') || !trimmed.endsWith('}')) return false
        if (!isValidJsonPrefix(trimmed)) return false

        var inString = false
        var escaped = false
        var depth = 0
        for (ch in trimmed) {
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{', '[' -> depth++
                    '}', ']' -> depth--
                }
            }
        }
        return !inString && depth == 0
    }
}

/**
 * Global registry wired into `Application.onTrimMemory(level)` so active local model sessions
 * unload immediately under system memory pressure.
 */
object LocalAiSessionRegistry {
    private val sessions = CopyOnWriteArraySet<LiteRtInferenceSession>()

    fun register(session: LiteRtInferenceSession) {
        sessions.add(session)
    }

    fun unregister(session: LiteRtInferenceSession) {
        sessions.remove(session)
    }

    fun onTrimMemory(level: Int) {
        for (session in sessions) {
            session.onTrimMemory(level)
        }
    }

    fun activeSessionCount(): Int = sessions.size
}

/**
 * v3.5.40 G4: LiteRT-LM v0.21.0 session controller with:
 * - CPU (XNNPACK) default backend for JSON classification (avoids Mali-G715 issue #2202).
 * - Explicit GPU checksum self-test (3 deterministic prompts) with permanent session fallback to CPU.
 * - Schema-injected system prompt (`temperature` clamped to `0.1..0.2`).
 * - Streaming JSON prefix validation that aborts immediately on invalid tokens.
 * - Retry budget capped at 3 attempts and max 256 output tokens.
 * - Immediate model unload via [onTrimMemory].
 */
class LiteRtInferenceSession(
    private val cpuEngine: LiteRtBackendEngine,
    private val gpuEngine: LiteRtBackendEngine? = null,
    private val enableGpuDelegate: Boolean = false,
    private val registerForTrimMemory: Boolean = true,
    private val thermalGuardrail: ThermalGuardrail? = null,
    private val modelFileVerifier: (() -> Boolean)? = null
) {
    @Volatile
    var activeBackend: LiteRtBackend = LiteRtBackend.CPU_XNNPACK
        private set

    @Volatile
    var gpuPermanentlyDisabledForSession: Boolean = false
        private set

    @Volatile
    var currentLoadedSpec: LocalModelSpec? = null
        private set

    @Volatile
    var lastTrimMemoryUnloadLevel: Int? = null
        private set

    init {
        if (registerForTrimMemory) {
            LocalAiSessionRegistry.register(this)
        }
    }

    /**
     * Loads [spec] using CPU (XNNPACK) by default. Only selects GPU when [enableGpuDelegate] is
     * explicitly true, GPU is not disabled for the session, and the 3-prompt JSON checksum
     * self-test passes without corruption.
     */
    suspend fun prepare(
        spec: LocalModelSpec,
        budget: ThermalBudget = thermalGuardrail?.sampleCurrent() ?: ThermalGuardrail.mapHeadroomToBudget(null)
    ): LiteRtBackend = withContext(Dispatchers.Default) {
        val effectiveBudget = thermalGuardrail?.sampleCurrent()?.let { live ->
            if (live.action == SenseiAction.PAUSE || live.threads < budget.threads) live else budget
        } ?: budget
        if (effectiveBudget.action == SenseiAction.PAUSE) {
            unload()
            return@withContext activeBackend
        }
        if (enableGpuDelegate && gpuEngine != null && !gpuPermanentlyDisabledForSession) {
            val loaded = gpuEngine.loadModel(spec, effectiveBudget)
            if (loaded && runGpuChecksumSelfTest(gpuEngine)) {
                cpuEngine.unload()
                activeBackend = LiteRtBackend.GPU_DELEGATE
                currentLoadedSpec = spec
                return@withContext activeBackend
            }
            gpuEngine.unload()
            gpuPermanentlyDisabledForSession = true
        }
        cpuEngine.loadModel(spec, effectiveBudget)
        activeBackend = LiteRtBackend.CPU_XNNPACK
        currentLoadedSpec = spec
        activeBackend
    }

    /**
     * Runs 3 deterministic JSON checksum prompts on GPU.
     * Uses strict [JSONObject] key/type validation so whitespace formatting or unexpected keys
     * cannot skew the verdict. Any malformed output disables GPU permanently for this session.
     */
    internal suspend fun runGpuChecksumSelfTest(engine: LiteRtBackendEngine): Boolean {
        var malformedCount = 0
        for ((index, prompt) in GPU_SELF_TEST_PROMPTS.withIndex()) {
            val expectedId = index + 1
            val output = runCatching {
                engine.generateJsonStream(
                    systemPrompt = GPU_SELF_TEST_SYSTEM_PROMPT,
                    userPrompt = prompt,
                    temperature = DEFAULT_TEMPERATURE,
                    maxOutputTokens = 64,
                    onToken = { prefix -> LiteRtJsonValidator.isValidJsonPrefix(prefix) }
                )
            }.getOrDefault("")
            val valid = isValidSelfTestPayload(output, expectedId)
            if (!valid) malformedCount++
        }
        return malformedCount == 0
    }

    internal fun isValidSelfTestPayload(rawOutput: String, expectedId: Int): Boolean {
        if (!LiteRtJsonValidator.isValidCompleteJsonObject(rawOutput)) return false
        return runCatching {
            val obj = JSONObject(rawOutput.trim())
            if (obj.length() != 2) return@runCatching false
            val okValue = obj.opt("ok")
            val idValue = obj.opt("id")
            okValue is Boolean && okValue &&
                (idValue is Int && idValue == expectedId || idValue is Long && idValue == expectedId.toLong())
        }.getOrDefault(false)
    }

    /**
     * Executes structured JSON classification with schema injection, `temperature` clamped to
     * `0.1f..0.2f`, streaming prefix abort, max 3 retries, and 256-token output cap.
     */
    suspend fun classifyStructuredJson(
        baseSystemPrompt: String,
        jsonSchema: String,
        userPrompt: String,
        temperature: Float = DEFAULT_TEMPERATURE,
        maxOutputTokens: Int = MAX_OUTPUT_TOKENS,
        maxRetries: Int = MAX_RETRIES
    ): StructuredJsonResult = withContext(Dispatchers.Default) {
        if (modelFileVerifier != null && !modelFileVerifier.invoke()) {
            return@withContext StructuredJsonResult(
                ok = false,
                json = null,
                backendUsed = activeBackend,
                attempts = 0,
                error = "model_not_verified_on_disk"
            )
        }
        val thermalBudget = thermalGuardrail?.budget?.value
        if (thermalBudget?.action == SenseiAction.PAUSE) {
            unload()
            return@withContext StructuredJsonResult(
                ok = false,
                json = null,
                backendUsed = activeBackend,
                attempts = 0,
                thermalPaused = true,
                error = "thermal_paused"
            )
        }
        val isThrottled = thermalBudget?.action == SenseiAction.THROTTLE
        val effectiveTokenCap = if (isThrottled) minOf(MAX_OUTPUT_TOKENS, thermalBudget?.batchSize?.takeIf { it > 0 } ?: 128) else MAX_OUTPUT_TOKENS
        val safeTemp = temperature.coerceIn(MIN_TEMPERATURE, MAX_TEMPERATURE)
        val safeMaxTokens = maxOutputTokens.coerceIn(16, effectiveTokenCap)
        val safeRetries = maxRetries.coerceIn(1, MAX_RETRIES)
        val systemPrompt = LiteRtJsonValidator.buildSchemaSystemPrompt(baseSystemPrompt, jsonSchema)

        var attempts = 0
        var fellBack = false
        var abortedPrefix = false
        var lastError: String? = null

        while (attempts < safeRetries) {
            attempts++
            val engine = currentEngine()
            var prefixAbortedThisAttempt = false
            val streamBuffer = StringBuilder()

            val raw = runCatching {
                engine.generateJsonStream(
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    temperature = safeTemp,
                    maxOutputTokens = safeMaxTokens,
                    onToken = { chunk ->
                        streamBuffer.append(chunk)
                        val valid = LiteRtJsonValidator.isValidJsonPrefix(streamBuffer.toString())
                        if (!valid) prefixAbortedThisAttempt = true
                        valid
                    }
                )
            }.getOrElse { ex ->
                lastError = ex.message ?: "inference_error"
                ""
            }

            if (prefixAbortedThisAttempt) {
                abortedPrefix = true
                lastError = "invalid_json_prefix"
            }

            val candidate = raw.ifBlank { streamBuffer.toString() }.trim()
            if (!prefixAbortedThisAttempt && LiteRtJsonValidator.isValidCompleteJsonObject(candidate)) {
                return@withContext StructuredJsonResult(
                    ok = true,
                    json = candidate,
                    backendUsed = activeBackend,
                    attempts = attempts,
                    abortedInvalidPrefix = abortedPrefix,
                    fellBackToCpu = fellBack,
                    thermalThrottled = isThrottled
                )
            }

            // If GPU produced malformed JSON, permanently fall back to CPU XNNPACK for this session.
            if (activeBackend == LiteRtBackend.GPU_DELEGATE) {
                gpuEngine?.unload()
                gpuPermanentlyDisabledForSession = true
                activeBackend = LiteRtBackend.CPU_XNNPACK
                currentLoadedSpec?.let { spec ->
                    cpuEngine.loadModel(spec, ThermalGuardrail.mapHeadroomToBudget(null))
                }
                fellBack = true
            }
        }

        StructuredJsonResult(
            ok = false,
            json = null,
            backendUsed = activeBackend,
            attempts = attempts,
            abortedInvalidPrefix = abortedPrefix,
            fellBackToCpu = fellBack,
            thermalThrottled = isThrottled,
            error = lastError ?: "max_retries_exceeded"
        )
    }

    /**
     * Unloads model weights immediately when system reports low memory pressure.
     */
    fun onTrimMemory(level: Int) {
        if (level >= TRIM_MEMORY_LOW_THRESHOLD) {
            lastTrimMemoryUnloadLevel = level
            unload()
        }
    }

    fun unload() {
        gpuEngine?.unload()
        cpuEngine.unload()
        currentLoadedSpec = null
    }

    fun close() {
        unload()
        if (registerForTrimMemory) {
            LocalAiSessionRegistry.unregister(this)
        }
    }

    private fun currentEngine(): LiteRtBackendEngine =
        if (activeBackend == LiteRtBackend.GPU_DELEGATE && gpuEngine != null && !gpuPermanentlyDisabledForSession) {
            gpuEngine
        } else {
            cpuEngine
        }

    companion object {
        const val MIN_TEMPERATURE: Float = 0.1f
        const val MAX_TEMPERATURE: Float = 0.2f
        const val DEFAULT_TEMPERATURE: Float = 0.15f
        const val MAX_RETRIES: Int = 3
        const val MAX_OUTPUT_TOKENS: Int = 256
        // Matches legacy ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW (10) without deprecation warnings on API 34+.
        const val TRIM_MEMORY_LOW_THRESHOLD: Int = 10

        const val GPU_SELF_TEST_SYSTEM_PROMPT =
            "Return strictly valid JSON: {\"ok\":true,\"id\":N} with no extra text."

        val GPU_SELF_TEST_PROMPTS: List<String> = listOf(
            "Self-test checksum 1",
            "Self-test checksum 2",
            "Self-test checksum 3"
        )
    }
}
