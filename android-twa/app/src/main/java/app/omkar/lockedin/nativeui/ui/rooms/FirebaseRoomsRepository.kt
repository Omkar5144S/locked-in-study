package app.omkar.lockedin.nativeui.ui.rooms

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.PetAccessory
import app.omkar.lockedin.nativeui.data.StudyPetId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
    val updatedAtMs: Long = 0L,
    val isActive: Boolean = true,
    val isOfflineFallback: Boolean = false,
    val maxParticipants: Int = 8,
    val isPod: Boolean = false,
    val podGoal: String = "",
    val podWeeklyTargetMinutes: Int = 900,
    val podScheduleText: String = "",
    val podLowBandwidth: Boolean = false
)

data class RoomParticipant(
    val peerId: String,
    val displayName: String,
    val initials: String,
    val subject: String,
    val status: String,
    val isSelf: Boolean = false,
    val micEnabled: Boolean = false,
    val camEnabled: Boolean = false,
    val timerShared: Boolean = false,
    val studyIntent: String = "Deep Focus",
    /** Companion a peer is studying with, so a room shows real pets (R5). */
    val petId: StudyPetId = StudyPetId.EMBER_FOX,
    val petAccessories: Set<PetAccessory> = emptySet()
)

data class RoomMessage(
    val id: String,
    val senderName: String,
    val text: String,
    val timestampMs: Long,
    val isSelf: Boolean = false,
    val senderUid: String = ""
)

data class RoomConnectionSignal(
    val id: String,
    val fromUid: String,
    val toUid: String,
    val offerSdp: String,
    val answerSdp: String,
    val offerIceCandidates: List<String>,
    val answerIceCandidates: List<String>,
    val updatedAtMs: Long
)

data class FirestoreTimestampWire(
    val integerValue: String? = null,
    val doubleValue: String? = null,
    val stringValue: String? = null,
    val timestampValue: String? = null
)

class FirebaseRoomsRepository(context: Context) {

    companion object {
        internal const val PROJECT_ID = "my-study-project-c37cd"
        internal const val WEB_API_KEY = "AIzaSyDFPaC9mEWz5rdjFR6WC7ANx8lwuxk41z0"
        private const val BASE_URL =
            "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents"
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val CONNECT_TIMEOUT_MS = 8000
        private const val READ_TIMEOUT_MS = 8000
        // R2 Step 4: participants whose heartbeat is older than 45 s are pruned as ghosts.
        // Writers heartbeat every 30 s (RoomSessionLogic.ROOM_HEARTBEAT_INTERVAL_MS).
        private const val ACTIVE_HEARTBEAT_MS = 45_000L
        private const val FUTURE_HEARTBEAT_TOLERANCE_MS = 5 * 60_000L
        private const val EMPTY_ROOM_PRUNE_MS = 5 * 60_000L
        private const val MAIN_ROOM_ID = "MAIN-STUDY-HALL"
        private val PINNED_PUBLIC_ROOMS = setOf(MAIN_ROOM_ID, "JEE-ASPIRANTS", "NEET-GRIND", "NIGHT-OWLS")

        // Seeded 24/7 community halls (mirrors communityRoomDefinitions below — keep in sync).
        // These are permanent halls listed in the directory even when empty, so the first
        // student must be able to join one that currently has nobody inside.
        private val SEEDED_COMMUNITY_HALL_IDS: Set<String> = listOf(
            "MAIN-STUDY-HALL" to 4, "JEE" to 4, "NEET" to 4,
            "NIGHT-OWLS" to 4, "COMMERCE" to 2, "HUMANITIES" to 2
        ).flatMap { (prefix, count) -> (1..count).map { index -> "$prefix-${index.toString().padStart(2, '0')}" } }.toSet()

        private val JOINABLE_WHEN_EMPTY_ROOM_IDS: Set<String> = PINNED_PUBLIC_ROOMS + SEEDED_COMMUNITY_HALL_IDS

        fun isJoinableWhenEmpty(canonicalRoomId: String): Boolean =
            normalizeRoomCode(canonicalRoomId) in JOINABLE_WHEN_EMPTY_ROOM_IDS
        private val RANDOM = SecureRandom()

        val PUBLIC_ROOMS_FIRESTORE_RULES: String = """
            rules_version = '2';
            service cloud.firestore {
              match /databases/{database}/documents {
                match /rooms/{roomId} {
                  allow read, create, update: if true;
                  match /participants/{participantId} {
                    allow read, write: if true;
                  }
                  match /messages/{messageId} {
                    allow read, create: if true;
                  }
                  match /connections/{connectionId} {
                    allow read, write: if true;
                    match /callerCandidates/{candidateId} { allow read, write: if true; }
                    match /calleeCandidates/{candidateId} { allow read, write: if true; }
                  }
                }
              }
            }
        """.trimIndent()

        fun normalizeRoomCode(raw: String): String {
            return RoomSessionLogic.canonicalRoomId(raw)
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

        fun isParticipantHeartbeatActive(lastHeartbeatAtMs: Long, nowMs: Long): Boolean =
            lastHeartbeatAtMs > 0L && lastHeartbeatAtMs <= nowMs + FUTURE_HEARTBEAT_TOLERANCE_MS &&
                nowMs - lastHeartbeatAtMs <= ACTIVE_HEARTBEAT_MS

        /** Firestore may return a timestampValue or an epoch integer depending on document age/schema. */
        fun parseHeartbeatTimestamp(fields: JSONObject): Long {
            val wire = linkedMapOf<String, FirestoreTimestampWire>()
            for (key in listOf("lastHeartbeatAt", "lastHeartbeat", "lastSeen", "updatedAt", "heartbeat", "timestamp", "joinedAt")) {
                val value = fields.optJSONObject(key) ?: continue
                wire[key] = FirestoreTimestampWire(
                    integerValue = value.optString("integerValue", "").takeIf { it.isNotBlank() },
                    doubleValue = value.optString("doubleValue", "").takeIf { it.isNotBlank() },
                    stringValue = value.optString("stringValue", "").takeIf { it.isNotBlank() },
                    timestampValue = value.optString("timestampValue", "").takeIf { it.isNotBlank() }
                )
            }
            return parseHeartbeatTimestamp(wire)
        }

        fun parseHeartbeatTimestamp(fields: Map<String, FirestoreTimestampWire>): Long {
            for (key in listOf("lastHeartbeatAt", "lastHeartbeat", "lastSeen", "updatedAt", "heartbeat", "timestamp", "joinedAt")) {
                fields[key]?.let { parseFirestoreTimestamp(it)?.let { ms -> if (ms > 0L) return ms } }
            }
            return 0L
        }

        fun parseFirestoreTimestamp(value: JSONObject): Long? = parseFirestoreTimestamp(FirestoreTimestampWire(
            integerValue = value.optString("integerValue", "").takeIf { it.isNotBlank() },
            doubleValue = value.optString("doubleValue", "").takeIf { it.isNotBlank() },
            stringValue = value.optString("stringValue", "").takeIf { it.isNotBlank() },
            timestampValue = value.optString("timestampValue", "").takeIf { it.isNotBlank() }
        ))

        fun parseFirestoreTimestamp(value: FirestoreTimestampWire): Long? {
            val parsed = value.integerValue?.toLongOrNull()
                ?: value.doubleValue?.toDoubleOrNull()?.toLong()
                ?: parseIsoTimestampMs(value.timestampValue.orEmpty())
                ?: parseFlexibleTimestampString(value.stringValue.orEmpty())
            if (parsed == null || parsed <= 0L) return null
            return if (parsed < 100_000_000_000L) parsed * 1000L else parsed
        }

        private fun parseFlexibleTimestampString(raw: String): Long? = raw.toLongOrNull()?.let {
            if (it < 100_000_000_000L) it * 1000L else it
        } ?: parseIsoTimestampMs(raw)

        fun parseParticipantTimestamp(fields: JSONObject): Long = parseHeartbeatTimestamp(fields)

        fun isPublicRoomFields(fields: JSONObject): Boolean {
            val isPrivate = fields.optJSONObject("isPrivate")?.optBoolean("booleanValue", false) ?: false
            val isPublic = fields.optJSONObject("isPublic")?.optBoolean("booleanValue", true) ?: true
            val visibility = fields.optJSONObject("visibility")?.optString("stringValue", "").orEmpty()
            return isPublicRoom(isPrivate, isPublic, visibility)
        }

        fun isPublicRoom(isPrivate: Boolean, isPublic: Boolean, visibility: String): Boolean =
            !isPrivate && isPublic && !visibility.equals("private", true)

        fun visiblePublicRooms(rooms: List<StudyRoom>): List<StudyRoom> = rooms.filterNot { it.isPrivate }

        fun connectionDocumentId(firstPeerId: String, secondPeerId: String): String =
            listOf(firstPeerId, secondPeerId).sorted().joinToString("_")

        fun parseSignalFields(id: String, fields: JSONObject): RoomConnectionSignal? {
            val values = mapOf(
                "fromUid" to readStringStatic(fields, "fromUid"), "toUid" to readStringStatic(fields, "toUid"),
                "callerId" to readStringStatic(fields, "callerId"), "calleeId" to readStringStatic(fields, "calleeId"),
                "offerSdp" to readStringStatic(fields, "offerSdp"), "answerSdp" to readStringStatic(fields, "answerSdp"),
                "offer.sdp" to readMapStringStatic(fields, "offer", "sdp"),
                "answer.sdp" to readMapStringStatic(fields, "answer", "sdp"),
                "updatedAtMs" to fields.optJSONObject("updatedAtMs")?.optString("integerValue", "").orEmpty()
            )
            return parseSignalFields(id, values)
        }

        fun parseSignalFields(id: String, fields: Map<String, String>): RoomConnectionSignal? {
            val from = fields["fromUid"].orEmpty().ifBlank { fields["callerId"].orEmpty() }
            val to = fields["toUid"].orEmpty().ifBlank { fields["calleeId"].orEmpty() }
            if (id.isBlank() || from.isBlank() || to.isBlank()) return null
            val offer = fields["offerSdp"].orEmpty().ifBlank { fields["offer.sdp"].orEmpty() }
            val answer = fields["answerSdp"].orEmpty().ifBlank { fields["answer.sdp"].orEmpty() }
            val updated = fields["updatedAtMs"]?.toLongOrNull() ?: 0L
            return RoomConnectionSignal(id, from, to, offer, answer, emptyList(), emptyList(), updated)
        }

        private fun readStringStatic(fields: JSONObject, key: String): String =
            fields.optJSONObject(key)?.optString("stringValue", "").orEmpty()

        private fun readMapStringStatic(fields: JSONObject, key: String, child: String): String =
            fields.optJSONObject(key)?.optJSONObject("mapValue")?.optJSONObject("fields")?.let { readStringStatic(it, child) }.orEmpty()

        fun parseHeartbeatValue(epochMillis: String, isoTimestamp: String): Long? =
            epochMillis.toLongOrNull() ?: parseIsoTimestampMs(isoTimestamp)

        internal fun buildMemberUidsCommitBody(roomId: String, uid: String, add: Boolean): String {
            val opKey = if (add) "appendMissingElements" else "removeAllFromArray"
            val docPath = "projects/$PROJECT_ID/databases/(default)/documents/rooms/$roomId"
            val valueObj = JSONObject().put("stringValue", uid)
            val transform = JSONObject()
                .put("document", docPath)
                .put(
                    "fieldTransforms",
                    JSONArray().put(
                        JSONObject()
                            .put("fieldPath", "memberUids")
                            .put(opKey, JSONObject().put("values", JSONArray().put(valueObj)))
                    )
                )
            return JSONObject().put("writes", JSONArray().put(JSONObject().put("transform", transform))).toString()
        }

        internal fun canHitMemberUidsFastPath(memberUids: List<String>, uid: String): Boolean =
            uid.isNotBlank() && memberUids.contains(uid)

        private fun parseIsoTimestampMs(iso: String): Long? {
            if (iso.isBlank()) return null
            return try { java.time.Instant.parse(iso).toEpochMilli() } catch (_: Exception) { null }
        }

        fun shouldPruneEmptyRoom(roomId: String, activeCount: Int, lastActivityAtMs: Long, nowMs: Long): Boolean =
            roomId != MAIN_ROOM_ID && activeCount == 0 && nowMs - lastActivityAtMs >= EMPTY_ROOM_PRUNE_MS

        fun noActiveRoomMessage(code: String) =
            "No active room found for code $code. Check the code or create a new room."

        fun mayInitializeMissingRoom(code: String): Boolean = isJoinableWhenEmpty(code)

        fun roomCanBeJoined(isActive: Boolean, isPinnedPublicHall: Boolean, activeParticipants: Int): Boolean =
            isActive && (isPinnedPublicHall || activeParticipants > 0)
    }

    private val appContext = context.applicationContext
    private val quotaGuard = FirestoreQuotaGuard(appContext)
    private val localRoomsCache = linkedMapOf<String, StudyRoom>()
    private val joinedRooms = mutableSetOf<String>()
    private val lastHeartbeatWriteMs = mutableMapOf<String, Long>()
    private val lastHeartbeatSnapshot = mutableMapOf<String, RoomSessionLogic.HeartbeatSnapshot>()

    @Volatile
    var lastSyncError: String? = null
        private set

    @Volatile
    var lastHttpCode: Int = 0
        private set

    @Volatile var lastParticipantWriteDiagnostic: String = "Not written yet"
        private set
    @Volatile var lastParticipantReadDiagnostic: String = "Not queried yet"
        private set
    @Volatile private var lastSignalReadDiagnostic: String = "Not queried yet"
    @Volatile private var lastRequestBearerAttached: Boolean = false

    fun connectionDiagnostics(): String {
        val uid = PresenceAuth.getUid(appContext).ifBlank { PresenceAuth.getOrCreateGuestUid(appContext) }
        return "Auth uid=${uid.take(6)}… bearer=$lastRequestBearerAttached apiKey=${PresenceAuth.getApiKey(appContext).isNotBlank()}\n" +
            "Write: $lastParticipantWriteDiagnostic\nRead: $lastParticipantReadDiagnostic\nSignals: $lastSignalReadDiagnostic\n" +
            "Last HTTP=$lastHttpCode ${lastSyncError.orEmpty()}"
    }

    val isPermissionDenied: Boolean
        get() = lastHttpCode == 403 ||
            (lastSyncError?.contains("403") == true) ||
            (lastSyncError?.contains("PERMISSION_DENIED", ignoreCase = true) == true)

    init {
        PresenceAuth.configure(appContext, WEB_API_KEY)
    }

    private fun resolveAuthOrGuest(): Pair<String?, String> {
        PresenceAuth.configure(appContext, WEB_API_KEY)
        val (token, uid) = PresenceAuth.getTokenAndUid(appContext)
        if (token.isNullOrBlank()) {
            val detail = PresenceAuth.getLastError()
            throw IllegalStateException(
                if (detail.contains("TOO_MANY_ATTEMPTS", ignoreCase = true))
                    "Firebase is rate limiting sign-ins. Wait a few minutes, then retry."
                else "Firebase anonymous sign-in failed: $detail"
            )
        }
        check(uid.isNotBlank()) { "Firebase anonymous sign-in returned no localId" }
        return token to uid
    }

    /** Auth for best-effort background writes: null instead of throwing when auth is unavailable. */
    private fun resolveAuthOrSkip(): Pair<String?, String>? = try {
        resolveAuthOrGuest()
    } catch (error: Exception) {
        lastSyncError = error.message ?: "Firebase authentication unavailable"
        null
    }

    fun getSelfPeerId(): String {
        val uid = PresenceAuth.getUid(appContext).ifBlank { PresenceAuth.getOrCreateGuestUid(appContext) }
        return "native_$uid"
    }

    suspend fun fetchPublicRooms(): Pair<List<StudyRoom>, Boolean> = withContext(Dispatchers.IO) {
        val (token, uid) = try {
            resolveAuthOrGuest()
        } catch (error: Exception) {
            lastSyncError = error.message ?: "Firebase authentication unavailable"
            return@withContext fallbackDirectory() to !hasInternetConnection()
        }
        val url = "$BASE_URL/rooms?pageSize=100"
        val res = request("GET", url, null, token)
        if (res == null) {
            return@withContext fallbackDirectory() to !hasInternetConnection()
        }
        // The directory GET succeeded; best-effort sub-writes below (seed/prune) must
        // not leak their errors into lastSyncError — that produced a raw "HTTP 403"
        // banner over a perfectly loaded directory (v1.7.0.2 device report).
        val directorySyncError = lastSyncError
        val directoryHttpCode = lastHttpCode
        val docs = res.optJSONArray("documents") ?: JSONArray()
        val parsed = mutableListOf<StudyRoom>()
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val room = parseRoomDoc(doc) ?: continue
            if (!room.isPrivate) {
                // Live count only — persisting activeCount back costs a write per room
                // per fetch and 403s on legacy room docs under isValidRoom hasOnly.
                val (activeCount, newestHeartbeat) = countActiveParticipants(room.id, token)
                if (room.id == MAIN_ROOM_ID) {
                    parsed.add(room.copy(activeCount = activeCount))
                } else if (activeCount > 0 || isSeededCommunityRoom(room.id)) {
                    parsed.add(room.copy(activeCount = activeCount))
                } else if (shouldPruneEmptyRoom(room.id, activeCount, maxOf(room.updatedAtMs, newestHeartbeat), System.currentTimeMillis())) {
                    request("DELETE", "$BASE_URL/rooms/${urlEncode(room.id)}", null, token)
                }
            }
        }
        val pinned = communityRoomDefinitions()
        for (hall in pinned.asReversed()) if (parsed.none { it.id == hall.id }) {
            val seeded = seedCommunityRoom(hall, token, uid)
            val activeCount = countActiveParticipants(hall.id, token).first
            parsed.add(0, seeded.copy(activeCount = activeCount))
        }
        val publicRooms = visiblePublicRooms(parsed).sortedWith(
            compareByDescending<StudyRoom> { it.id == "MAIN-STUDY-HALL" }.thenByDescending { it.activeCount }
        )
        lastSyncError = directorySyncError
        lastHttpCode = directoryHttpCode
        publicRooms.map { it.copy(maxParticipants = 16) } to false
    }

    private fun hasInternetConnection(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun communityRoomDefinitions(): List<StudyRoom> {
        val categories = listOf("Main Study Hall" to 4, "JEE" to 4, "NEET" to 4, "Night Owls" to 4, "Commerce" to 2, "Humanities" to 2)
        return categories.flatMap { (category, count) -> (1..count).map { index ->
            val id = "${category.uppercase(Locale.US).replace(' ', '-')}-${index.toString().padStart(2, '0')}"
            StudyRoom(id, id, if (category == "Main Study Hall") "Main Study Hall $index (24/7)" else "$category $index (24/7)", category, false, "community", 0, maxParticipants = 16)
        } }
    }

    private fun isSeededCommunityRoom(id: String): Boolean =
        communityRoomDefinitions().any { it.id == id }

    private fun seedCommunityRoom(room: StudyRoom, token: String?, uid: String): StudyRoom {
        val now = isoTimestampNow()
        val fields = JSONObject().apply {
            put("roomId", str(room.id)); put("title", str(room.name)); put("name", str(room.name))
            put("sector", str("all")); put("hostUid", str(uid)); put("hostId", str(uid))
            put("activeCount", intVal(0)); put("participantCount", intVal(0)); put("visibility", str("public"))
            put("isPublic", boolVal(true)); put("trackTag", str(room.subject)); put("maxParticipants", intVal(16))
            put("isPrivate", boolVal(false)); put("createdAt", tsVal(now)); put("lastPing", tsVal(now)); put("updatedAt", tsVal(now))
        }
        request("PATCH", "$BASE_URL/rooms/${urlEncode(room.id)}", JSONObject().put("fields", fields).toString(), token)
        return room.copy(hostUid = uid, maxParticipants = 16)
    }

    private fun seedMainStudyHall(token: String?, uid: String): StudyRoom {
        val nowIso = isoTimestampNow()
        val timerFields = JSONObject().apply {
            put("mode", str("POMODORO"))
            put("duration", intVal(1500))
            put("isPaused", boolVal(true))
            put("remaining", intVal(1500))
        }
        val fields = JSONObject().apply {
            put("roomId", str("MAIN-STUDY-HALL"))
            put("title", str("Main Study Hall (24/7 Community)"))
            put("name", str("Main Study Hall (24/7 Community)"))
            put("sector", str("all"))
            put("hostUid", str(uid))
            put("hostId", str(uid))
            put("activeCount", intVal(0))
            put("participantCount", intVal(0))
            put("visibility", str("public"))
            put("isPublic", boolVal(true))
            put("trackTag", str("General"))
            put("maxParticipants", intVal(16))
            put("isPrivate", boolVal(false))
            put("timerState", JSONObject().put("mapValue", JSONObject().put("fields", timerFields)))
            put("createdAt", tsVal(nowIso))
            put("lastPing", tsVal(nowIso))
            put("updatedAt", tsVal(nowIso))
        }
        val body = JSONObject().put("fields", fields).toString()
        val res = request("PATCH", "$BASE_URL/rooms/MAIN-STUDY-HALL", body, token)
        return StudyRoom(
            id = "MAIN-STUDY-HALL",
            code = "MAIN-STUDY-HALL",
            name = "Main Study Hall (24/7 Community)",
            subject = "All Subjects",
            isPrivate = false,
            hostUid = uid,
            activeCount = 0,
            timerDurationSec = 25 * 60,
            isRunning = false,
            updatedAtMs = System.currentTimeMillis(),
            isOfflineFallback = (res == null)
        )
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
        val (token, uid) = resolveAuthOrGuest()
        val peerId = getSelfPeerId()
        val nowMs = System.currentTimeMillis()
        val nowIso = isoTimestampNow(nowMs)
        val timerFields = JSONObject().apply {
            put("mode", str("FOCUS"))
            put("duration", intVal(durationSec))
            put("isPaused", boolVal(true))
            put("remaining", intVal(durationSec))
        }
        val fields = JSONObject().apply {
            put("roomId", str(code))
            put("roomCode", str(code))
            put("title", str(cleanName))
            put("name", str(cleanName))
            put("sector", str(cleanSubject))
            put("hostUid", str(uid))
            put("hostId", str(uid))
            put("memberUids", strArrayVal(listOf(uid)))
            put("activeCount", intVal(1))
            put("participantCount", intVal(1))
            put("visibility", str(if (isPrivate) "private" else "public"))
            put("isPrivate", boolVal(isPrivate))
            put("isPublic", boolVal(!isPrivate))
            put("trackTag", str(cleanSubject))
            put("maxParticipants", intVal(8))
            put("timerState", JSONObject().put("mapValue", JSONObject().put("fields", timerFields)))
            put("createdAt", tsVal(nowIso))
            put("lastPing", tsVal(nowIso))
            put("updatedAt", tsVal(nowIso))
        }
        val body = JSONObject().put("fields", fields).toString()
        val url = "$BASE_URL/rooms/${urlEncode(code)}"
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
            updatedAtMs = nowMs,
            isOfflineFallback = isOffline
        )
        localRoomsCache[code] = room
        room
    }

    suspend fun createPod(
        name: String,
        examGoal: String,
        weeklyTargetMinutes: Int,
        scheduleText: String,
        hostName: String,
        hostInitials: String,
        isPrivate: Boolean = true,
        lowBandwidthMode: Boolean = false
    ): StudyRoom = withContext(Dispatchers.IO) {
        val code = generateRoomCode()
        val cleanName = name.trim().ifBlank { "Study Pod $code" }.take(60)
        val cleanGoal = examGoal.trim().ifBlank { "JEE Main" }.take(120)
        val safeTarget = weeklyTargetMinutes.coerceIn(60, 10080)
        val cleanSchedule = scheduleText.trim().ifBlank { "Daily 7:00 PM • 50/10" }.take(200)
        val (token, uid) = resolveAuthOrGuest()
        val peerId = getSelfPeerId()
        val nowMs = System.currentTimeMillis()
        val nowIso = isoTimestampNow(nowMs)
        val durationSec = 50 * 60
        val timerFields = JSONObject().apply {
            put("mode", str("FOCUS"))
            put("duration", intVal(durationSec))
            put("isPaused", boolVal(true))
            put("remaining", intVal(durationSec))
        }
        val fields = JSONObject().apply {
            put("roomId", str(code))
            put("roomCode", str(code))
            put("title", str(cleanName))
            put("name", str(cleanName))
            put("sector", str(cleanGoal.take(40)))
            put("hostUid", str(uid))
            put("hostId", str(uid))
            put("memberUids", strArrayVal(listOf(uid)))
            put("activeCount", intVal(1))
            put("participantCount", intVal(1))
            put("visibility", str(if (isPrivate) "private" else "public"))
            put("isPrivate", boolVal(isPrivate))
            put("isPublic", boolVal(!isPrivate))
            put("trackTag", str(cleanGoal.take(40)))
            put("maxParticipants", intVal(12))
            put("isPod", boolVal(true))
            put("podGoal", str(cleanGoal))
            put("podWeeklyTargetMinutes", intVal(safeTarget))
            put("podScheduleText", str(cleanSchedule))
            put("podLowBandwidth", boolVal(lowBandwidthMode))
            put("timerState", JSONObject().put("mapValue", JSONObject().put("fields", timerFields)))
            put("createdAt", tsVal(nowIso))
            put("lastPing", tsVal(nowIso))
            put("updatedAt", tsVal(nowIso))
        }
        val body = JSONObject().put("fields", fields).toString()
        val url = "$BASE_URL/rooms/${urlEncode(code)}"
        val res = request("PATCH", url, body, token)
        val isOffline = (res == null)
        if (!isOffline) {
            writeParticipant(code, peerId, uid, hostName, hostInitials, cleanGoal.take(32), "LOCKED_IN", token)
        }
        val room = StudyRoom(
            id = code,
            code = code,
            name = cleanName,
            subject = cleanGoal,
            isPrivate = isPrivate,
            hostUid = uid,
            activeCount = 1,
            timerDurationSec = durationSec,
            isRunning = false,
            updatedAtMs = nowMs,
            isOfflineFallback = isOffline,
            maxParticipants = 12,
            isPod = true,
            podGoal = cleanGoal,
            podWeeklyTargetMinutes = safeTarget,
            podScheduleText = cleanSchedule,
            podLowBandwidth = lowBandwidthMode
        )
        localRoomsCache[code] = room
        room
    }

    suspend fun reportPeerOrPod(
        roomId: String,
        targetUserId: String,
        reason: String,
        senderName: String
    ): Boolean = withContext(Dispatchers.IO) {
        val (token, uid) = resolveAuthOrSkip() ?: return@withContext false
        if (uid.isBlank()) return@withContext false
        val nowIso = isoTimestampNow(System.currentTimeMillis())
        val fields = JSONObject().apply {
            put("type", str("POD_REPORT"))
            put("senderId", str(uid))
            put("senderName", str(senderName.ifBlank { "Scholar" }.take(45)))
            put("message", str(reason.trim().ifBlank { "Inappropriate behavior" }.take(400)))
            put("targetUserId", str(targetUserId.take(120)))
            put("timestamp", tsVal(nowIso))
        }
        val body = JSONObject().put("fields", fields).toString()
        val url = "$BASE_URL/rooms/${urlEncode(roomId)}/events?key=${urlEncode(WEB_API_KEY)}"
        request("POST", url, body, token) != null
    }

    suspend fun joinRoomByCode(
        rawCode: String,
        displayName: String,
        initials: String,
        subject: String
    ): StudyRoom = withContext(Dispatchers.IO) {
        val cleanCode = normalizeRoomCode(rawCode)
        val (token, uid) = resolveAuthOrGuest()
        val peerId = getSelfPeerId()
        // 1. Direct lookup
        val directUrl = "$BASE_URL/rooms/${urlEncode(cleanCode)}?key=${urlEncode(WEB_API_KEY)}"
        val directDoc = request("GET", directUrl, null, token)
        var found = directDoc?.let { parseRoomDoc(it) }

        // 2. Fallback targeted query (limit 1) instead of scanning 50 docs
        if (found == null) {
            val queryBody = JSONObject().put(
                "structuredQuery",
                JSONObject()
                    .put("from", JSONArray().put(JSONObject().put("collectionId", "rooms")))
                    .put(
                        "where",
                        JSONObject().put(
                            "fieldFilter",
                            JSONObject()
                                .put("field", JSONObject().put("fieldPath", "roomId"))
                                .put("op", "EQUAL")
                                .put("value", str(cleanCode))
                        )
                    )
                    .put("limit", 1)
            ).toString()
            val queryUrl = "$BASE_URL:runQuery?key=${urlEncode(WEB_API_KEY)}"
            val queryRes = requestRaw("POST", queryUrl, queryBody, token)
            if (queryRes != null) {
                val arr = runCatching { JSONArray(queryRes) }.getOrNull()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val doc = arr.optJSONObject(i)?.optJSONObject("document") ?: continue
                        val candidate = parseRoomDoc(doc) ?: continue
                        found = candidate
                        break
                    }
                }
            }
        }

        if (found != null) {
            val canonicalId = normalizeRoomCode(found.id)
            val activeParticipants = countActiveParticipants(canonicalId, token).first
            val pinned = isJoinableWhenEmpty(canonicalId)
            val active = roomCanBeJoined(found.isActive, pinned, activeParticipants)
            if (!active) throw IllegalArgumentException(noActiveRoomMessage(cleanCode))
            val parentOk = true // A successful room lookup is authoritative; joins never initialize a parent.
            val participantOk = parentOk && writeParticipant(
                canonicalId,
                peerId,
                uid,
                displayName,
                initials,
                subject.ifBlank { found.subject },
                "LOCKED_IN",
                token
            )
            return@withContext found.copy(id = canonicalId, code = canonicalId, isOfflineFallback = !participantOk)
        }

        if (mayInitializeMissingRoom(cleanCode)) {
            val pinnedRoom = StudyRoom(cleanCode, cleanCode, cleanCode.replace('-', ' '), "All Subjects",
                false, uid, 0)
            if (ensureParentRoom(cleanCode, uid, pinnedRoom.name, pinnedRoom.subject) &&
                writeParticipant(cleanCode, peerId, uid, displayName, initials, subject.ifBlank { "General" }, "LOCKED_IN", token)
            ) return@withContext pinnedRoom.copy(activeCount = 1)
        }
        throw IllegalArgumentException(noActiveRoomMessage(cleanCode))
    }

    suspend fun joinPublicRoom(
        room: StudyRoom,
        displayName: String,
        initials: String,
        subject: String
    ): StudyRoom = withContext(Dispatchers.IO) {
        val (token, uid) = resolveAuthOrGuest()
        val peerId = getSelfPeerId()
        val canonicalRoomId = normalizeRoomCode(room.id)
        val lookedUp = request("GET", "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}", null, token)
        val found = lookedUp?.let { parseRoomDoc(it) }
        if (found == null && mayInitializeMissingRoom(canonicalRoomId)) {
            val initialized = ensureParentRoom(canonicalRoomId, uid, room.name, room.subject)
            val joined = initialized && writeParticipant(canonicalRoomId, peerId, uid, displayName, initials, subject, "LOCKED_IN", token)
            if (joined) return@withContext room.copy(activeCount = 1, isOfflineFallback = false)
        }
        val activeParticipants = countActiveParticipants(canonicalRoomId, token).first
        if (found == null || !roomCanBeJoined(found.isActive, mayInitializeMissingRoom(canonicalRoomId), activeParticipants)) {
            throw IllegalArgumentException(noActiveRoomMessage(canonicalRoomId))
        }
        val ok = writeParticipant(
            canonicalRoomId,
            peerId,
            uid,
            displayName,
            initials,
            subject.ifBlank { room.subject },
            "LOCKED_IN",
            token
        )
        room.copy(id = canonicalRoomId, code = canonicalRoomId, isOfflineFallback = !ok)
    }

    suspend fun syncRoomState(
        roomId: String,
        displayName: String,
        initials: String,
        subject: String,
        status: String,
        micEnabled: Boolean = false,
        camEnabled: Boolean = false,
        timerShared: Boolean = false,
        studyIntent: String = "Deep Focus"
    ): Triple<StudyRoom?, List<RoomParticipant>, List<RoomMessage>> = withContext(Dispatchers.IO) {
        val canonicalRoomId = normalizeRoomCode(roomId)
        // An auth failure must degrade to an empty remote snapshot, never crash the sync job:
        // an unattended invalidate race used to take the whole app down (v1.7.0.1 report).
        val (token, uid) = try {
            resolveAuthOrGuest()
        } catch (error: Exception) {
            lastSyncError = error.message ?: "Firebase authentication unavailable"
            return@withContext Triple<StudyRoom?, List<RoomParticipant>, List<RoomMessage>>(
                null,
                emptyList(),
                emptyList()
            )
        }
        val peerId = getSelfPeerId()
        // Best-effort heartbeat (deduplicated + throttled to 45s internally)
        writeParticipant(
            roomId = canonicalRoomId,
            peerId = peerId,
            uid = uid,
            displayName = displayName,
            initials = initials,
            subject = subject,
            status = status,
            token = token,
            micEnabled = micEnabled,
            camEnabled = camEnabled,
            timerShared = timerShared,
            studyIntent = studyIntent
        )

        coroutineScope {
            val roomDeferred = async {
                request(
                    "GET",
                    "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}?key=${urlEncode(WEB_API_KEY)}",
                    null,
                    token
                )?.let { parseRoomDoc(it) }
            }
            val partDeferred = async {
                val partRes = request(
                    "GET",
                    "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}/participants?pageSize=100&key=${urlEncode(WEB_API_KEY)}",
                    null,
                    token
                )
                val participantHttpCode = lastHttpCode
                val participantError = lastSyncError
                val participants = mutableListOf<RoomParticipant>()
                val partDocs = partRes?.optJSONArray("documents")
                if (partDocs != null) {
                    for (i in 0 until partDocs.length()) {
                        val p = parseParticipantDoc(partDocs.optJSONObject(i) ?: continue, peerId)
                        if (p != null) participants.add(p)
                    }
                }
                lastParticipantReadDiagnostic = "room=$canonicalRoomId HTTP=$participantHttpCode raw=${partDocs?.length() ?: 0} filtered=${participants.size}" +
                    (participantError?.let { " error=$it" } ?: "")
                participants
            }
            val msgDeferred = async {
                val msgRes = request(
                    "GET",
                    "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}/messages?pageSize=50&key=${urlEncode(WEB_API_KEY)}",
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
                messages
            }
            Triple(roomDeferred.await(), partDeferred.await(), msgDeferred.await())
        }
    }

    // Shared Room Whiteboard (rooms/{roomId}/whiteboard)
    suspend fun fetchWhiteboardState(roomId: String): Pair<List<SharedStroke>, Int> = withContext(Dispatchers.IO) {
        val canonicalRoomId = normalizeRoomCode(roomId)
        val token = try {
            resolveAuthOrGuest().first
        } catch (error: Exception) {
            lastSyncError = error.message ?: "Firebase authentication unavailable"
            return@withContext emptyList<SharedStroke>() to 0
        }
        val res = request(
            "GET",
            "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}/whiteboard?pageSize=200",
            null,
            token
        ) ?: return@withContext emptyList<SharedStroke>() to 0
        val docs = res.optJSONArray("documents") ?: return@withContext emptyList<SharedStroke>() to 0
        parseWhiteboardDocs((0 until docs.length()).mapNotNull { docs.optJSONObject(it) })
    }

    /** Shared by REST polling and the WebChannel listen cache (R2 Step 1). */
    internal fun parseWhiteboardDocs(docs: List<JSONObject>): Pair<List<SharedStroke>, Int> {
        var clearEpoch = 0
        val strokes = mutableListOf<SharedStroke>()
        for (doc in docs) {
            val docId = doc.optString("name", "").substringAfterLast('/')
            val fields = doc.optJSONObject("fields") ?: continue
            val type = readStr(fields, "type")
            if (docId == "_meta" || type == "meta") {
                clearEpoch = maxOf(clearEpoch, readInt(fields, "clearEpoch", 0))
            } else if (type == "stroke" && !readBool(fields, "deleted", false)) {
                val id = readStr(fields, "id").ifBlank { docId }
                val pts = WhiteboardModel.decodePoints(readStr(fields, "pointsEncoded"))
                if (id.isNotBlank() && pts.isNotEmpty()) {
                    val colorArgb = readLong(fields, "colorArgb", 0xFFFFFFFFL)
                    val thickness = fields.optJSONObject("thickness")?.let { tObj ->
                        tObj.optString("doubleValue", "").toFloatOrNull()
                            ?: tObj.optString("integerValue", "").toFloatOrNull()
                    } ?: 4f
                    val epoch = readInt(fields, "epoch", 0)
                    val createdAt = readTimestampOrLongMs(fields, "createdAt", 0L)
                    strokes += SharedStroke(
                        id = id,
                        colorArgb = colorArgb,
                        thickness = thickness.coerceAtLeast(0.5f),
                        points = pts,
                        isEraser = readBool(fields, "isEraser", false),
                        isTape = readBool(fields, "isTape", false) || readStr(fields, "shape") == "tape",
                        authorUid = readStr(fields, "authorUid"),
                        epoch = epoch,
                        createdAtMs = createdAt,
                        shape = readStr(fields, "shape").ifBlank { "freehand" },
                        hlcTimestamp = readStr(fields, "hlcTimestamp")
                    )
                }
            }
        }
        return strokes to clearEpoch
    }

    /** Parses one connections document (native array fields; listen mode does not fetch web subcollections). */
    internal fun parseConnectionDoc(doc: JSONObject): RoomConnectionSignal? {
        val id = doc.optString("name", "").substringAfterLast('/')
        if (id.isBlank()) return null
        val fields = doc.optJSONObject("fields") ?: return null
        val signal = parseSignalFields(id, fields) ?: return null
        val offerIce = if (fields.has("offerIceCandidates")) readStringArray(fields, "offerIceCandidates") else emptyList()
        val answerIce = if (fields.has("answerIceCandidates")) readStringArray(fields, "answerIceCandidates") else emptyList()
        return signal.copy(
            offerIceCandidates = offerIce,
            answerIceCandidates = answerIce,
            updatedAtMs = readLong(fields, "updatedAtMs", signal.updatedAtMs)
        )
    }

    suspend fun deleteParticipant(roomId: String, peerId: String): Boolean = withContext(Dispatchers.IO) {
        if (peerId.isBlank()) return@withContext false
        val (token, _) = resolveAuthOrSkip() ?: return@withContext false
        val canonicalRoomId = normalizeRoomCode(roomId)
        request("DELETE", "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}/participants/${urlEncode(peerId)}", null, token) != null
    }

    /** R2 Step 4: a peer that failed ICE after retries leaves the roster AND Firestore. */
    suspend fun deleteParticipantAndSignals(roomId: String, peerId: String): Boolean = withContext(Dispatchers.IO) {
        if (peerId.isBlank()) return@withContext false
        fetchRoomSignals(roomId).filter { it.fromUid == peerId || it.toUid == peerId }
            .forEach { signal -> deleteConnectionSignal(roomId, signal.id) }
        deleteParticipant(roomId, peerId)
    }

    suspend fun upsertWhiteboardStroke(roomId: String, stroke: SharedStroke, epoch: Int): Boolean =
        upsertWhiteboardStrokesBatch(roomId, listOf(stroke), epoch)

    suspend fun upsertWhiteboardStrokesBatch(
        roomId: String,
        strokes: List<SharedStroke>,
        epoch: Int
    ): Boolean = withContext(Dispatchers.IO) {
        if (strokes.isEmpty()) return@withContext true
        val canonicalRoomId = normalizeRoomCode(roomId)
        val (token, uid) = resolveAuthOrSkip() ?: return@withContext false
        val nowIso = isoTimestampNow()
        val peerId = getSelfPeerId()
        var allSucceeded = true
        for (chunk in strokes.chunked(500)) {
            val writes = JSONArray()
            for (stroke in chunk) {
                val encoded = WhiteboardModel.encodePoints(stroke.points).take(8000)
                if (encoded.isBlank()) continue
                val hex = String.format(Locale.US, "#%06x", (stroke.colorArgb and 0xFFFFFFL))
                val fields = JSONObject().apply {
                    put("type", str("stroke"))
                    put("id", str(stroke.id.take(100)))
                    put("authorUid", str(stroke.authorUid.ifBlank { uid }))
                    put("peerId", str(peerId))
                    put("color", str(hex))
                    put("colorArgb", intVal(stroke.colorArgb))
                    put("thickness", JSONObject().put("doubleValue", stroke.thickness.toDouble()))
                    put("isEraser", boolVal(stroke.isEraser))
                    put("isTape", boolVal(stroke.isTape || stroke.shape == "tape"))
                    put("shape", str(stroke.shape.ifBlank { "freehand" }))
                    put("pointsEncoded", str(encoded))
                    put("epoch", intVal(maxOf(epoch, stroke.epoch).coerceAtLeast(0)))
                    put("deleted", boolVal(false))
                    put("createdAt", intVal(if (stroke.createdAtMs > 0L) stroke.createdAtMs else System.currentTimeMillis()))
                    if (stroke.hlcTimestamp.isNotBlank()) {
                        put("hlcTimestamp", str(stroke.hlcTimestamp))
                    }
                    put("updatedAt", tsVal(nowIso))
                }
                val docName = "projects/$PROJECT_ID/databases/(default)/documents/rooms/$canonicalRoomId/whiteboard/${stroke.id.take(100)}"
                writes.put(
                    JSONObject().put(
                        "update",
                        JSONObject()
                            .put("name", docName)
                            .put("fields", fields)
                    )
                )
            }
            if (writes.length() == 0) continue
            val ok = request(
                "POST",
                "$BASE_URL:commit",
                JSONObject().put("writes", writes).toString(),
                token
            ) != null
            if (!ok) allSucceeded = false
        }
        allSucceeded
    }

    suspend fun deleteWhiteboardStroke(roomId: String, strokeId: String): Boolean = withContext(Dispatchers.IO) {
        val canonicalRoomId = normalizeRoomCode(roomId)
        val (token, _) = resolveAuthOrSkip() ?: return@withContext false
        request(
            "DELETE",
            "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}/whiteboard/${urlEncode(strokeId)}",
            null,
            token
        ) != null
    }

    suspend fun clearWhiteboard(roomId: String, nextEpoch: Int): Boolean = withContext(Dispatchers.IO) {
        val canonicalRoomId = normalizeRoomCode(roomId)
        val (token, uid) = resolveAuthOrSkip() ?: return@withContext false
        val fields = JSONObject().apply {
            put("type", str("meta"))
            put("clearEpoch", intVal(nextEpoch.coerceAtLeast(1)))
            put("updatedBy", str(uid))
            put("updatedAt", tsVal(isoTimestampNow()))
        }
        request(
            "PATCH",
            "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}/whiteboard/_meta",
            JSONObject().put("fields", fields).toString(),
            token
        ) != null
    }

    suspend fun updateLocalMediaState(roomId: String, displayName: String, initials: String, subject: String,
        status: String, micEnabled: Boolean, camEnabled: Boolean, timerShared: Boolean, studyIntent: String = "Deep Focus") = withContext(Dispatchers.IO) {
        val (token, uid) = resolveAuthOrSkip() ?: return@withContext
        val peerId = getSelfPeerId()
        writeParticipant(roomId, peerId, uid, displayName, initials, subject, status, token,
            micEnabled, camEnabled, timerShared, force = true, studyIntent = studyIntent)
    }

    suspend fun sendMessage(
        roomId: String,
        senderName: String,
        text: String
    ): RoomMessage = withContext(Dispatchers.IO) {
        val cleanText = text.trim().take(400)
        val nowMs = System.currentTimeMillis()
        val localMsg = RoomMessage(
            id = "local_$nowMs",
            senderName = senderName.ifBlank { "Scholar" },
            text = cleanText,
            timestampMs = nowMs,
            isSelf = true,
            senderUid = getSelfPeerId()
        )
        if (cleanText.isEmpty()) return@withContext localMsg
        val (token, uid) = resolveAuthOrSkip() ?: return@withContext localMsg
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

    suspend fun upsertConnectionSignal(
        roomId: String,
        fromUid: String,
        toUid: String,
        offerSdp: String? = null,
        answerSdp: String? = null,
        iceCandidates: List<String>? = null,
        candidatesForOfferer: Boolean = fromUid < toUid
    ): Boolean = withContext(Dispatchers.IO) {
        if (fromUid.isBlank() || toUid.isBlank() || fromUid == toUid) return@withContext false
        val (token, _) = resolveAuthOrSkip() ?: return@withContext false
        val id = connectionDocumentId(fromUid, toUid)
        val fields = JSONObject()
        val mask = mutableListOf<String>()
        fields.put("fromUid", str(fromUid)); mask += "fromUid"
        fields.put("toUid", str(toUid)); mask += "toUid"
        fields.put("callerId", str(fromUid)); mask += "callerId"
        fields.put("calleeId", str(toUid)); mask += "calleeId"
        if (offerSdp != null) {
            fields.put("offerSdp", str(offerSdp)); mask += "offerSdp"
            fields.put("offer", JSONObject().put("mapValue", JSONObject().put("fields", JSONObject()
                .put("type", str("offer")).put("sdp", str(offerSdp))))); mask += "offer"
        }
        if (answerSdp != null) {
            fields.put("answerSdp", str(answerSdp)); mask += "answerSdp"
            fields.put("answer", JSONObject().put("mapValue", JSONObject().put("fields", JSONObject()
                .put("type", str("answer")).put("sdp", str(answerSdp))))); mask += "answer"
        }
        if (iceCandidates != null) {
            // R2 Step 1: candidates ride in the connection document array fields only.
            // The old per-candidate callerCandidates/calleeCandidates subcollection
            // writes (web-app compatibility) cost one sequential HTTP round trip per
            // ICE candidate on every publish — a major join-latency and quota sink.
            // fetchRoomSignals still reads web-written subcollections as a fallback.
            val field = if (candidatesForOfferer) "offerIceCandidates" else "answerIceCandidates"
            fields.put(field, JSONObject().put("arrayValue", JSONObject().put("values", JSONArray().apply {
                iceCandidates.forEach { put(str(it)) }
            })))
            mask += field
        }
        fields.put("updatedAtMs", intVal(System.currentTimeMillis())); mask += "updatedAtMs"
        val query = mask.joinToString("") { "&updateMask.fieldPaths=${urlEncode(it)}" }
        request("PATCH", "$BASE_URL/rooms/${urlEncode(roomId)}/connections/${urlEncode(id)}?$query",
            JSONObject().put("fields", fields).toString(), token) != null
    }

    suspend fun fetchRoomSignals(roomId: String): List<RoomConnectionSignal> = withContext(Dispatchers.IO) {
        val token = try {
            resolveAuthOrGuest().first
        } catch (error: Exception) {
            lastSignalReadDiagnostic = "auth unavailable: ${error.message.orEmpty()}"
            return@withContext emptyList()
        }
        val canonicalRoomId = normalizeRoomCode(roomId)
        val res = request("GET", "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}/connections?pageSize=100", null, token)
            ?: run { lastSignalReadDiagnostic = "room=$canonicalRoomId HTTP=$lastHttpCode raw=0 error=${lastSyncError.orEmpty()}"; return@withContext emptyList() }
        val docs = res.optJSONArray("documents") ?: JSONArray()
        buildList {
            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val fields = doc.optJSONObject("fields") ?: continue
                val id = doc.optString("name", "").substringAfterLast('/')
                val signal = parseSignalFields(id, fields) ?: continue
                val offerIce = if (fields.has("offerIceCandidates")) readStringArray(fields, "offerIceCandidates")
                    else fetchWebIceCandidates(canonicalRoomId, id, "callerCandidates", token)
                val answerIce = if (fields.has("answerIceCandidates")) readStringArray(fields, "answerIceCandidates")
                    else fetchWebIceCandidates(canonicalRoomId, id, "calleeCandidates", token)
                add(signal.copy(offerIceCandidates = offerIce, answerIceCandidates = answerIce,
                    updatedAtMs = readLong(fields, "updatedAtMs", signal.updatedAtMs)))
            }
        }.also { lastSignalReadDiagnostic = "room=$canonicalRoomId HTTP=$lastHttpCode raw=${docs.length()} parsed=${it.size}" }
    }

    suspend fun deleteConnectionSignal(roomId: String, connectionId: String): Boolean = withContext(Dispatchers.IO) {
        val (token, _) = resolveAuthOrSkip() ?: return@withContext false
        val base = "$BASE_URL/rooms/${urlEncode(roomId)}/connections/${urlEncode(connectionId)}"
        for (collection in listOf("callerCandidates", "calleeCandidates")) {
            val candidates = request("GET", "$base/$collection?pageSize=100", null, token) ?: return@withContext false
            val documents = candidates.optJSONArray("documents") ?: JSONArray()
            for (index in 0 until documents.length()) {
                val path = documents.optJSONObject(index)?.optString("name", "").orEmpty()
                val documentUrl = firestoreResourceUrl(path) ?: continue
                if (request("DELETE", documentUrl, null, token) == null) return@withContext false
            }
        }
        request("DELETE", base, null, token) != null
    }

    private fun readStringArray(fields: JSONObject, key: String): List<String> {
        val values = fields.optJSONObject(key)?.optJSONObject("arrayValue")?.optJSONArray("values") ?: return emptyList()
        return (0 until values.length()).mapNotNull { values.optJSONObject(it)?.optString("stringValue") }
    }

    private fun readMapStr(fields: JSONObject, key: String, child: String): String =
        fields.optJSONObject(key)?.optJSONObject("mapValue")?.optJSONObject("fields")?.let { readStr(it, child) }.orEmpty()

    private fun fetchWebIceCandidates(roomId: String, signalId: String, collection: String, token: String?): List<String> {
        val response = request("GET", "$BASE_URL/rooms/${urlEncode(roomId)}/connections/${urlEncode(signalId)}/${collection}?pageSize=100", null, token)
            ?: return emptyList()
        val documents = response.optJSONArray("documents") ?: return emptyList()
        return (0 until documents.length()).mapNotNull { index ->
            val candidateField = documents.optJSONObject(index)?.optJSONObject("fields")?.optJSONObject("candidate") ?: return@mapNotNull null
            val candidateFields = candidateField.optJSONObject("mapValue")?.optJSONObject("fields") ?: return@mapNotNull null
            val candidate = readStr(candidateFields, "candidate")
            val sdpMid = readStr(candidateFields, "sdpMid")
            val line = readInt(candidateFields, "sdpMLineIndex", 0)
            "$sdpMid|$line|$candidate"
        }
    }

    suspend fun updateRoomTimer(
        roomId: String,
        durationSec: Int,
        secondsLeft: Int,
        isRunning: Boolean,
        timerEndAtMs: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val (token, _) = resolveAuthOrSkip() ?: return@withContext false
        val nowMs = System.currentTimeMillis()
        val nowIso = isoTimestampNow(nowMs)
        val timerFields = JSONObject().apply {
            put("mode", str("FOCUS"))
            put("duration", intVal(durationSec.coerceIn(60, 86400)))
            put("isPaused", boolVal(!isRunning))
            put("remaining", intVal(secondsLeft.coerceIn(0, 86400)))
            if (isRunning && timerEndAtMs > 0L) {
                put("startedAt", tsVal(nowIso))
                put("endsAt", intVal(timerEndAtMs))
            } else {
                put("startedAt", JSONObject().put("nullValue", JSONObject.NULL))
                put("endsAt", JSONObject().put("nullValue", JSONObject.NULL))
            }
        }
        val fields = JSONObject().apply {
            put("timerState", JSONObject().put("mapValue", JSONObject().put("fields", timerFields)))
            put("updatedAt", tsVal(nowIso))
        }
        val body = JSONObject().put("fields", fields).toString()
        val url = "$BASE_URL/rooms/${urlEncode(roomId)}" +
            "?updateMask.fieldPaths=timerState" +
            "&updateMask.fieldPaths=updatedAt"
        request("PATCH", url, body, token) != null
    }

    suspend fun leaveRoom(roomId: String) = withContext(Dispatchers.IO) {
        joinedRooms.remove(roomId)
        lastHeartbeatWriteMs.remove(roomId)
        lastHeartbeatSnapshot.remove(normalizeRoomCode(roomId))
        val (token, uid) = resolveAuthOrSkip() ?: return@withContext
        val peerId = getSelfPeerId()
        fetchRoomSignals(roomId).filter { it.fromUid == peerId || it.toUid == peerId }
            .forEach { signal -> deleteConnectionSignal(roomId, signal.id) }
        val url = "$BASE_URL/rooms/${urlEncode(roomId)}/participants/${urlEncode(peerId)}"
        request("DELETE", url, null, token)
        removeRoomMembershipIfUnused(roomId, uid, token)
    }

    private fun writeParticipant(
        roomId: String,
        peerId: String,
        uid: String,
        displayName: String,
        initials: String,
        subject: String,
        status: String,
        token: String?,
        micEnabled: Boolean = false,
        camEnabled: Boolean = false,
        timerShared: Boolean = false,
        force: Boolean = false,
        studyIntent: String = "Deep Focus"
    ): Boolean {
        val cleanName = displayName.trim().ifBlank { "Scholar" }.take(40)
        val cleanSubject = subject.trim().ifBlank { "General" }.take(40)
        val canonicalRoomId = normalizeRoomCode(roomId)
        val nowMs = System.currentTimeMillis()
        val snapshot = RoomSessionLogic.HeartbeatSnapshot(
            roomId = canonicalRoomId,
            isRunning = status == "FOCUSING",
            subject = cleanSubject,
            micEnabled = micEnabled,
            camEnabled = camEnabled,
            timerShared = timerShared,
            studyIntent = studyIntent.take(32)
        )
        if (!force && joinedRooms.contains(canonicalRoomId) && !RoomSessionLogic.shouldWriteHeartbeat(
                lastSnapshot = lastHeartbeatSnapshot[canonicalRoomId],
                current = snapshot,
                lastWriteMs = lastHeartbeatWriteMs[canonicalRoomId] ?: 0L,
                nowMs = nowMs
            )
        ) {
            return true
        }
        val nowIso = isoTimestampNow(nowMs)
        val isFirstJoin = !joinedRooms.contains(roomId)
        // R5: peers see the real companion, procedurally encoded (no sprites, no assets).
        val selfPet = EconomyAndPetStore.state.value
        val petIdName = RoomPetPresence.encodePetId(selfPet.activePet)
        val petAccessoryNames = RoomPetPresence.encodeAccessories(selfPet.equippedAccessories)
        val fields = JSONObject().apply {
            put("peerId", str(peerId))
            put("userId", str(uid))
            put("callSign", str(cleanName))
            put("displayName", str(cleanName))
            put("nowPlaying", str(subject.trim().ifBlank { "General" }.take(40)))
            put("status", str(status.take(28)))
            put("initials", str(initials.take(2).uppercase(Locale.US)))
            put("micEnabled", boolVal(micEnabled))
            put("camEnabled", boolVal(camEnabled))
            put("timerShared", boolVal(timerShared))
            put("studyIntent", str(studyIntent.take(32)))
            put("petId", str(petIdName))
            put("petAccessories", str(petAccessoryNames))
            if (isFirstJoin) {
                put("joinedAt", tsVal(nowIso))
            }
            put("lastSeen", tsVal(nowIso))
            put("lastHeartbeat", tsVal(nowIso))
            put("lastHeartbeatAt", intVal(nowMs))
            put("isVerified", boolVal(false))
        }
        val body = JSONObject().put("fields", fields).toString()
        val basePath = "$BASE_URL/rooms/${urlEncode(canonicalRoomId)}/participants/${urlEncode(peerId)}"
        val updateMask = "updateMask.fieldPaths=peerId&updateMask.fieldPaths=initials" +
            "&updateMask.fieldPaths=micEnabled&updateMask.fieldPaths=camEnabled" +
            "&updateMask.fieldPaths=timerShared&updateMask.fieldPaths=studyIntent" +
            "&updateMask.fieldPaths=callSign&updateMask.fieldPaths=displayName" +
            "&updateMask.fieldPaths=nowPlaying&updateMask.fieldPaths=status" +
            "&updateMask.fieldPaths=lastSeen&updateMask.fieldPaths=lastHeartbeat" +
            "&updateMask.fieldPaths=lastHeartbeatAt&updateMask.fieldPaths=petId" +
            "&updateMask.fieldPaths=petAccessories"
        val res = if (isFirstJoin) {
            request("PATCH", basePath, body, token)
                ?: request(
                    "PATCH",
                    "$basePath?$updateMask",
                    body,
                    token
                )
        } else {
            request(
                "PATCH",
                "$basePath?$updateMask",
                body,
                token
            )
        }
        if (res != null && writeRoomMembership(canonicalRoomId, uid, peerId, token)) {
            joinedRooms.add(canonicalRoomId)
            lastHeartbeatWriteMs[canonicalRoomId] = nowMs
            lastHeartbeatSnapshot[canonicalRoomId] = snapshot
            lastParticipantWriteDiagnostic = "room=$canonicalRoomId HTTP=$lastHttpCode OK"
            return true
        }
        lastParticipantWriteDiagnostic = "room=$canonicalRoomId HTTP=$lastHttpCode ${lastSyncError.orEmpty()}"
        return false
    }

    private fun writeRoomMembership(roomId: String, uid: String, peerId: String, token: String?): Boolean {
        val fields = JSONObject().apply {
            put("userId", str(uid))
            put("peerId", str(peerId))
            put("updatedAt", tsVal(isoTimestampNow()))
        }
        val url = "$BASE_URL/rooms/${urlEncode(roomId)}/members/${urlEncode(uid)}"
        val memberOk = request("PATCH", url, JSONObject().put("fields", fields).toString(), token) != null
        if (memberOk) {
            updateRoomMemberUids(roomId, uid, add = true, token = token)
        }
        return memberOk
    }

    private fun updateRoomMemberUids(roomId: String, uid: String, add: Boolean, token: String?): Boolean {
        if (roomId.isBlank() || uid.isBlank()) return false
        val body = buildMemberUidsCommitBody(roomId, uid, add)
        return requestRaw("POST", "$BASE_URL:commit", body, token) != null
    }

    private fun removeRoomMembershipIfUnused(roomId: String, uid: String, token: String?) {
        val participants = request("GET", "$BASE_URL/rooms/${urlEncode(roomId)}/participants?pageSize=100", null, token)
            ?: return // Keep membership if participant state could not be checked.
        val documents = participants.optJSONArray("documents") ?: JSONArray()
        val remainingPeerId = (0 until documents.length()).firstNotNullOfOrNull { index ->
            val doc = documents.optJSONObject(index) ?: return@firstNotNullOfOrNull null
            val fields = doc.optJSONObject("fields") ?: return@firstNotNullOfOrNull null
            if (readStr(fields, "userId") != uid) return@firstNotNullOfOrNull null
            readStr(fields, "peerId").ifBlank { doc.optString("name", "").substringAfterLast('/') }
        }
        if (remainingPeerId.isNullOrBlank()) {
            request("DELETE", "$BASE_URL/rooms/${urlEncode(roomId)}/members/${urlEncode(uid)}", null, token)
            updateRoomMemberUids(roomId, uid, add = false, token = token)
        } else {
            writeRoomMembership(roomId, uid, remainingPeerId, token)
        }
    }

    private fun ensureParentRoom(roomId: String, uid: String, name: String, subject: String): Boolean {
        val canonicalId = normalizeRoomCode(roomId)
        val encoded = urlEncode(canonicalId)
        val existing = request("GET", "$BASE_URL/rooms/$encoded", null, resolveAuthOrGuest().first)
        if (existing != null && existing.has("fields")) return true
        val now = isoTimestampNow()
        val fields = JSONObject().apply {
            put("roomId", str(canonicalId)); put("roomCode", str(canonicalId))
            put("title", str(name.take(60))); put("name", str(name.take(60)))
            put("sector", str(subject.take(32))); put("hostUid", str(uid)); put("hostId", str(uid))
            put("memberUids", strArrayVal(listOf(uid)))
            put("visibility", str("public")); put("isPrivate", boolVal(false))
            put("isPublic", boolVal(true)); put("trackTag", str(subject.take(50))); put("maxParticipants", intVal(8))
            put("activeCount", intVal(0))
            put("createdAt", tsVal(now)); put("lastPing", tsVal(now)); put("updatedAt", tsVal(now))
        }
        return request("PATCH", "$BASE_URL/rooms/$encoded", JSONObject().put("fields", fields).toString(), resolveAuthOrGuest().first) != null
    }

    private fun fallbackDirectory(): List<StudyRoom> {
        return listOf(
            StudyRoom(
                id = MAIN_ROOM_ID,
                code = MAIN_ROOM_ID,
                name = "Main Study Hall (24/7 Community)",
                subject = "All Subjects",
                isPrivate = false,
                hostUid = "community",
                activeCount = 0,
                timerDurationSec = 25 * 60,
                isRunning = false,
                isOfflineFallback = true
            )
        )
    }

    internal fun parseRoomDoc(doc: JSONObject): StudyRoom? {
        val docName = doc.optString("name", "")
        val docId = docName.substringAfterLast('/')
        if (docId.isBlank()) return null
        val fields = doc.optJSONObject("fields") ?: return null
        val roomId = readStr(fields, "roomId").ifBlank { docId }
        val title = readStr(fields, "title").ifBlank { readStr(fields, "name") }.ifBlank { roomId }
        val sector = readStr(fields, "trackTag").ifBlank { readStr(fields, "sector") }.let {
            if (it.isBlank() || it.equals("all", ignoreCase = true)) "All Subjects" else it
        }
        val isPrivate = !isPublicRoomFields(fields)
        val hostUid = readStr(fields, "hostUid").ifBlank { readStr(fields, "hostId") }
        val activeCount = maxOf(
            readInt(fields, "activeCount", 0),
            readInt(fields, "participantCount", 0)
        ).coerceAtLeast(0)

        var secondsLeft = readInt(fields, "secondsLeft", 25 * 60).coerceIn(60, 86400)
        var isRunning = readBool(fields, "isRunning", false)
        var timerEndAt = readTimestampOrLongMs(fields, "timerEndAt", 0L)

        val tsFields = fields.optJSONObject("timerState")
            ?.optJSONObject("mapValue")
            ?.optJSONObject("fields")
        if (tsFields != null) {
            val isPaused = readBool(tsFields, "isPaused", !isRunning)
            isRunning = !isPaused
            val duration = readInt(tsFields, "duration", secondsLeft).coerceIn(60, 86400)
            secondsLeft = readInt(tsFields, "remaining", duration).coerceIn(0, 86400)
            val endsAt = readTimestampOrLongMs(tsFields, "endsAt", 0L)
            if (endsAt > 0L) {
                timerEndAt = endsAt
            } else if (isRunning) {
                val startedAt = readTimestampOrLongMs(tsFields, "startedAt", 0L)
                if (startedAt > 0L) {
                    timerEndAt = startedAt + duration * 1000L
                }
            } else {
                timerEndAt = 0L
            }
        }
        val updatedAtMs = readTimestampOrLongMs(fields, "updatedAt", 0L)
            .let { if (it > 0L) it else readLong(fields, "updatedAtMs", 0L) }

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
            updatedAtMs = updatedAtMs,
            isActive = readBool(fields, "isActive", true),
            isOfflineFallback = false,
            maxParticipants = readInt(fields, "maxParticipants", readInt(fields, "maxCapacity", 8)).coerceIn(1, 100),
            isPod = readBool(fields, "isPod", false),
            podGoal = readStr(fields, "podGoal"),
            podWeeklyTargetMinutes = readInt(fields, "podWeeklyTargetMinutes", 900).coerceIn(60, 10080),
            podScheduleText = readStr(fields, "podScheduleText"),
            podLowBandwidth = readBool(fields, "podLowBandwidth", false)
        )
    }

    internal fun parseParticipantDoc(doc: JSONObject, selfPeerId: String): RoomParticipant? {        val docId = doc.optString("name", "").substringAfterLast('/')
        if (docId.isBlank()) return null
        val fields = doc.optJSONObject("fields") ?: return null
        val heartbeat = parseParticipantTimestamp(fields)
        if (!isParticipantHeartbeatActive(heartbeat, System.currentTimeMillis())) return null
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
            isSelf = peerId == selfPeerId,
            micEnabled = readBool(fields, "micEnabled", false),
            camEnabled = readBool(fields, "camEnabled", false),
            timerShared = readBool(fields, "timerShared", false),
            studyIntent = readStr(fields, "studyIntent").ifBlank { "Deep Focus" },
            petId = decodePetId(readStr(fields, "petId")),
            petAccessories = decodePetAccessories(readStr(fields, "petAccessories"))
        )
    }

    private fun countActiveParticipants(roomId: String, token: String?): Pair<Int, Long> {
        val res = request("GET", "$BASE_URL/rooms/${urlEncode(roomId)}/participants?pageSize=100", null, token)
            ?: return 0 to 0L
        val docs = res.optJSONArray("documents") ?: JSONArray()
        val now = System.currentTimeMillis()
        var active = 0
        var newest = 0L
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val fields = doc.optJSONObject("fields") ?: continue
            val heartbeat = parseHeartbeatTimestamp(fields)
            newest = maxOf(newest, heartbeat)
            // Stale docs are filtered by heartbeat everywhere they are read. Deleting
            // other users' participant docs 403s under the rules (owner/admin only) and
            // polluted lastSyncError — don't attempt it here (v1.7.0.2).
            if (isParticipantHeartbeatActive(heartbeat, now)) active++
        }
        return active to newest
    }

    internal fun parseMessageDoc(doc: JSONObject, selfUid: String): RoomMessage? {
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
            isSelf = uid.isNotBlank() && uid == selfUid,
            senderUid = uid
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

    private fun readTimestampOrLongMs(fields: JSONObject, key: String, default: Long): Long {
        val obj = fields.optJSONObject(key) ?: return default
        val intStr = obj.optString("integerValue", "")
        if (intStr.isNotBlank()) {
            intStr.toLongOrNull()?.let { return it }
        }
        val tsStr = obj.optString("timestampValue", "")
        if (tsStr.isNotBlank()) {
            parseIsoTimestampMs(tsStr)?.let { return it }
        }
        return default
    }

    private fun parseIsoTimestampMs(iso: String): Long? {
        return try {
            val cleaned = iso.replace("Z", "")
                .let { s ->
                    val dotIdx = s.indexOf('.')
                    if (dotIdx >= 0) {
                        val frac = s.substring(dotIdx + 1).take(3).padEnd(3, '0')
                        s.substring(0, dotIdx) + "." + frac
                    } else {
                        "$s.000"
                    }
                }
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(cleaned)?.time
        } catch (_: Exception) {
            null
        }
    }

    private fun isoTimestampNow(nowMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(nowMs))
    }

    private fun str(v: String) = JSONObject().put("stringValue", v)
    private fun intVal(v: Int) = JSONObject().put("integerValue", v.toString())
    private fun intVal(v: Long) = JSONObject().put("integerValue", v.toString())
    private fun boolVal(v: Boolean) = JSONObject().put("booleanValue", v)
    private fun tsVal(iso: String) = JSONObject().put("timestampValue", iso)
    private fun strArrayVal(items: List<String>) = JSONObject().put(
        "arrayValue",
        JSONObject().put("values", JSONArray().apply { items.forEach { put(str(it)) } })
    )

    private fun urlEncode(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun firestoreResourceUrl(name: String): String? {
        val documentPath = name.substringAfter("/documents/", "")
        if (documentPath.isBlank()) return null
        return "$BASE_URL/${documentPath.split('/').joinToString("/") { urlEncode(it) }}"
    }

    private fun requestRaw(
        method: String,
        urlString: String,
        body: String?,
        token: String?,
        retryOnAuthError: Boolean = true
    ): String? {
        val isRead = method == "GET" || urlString.contains(":runQuery")
        val isWrite = !isRead && (method == "PATCH" || method == "POST" || method == "PUT" || method == "DELETE")
        if ((isRead || isWrite) && !quotaGuard.tryConsume(isRead)) {
            lastSyncError = FirestoreQuotaGuard.SAVED_MESSAGE
            lastHttpCode = 429
            return null
        }
        var conn: HttpURLConnection? = null
        return try {
            val finalUrl = if (urlString.contains("key=")) {
                urlString
            } else {
                val sep = if (urlString.contains('?')) '&' else '?'
                "$urlString${sep}key=${urlEncode(WEB_API_KEY)}"
            }
            conn = (URL(finalUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", PresenceAuth.authorizationHeader(token).orEmpty())
                lastRequestBearerAttached = !token.isNullOrBlank()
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
            lastHttpCode = code
            if (code == 401 && retryOnAuthError && !token.isNullOrBlank()) {
                conn.disconnect()
                conn = null
                PresenceAuth.invalidateToken(appContext)
                val freshToken = PresenceAuth.getIdToken(appContext)
                return requestRaw(method, urlString, body, freshToken, retryOnAuthError = false)
            }
            if (code !in 200..299) {
                if (code == 429) {
                    quotaGuard.tripRemoteCooldown()
                }
                return null
            }
            readStreamText(conn.inputStream)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun request(
        method: String,
        urlString: String,
        body: String?,
        token: String?,
        retryOnAuthError: Boolean = true
    ): JSONObject? {
        val isRead = method == "GET"
        val isWrite = method == "PATCH" || method == "POST" || method == "PUT" || method == "DELETE"
        if ((isRead || isWrite) && !quotaGuard.tryConsume(isRead)) {
            lastSyncError = FirestoreQuotaGuard.SAVED_MESSAGE
            lastHttpCode = 429
            return null
        }
        var conn: HttpURLConnection? = null
        return try {
            val finalUrl = if (urlString.contains("key=")) {
                urlString
            } else {
                val sep = if (urlString.contains('?')) '&' else '?'
                "$urlString${sep}key=${urlEncode(WEB_API_KEY)}"
            }
            conn = (URL(finalUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", PresenceAuth.authorizationHeader(token).orEmpty())
                lastRequestBearerAttached = !token.isNullOrBlank()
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
            lastHttpCode = code
            if (code == 401 && retryOnAuthError && !token.isNullOrBlank()) {
                // Only 401 means the token is bad. A 403 is a rules rejection: invalidating there
                // minted a fresh anonymous uid per rejected write and tripped Firebase's
                // per-IP sign-up limit (TOO_MANY_ATTEMPTS_TRY_LATER, v1.7.0.3 device report).
                conn.disconnect()
                conn = null
                PresenceAuth.invalidateToken(appContext)
                val freshToken = PresenceAuth.getIdToken(appContext)
                return request(method, urlString, body, freshToken, retryOnAuthError = false)
            }
            if (code !in 200..299) {
                if (code == 429) {
                    quotaGuard.tripRemoteCooldown()
                }
                val errBody = readStreamText(conn.errorStream)
                val detail = extractFirestoreError(errBody)
                val authErr = PresenceAuth.getLastError()
                lastSyncError = buildString {
                    append(RoomSessionLogic.diagnosticError(code, detail.ifBlank { errBody }))
                    if (token.isNullOrBlank() && authErr.isNotBlank()) {
                        append(" ($authErr)")
                    }
                }
                return null
            }
            lastSyncError = null
            lastHttpCode = code
            if (method == "DELETE") return JSONObject()
            val text = readStreamText(conn.inputStream)
            if (text.isBlank()) JSONObject() else JSONObject(text)
        } catch (e: Exception) {
            val authErr = PresenceAuth.getLastError()
            lastSyncError = "${e.javaClass.simpleName}: ${e.message ?: "Network error"}" +
                if (token.isNullOrBlank() && authErr.isNotBlank()) " ($authErr)" else ""
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun readStreamText(stream: java.io.InputStream?): String {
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

    private fun extractFirestoreError(raw: String): String {
        if (raw.isBlank()) return ""
        return try {
            val json = JSONObject(raw)
            val err = json.optJSONObject("error")
            val status = err?.optString("status", "") ?: ""
            val message = err?.optString("message", "") ?: ""
            when {
                status.isNotBlank() && message.isNotBlank() -> "$status - $message"
                message.isNotBlank() -> message
                status.isNotBlank() -> status
                else -> raw
            }.take(140)
        } catch (_: Exception) {
            raw.trim().take(140)
        }
    }
}
