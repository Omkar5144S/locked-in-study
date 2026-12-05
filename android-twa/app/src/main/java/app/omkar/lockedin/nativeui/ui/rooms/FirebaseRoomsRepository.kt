package app.omkar.lockedin.nativeui.ui.rooms

import android.content.Context
import app.omkar.lockedin.PresenceAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

data class StudyRoom(
    val id: String,
    val code: String,
    val name: String,
    val subject: String,
    val isPrivate: Boolean,
    val hostUid: String,
    val activeCount: Int,
    val timerDurationSec: Int = 25 * 60,
    val timerEndAtMs: Long = 0L,
    val isRunning: Boolean = false,
    val isOfflineFallback: Boolean = false
)

data class RoomParticipant(
    val peerId: String,
    val displayName: String,
    val initials: String,
    val subject: String,
    val status: String,
    val isSelf: Boolean = false
)

data class RoomMessage(
    val id: String,
    val senderName: String,
    val text: String,
    val timestampMs: Long,
    val isSelf: Boolean = false
)

class FirebaseRoomsRepository(context: Context) {

    companion object {
        private const val PROJECT_ID = "my-study-project-c37cd"
        private const val WEB_API_KEY = "AIzaSyDFPaC9mEWz5rdjFR6WC7ANx8lwuxk41z0"
        private const val BASE_URL =
            "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents"
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val CONNECT_TIMEOUT_MS = 5000
        private const val READ_TIMEOUT_MS = 5000
        private val RANDOM = SecureRandom()

        fun normalizeRoomCode(raw: String): String {
            return raw.trim().uppercase().replace(Regex("[^A-Z0-9-]"), "")
        }

        fun generateRoomCode(): String {
            val sb = StringBuilder(6)
            repeat(6) {
                sb.append(CODE_ALPHABET[RANDOM.nextInt(CODE_ALPHABET.length)])
            }
            return sb.toString()
        }

        fun deriveInitials(name: String): String {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "ST"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts[0].first()}${parts[1].first()}".uppercase()
            }
        }
    }

    private val appContext = context.applicationContext
    private val localRoomsCache = linkedMapOf<String, StudyRoom>()

    init {
        PresenceAuth.configure(appContext, WEB_API_KEY)
    }

    private fun ensureAuthToken(): Pair<String, String>? {
        PresenceAuth.configure(appContext, WEB_API_KEY)
        val token = PresenceAuth.getIdToken(appContext)
        val uid = PresenceAuth.getUid(appContext)
        if (token.isNullOrBlank() || uid.isNullOrBlank()) return null
        return token to uid
    }

    fun getSelfPeerId(): String {
        val uid = PresenceAuth.getUid(appContext)
        return if (uid.isNotBlank()) "native_$uid" else "native_local"
    }

    suspend fun fetchPublicRooms(): Pair<List<StudyRoom>, Boolean> = withContext(Dispatchers.IO) {
        val auth = ensureAuthToken()
        if (auth == null) {
            return@withContext fallbackDirectory() to true
        }
        val (token, _) = auth
        val url = "$BASE_URL/rooms?pageSize=50&key=${urlEncode(WEB_API_KEY)}"
        val res = request("GET", url, null, token)
        if (res == null) {
            return@withContext fallbackDirectory() to true
        }
        val docs = res.optJSONArray("documents") ?: JSONArray()
        val parsed = mutableListOf<StudyRoom>()
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val room = parseRoomDoc(doc) ?: continue
            if (!room.isPrivate) {
                parsed.add(room)
            }
        }
        // Merge any local-only rooms not yet on server
        for ((id, localRoom) in localRoomsCache) {
            if (!localRoom.isPrivate && parsed.none { it.id.equals(id, ignoreCase = true) }) {
                parsed.add(0, localRoom)
            }
        }
        parsed.sortByDescending { it.activeCount }
        parsed to false
    }

    suspend fun createRoom(
        name: String,
        subject: String,
        isPrivate: Boolean,
        hostName: String,
        hostInitials: String,
        focusMinutes: Int = 25
    ): StudyRoom = withContext(Dispatchers.IO) {
        val code = generateRoomCode()
        val cleanName = name.trim().ifBlank { "Study Lounge $code" }.take(60)
        val cleanSubject = subject.trim().ifBlank { "General" }.take(32)
        val durationSec = (focusMinutes.coerceIn(5, 180)) * 60
        val auth = ensureAuthToken()
        val peerId = getSelfPeerId()

        if (auth == null) {
            val offline = StudyRoom(
                id = code,
                code = code,
                name = cleanName,
                subject = cleanSubject,
                isPrivate = isPrivate,
                hostUid = peerId,
                activeCount = 1,
                timerDurationSec = durationSec,
                isRunning = false,
                isOfflineFallback = true
            )
            localRoomsCache[code] = offline
            return@withContext offline
        }

        val (token, uid) = auth
        val nowMs = System.currentTimeMillis()
        val fields = JSONObject().apply {
            put("roomId", str(code))
            put("title", str(cleanName))
            put("name", str(cleanName))
            put("sector", str(cleanSubject))
            put("hostUid", str(uid))
            put("hostId", str(uid))
            put("activeCount", intVal(1))
            put("participantCount", intVal(1))
            put("visibility", str(if (isPrivate) "private" else "public"))
            put("isPrivate", boolVal(isPrivate))
            put("timerMode", str("FOCUS"))
            put("secondsLeft", intVal(durationSec))
            put("isRunning", boolVal(false))
            put("timerEndAt", intVal(0))
            put("updatedAtMs", intVal(nowMs))
        }
        val body = JSONObject().put("fields", fields).toString()
        val url = "$BASE_URL/rooms/${urlEncode(code)}?key=${urlEncode(WEB_API_KEY)}"
        val res = request("PATCH", url, body, token)
        val isOffline = (res == null)

        if (!isOffline) {
            writeParticipant(code, peerId, uid, hostName, hostInitials, cleanSubject, "LOCKED_IN", token)
        }

        val room = StudyRoom(
            id = code,
            code = code,
            name = cleanName,
            subject = cleanSubject,
            isPrivate = isPrivate,
            hostUid = uid,
            activeCount = 1,
            timerDurationSec = durationSec,
            isRunning = false,
            isOfflineFallback = isOffline
        )
        localRoomsCache[code] = room
        room
    }

    suspend fun joinRoomByCode(
        rawCode: String,
        displayName: String,
        initials: String,
        subject: String
    ): StudyRoom = withContext(Dispatchers.IO) {
        val cleanCode = normalizeRoomCode(rawCode)
        val peerId = getSelfPeerId()
        val auth = ensureAuthToken()

        if (auth == null) {
            val cached = localRoomsCache[cleanCode]
            if (cached != null) return@withContext cached.copy(isOfflineFallback = true)
            val offline = StudyRoom(
                id = cleanCode,
                code = cleanCode,
                name = "Study Room $cleanCode",
                subject = subject.ifBlank { "General" },
                isPrivate = false,
                hostUid = peerId,
                activeCount = 1,
                timerDurationSec = 25 * 60,
                isRunning = false,
                isOfflineFallback = true
            )
            localRoomsCache[cleanCode] = offline
            return@withContext offline
        }

        val (token, uid) = auth
        // 1. Direct lookup
        val directUrl = "$BASE_URL/rooms/${urlEncode(cleanCode)}?key=${urlEncode(WEB_API_KEY)}"
        val directDoc = request("GET", directUrl, null, token)
        var found = directDoc?.let { parseRoomDoc(it) }

        // 2. Fallback scan if casing/id differed
        if (found == null) {
            val listUrl = "$BASE_URL/rooms?pageSize=50&key=${urlEncode(WEB_API_KEY)}"
            val listRes = request("GET", listUrl, null, token)
            val docs = listRes?.optJSONArray("documents")
            if (docs != null) {
                for (i in 0 until docs.length()) {
                    val candidate = parseRoomDoc(docs.optJSONObject(i) ?: continue) ?: continue
                    if (normalizeRoomCode(candidate.code) == cleanCode ||
                        normalizeRoomCode(candidate.id) == cleanCode
                    ) {
                        found = candidate
                        break
                    }
                }
            }
        }

        if (found != null) {
            writeParticipant(
                found.id,
                peerId,
                uid,
                displayName,
                initials,
                subject.ifBlank { found.subject },
                "LOCKED_IN",
                token
            )
            return@withContext found.copy(isOfflineFallback = false)
        }

        // Instant local/offline fallback so room entry never stalls
        val localRoom = localRoomsCache[cleanCode] ?: StudyRoom(
            id = cleanCode,
            code = cleanCode,
            name = "Study Room $cleanCode",
            subject = subject.ifBlank { "General" },
            isPrivate = false,
            hostUid = uid,
            activeCount = 1,
            timerDurationSec = 25 * 60,
            isRunning = false,
            isOfflineFallback = true
        )
        localRoomsCache[cleanCode] = localRoom
        localRoom
    }

    suspend fun joinPublicRoom(
        room: StudyRoom,
        displayName: String,
        initials: String,
        subject: String
    ): StudyRoom = withContext(Dispatchers.IO) {
        if (room.isOfflineFallback) return@withContext room
        val auth = ensureAuthToken() ?: return@withContext room.copy(isOfflineFallback = true)
        val (token, uid) = auth
        val peerId = getSelfPeerId()
        val ok = writeParticipant(
            room.id,
            peerId,
            uid,
            displayName,
            initials,
            subject.ifBlank { room.subject },
            "LOCKED_IN",
            token
        )
        room.copy(isOfflineFallback = !ok)
    }

    suspend fun syncRoomState(
        roomId: String,
        displayName: String,
        initials: String,
        subject: String,
        status: String
    ): Triple<StudyRoom?, List<RoomParticipant>, List<RoomMessage>> = withContext(Dispatchers.IO) {
        val auth = ensureAuthToken()
        val peerId = getSelfPeerId()
        val selfFallback = RoomParticipant(
            peerId = peerId,
            displayName = displayName.ifBlank { "Scholar" },
            initials = initials.ifBlank { deriveInitials(displayName) },
            subject = subject.ifBlank { "General" },
            status = status,
            isSelf = true
        )
        if (auth == null) {
            return@withContext Triple(null, listOf(selfFallback), emptyList())
        }
        val (token, uid) = auth

        // Best-effort heartbeat
        writeParticipant(roomId, peerId, uid, displayName, initials, subject, status, token)

        // Room doc
        val roomDoc = request(
            "GET",
            "$BASE_URL/rooms/${urlEncode(roomId)}?key=${urlEncode(WEB_API_KEY)}",
            null,
            token
        )
        val updatedRoom = roomDoc?.let { parseRoomDoc(it) }

        // Participants
        val partRes = request(
            "GET",
            "$BASE_URL/rooms/${urlEncode(roomId)}/participants?pageSize=30&key=${urlEncode(WEB_API_KEY)}",
            null,
            token
        )
        val participants = mutableListOf<RoomParticipant>()
        val partDocs = partRes?.optJSONArray("documents")
        if (partDocs != null) {
            for (i in 0 until partDocs.length()) {
                val p = parseParticipantDoc(partDocs.optJSONObject(i) ?: continue, peerId)
                if (p != null) participants.add(p)
            }
        }
        if (participants.none { it.isSelf }) {
            participants.add(0, selfFallback)
        }

        // Messages
        val msgRes = request(
            "GET",
            "$BASE_URL/rooms/${urlEncode(roomId)}/messages?pageSize=50&key=${urlEncode(WEB_API_KEY)}",
            null,
            token
        )
        val messages = mutableListOf<RoomMessage>()
        val msgDocs = msgRes?.optJSONArray("documents")
        if (msgDocs != null) {
            for (i in 0 until msgDocs.length()) {
                val m = parseMessageDoc(msgDocs.optJSONObject(i) ?: continue, uid)
                if (m != null) messages.add(m)
            }
        }
        messages.sortBy { it.timestampMs }

        Triple(updatedRoom, participants, messages)
    }

    suspend fun sendMessage(
        roomId: String,
        senderName: String,
        text: String
    ): RoomMessage = withContext(Dispatchers.IO) {
        val cleanText = text.trim().take(200)
        val nowMs = System.currentTimeMillis()
        val auth = ensureAuthToken()
        val localMsg = RoomMessage(
            id = "local_$nowMs",
            senderName = senderName.ifBlank { "Scholar" },
            text = cleanText,
            timestampMs = nowMs,
            isSelf = true
        )
        if (auth == null || cleanText.isEmpty()) return@withContext localMsg

        val (token, uid) = auth
        val fields = JSONObject().apply {
            put("uid", str(uid))
            put("senderName", str(senderName.ifBlank { "Scholar" }.take(40)))
            put("text", str(cleanText))
            put("clientTs", intVal(nowMs))
        }
        val body = JSONObject().put("fields", fields).toString()
        val url = "$BASE_URL/rooms/${urlEncode(roomId)}/messages?key=${urlEncode(WEB_API_KEY)}"
        val res = request("POST", url, body, token)
        if (res != null) {
            val docName = res.optString("name", "")
            val docId = docName.substringAfterLast('/').ifBlank { localMsg.id }
            return@withContext localMsg.copy(id = docId)
        }
        localMsg
    }

    suspend fun updateRoomTimer(
        roomId: String,
        secondsLeft: Int,
        isRunning: Boolean,
        timerEndAtMs: Long
    ) = withContext(Dispatchers.IO) {
        val auth = ensureAuthToken() ?: return@withContext
        val (token, _) = auth
        val fields = JSONObject().apply {
            put("secondsLeft", intVal(secondsLeft.toLong()))
            put("isRunning", boolVal(isRunning))
            put("timerEndAt", intVal(timerEndAtMs))
            put("timerMode", str("FOCUS"))
        }
        val body = JSONObject().put("fields", fields).toString()
        val url = "$BASE_URL/rooms/${urlEncode(roomId)}" +
            "?updateMask.fieldPaths=secondsLeft" +
            "&updateMask.fieldPaths=isRunning" +
            "&updateMask.fieldPaths=timerEndAt" +
            "&updateMask.fieldPaths=timerMode" +
            "&key=${urlEncode(WEB_API_KEY)}"
        request("PATCH", url, body, token)
    }

    suspend fun leaveRoom(roomId: String) = withContext(Dispatchers.IO) {
        val auth = ensureAuthToken() ?: return@withContext
        val (token, _) = auth
        val peerId = getSelfPeerId()
        val url = "$BASE_URL/rooms/${urlEncode(roomId)}/participants/${urlEncode(peerId)}?key=${urlEncode(WEB_API_KEY)}"
        request("DELETE", url, null, token)
    }

    private fun writeParticipant(
        roomId: String,
        peerId: String,
        uid: String,
        displayName: String,
        initials: String,
        subject: String,
        status: String,
        token: String
    ): Boolean {
        val cleanName = displayName.trim().ifBlank { "Scholar" }.take(40)
        val cleanInitials = initials.trim().ifBlank { deriveInitials(cleanName) }.take(2).uppercase()
        val fields = JSONObject().apply {
            put("peerId", str(peerId))
            put("userId", str(uid))
            put("callSign", str(cleanName))
            put("displayName", str(cleanName))
            put("initials", str(cleanInitials))
            put("nowPlaying", str(subject.trim().ifBlank { "General" }.take(40)))
            put("status", str(status))
            put("lastSeenMs", intVal(System.currentTimeMillis()))
        }
        val body = JSONObject().put("fields", fields).toString()
        val url = "$BASE_URL/rooms/${urlEncode(roomId)}/participants/${urlEncode(peerId)}?key=${urlEncode(WEB_API_KEY)}"
        return request("PATCH", url, body, token) != null
    }

    private fun fallbackDirectory(): List<StudyRoom> {
        val list = mutableListOf<StudyRoom>()
        list.addAll(localRoomsCache.values.filter { !it.isPrivate })
        if (list.none { it.id == "MAIN-STUDY-HALL" }) {
            list.add(
                StudyRoom(
                    id = "MAIN-STUDY-HALL",
                    code = "MAIN-STUDY-HALL",
                    name = "Main Study Hall (24/7)",
                    subject = "All Subjects",
                    isPrivate = false,
                    hostUid = "community",
                    activeCount = 1,
                    timerDurationSec = 25 * 60,
                    isRunning = false,
                    isOfflineFallback = true
                )
            )
        }
        return list
    }

    private fun parseRoomDoc(doc: JSONObject): StudyRoom? {
        val docName = doc.optString("name", "")
        val docId = docName.substringAfterLast('/')
        if (docId.isBlank()) return null
        val fields = doc.optJSONObject("fields") ?: return null
        val roomId = readStr(fields, "roomId").ifBlank { docId }
        val title = readStr(fields, "title").ifBlank { readStr(fields, "name") }.ifBlank { roomId }
        val sector = readStr(fields, "sector").ifBlank { "General" }
        val visibility = readStr(fields, "visibility")
        val isPrivate = readBool(fields, "isPrivate", false) || visibility.equals("private", ignoreCase = true)
        val hostUid = readStr(fields, "hostUid").ifBlank { readStr(fields, "hostId") }
        val activeCount = maxOf(
            readInt(fields, "activeCount", 0),
            readInt(fields, "participantCount", 1)
        ).coerceAtLeast(1)
        val secondsLeft = readInt(fields, "secondsLeft", 25 * 60).coerceIn(60, 86400)
        val isRunning = readBool(fields, "isRunning", false)
        val timerEndAt = readLong(fields, "timerEndAt", 0L)
        return StudyRoom(
            id = docId,
            code = roomId,
            name = title,
            subject = sector,
            isPrivate = isPrivate,
            hostUid = hostUid,
            activeCount = activeCount,
            timerDurationSec = secondsLeft,
            timerEndAtMs = timerEndAt,
            isRunning = isRunning,
            isOfflineFallback = false
        )
    }

    private fun parseParticipantDoc(doc: JSONObject, selfPeerId: String): RoomParticipant? {
        val docId = doc.optString("name", "").substringAfterLast('/')
        if (docId.isBlank()) return null
        val fields = doc.optJSONObject("fields") ?: return null
        val peerId = readStr(fields, "peerId").ifBlank { docId }
        val name = readStr(fields, "displayName").ifBlank { readStr(fields, "callSign") }.ifBlank { "Scholar" }
        val initials = readStr(fields, "initials").ifBlank { deriveInitials(name) }.take(2).uppercase()
        val subject = readStr(fields, "nowPlaying").ifBlank { "Focusing" }
        val status = readStr(fields, "status").ifBlank { "LOCKED_IN" }
        return RoomParticipant(
            peerId = peerId,
            displayName = name,
            initials = initials,
            subject = subject,
            status = status,
            isSelf = peerId == selfPeerId
        )
    }

    private fun parseMessageDoc(doc: JSONObject, selfUid: String): RoomMessage? {
        val docId = doc.optString("name", "").substringAfterLast('/')
        if (docId.isBlank()) return null
        val fields = doc.optJSONObject("fields") ?: return null
        val text = readStr(fields, "text")
        if (text.isBlank()) return null
        val uid = readStr(fields, "uid")
        val sender = readStr(fields, "senderName").ifBlank { "Scholar" }
        val ts = readLong(fields, "clientTs", 0L)
        return RoomMessage(
            id = docId,
            senderName = sender,
            text = text,
            timestampMs = ts,
            isSelf = uid.isNotBlank() && uid == selfUid
        )
    }

    private fun readStr(fields: JSONObject, key: String): String =
        fields.optJSONObject(key)?.optString("stringValue", "") ?: ""

    private fun readBool(fields: JSONObject, key: String, default: Boolean): Boolean {
        val obj = fields.optJSONObject(key) ?: return default
        return if (obj.has("booleanValue")) obj.optBoolean("booleanValue", default) else default
    }

    private fun readInt(fields: JSONObject, key: String, default: Int): Int {
        val obj = fields.optJSONObject(key) ?: return default
        return obj.optString("integerValue", "").toIntOrNull() ?: default
    }

    private fun readLong(fields: JSONObject, key: String, default: Long): Long {
        val obj = fields.optJSONObject(key) ?: return default
        return obj.optString("integerValue", "").toLongOrNull() ?: default
    }

    private fun str(v: String) = JSONObject().put("stringValue", v)
    private fun intVal(v: Int) = JSONObject().put("integerValue", v.toString())
    private fun intVal(v: Long) = JSONObject().put("integerValue", v.toString())
    private fun boolVal(v: Boolean) = JSONObject().put("booleanValue", v)

    private fun urlEncode(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun request(method: String, urlString: String, body: String?, token: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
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
            if (code !in 200..299) return null
            if (method == "DELETE") return JSONObject()
            val input = conn.inputStream
            val bos = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var n: Int
            while (input.read(buf).also { n = it } != -1) {
                bos.write(buf, 0, n)
            }
            input.close()
            val text = bos.toString("UTF-8")
            if (text.isBlank()) JSONObject() else JSONObject(text)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
