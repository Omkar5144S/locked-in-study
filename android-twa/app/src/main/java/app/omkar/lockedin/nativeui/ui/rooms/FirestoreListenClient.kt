package app.omkar.lockedin.nativeui.ui.rooms

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Random

sealed interface RoomListenEvent {
    data class DocumentUpsert(val path: String, val document: JSONObject) : RoomListenEvent
    data class DocumentDeleted(val path: String) : RoomListenEvent
    /** A listen target reached CURRENT (initial snapshot for that target is complete). targetId -1 = all targets. */
    data class TargetCurrent(val targetId: Int) : RoomListenEvent
    /** Server cache can no longer be trusted (RESET / filter mismatch): caller must reseed. */
    object ResyncRequired : RoomListenEvent
}

class FirestoreListenException(message: String) : Exception(message)

/**
 * Firestore realtime listen over the WebChannel protocol (R2 Step 1, Option A as
 * actually served by Google): plain `documents:listen` over REST returns HTTP 400
 * "Invalid value (Object)" for every body shape — Listen is gRPC/WebChannel only.
 * WebChannel is the transport firebase-js-sdk uses: a form POST handshake opens a
 * session (SID in the framed body, stickiness id in the X-HTTP-Session-Id header),
 * then a long-lived GET "back channel" streams `<len>\n[[id,[message]],…]` frames.
 * Verified live against production Firestore (2026-12-11 probe): handshake 200 with
 * SID + header, back channel requires `gsessionid=<header value>`, frames carry
 * documentChange/targetChange messages in ProtoJSON.
 *
 * One session carries four targets for a room: the room document plus query targets
 * on participants, messages and connections. Whiteboard is deliberately not a listen
 * target: a live probe against production showed the deployed rules REMOVE-deny
 * whiteboard listen queries ("Missing or insufficient permissions") even for room
 * members, while connections queries stream fine. Live strokes travel over the
 * WebRTC DataChannel anyway; [RoomsViewModel] REST-fetches whiteboard state every
 * 4 s while streaming. The collector keeps a document cache from these events and
 * falls back to the existing REST polling cycle after two consecutive stream
 * failures.
 */
class FirestoreListenClient(context: Context) {

    private val appContext = context.applicationContext

    companion object {
        private const val CHANNEL_URL =
            "https://firestore.googleapis.com/google.firestore.v1.Firestore/Listen/channel"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val BACK_CHANNEL_READ_TIMEOUT_MS = 70_000
        private const val MAX_SESSION_ATTEMPTS = 3
        private val RANDOM = Random()

        fun databasePath(projectId: String): String =
            "projects/$projectId/databases/(default)"
    }

    private data class ListenSession(
        val sid: String,
        val gsessionid: String,
        var lastReceivedId: Long = 0L,
        var requestId: Long = 1L
    )

    /**
     * Streams room events until the stream fails (throws [FirestoreListenException]
     * or completes) or the collector is cancelled. Normal back-channel rotation
     * (~60 s server lifetime) is handled inside: the same session is reopened with
     * the last acknowledged message id, so no event is lost or duplicated.
     * [tokenProvider] is consulted per handshake so an expired idToken self-heals.
     */
    fun roomEvents(roomId: String, tokenProvider: () -> String?): Flow<RoomListenEvent> = flow {
        val canonicalRoomId = RoomSessionLogic.canonicalRoomId(roomId)
        val database = databasePath(FirebaseRoomsRepository.PROJECT_ID)
        val roomPath = "$database/documents/rooms/$canonicalRoomId"
        val targets = listOf(
            JSONObject().put("database", database).put(
                "addTarget",
                JSONObject()
                    .put("documents", JSONObject().put("documents", JSONArray().put(roomPath)))
                    .put("targetId", 1)
            ),
            queryTarget(database, roomPath, "participants", 2),
            queryTarget(database, roomPath, "messages", 3),
            queryTarget(database, roomPath, "connections", 4)
        )

        var session: ListenSession? = null
        var sessionFailures = 0
        try {
            while (true) {
                val active = session ?: openSession(database, targets, tokenProvider)
                    .also { session = it; sessionFailures = 0 }
                var connection: HttpURLConnection? = null
                try {
                    connection = openBackChannel(database, active)
                    if (connection.responseCode !in 200..299) {
                        connection.disconnect()
                        // Unknown session on the server: start over with a fresh handshake.
                        session = null
                        sessionFailures++
                        if (sessionFailures >= MAX_SESSION_ATTEMPTS) {
                            throw FirestoreListenException("Listen back channel HTTP ${staleCode(connection)}")
                        }
                        continue
                    }
                    readBackChannelFrames(connection, active) { event -> emit(event) }
                    // Clean EOF: server rotated the back channel; reopen the same session.
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: FirestoreListenException) {
                    session = null
                    throw error
                } catch (error: Exception) {
                    // Idle timeout / IO drop: reopen the same session a few times first.
                    sessionFailures++
                    if (sessionFailures >= MAX_SESSION_ATTEMPTS) session = null
                    if (session == null && sessionFailures >= MAX_SESSION_ATTEMPTS) {
                        throw FirestoreListenException("Listen stream dropped: ${error.message ?: error.javaClass.simpleName}")
                    }
                    Thread.sleep(RoomSessionLogic.streamRetryDelayMs(sessionFailures))
                } finally {
                    connection?.disconnect()
                }
            }
        } finally {
            session?.let { runCatching { terminateSession(database, it) } }
        }
    }.flowOn(Dispatchers.IO)

    private fun staleCode(connection: HttpURLConnection): Int = runCatching { connection.responseCode }.getOrDefault(0)

    private fun queryTarget(database: String, roomPath: String, collectionId: String, targetId: Int): JSONObject =
        JSONObject()
            .put("database", database)
            .put(
                "addTarget",
                JSONObject()
                    .put(
                        "query",
                        JSONObject()
                            .put("parent", roomPath)
                            .put(
                                "structuredQuery",
                                JSONObject().put(
                                    "from",
                                    JSONArray().put(JSONObject().put("collectionId", collectionId))
                                )
                            )
                    )
                    .put("targetId", targetId)
            )

    private fun randomToken(length: Int = 12): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..length).map { alphabet[RANDOM.nextInt(alphabet.length)] }.joinToString("")
    }

    private fun formEncode(fields: List<Pair<String, String>>): String =
        fields.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }

    private fun databaseQuery(database: String): String =
        "database=${URLEncoder.encode(database, "UTF-8")}"

    private fun openSession(
        database: String,
        targets: List<JSONObject>,
        tokenProvider: () -> String?
    ): ListenSession {
        val token = tokenProvider()?.takeIf { it.isNotBlank() }
            ?: throw FirestoreListenException("No id token for listen handshake")
        val headersValue = listOf(
            "Authorization:Bearer $token",
            "Content-Type:application/json",
            "X-Goog-Api-Client:gl-js/11.6.0 gl-android/LOCKED-IN-WebChannel",
            "x-goog-api-key:${FirebaseRoomsRepository.WEB_API_KEY}"
        ).joinToString("\r\n") + "\r\n"

        val formFields = mutableListOf(
            "headers" to headersValue,
            "count" to targets.size.toString(),
            "ofs" to "0"
        )
        targets.forEachIndexed { index, request -> formFields += "req${index}___data__" to request.toString() }
        val body = formEncode(formFields).toByteArray(Charsets.UTF_8)

        val url = "$CHANNEL_URL?VER=8&${databaseQuery(database)}" +
            "&RID=1&CVER=22&X-HTTP-Session-Id=gsessionid&zx=${randomToken()}&t=1"
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = CONNECT_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("Authorization", "Bearer $token")
                outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = runCatching { conn.errorStream?.bufferedReader()?.readText().orEmpty() }.getOrDefault("")
                throw FirestoreListenException("Listen handshake HTTP $code ${errBody.take(160)}")
            }
            val gsessionid = conn.getHeaderField("X-HTTP-Session-Id").orEmpty()
            val text = conn.inputStream.use { input ->
                InputStreamReader(input, Charsets.UTF_8).use { it.readText() }
            }
            val frame = RoomSessionLogic.extractWebChannelFrames(text).frames.firstOrNull()
                ?: throw FirestoreListenException("Listen handshake returned no frame")
            val payload = JSONArray(frame)
            val sid = payload.optJSONArray(0)?.optJSONArray(1)?.optString(1).orEmpty()
            if (sid.isBlank()) throw FirestoreListenException("Listen handshake returned no SID")
            ListenSession(sid = sid, gsessionid = gsessionid.ifBlank { sid })
        } catch (error: FirestoreListenException) {
            throw error
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw FirestoreListenException("Listen handshake failed: ${error.message ?: error.javaClass.simpleName}")
        } finally {
            conn?.disconnect()
        }
    }

    private fun openBackChannel(database: String, session: ListenSession): HttpURLConnection {
        session.requestId++
        val url = "$CHANNEL_URL?VER=8&${databaseQuery(database)}" +
            "&RID=rpc&SID=${URLEncoder.encode(session.sid, "UTF-8")}" +
            "&AID=${session.lastReceivedId}&CI=0&TYPE=xmlhttp&zx=${randomToken()}&t=1" +
            "&gsessionid=${URLEncoder.encode(session.gsessionid, "UTF-8")}"
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = BACK_CHANNEL_READ_TIMEOUT_MS
        }
    }

    private suspend fun readBackChannelFrames(
        connection: HttpURLConnection,
        session: ListenSession,
        emit: suspend (RoomListenEvent) -> Unit
    ) {
        val reader = InputStreamReader(connection.inputStream, Charsets.UTF_8)
        val buffer = StringBuilder()
        val chunk = CharArray(4096)
        while (true) {
            val read = reader.read(chunk) // throws SocketTimeoutException after 70 s idle
            if (read < 0) return // clean EOF: server rotated the back channel
            if (read == 0) continue
            buffer.append(chunk, 0, read)
            val extracted = RoomSessionLogic.extractWebChannelFrames(buffer.toString())
            buffer.setLength(0)
            buffer.append(extracted.remainder)
            for (frame in extracted.frames) {
                val entries = runCatching { JSONArray(frame) }.getOrNull() ?: continue
                for (i in 0 until entries.length()) {
                    val entry = entries.optJSONArray(i) ?: continue
                    val id = entry.optLong(0, session.lastReceivedId)
                    if (id > session.lastReceivedId) session.lastReceivedId = id
                    val messages = entry.optJSONArray(1) ?: continue
                    for (m in 0 until messages.length()) {
                        val message = messages.opt(m) ?: continue
                        if (message is String) continue // "noop" keep-alive
                        if (message is JSONObject) {
                            parseListenMessage(message)?.let { emit(it) }
                        }
                    }
                }
            }
        }
    }

    private fun parseListenMessage(message: JSONObject): RoomListenEvent? = when {
        message.has("documentChange") -> {
            val document = message.getJSONObject("documentChange").optJSONObject("document") ?: return null
            val path = document.optString("name").takeIf { it.isNotBlank() } ?: return null
            RoomListenEvent.DocumentUpsert(path, document)
        }
        message.has("documentDelete") -> {
            val path = message.getJSONObject("documentDelete").optString("document")
            path.takeIf { it.isNotBlank() }?.let { RoomListenEvent.DocumentDeleted(it) }
        }
        message.has("documentRemove") -> {
            val path = message.getJSONObject("documentRemove").optString("document")
            path.takeIf { it.isNotBlank() }?.let { RoomListenEvent.DocumentDeleted(it) }
        }
        message.has("targetChange") -> {
            val change = message.getJSONObject("targetChange")
            when (change.optString("targetChangeType")) {
                "CURRENT" -> {
                    val ids = change.optJSONArray("targetIds")
                    val targetId = if (ids != null && ids.length() > 0) ids.optInt(0, -1) else -1
                    RoomListenEvent.TargetCurrent(targetId)
                }
                "RESET" -> RoomListenEvent.ResyncRequired
                "REMOVE" -> {
                    val cause = change.optJSONObject("cause")?.optString("message").orEmpty()
                    throw FirestoreListenException("Listen target removed: $cause".trim())
                }
                else -> null // ADD / NO_CHANGE are informational
            }
        }
        message.has("filter") -> {
            val filter = message.getJSONObject("filter")
            // unchangedNames present = server confirmed our cached set matches; without it, resync.
            if (filter.has("unchangedNames")) null else RoomListenEvent.ResyncRequired
        }
        message.has("error") -> {
            val detail = message.getJSONObject("error").optString("message")
            throw FirestoreListenException("Listen stream error: $detail".trim())
        }
        else -> null
    }

    private fun terminateSession(database: String, session: ListenSession) {
        session.requestId++
        val url = "$CHANNEL_URL?VER=8&${databaseQuery(database)}" +
            "&SID=${URLEncoder.encode(session.sid, "UTF-8")}&RID=${session.requestId}" +
            "&TYPE=terminate&zx=${randomToken()}&gsessionid=${URLEncoder.encode(session.gsessionid, "UTF-8")}"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5_000
            readTimeout = 5_000
            doOutput = true
            setFixedLengthStreamingMode(0)
        }
        try {
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }
}
