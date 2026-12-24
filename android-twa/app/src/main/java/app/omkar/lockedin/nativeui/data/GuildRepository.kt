package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.VisibleForTesting
import androidx.core.content.edit
import app.omkar.lockedin.Application
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.GuildEntity
import app.omkar.lockedin.data.db.GuildInviteEntity
import app.omkar.lockedin.data.db.GuildMemberEntity
import app.omkar.lockedin.data.db.PublicProfileEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.random.Random

enum class GuildExamTarget(val label: String) {
    JEE("JEE"),
    NEET("NEET")
}

data class GuildLeaderboardRow(
    val uid: String,
    val displayName: String,
    val deltaMinutes: Int,
    val totalMinutes: Int,
    val lastSyncedAt: Long,
    val isOwner: Boolean,
    val isMe: Boolean
)

data class QueuedGuildOp(
    val type: String, // CREATE_GUILD | JOIN_GUILD | LEAVE_GUILD | KICK_MEMBER | DISSOLVE_GUILD | UPDATE_GUILD
    val collection: String,
    val targetId: String,
    val payloadJson: String,
    val createdAtMs: Long
)

interface GuildRemoteClient {
    suspend fun createGuild(guild: GuildEntity, creatorMember: GuildMemberEntity, invite: GuildInviteEntity): Result<Unit>
    suspend fun resolveInvite(code: String): Result<GuildInviteEntity?>
    suspend fun getGuild(guildId: String): Result<GuildEntity?>
    suspend fun listMembers(guildId: String): Result<List<GuildMemberEntity>>
    suspend fun addMember(member: GuildMemberEntity, joinedViaCode: String? = null): Result<Unit>
    suspend fun deleteMember(guildId: String, uid: String): Result<Unit>
    suspend fun deleteGuildBatch(guildId: String, memberUids: List<String>, inviteCode: String): Result<Unit>
    suspend fun updateGuild(guildId: String, updates: Map<String, Any>): Result<Unit>
    suspend fun fetchPublicProfiles(uids: List<String>): Result<List<PublicProfileEntity>>
}

object GuildLogic {
    const val COLLECTION_GUILDS = "guilds"
    const val SUBCOLLECTION_MEMBERS = "members"
    const val COLLECTION_GUILD_INVITES = "guild_invites"
    const val MEMBERS_COLLECTION_PATTERN = "guilds/{gid}/members"
    const val MAX_MEMBERS = 20
    const val MAX_NAME_LEN = 30
    const val CODE_LENGTH = 6
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // excludes 0, O, 1, I

    val OFFLINE_QUEUE_ALLOWLIST: Set<String> = setOf(
        COLLECTION_GUILDS,
        MEMBERS_COLLECTION_PATTERN,
        COLLECTION_GUILD_INVITES
    )

    val CLASS_LEVELS = listOf("11", "12", "Dropper")

    const val OP_CREATE = "CREATE_GUILD"
    const val OP_JOIN = "JOIN_GUILD"
    const val OP_LEAVE = "LEAVE_GUILD"
    const val OP_KICK = "KICK_MEMBER"
    const val OP_DISSOLVE = "DISSOLVE_GUILD"
    const val OP_UPDATE = "UPDATE_GUILD"

    fun generateInviteCode(random: Random = Random.Default): String =
        (1..CODE_LENGTH).map { CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)] }.joinToString("")

    fun normalizeCode(raw: String): String =
        raw.trim().uppercase().filter { it.isLetterOrDigit() }.take(CODE_LENGTH)

    fun isAllowedQueueCollection(collection: String): Boolean =
        collection in OFFLINE_QUEUE_ALLOWLIST ||
            Regex("^guilds/[^/]+/members$").matches(collection)

    fun enqueueOp(existing: List<QueuedGuildOp>, newOp: QueuedGuildOp): List<QueuedGuildOp> {
        if (!isAllowedQueueCollection(newOp.collection)) return existing
        val filtered = existing.filterNot { it.type == newOp.type && it.targetId == newOp.targetId }
        return filtered + newOp
    }

    fun computeLeaderboard(
        guild: GuildEntity,
        members: List<GuildMemberEntity>,
        profilesByUid: Map<String, PublicProfileEntity>,
        baselinesByUid: Map<String, Int>,
        myUid: String
    ): List<GuildLeaderboardRow> {
        if (members.isEmpty()) return emptyList()
        return members.take(MAX_MEMBERS).map { m ->
            val prof = profilesByUid[m.uid]
            val currentMin = prof?.focusMinutes ?: 0
            val baseMin = baselinesByUid[m.uid] ?: 0
            GuildLeaderboardRow(
                uid = m.uid,
                displayName = prof?.displayName?.ifBlank { m.displayName } ?: m.displayName.ifBlank { "Student" },
                deltaMinutes = (currentMin - baseMin).coerceAtLeast(0),
                totalMinutes = currentMin,
                lastSyncedAt = prof?.lastSyncedAt ?: 0L,
                isOwner = m.uid == guild.ownerUid,
                isMe = m.uid == myUid
            )
        }.sortedWith(
            compareByDescending<GuildLeaderboardRow> { it.deltaMinutes }
                .thenBy { it.displayName.lowercase() }
        )
    }

    fun buildShareInviteUrl(guildName: String, inviteCode: String): String {
        val msg = "Join my LOCKED-IN Study guild '$guildName' with code: $inviteCode https://github.com/Omkar5144S/locked-in-study/releases/latest"
        return "https://wa.me/?text=" + URLEncoder.encode(msg, "UTF-8").replace("+", "%20")
    }

    fun buildShareInviteIntent(guildName: String, inviteCode: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(buildShareInviteUrl(guildName, inviteCode))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}

sealed class GuildActionResult<out T> {
    data class Success<T>(val data: T) : GuildActionResult<T>()
    data class QueuedOffline<T>(val data: T) : GuildActionResult<T>()
    data class Error(val code: String, val message: String) : GuildActionResult<Nothing>()
}

data class GuildReconcileResult(
    val kickedGuildNames: List<String> = emptyList(),
    val dissolvedGuildNames: List<String> = emptyList(),
    val kickedGuildIds: Set<String> = emptySet(),
    val dissolvedGuildIds: Set<String> = emptySet(),
    val updatedCount: Int = 0
)

/**
 * v3.3.0.3 Group 2: Offline-first Guild repository.
 * Client-side rules enforce ownership & self-join; client enforces 20-member cap.
 */
object GuildRepository {
    private const val PREFS_NAME = "lockedin_guilds_prefs"
    private const val KEY_QUEUE = "offline_queue_json"
    private const val KEY_BASELINES_PREFIX = "guild_baseline_"
    private const val KEY_WEEK_PREFIX = "guild_week_start_"
    const val MAX_RECONCILE_GUILDS = 5

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun clearLastError() {
        _lastError.value = null
    }

    @VisibleForTesting
    internal var remoteClientOverride: GuildRemoteClient? = null

    @VisibleForTesting
    internal var currentUidOverride: (() -> String?)? = null

    @VisibleForTesting
    internal var dbOverride: AppDatabase? = null

    @VisibleForTesting
    internal var isOfflineOverride: (() -> Boolean)? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun db(context: Context): AppDatabase? =
        dbOverride ?: (context.applicationContext as? Application)?.container?.database

    private fun currentUid(): String? =
        currentUidOverride?.invoke() ?: runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()

    private fun isOfflineNow(): Boolean =
        isOfflineOverride?.invoke() ?: OfflineStateManager.isOffline.value

    private fun remoteClient(): GuildRemoteClient? =
        remoteClientOverride ?: runCatching {
            val fs = FirebaseFirestore.getInstance()
            FirestoreGuildRemoteClient(fs)
        }.getOrNull()

    private fun notifyLocalWrite(context: Context) {
        runCatching { FirestoreSyncManager.notifyLocalWrite(context, "guilds") }
    }

    private fun readQueue(context: Context): List<QueuedGuildOp> {
        val raw = prefs(context).getString(KEY_QUEUE, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        QueuedGuildOp(
                            type = o.optString("type"),
                            collection = o.optString("collection"),
                            targetId = o.optString("targetId"),
                            payloadJson = o.optString("payloadJson"),
                            createdAtMs = o.optLong("createdAtMs")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveQueue(context: Context, queue: List<QueuedGuildOp>) {
        val arr = JSONArray()
        queue.forEach { op ->
            arr.put(
                JSONObject()
                    .put("type", op.type)
                    .put("collection", op.collection)
                    .put("targetId", op.targetId)
                    .put("payloadJson", op.payloadJson)
                    .put("createdAtMs", op.createdAtMs)
            )
        }
        prefs(context).edit { putString(KEY_QUEUE, arr.toString()) }
    }

    private fun enqueue(context: Context, op: QueuedGuildOp) {
        saveQueue(context, GuildLogic.enqueueOp(readQueue(context), op))
    }

    fun isGuildQueueEmpty(context: Context): Boolean = readQueue(context).isEmpty()

    fun getPendingGuildIds(context: Context): Set<String> =
        readQueue(context).mapNotNull { op ->
            op.targetId.substringBefore(':').takeIf { it.isNotBlank() }
        }.toSet()

    fun isGuildPending(context: Context, guildId: String): Boolean =
        guildId in getPendingGuildIds(context)

    fun observeMyGuilds(context: Context): Flow<List<GuildEntity>> =
        db(context)?.guildDao()?.observeGuilds() ?: flowOf(emptyList())

    fun observeMembers(context: Context, guildId: String): Flow<List<GuildMemberEntity>> =
        db(context)?.guildDao()?.observeMembers(guildId) ?: flowOf(emptyList())

    private fun extractErrorCode(err: Throwable?): String {
        if (err is FirebaseFirestoreException) return err.code.name
        val msg = err?.message.orEmpty().uppercase()
        if (msg.contains("PERMISSION_DENIED")) return "PERMISSION_DENIED"
        if (msg.contains("UNAUTHENTICATED")) return "UNAUTHENTICATED"
        return "UNKNOWN"
    }

    private fun isAuthOrPermissionError(err: Throwable?): Boolean {
        val code = extractErrorCode(err)
        return code == "PERMISSION_DENIED" || code == "UNAUTHENTICATED"
    }

    suspend fun listMyGuilds(context: Context): List<GuildEntity> = withContext(Dispatchers.IO) {
        db(context)?.guildDao()?.listGuilds().orEmpty()
    }

    suspend fun getGuild(context: Context, guildId: String): GuildEntity? = withContext(Dispatchers.IO) {
        db(context)?.guildDao()?.getGuild(guildId)
    }

    suspend fun listMembers(context: Context, guildId: String): List<GuildMemberEntity> = withContext(Dispatchers.IO) {
        db(context)?.guildDao()?.listMembers(guildId).orEmpty()
    }

    suspend fun createGuild(
        context: Context,
        name: String,
        examTarget: GuildExamTarget,
        classLevel: String,
        weeklyGoalMinutes: Int,
        ownerDisplayName: String = "You",
        guildIdOverride: String? = null,
        inviteCodeOverride: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): GuildActionResult<GuildEntity> = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext GuildActionResult.Error("UNAUTHENTICATED", "Sign in to create a guild")
        val cleanName = name.trim().take(GuildLogic.MAX_NAME_LEN)
        if (cleanName.isBlank()) {
            return@withContext GuildActionResult.Error("INVALID_NAME", "Enter a guild name")
        }
        val safeClass = classLevel.takeIf { it in GuildLogic.CLASS_LEVELS } ?: "11"
        val guildId = guildIdOverride?.takeIf { it.isNotBlank() }
            ?: "guild_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val code = inviteCodeOverride?.let { GuildLogic.normalizeCode(it) }?.takeIf { it.length == GuildLogic.CODE_LENGTH }
            ?: GuildLogic.generateInviteCode()
        val guild = GuildEntity(
            guildId = guildId,
            name = cleanName,
            ownerUid = myUid,
            examTarget = examTarget.label,
            classLevel = safeClass,
            weeklyGoalMinutes = weeklyGoalMinutes.coerceAtLeast(0),
            createdAt = nowMs,
            inviteCode = code,
            lastSyncedAt = nowMs
        )
        val member = GuildMemberEntity(
            guildId = guildId,
            uid = myUid,
            displayName = ownerDisplayName.trim().ifBlank { "You" }.take(28),
            joinedAt = nowMs
        )
        val invite = GuildInviteEntity(
            code = code,
            guildId = guildId,
            ownerUid = myUid,
            createdAt = nowMs
        )
        db(context)?.guildDao()?.let { dao ->
            dao.upsertGuild(guild)
            dao.upsertMember(member)
            dao.upsertInvite(invite)
        }
        notifyLocalWrite(context)

        val remote = remoteClient()
        if (remote == null || isOfflineNow()) {
            enqueue(
                context,
                QueuedGuildOp(
                    GuildLogic.OP_CREATE,
                    GuildLogic.COLLECTION_GUILDS,
                    guildId,
                    encodeGuild(guild, member.displayName),
                    nowMs
                )
            )
            return@withContext GuildActionResult.Success(guild)
        }
        val res = remote.createGuild(guild, member, invite)
        if (res.isFailure) {
            val err = res.exceptionOrNull()
            if (isAuthOrPermissionError(err)) {
                val code = extractErrorCode(err)
                val msg = err?.message ?: code
                _lastError.value = msg
                return@withContext GuildActionResult.Error(code, msg)
            }
            enqueue(
                context,
                QueuedGuildOp(
                    GuildLogic.OP_CREATE,
                    GuildLogic.COLLECTION_GUILDS,
                    guildId,
                    encodeGuild(guild, member.displayName),
                    nowMs
                )
            )
        }
        GuildActionResult.Success(guild)
    }

    suspend fun joinGuild(
        context: Context,
        rawCode: String,
        displayName: String = "Student",
        nowMs: Long = System.currentTimeMillis()
    ): GuildActionResult<GuildEntity> = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext GuildActionResult.Error("UNAUTHENTICATED", "Sign in to join a guild")
        val code = GuildLogic.normalizeCode(rawCode)
        if (code.length != GuildLogic.CODE_LENGTH) {
            return@withContext GuildActionResult.Error("INVALID_CODE", "Invalid invite code")
        }
        val dao = db(context)?.guildDao()
        val remote = remoteClient()
        val invite = if (remote != null && !isOfflineNow()) {
            remote.resolveInvite(code).getOrNull() ?: dao?.getInvite(code)
        } else {
            dao?.getInvite(code)
        } ?: return@withContext GuildActionResult.Error("INVALID_CODE", "Invalid invite code")

        val guild = if (remote != null && !isOfflineNow()) {
            remote.getGuild(invite.guildId).getOrNull() ?: dao?.getGuild(invite.guildId)
        } else {
            dao?.getGuild(invite.guildId)
        } ?: return@withContext GuildActionResult.Error("INVALID_CODE", "Guild not found")

        val members = if (remote != null && !isOfflineNow()) {
            remote.listMembers(guild.guildId).getOrNull() ?: dao?.listMembers(guild.guildId).orEmpty()
        } else {
            dao?.listMembers(guild.guildId).orEmpty()
        }
        // Idempotent: already a member -> no-op success
        if (members.any { it.uid == myUid }) {
            dao?.upsertGuild(guild)
            dao?.upsertMembers(members)
            return@withContext GuildActionResult.Success(guild)
        }
        // G2d: Client-side 20-member cap
        if (members.size >= GuildLogic.MAX_MEMBERS) {
            return@withContext GuildActionResult.Error("GUILD_FULL", "Guild is full")
        }
        val myMember = GuildMemberEntity(
            guildId = guild.guildId,
            uid = myUid,
            displayName = displayName.trim().ifBlank { "Student" }.take(28),
            joinedAt = nowMs
        )
        dao?.upsertGuild(guild)
        dao?.upsertMembers(members + myMember)
        notifyLocalWrite(context)

        if (remote == null || isOfflineNow()) {
            enqueue(
                context,
                QueuedGuildOp(
                    GuildLogic.OP_JOIN,
                    "guilds/${guild.guildId}/members",
                    "${guild.guildId}:$myUid",
                    encodeMember(myMember, joinedViaCode = code),
                    nowMs
                )
            )
            return@withContext GuildActionResult.Success(guild)
        }
        val addRes = remote.addMember(myMember, joinedViaCode = code)
        if (addRes.isFailure) {
            val err = addRes.exceptionOrNull()
            if (isAuthOrPermissionError(err)) {
                val code = extractErrorCode(err)
                val msg = err?.message ?: code
                _lastError.value = msg
                return@withContext GuildActionResult.Error(code, msg)
            }
            enqueue(
                context,
                QueuedGuildOp(
                    GuildLogic.OP_JOIN,
                    "guilds/${guild.guildId}/members",
                    "${guild.guildId}:$myUid",
                    encodeMember(myMember, joinedViaCode = code),
                    nowMs
                )
            )
        }
        GuildActionResult.Success(guild)
    }

    suspend fun leaveGuild(
        context: Context,
        guildId: String,
        nowMs: Long = System.currentTimeMillis()
    ): GuildActionResult<Unit> = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext GuildActionResult.Error("UNAUTHENTICATED", "Sign in first")
        val dao = db(context)?.guildDao()
        val guild = dao?.getGuild(guildId)
            ?: return@withContext GuildActionResult.Error("NOT_FOUND", "Guild not found")
        if (guild.ownerUid == myUid) {
            return@withContext GuildActionResult.Error("OWNER_MUST_DISSOLVE", "Dissolve the guild before leaving")
        }
        dao.deleteMember(guildId, myUid)
        dao.deleteGuild(guildId)
        notifyLocalWrite(context)

        val remote = remoteClient()
        if (remote == null || isOfflineNow()) {
            enqueue(
                context,
                QueuedGuildOp(GuildLogic.OP_LEAVE, "guilds/$guildId/members", "$guildId:$myUid", "", nowMs)
            )
            return@withContext GuildActionResult.QueuedOffline(Unit)
        }
        val res = remote.deleteMember(guildId, myUid)
        if (res.isFailure) {
            val err = res.exceptionOrNull()
            if (isAuthOrPermissionError(err)) {
                val code = extractErrorCode(err)
                val msg = err?.message ?: code
                _lastError.value = msg
                return@withContext GuildActionResult.Error(code, msg)
            }
            enqueue(
                context,
                QueuedGuildOp(GuildLogic.OP_LEAVE, "guilds/$guildId/members", "$guildId:$myUid", "", nowMs)
            )
            return@withContext GuildActionResult.QueuedOffline(Unit)
        }
        GuildActionResult.Success(Unit)
    }

    suspend fun kickMember(
        context: Context,
        guildId: String,
        targetUid: String,
        nowMs: Long = System.currentTimeMillis()
    ): GuildActionResult<Unit> = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext GuildActionResult.Error("UNAUTHENTICATED", "Sign in first")
        val dao = db(context)?.guildDao()
        val guild = dao?.getGuild(guildId)
            ?: return@withContext GuildActionResult.Error("NOT_FOUND", "Guild not found")
        if (guild.ownerUid != myUid) {
            return@withContext GuildActionResult.Error("NOT_OWNER", "Only the guild owner can kick members")
        }
        if (targetUid == myUid) {
            return@withContext GuildActionResult.Error("CANNOT_KICK_OWNER", "Owner cannot kick themselves")
        }
        dao.deleteMember(guildId, targetUid)
        notifyLocalWrite(context)

        val remote = remoteClient()
        if (remote == null || isOfflineNow()) {
            enqueue(
                context,
                QueuedGuildOp(GuildLogic.OP_KICK, "guilds/$guildId/members", "$guildId:$targetUid", "", nowMs)
            )
            return@withContext GuildActionResult.QueuedOffline(Unit)
        }
        val res = remote.deleteMember(guildId, targetUid)
        if (res.isFailure) {
            val err = res.exceptionOrNull()
            if (isAuthOrPermissionError(err)) {
                val code = extractErrorCode(err)
                val msg = err?.message ?: code
                _lastError.value = msg
                return@withContext GuildActionResult.Error(code, msg)
            }
            enqueue(
                context,
                QueuedGuildOp(GuildLogic.OP_KICK, "guilds/$guildId/members", "$guildId:$targetUid", "", nowMs)
            )
            return@withContext GuildActionResult.QueuedOffline(Unit)
        }
        GuildActionResult.Success(Unit)
    }

    suspend fun dissolveGuild(
        context: Context,
        guildId: String,
        nowMs: Long = System.currentTimeMillis()
    ): GuildActionResult<Unit> = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext GuildActionResult.Error("UNAUTHENTICATED", "Sign in first")
        val dao = db(context)?.guildDao()
        val guild = dao?.getGuild(guildId)
            ?: return@withContext GuildActionResult.Error("NOT_FOUND", "Guild not found")
        if (guild.ownerUid != myUid) {
            return@withContext GuildActionResult.Error("NOT_OWNER", "Only the guild owner can dissolve the guild")
        }
        val memberUids = dao.listMembers(guildId).map { it.uid }
        dao.deleteMembersForGuild(guildId)
        dao.deleteInvitesForGuild(guildId)
        dao.deleteGuild(guildId)
        notifyLocalWrite(context)

        val remote = remoteClient()
        if (remote == null || isOfflineNow()) {
            enqueue(
                context,
                QueuedGuildOp(
                    GuildLogic.OP_DISSOLVE,
                    GuildLogic.COLLECTION_GUILDS,
                    guildId,
                    JSONObject().put("inviteCode", guild.inviteCode).put("members", JSONArray(memberUids)).toString(),
                    nowMs
                )
            )
            return@withContext GuildActionResult.QueuedOffline(Unit)
        }
        val res = remote.deleteGuildBatch(guildId, memberUids, guild.inviteCode)
        if (res.isFailure) {
            val err = res.exceptionOrNull()
            if (isAuthOrPermissionError(err)) {
                val code = extractErrorCode(err)
                val msg = err?.message ?: code
                _lastError.value = msg
                return@withContext GuildActionResult.Error(code, msg)
            }
            enqueue(
                context,
                QueuedGuildOp(
                    GuildLogic.OP_DISSOLVE,
                    GuildLogic.COLLECTION_GUILDS,
                    guildId,
                    JSONObject().put("inviteCode", guild.inviteCode).put("members", JSONArray(memberUids)).toString(),
                    nowMs
                )
            )
            return@withContext GuildActionResult.QueuedOffline(Unit)
        }
        GuildActionResult.Success(Unit)
    }

    suspend fun updateGuild(
        context: Context,
        guildId: String,
        name: String? = null,
        weeklyGoalMinutes: Int? = null,
        nowMs: Long = System.currentTimeMillis()
    ): GuildActionResult<GuildEntity> = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() }
            ?: return@withContext GuildActionResult.Error("UNAUTHENTICATED", "Sign in first")
        val dao = db(context)?.guildDao()
        val guild = dao?.getGuild(guildId)
            ?: return@withContext GuildActionResult.Error("NOT_FOUND", "Guild not found")
        if (guild.ownerUid != myUid) {
            return@withContext GuildActionResult.Error("NOT_OWNER", "Only the guild owner can update the guild")
        }
        val updated = guild.copy(
            name = name?.trim()?.take(GuildLogic.MAX_NAME_LEN)?.ifBlank { guild.name } ?: guild.name,
            weeklyGoalMinutes = weeklyGoalMinutes?.coerceAtLeast(0) ?: guild.weeklyGoalMinutes,
            lastSyncedAt = nowMs
        )
        dao.upsertGuild(updated)
        notifyLocalWrite(context)

        val updates = buildMap<String, Any> {
            if (name != null) put("name", updated.name)
            if (weeklyGoalMinutes != null) put("weeklyGoalMinutes", updated.weeklyGoalMinutes)
            put("lastSyncedAt", nowMs)
        }
        val remote = remoteClient()
        if (remote == null || isOfflineNow()) {
            enqueue(
                context,
                QueuedGuildOp(GuildLogic.OP_UPDATE, GuildLogic.COLLECTION_GUILDS, guildId, encodeGuild(updated), nowMs)
            )
            return@withContext GuildActionResult.QueuedOffline(updated)
        }
        val res = remote.updateGuild(guildId, updates)
        if (res.isFailure) {
            val err = res.exceptionOrNull()
            if (isAuthOrPermissionError(err)) {
                val code = extractErrorCode(err)
                val msg = err?.message ?: code
                _lastError.value = msg
                return@withContext GuildActionResult.Error(code, msg)
            }
            enqueue(
                context,
                QueuedGuildOp(GuildLogic.OP_UPDATE, GuildLogic.COLLECTION_GUILDS, guildId, encodeGuild(updated), nowMs)
            )
            return@withContext GuildActionResult.QueuedOffline(updated)
        }
        GuildActionResult.Success(updated)
    }

    /** G3e: Reuses DST-safe Monday 00:00 window; stores per-guild baseline snapshot on first open this week. */
    suspend fun getOrInitWeeklyBaselines(
        context: Context,
        guildId: String,
        memberProfiles: Map<String, PublicProfileEntity>,
        forceRefresh: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Map<String, Int> = withContext(Dispatchers.IO) {
        val window = FriendsLogic.computeCurrentWeekWindow(nowMs)
        val weekKey = "$KEY_WEEK_PREFIX$guildId"
        val baseKey = "$KEY_BASELINES_PREFIX$guildId"
        val storedWeekStart = prefs(context).getLong(weekKey, 0L)
        if (!forceRefresh && storedWeekStart == window.startMs) {
            val raw = prefs(context).getString(baseKey, null).orEmpty()
            if (raw.isNotBlank()) {
                return@withContext runCatching {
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
        }
        val snapshot = FriendsRepository.readWeeklyBaselines(context).toMutableMap()
        memberProfiles.forEach { (uid, prof) ->
            snapshot.putIfAbsent(uid, prof.focusMinutes)
        }
        val obj = JSONObject()
        snapshot.forEach { (k, v) -> obj.put(k, v) }
        prefs(context).edit {
            putLong(weekKey, window.startMs)
            putString(baseKey, obj.toString())
        }
        snapshot
    }

    suspend fun refreshGuildProfiles(
        context: Context,
        memberUids: List<String>
    ): Map<String, PublicProfileEntity> = withContext(Dispatchers.IO) {
        val capped = memberUids.distinct().take(GuildLogic.MAX_MEMBERS)
        if (capped.isEmpty()) return@withContext emptyMap()
        val remote = remoteClient()
        if (remote != null && !isOfflineNow()) {
            val fetched = remote.fetchPublicProfiles(capped).getOrNull().orEmpty()
            if (fetched.isNotEmpty()) {
                db(context)?.publicProfileDao()?.upsertAll(fetched)
            }
        }
        db(context)?.publicProfileDao()?.getByUids(capped)?.associateBy { it.uid }.orEmpty()
    }

    /**
     * Drains queued guild operations from `lockedin_guilds_prefs` to Firestore.
     * Transient failures stay queued; PERMISSION_DENIED / UNAUTHENTICATED drop without requeueing
     * and surface an error via [lastError].
     */
    suspend fun flushOfflineQueue(context: Context): Int = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() } ?: return@withContext 0
        val remote = remoteClient() ?: return@withContext 0
        val queue = readQueue(context)
        if (queue.isEmpty()) return@withContext 0
        val remaining = mutableListOf<QueuedGuildOp>()
        var flushed = 0
        for (op in queue) {
            val result: Result<Unit> = runCatching {
                when (op.type) {
                    GuildLogic.OP_CREATE -> {
                        val obj = JSONObject(op.payloadJson)
                        val guild = decodeGuild(obj)
                        val ownerName = obj.optString("ownerDisplayName").ifBlank { "You" }
                        val creator = GuildMemberEntity(
                            guildId = guild.guildId,
                            uid = guild.ownerUid.ifBlank { myUid },
                            displayName = ownerName,
                            joinedAt = guild.createdAt
                        )
                        val invite = GuildInviteEntity(
                            code = guild.inviteCode,
                            guildId = guild.guildId,
                            ownerUid = guild.ownerUid.ifBlank { myUid },
                            createdAt = guild.createdAt
                        )
                        remote.createGuild(guild, creator, invite).getOrThrow()
                    }
                    GuildLogic.OP_JOIN -> {
                        val obj = JSONObject(op.payloadJson)
                        val member = decodeMember(obj)
                        val joinedViaCode = obj.optString("joinedViaCode").takeIf { it.isNotBlank() }
                        remote.addMember(member, joinedViaCode = joinedViaCode).getOrThrow()
                    }
                    GuildLogic.OP_LEAVE, GuildLogic.OP_KICK -> {
                        val parts = op.targetId.split(':', limit = 2)
                        val gid = parts.getOrNull(0).orEmpty()
                        val uid = parts.getOrNull(1).orEmpty()
                        if (gid.isNotBlank() && uid.isNotBlank()) {
                            remote.deleteMember(gid, uid).getOrThrow()
                        }
                    }
                    GuildLogic.OP_DISSOLVE -> {
                        val obj = JSONObject(op.payloadJson)
                        val inviteCode = obj.optString("inviteCode")
                        val arr = obj.optJSONArray("members") ?: JSONArray()
                        val memberUids = buildList {
                            for (i in 0 until arr.length()) {
                                val u = arr.optString(i)
                                if (u.isNotBlank()) add(u)
                            }
                        }
                        remote.deleteGuildBatch(op.targetId, memberUids, inviteCode).getOrThrow()
                    }
                    GuildLogic.OP_UPDATE -> {
                        val guild = decodeGuild(JSONObject(op.payloadJson))
                        remote.updateGuild(
                            guild.guildId,
                            mapOf(
                                "name" to guild.name,
                                "weeklyGoalMinutes" to guild.weeklyGoalMinutes,
                                "lastSyncedAt" to guild.lastSyncedAt
                            )
                        ).getOrThrow()
                    }
                }
            }
            if (result.isSuccess) {
                flushed++
            } else {
                val err = result.exceptionOrNull()
                if (isAuthOrPermissionError(err)) {
                    val code = extractErrorCode(err)
                    _lastError.value = err?.message?.ifBlank { code } ?: code
                } else {
                    remaining.add(op)
                }
            }
        }
        saveQueue(context, remaining)
        flushed
    }

    /**
     * Reconciles up to [maxGuilds] locally-known guilds against Firestore in a single pass.
     * - Missing guild doc remotely -> remove locally & report in [GuildReconcileResult.dissolvedGuildNames].
     * - Current user missing from remote members -> remove locally & report in [GuildReconcileResult.kickedGuildNames].
     * - Otherwise -> upsert remote guild + members and delete stale local member rows.
     */
    suspend fun reconcileMyGuilds(
        context: Context,
        maxGuilds: Int = MAX_RECONCILE_GUILDS
    ): GuildReconcileResult = withContext(Dispatchers.IO) {
        val myUid = currentUid()?.takeIf { it.isNotBlank() } ?: return@withContext GuildReconcileResult()
        val remote = remoteClient() ?: return@withContext GuildReconcileResult()
        if (isOfflineNow()) return@withContext GuildReconcileResult()
        val dao = db(context)?.guildDao() ?: return@withContext GuildReconcileResult()
        val pendingCreateIds = readQueue(context)
            .filter { it.type == GuildLogic.OP_CREATE }
            .map { it.targetId }
            .toSet()
        val pendingJoinKeys = readQueue(context)
            .filter { it.type == GuildLogic.OP_JOIN }
            .map { it.targetId }
            .toSet()

        val localGuilds = dao.listGuilds().take(maxGuilds)
        val kicked = mutableListOf<String>()
        val dissolved = mutableListOf<String>()
        val kickedIds = mutableSetOf<String>()
        val dissolvedIds = mutableSetOf<String>()
        var updated = 0

        for (localGuild in localGuilds) {
            if (localGuild.guildId in pendingCreateIds) continue
            val guildRes = remote.getGuild(localGuild.guildId)
            if (guildRes.isFailure) continue
            val remoteGuild = guildRes.getOrNull()
            if (remoteGuild == null) {
                dao.deleteMembersForGuild(localGuild.guildId)
                dao.deleteInvitesForGuild(localGuild.guildId)
                dao.deleteGuild(localGuild.guildId)
                dissolved.add(localGuild.name)
                dissolvedIds.add(localGuild.guildId)
                continue
            }
            dao.upsertGuild(remoteGuild)

            val membersRes = remote.listMembers(localGuild.guildId)
            if (membersRes.isFailure) continue
            val remoteMembers = membersRes.getOrNull().orEmpty()
            val remoteUids = remoteMembers.map { it.uid }.toSet()

            if (myUid !in remoteUids && "${localGuild.guildId}:$myUid" !in pendingJoinKeys) {
                dao.deleteMembersForGuild(localGuild.guildId)
                dao.deleteInvitesForGuild(localGuild.guildId)
                dao.deleteGuild(localGuild.guildId)
                kicked.add(remoteGuild.name)
                kickedIds.add(localGuild.guildId)
                continue
            }

            val localMembers = dao.listMembers(localGuild.guildId)
            for (lm in localMembers) {
                if (lm.uid !in remoteUids) {
                    dao.deleteMember(localGuild.guildId, lm.uid)
                }
            }
            if (remoteMembers.isNotEmpty()) {
                dao.upsertMembers(remoteMembers)
            }
            updated++
        }

        GuildReconcileResult(
            kickedGuildNames = kicked,
            dissolvedGuildNames = dissolved,
            kickedGuildIds = kickedIds,
            dissolvedGuildIds = dissolvedIds,
            updatedCount = updated
        )
    }

    private fun encodeGuild(g: GuildEntity, ownerDisplayName: String? = null): String = JSONObject()
        .put("guildId", g.guildId)
        .put("name", g.name)
        .put("ownerUid", g.ownerUid)
        .put("examTarget", g.examTarget)
        .put("classLevel", g.classLevel)
        .put("weeklyGoalMinutes", g.weeklyGoalMinutes)
        .put("createdAt", g.createdAt)
        .put("inviteCode", g.inviteCode)
        .put("lastSyncedAt", g.lastSyncedAt)
        .apply { if (!ownerDisplayName.isNullOrBlank()) put("ownerDisplayName", ownerDisplayName) }
        .toString()

    private fun decodeGuild(o: JSONObject): GuildEntity = GuildEntity(
        guildId = o.optString("guildId"),
        name = o.optString("name", "Guild"),
        ownerUid = o.optString("ownerUid"),
        examTarget = o.optString("examTarget", "JEE"),
        classLevel = o.optString("classLevel", "11"),
        weeklyGoalMinutes = o.optInt("weeklyGoalMinutes", 0),
        createdAt = o.optLong("createdAt", 0L),
        inviteCode = o.optString("inviteCode"),
        lastSyncedAt = o.optLong("lastSyncedAt", 0L)
    )

    private fun encodeMember(m: GuildMemberEntity, joinedViaCode: String? = null): String = JSONObject()
        .put("guildId", m.guildId)
        .put("uid", m.uid)
        .put("displayName", m.displayName)
        .put("joinedAt", m.joinedAt)
        .apply { if (!joinedViaCode.isNullOrBlank()) put("joinedViaCode", joinedViaCode) }
        .toString()

    private fun decodeMember(o: JSONObject): GuildMemberEntity = GuildMemberEntity(
        guildId = o.optString("guildId"),
        uid = o.optString("uid"),
        displayName = o.optString("displayName", "Student"),
        joinedAt = o.optLong("joinedAt", 0L)
    )
}

private class FirestoreGuildRemoteClient(
    private val firestore: FirebaseFirestore
) : GuildRemoteClient {
    private suspend fun <T> awaitTask(block: () -> com.google.android.gms.tasks.Task<T>): T =
        suspendCancellableCoroutine { cont ->
            block()
                .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
        }

    override suspend fun createGuild(
        guild: GuildEntity,
        creatorMember: GuildMemberEntity,
        invite: GuildInviteEntity
    ): Result<Unit> = runCatching {
        val batch = firestore.batch()
        val guildRef = firestore.collection(GuildLogic.COLLECTION_GUILDS).document(guild.guildId)
        batch.set(
            guildRef,
            mapOf(
                "guildId" to guild.guildId,
                "name" to guild.name,
                "ownerUid" to guild.ownerUid,
                "examTarget" to guild.examTarget,
                "classLevel" to guild.classLevel,
                "weeklyGoalMinutes" to guild.weeklyGoalMinutes,
                "createdAt" to guild.createdAt,
                "inviteCode" to guild.inviteCode,
                "lastSyncedAt" to guild.lastSyncedAt
            ),
            SetOptions.merge()
        )
        batch.set(
            guildRef.collection(GuildLogic.SUBCOLLECTION_MEMBERS).document(creatorMember.uid),
            mapOf(
                "guildId" to creatorMember.guildId,
                "uid" to creatorMember.uid,
                "displayName" to creatorMember.displayName,
                "joinedAt" to creatorMember.joinedAt,
                "joinedViaCode" to invite.code
            ),
            SetOptions.merge()
        )
        batch.set(
            firestore.collection(GuildLogic.COLLECTION_GUILD_INVITES).document(invite.code),
            mapOf(
                "code" to invite.code,
                "guildId" to invite.guildId,
                "ownerUid" to invite.ownerUid,
                "createdAt" to invite.createdAt
            ),
            SetOptions.merge()
        )
        awaitTask { batch.commit() }
        Unit
    }

    override suspend fun resolveInvite(code: String): Result<GuildInviteEntity?> = runCatching {
        val snap = awaitTask {
            firestore.collection(GuildLogic.COLLECTION_GUILD_INVITES).document(code).get()
        }
        if (!snap.exists()) return@runCatching null
        GuildInviteEntity(
            code = snap.getString("code") ?: code,
            guildId = snap.getString("guildId") ?: return@runCatching null,
            ownerUid = snap.getString("ownerUid") ?: "",
            createdAt = snap.getLong("createdAt") ?: 0L
        )
    }

    override suspend fun getGuild(guildId: String): Result<GuildEntity?> = runCatching {
        val snap = awaitTask {
            firestore.collection(GuildLogic.COLLECTION_GUILDS).document(guildId).get()
        }
        if (!snap.exists()) return@runCatching null
        GuildEntity(
            guildId = snap.getString("guildId") ?: guildId,
            name = snap.getString("name") ?: "Guild",
            ownerUid = snap.getString("ownerUid") ?: "",
            examTarget = snap.getString("examTarget") ?: "JEE",
            classLevel = snap.getString("classLevel") ?: "11",
            weeklyGoalMinutes = (snap.getLong("weeklyGoalMinutes") ?: 0L).toInt(),
            createdAt = snap.getLong("createdAt") ?: 0L,
            inviteCode = snap.getString("inviteCode") ?: "",
            lastSyncedAt = snap.getLong("lastSyncedAt") ?: 0L
        )
    }

    override suspend fun listMembers(guildId: String): Result<List<GuildMemberEntity>> = runCatching {
        val snap = awaitTask {
            firestore.collection(GuildLogic.COLLECTION_GUILDS)
                .document(guildId)
                .collection(GuildLogic.SUBCOLLECTION_MEMBERS)
                .get()
        }
        snap.documents.mapNotNull { doc ->
            val uid = doc.getString("uid") ?: doc.id
            if (uid.isBlank()) return@mapNotNull null
            GuildMemberEntity(
                guildId = guildId,
                uid = uid,
                displayName = doc.getString("displayName") ?: "Student",
                joinedAt = doc.getLong("joinedAt") ?: 0L
            )
        }
    }

    override suspend fun addMember(member: GuildMemberEntity, joinedViaCode: String?): Result<Unit> = runCatching {
        val payload = buildMap<String, Any> {
            put("guildId", member.guildId)
            put("uid", member.uid)
            put("displayName", member.displayName)
            put("joinedAt", member.joinedAt)
            if (!joinedViaCode.isNullOrBlank()) {
                put("joinedViaCode", joinedViaCode)
            }
        }
        awaitTask {
            firestore.collection(GuildLogic.COLLECTION_GUILDS)
                .document(member.guildId)
                .collection(GuildLogic.SUBCOLLECTION_MEMBERS)
                .document(member.uid)
                .set(payload, SetOptions.merge())
        }
        Unit
    }

    override suspend fun deleteMember(guildId: String, uid: String): Result<Unit> = runCatching {
        awaitTask {
            firestore.collection(GuildLogic.COLLECTION_GUILDS)
                .document(guildId)
                .collection(GuildLogic.SUBCOLLECTION_MEMBERS)
                .document(uid)
                .delete()
        }
        Unit
    }

    override suspend fun deleteGuildBatch(
        guildId: String,
        memberUids: List<String>,
        inviteCode: String
    ): Result<Unit> = runCatching {
        val batch = firestore.batch()
        val guildRef = firestore.collection(GuildLogic.COLLECTION_GUILDS).document(guildId)
        memberUids.forEach { uid ->
            batch.delete(guildRef.collection(GuildLogic.SUBCOLLECTION_MEMBERS).document(uid))
        }
        if (inviteCode.isNotBlank()) {
            batch.delete(firestore.collection(GuildLogic.COLLECTION_GUILD_INVITES).document(inviteCode))
        }
        batch.delete(guildRef)
        awaitTask { batch.commit() }
        Unit
    }

    override suspend fun updateGuild(guildId: String, updates: Map<String, Any>): Result<Unit> = runCatching {
        awaitTask {
            firestore.collection(GuildLogic.COLLECTION_GUILDS)
                .document(guildId)
                .set(updates, SetOptions.merge())
        }
        Unit
    }

    override suspend fun fetchPublicProfiles(uids: List<String>): Result<List<PublicProfileEntity>> = runCatching {
        val results = mutableListOf<PublicProfileEntity>()
        for (uid in uids.distinct().take(GuildLogic.MAX_MEMBERS)) {
            val snap = awaitTask {
                firestore.collection(FriendsLogic.COLLECTION_PUBLIC_PROFILES).document(uid).get()
            }
            if (!snap.exists()) continue
            results.add(
                PublicProfileEntity(
                    uid = snap.getString("uid") ?: uid,
                    displayName = snap.getString("displayName") ?: "Student",
                    inviteCode = snap.getString("inviteCode") ?: "",
                    streak = (snap.getLong("streak") ?: 0L).toInt(),
                    xp = (snap.getLong("xp") ?: 0L).toInt(),
                    focusMinutes = (snap.getLong("focusMinutes") ?: 0L).toInt(),
                    chaptersDone = (snap.getLong("chaptersDone") ?: 0L).toInt(),
                    examTarget = snap.getString("examTarget") ?: "",
                    classLevel = snap.getString("classLevel") ?: "11",
                    lastSyncedAt = snap.getLong("lastSyncedAt") ?: 0L
                )
            )
        }
        results
    }
}
