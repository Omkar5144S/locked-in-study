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
}
