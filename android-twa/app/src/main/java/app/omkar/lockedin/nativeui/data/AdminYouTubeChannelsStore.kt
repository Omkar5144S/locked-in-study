package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.PresenceAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class AdminYouTubeChannel(
    val id: String,
    val name: String,
    val subject: String,
    val language: String,
    val source: String = "bundled"
)

object AdminYouTubeChannelsLogic {
    private val CHANNEL_ID_REGEX = Regex("^UC[A-Za-z0-9_-]{20,}$")
    private val CHANNEL_URL_REGEX = Regex("(?:youtube\\.com|youtu\\.be)/channel/(UC[A-Za-z0-9_-]{20,})")

    fun extractChannelId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        if (CHANNEL_ID_REGEX.matches(trimmed)) return trimmed
        val match = CHANNEL_URL_REGEX.find(trimmed)
        return match?.groupValues?.getOrNull(1)
    }

    fun validateChannelInput(
        idOrUrl: String,
        name: String,
        subject: String,
        language: String
    ): Pair<String?, String?> {
        val id = extractChannelId(idOrUrl)
            ?: return null to "Enter a valid UC… channel ID or /channel/UC… URL."
        if (name.trim().length < 2) return null to "Channel name is required."
        if (subject.isBlank()) return null to "Subject is required."
        if (language.isBlank()) return null to "Language is required."
        return id to null
    }

    fun parseBundledChannels(json: String): List<AdminYouTubeChannel> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("channels") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val id = obj.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            AdminYouTubeChannel(
                id = id,
                name = obj.optString("name", id).trim(),
                subject = obj.optString("subject", "Mixed").trim(),
                language = obj.optString("language", "en").trim(),
                source = "bundled"
            )
        }
    }

    fun mergeChannels(
        bundled: List<AdminYouTubeChannel>,
        remote: List<AdminYouTubeChannel>
    ): List<AdminYouTubeChannel> {
        if (remote.isEmpty()) return bundled
        val byId = LinkedHashMap<String, AdminYouTubeChannel>(bundled.size + remote.size)
        for (ch in bundled) byId[ch.id] = ch
        for (ch in remote) byId[ch.id] = ch
        return byId.values.toList()
    }
}

object AdminYouTubeChannelsStore {
    private const val FIRESTORE_BASE =
        "https://firestore.googleapis.com/v1/projects/my-study-project-c37cd/databases/(default)/documents"

    fun loadBundled(context: Context): List<AdminYouTubeChannel> =
        runCatching {
            val json = context.assets.open("youtube-channels.json").bufferedReader().use { it.readText() }
            AdminYouTubeChannelsLogic.parseBundledChannels(json)
        }.getOrDefault(emptyList())

    suspend fun fetchRemote(): List<AdminYouTubeChannel> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = URLEncoder.encode(LeaderboardRepository.WEB_API_KEY, "UTF-8")
            val conn = (URL("$FIRESTORE_BASE/youtube_channels?pageSize=200&key=$apiKey").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) return@withContext emptyList()
            val docs = JSONObject(body).optJSONArray("documents") ?: JSONArray()
            (0 until docs.length()).mapNotNull { idx ->
                val doc = docs.optJSONObject(idx) ?: return@mapNotNull null
                fromFirestoreDocument(doc)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveChannel(context: Context, channel: AdminYouTubeChannel): Result<AdminYouTubeChannel> =
        withContext(Dispatchers.IO) {
            val token = PresenceAuth.getIdToken(context)
            if (token.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("Sign in as admin before saving channels."))
            }
            val clean = channel.copy(source = "firestore")
            runCatching {
                val apiKey = URLEncoder.encode(LeaderboardRepository.WEB_API_KEY, "UTF-8")
                val docId = URLEncoder.encode(clean.id, "UTF-8")
                val conn = (URL("$FIRESTORE_BASE/youtube_channels/$docId?key=$apiKey").openConnection() as HttpURLConnection).apply {
                    requestMethod = "PATCH"
                    connectTimeout = 6_000
                    readTimeout = 8_000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                val payload = toFirestoreFields(clean).toString()
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    error("Firestore save failed (HTTP $code): ${body.take(180)}")
                }
                clean
            }
        }

    suspend fun deleteChannel(context: Context, channelId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val token = PresenceAuth.getIdToken(context)
            if (token.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("Sign in as admin before deleting channels."))
            }
            runCatching {
                val apiKey = URLEncoder.encode(LeaderboardRepository.WEB_API_KEY, "UTF-8")
                val docId = URLEncoder.encode(channelId, "UTF-8")
                val conn = (URL("$FIRESTORE_BASE/youtube_channels/$docId?key=$apiKey").openConnection() as HttpURLConnection).apply {
                    requestMethod = "DELETE"
                    connectTimeout = 6_000
                    readTimeout = 8_000
                    setRequestProperty("Authorization", "Bearer $token")
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299 && code != 404) {
                    error("Firestore delete failed (HTTP $code): ${body.take(180)}")
                }
            }
        }

    private fun fromFirestoreDocument(doc: JSONObject): AdminYouTubeChannel? {
        val fields = doc.optJSONObject("fields") ?: return null
        val docName = doc.optString("name", "")
        val docId = docName.substringAfterLast('/')
            .ifBlank { fields.optJSONObject("id")?.optString("stringValue", "").orEmpty() }
        if (docId.isBlank()) return null
        return AdminYouTubeChannel(
            id = docId,
            name = fields.optJSONObject("name")?.optString("stringValue", docId).orEmpty().ifBlank { docId },
            subject = fields.optJSONObject("subject")?.optString("stringValue", "Mixed").orEmpty().ifBlank { "Mixed" },
            language = fields.optJSONObject("language")?.optString("stringValue", "en").orEmpty().ifBlank { "en" },
            source = "firestore"
        )
    }

    private fun toFirestoreFields(channel: AdminYouTubeChannel): JSONObject {
        fun strVal(v: String) = JSONObject().put("stringValue", v)
        val fields = JSONObject()
            .put("id", strVal(channel.id))
            .put("name", strVal(channel.name))
            .put("subject", strVal(channel.subject))
            .put("language", strVal(channel.language))
            .put("createdAt", JSONObject().put("timestampValue", java.time.Instant.now().toString()))
        return JSONObject().put("fields", fields)
    }
}
