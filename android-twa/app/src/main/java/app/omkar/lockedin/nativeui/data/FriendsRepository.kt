package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.VisibleForTesting
import androidx.core.content.edit
import app.omkar.lockedin.Application
import app.omkar.lockedin.data.db.FriendEntity
import app.omkar.lockedin.data.db.FriendRequestEntity
import app.omkar.lockedin.data.db.PublicProfileEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class FriendRequestStatus { PENDING, ACCEPTED, DECLINED }

sealed class FriendActionResult {
    data object Completed : FriendActionResult()
    data object QueuedOffline : FriendActionResult()
    data class Failed(val code: String? = null, val cause: Throwable? = null) : FriendActionResult()
}

data class CompareTile(
    val label: String,
    val mine: String,
    val theirs: String,
    val deltaText: String,
    val deltaSign: Int // -1, 0, +1
)

data class WeeklyChallengeWindow(
    val startMs: Long,
    val endMs: Long
)

data class FriendLeaderboardEntry(
    val uid: String,
    val displayName: String,
    val deltaMinutes: Int,
    val totalMinutes: Int,
    val isMe: Boolean
)

data class QueuedFriendOp(
    val type: String, // SEND_REQUEST | ACCEPT_REQUEST | DECLINE_REQUEST | REMOVE_FRIEND | UPSERT_PUBLIC_PROFILE
    val targetUid: String,
    val payloadJson: String,
    val createdAtMs: Long
)

object FriendsLogic {
    const val PUBLIC_PROFILE_DEBOUNCE_MS = 30_000L
    const val MAX_COMPARE_REFRESH_FRIENDS = 20

    const val COLLECTION_PUBLIC_PROFILES = "public_profiles"
    const val COLLECTION_FRIEND_REQUESTS = "friend_requests"
    const val COLLECTION_FRIENDS = "friends"

    const val FUNCTIONS_REGION = "asia-south1"
    const val FN_ACCEPT_FRIEND_REQUEST = "acceptFriendRequest"
    const val FN_DECLINE_FRIEND_REQUEST = "declineFriendRequest"
    const val FN_REMOVE_FRIEND = "removeFriend"

    const val OP_SEND_REQUEST = "SEND_REQUEST"
    const val OP_ACCEPT_REQUEST = "ACCEPT_REQUEST"
    const val OP_DECLINE_REQUEST = "DECLINE_REQUEST"
    const val OP_REMOVE_FRIEND = "REMOVE_FRIEND"
    const val OP_UPSERT_PUBLIC_PROFILE = "UPSERT_PUBLIC_PROFILE"

    fun formatDelta(mine: Int, theirs: Int): Pair<String, Int> {
        val diff = mine - theirs
        return when {
            diff > 0 -> "+$diff" to 1
            diff < 0 -> "$diff" to -1
            else -> "0" to 0
        }
    }

    fun computeCompareTiles(me: PublicProfileEntity, friend: PublicProfileEntity): List<CompareTile> {
        val (sDelta, sSign) = formatDelta(me.streak, friend.streak)
        val (fDelta, fSign) = formatDelta(me.focusMinutes, friend.focusMinutes)
        val (xDelta, xSign) = formatDelta(me.xp, friend.xp)
        val (cDelta, cSign) = formatDelta(me.chaptersDone, friend.chaptersDone)
        val targetMatch = me.examTarget.equals(friend.examTarget, ignoreCase = true) && me.examTarget.isNotBlank()
        return listOf(
            CompareTile("Streak", "${me.streak}d", "${friend.streak}d", sDelta, sSign),
            CompareTile("Focus today", "${me.focusMinutes}m", "${friend.focusMinutes}m", fDelta, fSign),
            CompareTile("XP this week", "${me.xp}", "${friend.xp}", xDelta, xSign),
            CompareTile("Chapters done", "${me.chaptersDone}", "${friend.chaptersDone}", cDelta, cSign),
            CompareTile(
                "Exam target",
                me.examTarget.ifBlank { "—" },
                friend.examTarget.ifBlank { "—" },
                if (targetMatch) "Same" else "Diff",
                if (targetMatch) 0 else 0
            )
        )
    }

    /**
     * Computes DST-safe Monday 00:00:00.000 -> Sunday 23:59:59.999 in [zoneId].
     */
    fun computeCurrentWeekWindow(nowMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): WeeklyChallengeWindow {
        val zoned = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val monday = zoned.toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(zoneId)
        val nextMonday = monday.toLocalDate().plusDays(7).atStartOfDay(zoneId)
        return WeeklyChallengeWindow(
            startMs = monday.toInstant().toEpochMilli(),
            endMs = nextMonday.toInstant().toEpochMilli() - 1L
        )
    }

    fun computeLeaderboardEntries(
        myProfile: PublicProfileEntity,
        mutualFriends: List<FriendEntity>,
        profilesByUid: Map<String, PublicProfileEntity>,
        baselineMinutesByUid: Map<String, Int>
    ): List<FriendLeaderboardEntry> {
        val rows = mutableListOf<FriendLeaderboardEntry>()
        val myBase = baselineMinutesByUid[myProfile.uid] ?: 0
        rows.add(
            FriendLeaderboardEntry(
                uid = myProfile.uid,
                displayName = myProfile.displayName.ifBlank { "You" },
                deltaMinutes = (myProfile.focusMinutes - myBase).coerceAtLeast(0),
                totalMinutes = myProfile.focusMinutes,
                isMe = true
            )
        )
        for (f in mutualFriends) {
            val prof = profilesByUid[f.friendUid]
            val currentMin = prof?.focusMinutes ?: f.focusMinutes
            val baseMin = baselineMinutesByUid[f.friendUid] ?: 0
            rows.add(
                FriendLeaderboardEntry(
                    uid = f.friendUid,
                    displayName = prof?.displayName?.ifBlank { f.displayName } ?: f.displayName,
                    deltaMinutes = (currentMin - baseMin).coerceAtLeast(0),
                    totalMinutes = currentMin,
                    isMe = false
                )
            )
        }
        return rows.sortedWith(compareByDescending<FriendLeaderboardEntry> { it.deltaMinutes }.thenBy { it.displayName.lowercase() })
    }

    /** Idempotent merge for queued ops (latest SEND_REQUEST to same target overwrites). */
    fun enqueueOp(existing: List<QueuedFriendOp>, newOp: QueuedFriendOp): List<QueuedFriendOp> {
        val filtered = existing.filterNot { it.type == newOp.type && it.targetUid == newOp.targetUid }
        return filtered + newOp
    }

    /** Builds WhatsApp deep-link URL string (pure JVM, testable without Android Uri). */
    fun buildWhatsAppNudgeUrl(friendName: String, myInviteCode: String): String {
        val safeName = friendName.trim().ifBlank { "buddy" }
        val codePart = myInviteCode.trim().takeIf { it.isNotEmpty() }?.let { " (code: $it)" }.orEmpty()
        val message = "Hey $safeName! Let's lock in on LOCKED-IN Study today — join me$codePart https://github.com/Omkar5144S/locked-in-study/releases/latest"
        return "https://wa.me/?text=" + java.net.URLEncoder.encode(message, "UTF-8").replace("+", "%20")
    }

    /** Builds WhatsApp deep-link intent for nudging a friend (no push infra). */
    fun buildWhatsAppNudgeUri(friendName: String, myInviteCode: String): Uri =
        Uri.parse(buildWhatsAppNudgeUrl(friendName, myInviteCode))

    fun buildWhatsAppNudgeIntent(friendName: String, myInviteCode: String): Intent =
        Intent(Intent.ACTION_VIEW, buildWhatsAppNudgeUri(friendName, myInviteCode)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}

interface FriendsCallableClient {
    suspend fun acceptFriendRequest(fromUid: String): Result<Unit>
    suspend fun declineFriendRequest(fromUid: String): Result<Unit>
    suspend fun removeFriend(friendUid: String): Result<Unit>
}

object FriendsRepository {
    private const val PREFS_NAME = "lockedin_friends_prefs"
    private const val KEY_QUEUE = "offline_queue_json"
    private const val KEY_CHALLENGE_START = "weekly_challenge_start_ms"
    private const val KEY_CHALLENGE_END = "weekly_challenge_end_ms"
    private const val KEY_CHALLENGE_BASELINES = "weekly_challenge_baselines_json"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var publicProfileJob: Job? = null

    @VisibleForTesting
    @Volatile
    internal var callableClientOverride: FriendsCallableClient? = null

    @VisibleForTesting
    @Volatile
    internal var currentUidOverride: (() -> String?)? = null

    @VisibleForTesting
    @Volatile
    internal var isOfflineOverride: (() -> Boolean)? = null

    @VisibleForTesting
    @Volatile
    internal var chaptersDoneProviderOverride: (() -> Int)? = null

    @Volatile
    internal var cachedChaptersDone: Int = 0

    suspend fun readMasteredChaptersCount(context: Context): Int = withContext(Dispatchers.IO) {
        val count = chaptersDoneProviderOverride?.invoke()
            ?: runCatching { db(context)?.chapterStatsDao()?.countMastered() ?: 0 }.getOrDefault(0)
        cachedChaptersDone = count
        count
    }

    private fun isOfflineNow(): Boolean =
        isOfflineOverride?.invoke() ?: OfflineStateManager.isOffline.value

    private fun callableClient(): FriendsCallableClient? {
        callableClientOverride?.let { return it }
        val functions = runCatching { FirebaseFunctions.getInstance(FriendsLogic.FUNCTIONS_REGION) }.getOrNull()
            ?: return null
        return object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> = runCatching {
                awaitTask {
                    functions.getHttpsCallable(FriendsLogic.FN_ACCEPT_FRIEND_REQUEST)
                        .call(mapOf("fromUid" to fromUid))
                }
                Unit
            }

            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> = runCatching {
                awaitTask {
                    functions.getHttpsCallable(FriendsLogic.FN_DECLINE_FRIEND_REQUEST)
                        .call(mapOf("fromUid" to fromUid))
                }
                Unit
            }

            override suspend fun removeFriend(friendUid: String): Result<Unit> = runCatching {
                awaitTask {
                    functions.getHttpsCallable(FriendsLogic.FN_REMOVE_FRIEND)
                        .call(mapOf("friendUid" to friendUid))
                }
                Unit
            }
        }
    }

    fun isPermissionOrAuthError(err: Throwable?): Boolean {
        if (err == null) return false
        if (err is FirebaseFunctionsException) {
            return err.code == FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                err.code == FirebaseFunctionsException.Code.UNAUTHENTICATED
        }
        val msg = err.message.orEmpty().uppercase()
        return msg.contains("PERMISSION_DENIED") || msg.contains("UNAUTHENTICATED")
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun db(context: Context) =
        (context.applicationContext as? Application)?.getContainer()?.database

    private fun firestoreOrNull(): FirebaseFirestore? = runCatching { FirebaseFirestore.getInstance() }.getOrNull()

    fun currentUid(): String? =
        currentUidOverride?.invoke() ?: runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()

    fun readQueue(context: Context): List<QueuedFriendOp> {
        val raw = prefs(context).getString(KEY_QUEUE, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                QueuedFriendOp(
                    type = o.optString("type"),
                    targetUid = o.optString("targetUid"),
                    payloadJson = o.optString("payloadJson"),
                    createdAtMs = o.optLong("createdAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveQueue(context: Context, ops: List<QueuedFriendOp>) {
        val arr = JSONArray()
        for (op in ops) {
            arr.put(JSONObject().apply {
                put("type", op.type)
                put("targetUid", op.targetUid)
                put("payloadJson", op.payloadJson)
                put("createdAtMs", op.createdAtMs)
            })
        }
        prefs(context).edit { putString(KEY_QUEUE, arr.toString()) }
    }

    fun hasPendingOp(context: Context, type: String, targetUid: String): Boolean =
        readQueue(context).any { it.type == type && it.targetUid == targetUid }

    fun getPendingCount(context: Context): Int = readQueue(context).size

    fun isFriendsQueueEmpty(context: Context): Boolean = getPendingCount(context) == 0

    fun buildMyPublicProfile(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        chaptersDoneOverride: Int? = null
    ): PublicProfileEntity {
        val uid = currentUid().orEmpty()
        val focusPrefs = context.getSharedPreferences("lockedin_native_focus", Context.MODE_PRIVATE)
        val displayName = focusPrefs.getString("student_name", "Scholar")?.ifBlank { "Scholar" } ?: "Scholar"
        val inviteCode = focusPrefs.getString("invite_code", "")?.trim().orEmpty()
            .ifBlank { uid.take(6).uppercase() }
        val examTarget = focusPrefs.getString("student_exam_target", "") ?: ""
        val classLevel = focusPrefs.getString("user_class_level", "11") ?: "11"
        val streak = StudyHistoryStore.getStreakDays(context)
        val xp = EconomyAndPetStore.state.value.totalXp
        val focusMin = StudyHistoryStore.getUnifiedDailyStudyMinutes(context)
        val chaptersDone = chaptersDoneOverride
            ?: chaptersDoneProviderOverride?.invoke()
            ?: cachedChaptersDone
        return PublicProfileEntity(
            uid = uid,
            displayName = displayName,
            inviteCode = inviteCode,
            streak = streak,
            xp = xp,
            focusMinutes = focusMin,
            chaptersDone = chaptersDone,
            examTarget = examTarget,
            classLevel = classLevel,
            lastSyncedAt = nowMs
        )
    }

    /** Debounced 30s public profile write routed through FirestoreSyncManager. */
    fun schedulePublicProfileWrite(context: Context, delayMs: Long = FriendsLogic.PUBLIC_PROFILE_DEBOUNCE_MS) {
        val appCtx = context.applicationContext
        publicProfileJob?.cancel()
        publicProfileJob = scope.launch {
            delay(delayMs)
            writeMyPublicProfileNow(appCtx)
        }
    }

    suspend fun writeMyPublicProfileNow(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
        val now = System.currentTimeMillis()
        val chaptersDone = readMasteredChaptersCount(context)
        val profile = buildMyPublicProfile(context, now, chaptersDoneOverride = chaptersDone)
        runCatching { db(context)?.publicProfileDao()?.upsert(profile) }
        val data = mapOf(
            "displayName" to profile.displayName,
            "inviteCode" to profile.inviteCode,
            "streak" to profile.streak,
            "xp" to profile.xp,
            "focusMinutes" to profile.focusMinutes,
            "chaptersDone" to profile.chaptersDone,
            "examTarget" to profile.examTarget,
            "classLevel" to profile.classLevel,
            "updatedAt" to now
        )
        val fs = firestoreOrNull()
        if (fs == null || OfflineStateManager.isOffline.value) {
            val payload = JSONObject(data).toString()
            saveQueue(
                context,
                FriendsLogic.enqueueOp(
                    readQueue(context),
                    QueuedFriendOp(FriendsLogic.OP_UPSERT_PUBLIC_PROFILE, uid, payload, now)
                )
            )
            return@withContext Result.success(Unit)
        }
        runCatching {
            awaitTask {
                fs.collection(FriendsLogic.COLLECTION_PUBLIC_PROFILES)
                    .document(uid)
                    .set(data, SetOptions.merge())
            }
            Unit
        }.onFailure {
            val payload = JSONObject(data).toString()
            saveQueue(
                context,
                FriendsLogic.enqueueOp(
                    readQueue(context),
                    QueuedFriendOp(FriendsLogic.OP_UPSERT_PUBLIC_PROFILE, uid, payload, now)
                )
            )
        }
    }

    /** Sends an idempotent friend request (overwrites, refreshes sentAt). */
    suspend fun sendFriendRequest(context: Context, toUidOrCode: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanInput = toUidOrCode.trim()
        if (cleanInput.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Enter an invite code or UID"))
        val myUid = currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Sign in first"))
        val me = buildMyPublicProfile(context)
        val now = System.currentTimeMillis()
        var targetUid = cleanInput
        val fs = firestoreOrNull()
        if (fs != null && !OfflineStateManager.isOffline.value && cleanInput.length <= 10) {
            runCatching {
                val snap = awaitTask {
                    fs.collection(FriendsLogic.COLLECTION_PUBLIC_PROFILES)
                        .whereEqualTo("inviteCode", cleanInput.uppercase())
                        .limit(1)
                        .get()
                }
                snap.documents.firstOrNull()?.id?.let { targetUid = it }
            }
        }
        if (targetUid == myUid) return@withContext Result.failure(IllegalArgumentException("Cannot add yourself"))

        val payload = mapOf(
            "fromUid" to myUid,
            "displayName" to me.displayName,
            "inviteCode" to me.inviteCode,
            "sentAt" to now,
            "status" to FriendRequestStatus.PENDING.name
        )
        if (fs == null || OfflineStateManager.isOffline.value) {
            saveQueue(
                context,
                FriendsLogic.enqueueOp(
                    readQueue(context),
                    QueuedFriendOp(FriendsLogic.OP_SEND_REQUEST, targetUid, JSONObject(payload).toString(), now)
                )
            )
            return@withContext Result.success("Request queued (Pending)")
        }
        runCatching {
            awaitTask {
                fs.collection(FriendsLogic.COLLECTION_FRIEND_REQUESTS)
                    .document(targetUid)
                    .collection("incoming")
                    .document(myUid)
                    .set(payload)
            }
            "Request sent"
        }.recoverCatching {
            saveQueue(
                context,
                FriendsLogic.enqueueOp(
                    readQueue(context),
                    QueuedFriendOp(FriendsLogic.OP_SEND_REQUEST, targetUid, JSONObject(payload).toString(), now)
                )
            )
            "Request queued (Pending)"
        }
    }

    /** Accepts incoming request via Cloud Function `acceptFriendRequest` (Admin SDK batch). */
    suspend fun acceptRequest(context: Context, req: FriendRequestEntity): FriendActionResult = withContext(Dispatchers.IO) {
        currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext FriendActionResult.Failed("UNAUTHENTICATED", IllegalStateException("Sign in first"))
        val now = System.currentTimeMillis()
        val payload = JSONObject()
            .put("fromUid", req.fromUid)
            .put("displayName", req.displayName)
            .put("inviteCode", req.inviteCode)
            .toString()
        val client = callableClient()
        if (client == null || isOfflineNow()) {
            saveQueue(
                context,
                FriendsLogic.enqueueOp(
                    readQueue(context),
                    QueuedFriendOp(FriendsLogic.OP_ACCEPT_REQUEST, req.fromUid, payload, now)
                )
            )
            return@withContext FriendActionResult.QueuedOffline
        }
        val res = client.acceptFriendRequest(req.fromUid)
        if (res.isSuccess) {
            val database = db(context)
            database?.friendDao()?.upsert(
                FriendEntity(
                    friendUid = req.fromUid,
                    displayName = req.displayName,
                    inviteCode = req.inviteCode,
                    lastSeenAt = now,
                    isMutual = true
                )
            )
            database?.friendRequestDao()?.deleteByFromUid(req.fromUid)
            saveQueue(
                context,
                readQueue(context).filterNot { it.type == FriendsLogic.OP_ACCEPT_REQUEST && it.targetUid == req.fromUid }
            )
            return@withContext FriendActionResult.Completed
        }
        val err = res.exceptionOrNull()
        if (isPermissionOrAuthError(err)) {
            return@withContext FriendActionResult.Failed("PERMISSION_DENIED", err ?: IllegalStateException("PERMISSION_DENIED"))
        }
        saveQueue(
            context,
            FriendsLogic.enqueueOp(
                readQueue(context),
                QueuedFriendOp(FriendsLogic.OP_ACCEPT_REQUEST, req.fromUid, payload, now)
            )
        )
        FriendActionResult.Failed(err?.message, err ?: IllegalStateException("Failed to accept friend request"))
    }

    /** Declines incoming request via Cloud Function `declineFriendRequest` (Admin SDK delete). */
    suspend fun declineRequest(context: Context, fromUid: String): FriendActionResult = withContext(Dispatchers.IO) {
        currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext FriendActionResult.Failed("UNAUTHENTICATED", IllegalStateException("Sign in first"))
        val now = System.currentTimeMillis()
        val payload = JSONObject().put("fromUid", fromUid).toString()
        val client = callableClient()
        if (client == null || isOfflineNow()) {
            saveQueue(
                context,
                FriendsLogic.enqueueOp(readQueue(context), QueuedFriendOp(FriendsLogic.OP_DECLINE_REQUEST, fromUid, payload, now))
            )
            return@withContext FriendActionResult.QueuedOffline
        }
        val res = client.declineFriendRequest(fromUid)
        if (res.isSuccess) {
            db(context)?.friendRequestDao()?.deleteByFromUid(fromUid)
            saveQueue(
                context,
                readQueue(context).filterNot { it.type == FriendsLogic.OP_DECLINE_REQUEST && it.targetUid == fromUid }
            )
            return@withContext FriendActionResult.Completed
        }
        val err = res.exceptionOrNull()
        if (isPermissionOrAuthError(err)) {
            return@withContext FriendActionResult.Failed("PERMISSION_DENIED", err ?: IllegalStateException("PERMISSION_DENIED"))
        }
        saveQueue(
            context,
            FriendsLogic.enqueueOp(readQueue(context), QueuedFriendOp(FriendsLogic.OP_DECLINE_REQUEST, fromUid, payload, now))
        )
        FriendActionResult.Failed(err?.message, err ?: IllegalStateException("Failed to decline friend request"))
    }

    /** Removes mutual friend from both sides via Cloud Function `removeFriend` (Admin SDK batch). */
    suspend fun removeFriend(context: Context, friendUid: String): FriendActionResult = withContext(Dispatchers.IO) {
        currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext FriendActionResult.Failed("UNAUTHENTICATED", IllegalStateException("Sign in first"))
        val now = System.currentTimeMillis()
        val payload = JSONObject().put("friendUid", friendUid).toString()
        val client = callableClient()
        if (client == null || isOfflineNow()) {
            saveQueue(
                context,
                FriendsLogic.enqueueOp(readQueue(context), QueuedFriendOp(FriendsLogic.OP_REMOVE_FRIEND, friendUid, payload, now))
            )
            return@withContext FriendActionResult.QueuedOffline
        }
        val res = client.removeFriend(friendUid)
        if (res.isSuccess) {
            db(context)?.friendDao()?.deleteByUid(friendUid)
            saveQueue(
                context,
                readQueue(context).filterNot { it.type == FriendsLogic.OP_REMOVE_FRIEND && it.targetUid == friendUid }
            )
            return@withContext FriendActionResult.Completed
        }
        val err = res.exceptionOrNull()
        if (isPermissionOrAuthError(err)) {
            return@withContext FriendActionResult.Failed("PERMISSION_DENIED", err ?: IllegalStateException("PERMISSION_DENIED"))
        }
        saveQueue(
            context,
            FriendsLogic.enqueueOp(readQueue(context), QueuedFriendOp(FriendsLogic.OP_REMOVE_FRIEND, friendUid, payload, now))
        )
        FriendActionResult.Failed(err?.message, err ?: IllegalStateException("Failed to remove friend"))
    }

    suspend fun listFriends(context: Context): List<FriendEntity> = withContext(Dispatchers.IO) {
        db(context)?.friendDao()?.listAll().orEmpty()
    }

    suspend fun listIncomingRequests(context: Context): List<FriendRequestEntity> = withContext(Dispatchers.IO) {
        db(context)?.friendRequestDao()?.listPending().orEmpty()
    }

    suspend fun getPublicProfile(context: Context, uid: String): PublicProfileEntity? = withContext(Dispatchers.IO) {
        db(context)?.publicProfileDao()?.getByUid(uid)
    }

    /** Fetches cached live public profiles for up to [FriendsLogic.MAX_COMPARE_REFRESH_FRIENDS] UIDs. */
    suspend fun getPublicProfilesMap(
        context: Context,
        uids: List<String>
    ): Map<String, PublicProfileEntity> = withContext(Dispatchers.IO) {
        val capped = uids.distinct().take(FriendsLogic.MAX_COMPARE_REFRESH_FRIENDS)
        if (capped.isEmpty()) return@withContext emptyMap()
        db(context)?.publicProfileDao()?.getByUids(capped)
            ?.associateBy { it.uid }
            .orEmpty()
    }

    /** Pull-to-refresh friends, incoming requests, and public_profiles (capped at 20). */
    suspend fun refreshAll(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Sign in first"))
        val fs = firestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Firestore unavailable"))
        val database = db(context) ?: return@withContext Result.failure(IllegalStateException("DB unavailable"))
        val now = System.currentTimeMillis()
        readMasteredChaptersCount(context)
        runCatching {
            flushOfflineQueue(context)
            // Incoming requests
            val reqSnap = awaitTask {
                fs.collection(FriendsLogic.COLLECTION_FRIEND_REQUESTS).document(myUid).collection("incoming").get()
            }
            val incoming = reqSnap.documents.map { doc ->
                FriendRequestEntity(
                    fromUid = doc.id,
                    displayName = doc.getString("displayName") ?: "Scholar",
                    inviteCode = doc.getString("inviteCode").orEmpty(),
                    sentAt = doc.getLong("sentAt") ?: now,
                    status = doc.getString("status") ?: FriendRequestStatus.PENDING.name
                )
            }
            database.friendRequestDao().clear()
            incoming.forEach { database.friendRequestDao().upsert(it) }

            // Mutual friends list
            val friendSnap = awaitTask {
                fs.collection(FriendsLogic.COLLECTION_FRIENDS).document(myUid).collection("list")
                    .limit(FriendsLogic.MAX_COMPARE_REFRESH_FRIENDS.toLong())
                    .get()
            }
            val friends = friendSnap.documents.map { doc ->
                FriendEntity(
                    friendUid = doc.id,
                    displayName = doc.getString("displayName") ?: "Scholar",
                    inviteCode = doc.getString("inviteCode").orEmpty(),
                    lastSeenAt = doc.getLong("updatedAt") ?: now,
                    isMutual = doc.getBoolean("isMutual") ?: true
                )
            }
            database.friendDao().upsertAll(friends)

            // Refresh public_profiles for up to 20 friends
            val profiles = mutableListOf<PublicProfileEntity>()
            for (f in friends.take(FriendsLogic.MAX_COMPARE_REFRESH_FRIENDS)) {
                val pSnap = runCatching {
                    awaitTask { fs.collection(FriendsLogic.COLLECTION_PUBLIC_PROFILES).document(f.friendUid).get() }
                }.getOrNull()
                if (pSnap != null && pSnap.exists()) {
                    val p = PublicProfileEntity(
                        uid = f.friendUid,
                        displayName = pSnap.getString("displayName") ?: f.displayName,
                        inviteCode = pSnap.getString("inviteCode") ?: f.inviteCode,
                        streak = (pSnap.getLong("streak") ?: 0L).toInt(),
                        xp = (pSnap.getLong("xp") ?: 0L).toInt(),
                        focusMinutes = (pSnap.getLong("focusMinutes") ?: 0L).toInt(),
                        chaptersDone = (pSnap.getLong("chaptersDone") ?: 0L).toInt(),
                        examTarget = pSnap.getString("examTarget").orEmpty(),
                        classLevel = pSnap.getString("classLevel") ?: "11",
                        lastSyncedAt = now
                    )
                    profiles.add(p)
                    database.friendDao().upsert(
                        f.copy(
                            displayName = p.displayName,
                            streak = p.streak,
                            xp = p.xp,
                            focusMinutes = p.focusMinutes,
                            chaptersDone = p.chaptersDone,
                            lastSeenAt = now
                        )
                    )
                }
            }
            if (profiles.isNotEmpty()) database.publicProfileDao().upsertAll(profiles)
        }
    }

    suspend fun flushOfflineQueue(context: Context): Int = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() } ?: return@withContext 0
        val fs = firestoreOrNull()
        val client = callableClient()
        if (fs == null && client == null) return@withContext 0
        val queue = readQueue(context)
        if (queue.isEmpty()) return@withContext 0
        val database = db(context)
        val now = System.currentTimeMillis()
        val remaining = mutableListOf<QueuedFriendOp>()
        var flushed = 0
        for (op in queue) {
            val ok = runCatching {
                when (op.type) {
                    FriendsLogic.OP_UPSERT_PUBLIC_PROFILE -> {
                        val firestore = fs ?: error("Firestore unavailable")
                        val map = jsonToMap(JSONObject(op.payloadJson))
                        awaitTask { firestore.collection(FriendsLogic.COLLECTION_PUBLIC_PROFILES).document(myUid).set(map, SetOptions.merge()) }
                    }
                    FriendsLogic.OP_SEND_REQUEST -> {
                        val firestore = fs ?: error("Firestore unavailable")
                        val map = jsonToMap(JSONObject(op.payloadJson))
                        awaitTask {
                            firestore.collection(FriendsLogic.COLLECTION_FRIEND_REQUESTS)
                                .document(op.targetUid)
                                .collection("incoming")
                                .document(myUid)
                                .set(map)
                        }
                    }
                    FriendsLogic.OP_ACCEPT_REQUEST -> {
                        val c = client ?: error("Functions unavailable")
                        c.acceptFriendRequest(op.targetUid).getOrThrow()
                        val payloadObj = runCatching { JSONObject(op.payloadJson) }.getOrNull()
                        val displayName = payloadObj?.optString("displayName")?.takeIf { it.isNotBlank() } ?: "Scholar"
                        val inviteCode = payloadObj?.optString("inviteCode").orEmpty()
                        database?.friendDao()?.upsert(
                            FriendEntity(
                                friendUid = op.targetUid,
                                displayName = displayName,
                                inviteCode = inviteCode,
                                lastSeenAt = now,
                                isMutual = true
                            )
                        )
                        database?.friendRequestDao()?.deleteByFromUid(op.targetUid)
                    }
                    FriendsLogic.OP_DECLINE_REQUEST -> {
                        val c = client ?: error("Functions unavailable")
                        c.declineFriendRequest(op.targetUid).getOrThrow()
                        database?.friendRequestDao()?.deleteByFromUid(op.targetUid)
                    }
                    FriendsLogic.OP_REMOVE_FRIEND -> {
                        val c = client ?: error("Functions unavailable")
                        c.removeFriend(op.targetUid).getOrThrow()
                        database?.friendDao()?.deleteByUid(op.targetUid)
                    }
                }
            }.isSuccess
            if (ok) flushed++ else remaining.add(op)
        }
        saveQueue(context, remaining)
        flushed
    }

    /** Starts a local Mon 00:00 -> Sun 23:59 weekly challenge window and snapshots baselines. */
    suspend fun startWeeklyChallenge(context: Context, nowMs: Long = System.currentTimeMillis()): WeeklyChallengeWindow =
        withContext(Dispatchers.IO) {
            val window = FriendsLogic.computeCurrentWeekWindow(nowMs)
            val chaptersDone = readMasteredChaptersCount(context)
            val me = buildMyPublicProfile(context, nowMs, chaptersDoneOverride = chaptersDone)
            val friends = listFriends(context)
            val baselines = JSONObject()
            baselines.put(me.uid, me.focusMinutes)
            for (f in friends) {
                baselines.put(f.friendUid, f.focusMinutes)
            }
            prefs(context).edit {
                putLong(KEY_CHALLENGE_START, window.startMs)
                putLong(KEY_CHALLENGE_END, window.endMs)
                putString(KEY_CHALLENGE_BASELINES, baselines.toString())
            }
            window
        }

    fun readWeeklyChallengeWindow(context: Context): WeeklyChallengeWindow? {
        val p = prefs(context)
        val start = p.getLong(KEY_CHALLENGE_START, 0L)
        val end = p.getLong(KEY_CHALLENGE_END, 0L)
        return if (start > 0L && end > start) WeeklyChallengeWindow(start, end) else null
    }

    fun readWeeklyBaselines(context: Context): Map<String, Int> {
        val raw = prefs(context).getString(KEY_CHALLENGE_BASELINES, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, obj.optInt(k, 0))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun jsonToMap(obj: JSONObject): Map<String, Any?> = buildMap {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            put(k, obj.opt(k))
        }
    }

    private suspend fun <T> awaitTask(block: () -> com.google.android.gms.tasks.Task<T>): T =
        suspendCancellableCoroutine { cont ->
            block()
                .addOnSuccessListener { res -> if (cont.isActive) cont.resume(res) }
                .addOnFailureListener { err -> if (cont.isActive) cont.resumeWithException(err) }
        }
}
