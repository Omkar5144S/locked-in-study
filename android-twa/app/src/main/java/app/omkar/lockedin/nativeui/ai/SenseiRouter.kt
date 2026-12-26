package app.omkar.lockedin.nativeui.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Routes Sensei requests between BYOK (direct streaming) and the free Cloud Function proxy
 * (`senseiProxy`, non-streaming, auth required). Never hard-fails chat.
 */
object SenseiRouter {

    enum class Route {
        BYOK_STREAMING,
        FREE_PROXY,
        OFFLINE_FALLBACK
    }

    const val DEFAULT_REGION = "asia-south1"
    const val FUNCTION_NAME = "senseiProxy"

    fun selectRoute(
        hasByokKey: Boolean,
        isSignedIn: Boolean,
        isOnline: Boolean
    ): Route = when {
        hasByokKey && isOnline -> Route.BYOK_STREAMING
        !hasByokKey && isSignedIn && isOnline -> Route.FREE_PROXY
        else -> Route.OFFLINE_FALLBACK
    }

    fun selectTier(taskHint: TaskHint): ModelTier = when (taskHint) {
        TaskHint.CLASSIFY -> ModelTier.CHEAP
        TaskHint.SHORT_REPLY -> ModelTier.FAST
        TaskHint.DEFAULT_CHAT -> ModelTier.EFFICIENT
        TaskHint.COMPLEX_REASONING -> ModelTier.CAPABLE
    }

    fun taskHintForMode(mode: TutorMode): TaskHint = when (mode) {
        TutorMode.QUICK_FORMULA -> TaskHint.SHORT_REPLY
        TutorMode.EXAM_TRAP -> TaskHint.DEFAULT_CHAT
        TutorMode.STEP_BY_STEP -> TaskHint.COMPLEX_REASONING
    }

    fun proxyUrl(projectId: String, region: String = DEFAULT_REGION): String =
        "https://$region-$projectId.cloudfunctions.net/$FUNCTION_NAME"

    data class ProxyResponse(
        val ok: Boolean,
        val text: String = "",
        val errorMessage: String = "",
        val quotaExhausted: Boolean = false
    )

    /**
     * Non-streaming HTTPS call to the `senseiProxy` Firebase callable endpoint.
     * Requires a valid Firebase ID token; returns a soft failure on any error.
     */
    suspend fun callFreeProxy(
        projectId: String,
        idToken: String,
        prompt: String,
        systemPrompt: String = ""
    ): ProxyResponse = withContext(Dispatchers.IO) {
        if (projectId.isBlank() || idToken.isBlank()) {
            return@withContext ProxyResponse(
                ok = false,
                errorMessage = "Sign in to use free Sensei AI, or add a BYOK key in Settings."
            )
        }
        var conn: HttpURLConnection? = null
        try {
            val url = URL(proxyUrl(projectId))
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            val dataObj = JSONObject().apply {
                put("prompt", prompt.take(4000))
                if (systemPrompt.isNotBlank()) put("systemPrompt", systemPrompt.take(1500))
            }
            val body = JSONObject().put("data", dataObj).toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.let { BufferedReader(InputStreamReader(it)).use(BufferedReader::readText) }.orEmpty()

            if (code !in 200..299) {
                val quotaHit = code == 429 || raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true)
                return@withContext ProxyResponse(
                    ok = false,
                    quotaExhausted = quotaHit,
                    errorMessage = if (quotaHit) {
                        "Free daily Sensei quota reached. Add a BYOK key for unlimited streaming."
                    } else {
                        "Free AI proxy unavailable (HTTP $code). Add a BYOK key or retry later."
                    }
                )
            }

            val root = JSONObject(raw)
            val result = root.optJSONObject("result") ?: root
            val text = result.optString("text", "").trim()
            if (text.isBlank()) {
                ProxyResponse(ok = false, errorMessage = "Empty reply from free AI proxy.")
            } else {
                ProxyResponse(ok = true, text = text)
            }
        } catch (t: Throwable) {
            ProxyResponse(
                ok = false,
                errorMessage = "Could not reach free AI proxy. Falling back to offline mode."
            )
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Routes a doubt/prompt through BYOK when configured, otherwise the free Sensei Cloud Function
     * proxy when signed in and online, otherwise soft-fails cleanly.
     */
    suspend fun solveDoubtWithFallback(
        context: android.content.Context,
        config: ByokConfig,
        streamName: String,
        subject: String,
        mode: TutorMode,
        question: String,
        systemPrompt: String = "You are Sensei, a concise JEE/NEET study tutor.",
        taskHint: TaskHint = taskHintForMode(mode),
        studentContextSummary: String? = null
    ): AiRestResponse {
        val isOnline = !app.omkar.lockedin.nativeui.data.OfflineStateManager.isOffline.value
        val authUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
        val effectiveSystemPrompt = SenseiContextAssembler.appendToSystemPrompt(
            systemPrompt,
            studentContextSummary.orEmpty()
        )
        return when (selectRoute(hasByokKey = config.isConfigured, isSignedIn = authUser != null, isOnline = isOnline)) {
            Route.BYOK_STREAMING -> AiRestClient.solveDoubt(
                config = config,
                streamName = streamName,
                subject = subject,
                mode = mode,
                question = question,
                studentContextSummary = studentContextSummary,
                taskHint = taskHint
            )
            Route.FREE_PROXY -> {
                val projectId = runCatching {
                    com.google.firebase.FirebaseApp.getInstance().options.projectId.orEmpty()
                }.getOrDefault("")
                val idToken = withContext(Dispatchers.IO) {
                    runCatching {
                        com.google.android.gms.tasks.Tasks.await(authUser!!.getIdToken(false)).token.orEmpty()
                    }.getOrDefault("")
                }
                val proxy = callFreeProxy(
                    projectId = projectId,
                    idToken = idToken,
                    prompt = question,
                    systemPrompt = effectiveSystemPrompt
                )
                if (proxy.ok && proxy.text.isNotBlank()) {
                    AiRestResponse(ok = true, text = proxy.text)
                } else {
                    AiRestResponse(ok = false, errorMessage = proxy.errorMessage.ifBlank { "Free AI proxy unavailable." })
                }
            }
            Route.OFFLINE_FALLBACK -> AiRestResponse(
                ok = false,
                errorMessage = "Sign in to use free Sensei AI, or add a BYOK key in Settings."
            )
        }
    }
}
