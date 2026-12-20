package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pure Kotlin representation of a single synced entity row.
 * Uses a JSON map for flexible schema preservation across Room table versions.
 */
data class SyncEntityRecord(
    val id: String,
    val updatedAtMs: Long,
    val payloadJson: String
)

/**
 * Cloud sync payload matching the v1 `lockedin_sync.json` contract.
 */
data class SyncPayload(
    val version: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = exportedAtMs,
    val data: Map<String, List<SyncEntityRecord>> = emptyMap(),
    val prefs: Map<String, Any?> = emptyMap()
)

enum class ConflictResolutionChoice {
    USE_CLOUD,
    USE_LOCAL,
    MERGE
}

data class SyncConflictInfo(
    val localModifiedAtMs: Long,
    val cloudUpdatedAtMs: Long,
    val lastSyncAtMs: Long,
    val cloudPayload: SyncPayload
)

enum class DriveSyncStatusKind {
    NOT_SIGNED_IN,
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE,
    CONFLICT,
    ERROR
}

data class DriveSyncUiState(
    val kind: DriveSyncStatusKind = DriveSyncStatusKind.NOT_SIGNED_IN,
    val autoSyncEnabled: Boolean = true,
    val lastSyncAtMs: Long = 0L,
    val pendingQueueSize: Int = 0,
    val signedInEmail: String = "",
    val message: String = "Not signed in",
    val conflict: SyncConflictInfo? = null,
    val lastPayloadBytes: Long = 0L,
    val queueOverflowed: Boolean = false
)

/**
 * Pure serializer and preference filter for `lockedin_sync.json`.
 */
object SyncSerializer {

    const val SCHEMA_VERSION = 1

    val SYNCED_DATA_KEYS: List<String> = listOf(
        "sessions",
        "pyq_attempts",
        "chapter_stats",
        "chapter_aliases",
        "syllabus_subjects",
        "syllabus_chapters",
        "syllabus_topics",
        "cards",
        "formula_bank",
        "mistakes",
        "streak_state",
        "doubt_threads",
        "doubt_messages",
        "notebook_pages",
        "mock_tests",
        "mock_results",
        "definition_bank",
        "focus_goals",
        "session_templates",
        "student_context",
        "bookmarks",
        "lecture_checkpoints",
        "lecture_recordings",
        "peer_pods",
        "pod_memberships",
        "pod_checkins",
        "revision_decks"
    )

    val SYNCED_PREF_EXACT_KEYS: Set<String> = setOf(
        "streakDays",
        "streak_freezes_available",
        "cleanDaysSinceLastFreeze",
        "exam_date_key",
        "exam_label",
        "syllabus_imported_jee_main",
        "daily_reminder",
        "daily_pyq_enabled",
        "review_reminder_enabled",
        "adaptive_notifications_enabled",
        "daily_digest_enabled",
        "onboarding_completed",
        "onboarding_auth_dismissed",
        "session_templates_json",
        FocusGoalLogic.PREFS_KEY_MINUTES,
        FocusGoalLogic.PREFS_KEY_MODE
    )

    fun isPrefKeySyncable(key: String): Boolean {
        if (key.startsWith("migration_v") && key.endsWith("_done")) return false
        if (key.startsWith("last_session_chip_dismissed_")) return false
        if (key.startsWith("ai_key_")) return false
        if (key.startsWith("ai_mentor_dismissed_")) return false
        if (key == "ai_provider_selected") return false
        if (key == "theme" || key == "locale" || key == "haptics" || key == "sound_effects" || key == "zen_landscape_enabled") {
            return false
        }
        if (key in SYNCED_PREF_EXACT_KEYS) return true
        if (key.startsWith("daily_reminder_")) return true
        return false
    }

    fun filterSyncablePrefs(rawPrefs: Map<String, Any?>): Map<String, Any?> =
        rawPrefs.filterKeys { isPrefKeySyncable(it) }

    fun serialize(payload: SyncPayload): String {
        val root = JSONObject()
        root.put("version", payload.version)
        root.put("exportedAtMs", payload.exportedAtMs)
        root.put("updatedAtMs", payload.updatedAtMs)

        val dataObj = JSONObject()
        for ((bucket, records) in payload.data) {
            val arr = JSONArray()
            for (record in records) {
                val obj = runCatching { JSONObject(record.payloadJson) }.getOrElse { JSONObject() }
                if (!obj.has("id") && record.id.isNotBlank()) obj.put("id", record.id)
                obj.put("updatedAtMs", record.updatedAtMs)
                arr.put(obj)
            }
            dataObj.put(bucket, arr)
        }
        root.put("data", dataObj)

        val prefsObj = JSONObject()
        for ((key, value) in filterSyncablePrefs(payload.prefs)) {
            if (value == null) continue
            prefsObj.put(key, value)
        }
        root.put("prefs", prefsObj)
        return root.toString()
    }

    fun deserialize(json: String): SyncPayload {
        val root = JSONObject(json)
        val version = root.optInt("version", SCHEMA_VERSION)
        val exportedAtMs = root.optLong("exportedAtMs", 0L)
        val updatedAtMs = root.optLong("updatedAtMs", exportedAtMs)

        val dataMap = linkedMapOf<String, List<SyncEntityRecord>>()
        val dataObj = root.optJSONObject("data")
        if (dataObj != null) {
            val keys = dataObj.keys()
            while (keys.hasNext()) {
                val bucket = keys.next()
                val arr = dataObj.optJSONArray(bucket) ?: continue
                val records = ArrayList<SyncEntityRecord>(arr.length())
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = item.optString("id").ifBlank { "${bucket}_$i" }
                    val ts = item.optLong("updatedAtMs", exportedAtMs)
                    records.add(
                        SyncEntityRecord(
                            id = id,
                            updatedAtMs = ts,
                            payloadJson = item.toString()
                        )
                    )
                }
                dataMap[bucket] = records
            }
        }

        val prefsMap = linkedMapOf<String, Any?>()
        val prefsObj = root.optJSONObject("prefs")
        if (prefsObj != null) {
            val keys = prefsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (!isPrefKeySyncable(key)) continue
                val value = prefsObj.get(key)
                if (value != JSONObject.NULL) {
                    prefsMap[key] = value
                }
            }
        }

        return SyncPayload(
            version = version,
            exportedAtMs = exportedAtMs,
            updatedAtMs = updatedAtMs,
            data = dataMap,
            prefs = prefsMap
        )
    }
}

/**
 * Pure conflict detection and merge engine (last-write-wins per entity, max streak).
 */
object SyncConflictResolver {

    fun hasConflict(
        localModifiedAtMs: Long,
        cloudUpdatedAtMs: Long,
        lastSyncAtMs: Long
    ): Boolean = localModifiedAtMs > lastSyncAtMs && cloudUpdatedAtMs > lastSyncAtMs

    fun merge(
        local: SyncPayload,
        cloud: SyncPayload,
        nowMs: Long = maxOf(local.updatedAtMs, cloud.updatedAtMs)
    ): SyncPayload {
        val mergedData = linkedMapOf<String, List<SyncEntityRecord>>()
        val allBuckets = (local.data.keys + cloud.data.keys).toSet()

        for (bucket in allBuckets) {
            val byId = linkedMapOf<String, SyncEntityRecord>()
            for (rec in local.data[bucket].orEmpty()) {
                byId[rec.id] = rec
            }
            for (cloudRec in cloud.data[bucket].orEmpty()) {
                val existing = byId[cloudRec.id]
                val shouldTakeCloud = when {
                    existing == null -> true
                    // N15: Both records lack real updatedAtMs -> compare content hash before choosing.
                    existing.updatedAtMs == 0L && cloudRec.updatedAtMs == 0L -> {
                        existing.payloadJson.hashCode() != cloudRec.payloadJson.hashCode() &&
                            cloud.updatedAtMs >= local.updatedAtMs
                    }
                    else -> cloudRec.updatedAtMs >= existing.updatedAtMs
                }
                if (shouldTakeCloud) {
                    byId[cloudRec.id] = cloudRec
                }
            }
            mergedData[bucket] = byId.values.toList()
        }

        val mergedPrefs = linkedMapOf<String, Any?>()
        val localPrefs = SyncSerializer.filterSyncablePrefs(local.prefs)
        val cloudPrefs = SyncSerializer.filterSyncablePrefs(cloud.prefs)
        val cloudWinsByDefault = cloud.updatedAtMs >= local.updatedAtMs

        if (cloudWinsByDefault) {
            mergedPrefs.putAll(localPrefs)
            mergedPrefs.putAll(cloudPrefs)
        } else {
            mergedPrefs.putAll(cloudPrefs)
            mergedPrefs.putAll(localPrefs)
        }

        // Streak invariant: never lose earned streak days or freezes during merge.
        val localStreak = (localPrefs["streakDays"] as? Number)?.toInt() ?: 0
        val cloudStreak = (cloudPrefs["streakDays"] as? Number)?.toInt() ?: 0
        if (localPrefs.containsKey("streakDays") || cloudPrefs.containsKey("streakDays")) {
            mergedPrefs["streakDays"] = maxOf(localStreak, cloudStreak)
        }

        val localFreezes = (localPrefs["streak_freezes_available"] as? Number)?.toInt() ?: 0
        val cloudFreezes = (cloudPrefs["streak_freezes_available"] as? Number)?.toInt() ?: 0
        if (localPrefs.containsKey("streak_freezes_available") || cloudPrefs.containsKey("streak_freezes_available")) {
            mergedPrefs["streak_freezes_available"] = maxOf(localFreezes, cloudFreezes)
        }

        return SyncPayload(
            version = SyncSerializer.SCHEMA_VERSION,
            exportedAtMs = nowMs,
            updatedAtMs = nowMs,
            data = mergedData,
            prefs = mergedPrefs
        )
    }
}

/**
 * SharedPreferences-backed offline write queue stored under `sync_pending_queue`.
 */
data class PendingSyncWrite(
    val tag: String,
    val createdAtMs: Long
)

object SyncOfflineQueue {

    const val PREF_KEY = "sync_pending_queue"
    const val KEY_QUEUE_OVERFLOW = "sync_queue_overflowed"
    const val MAX_QUEUE_SIZE = 100

    fun enqueueJson(existingJson: String, tag: String, nowMs: Long): String {
        return enqueueJsonWithOverflow(existingJson, tag, nowMs).first
    }

    fun enqueueJsonWithOverflow(existingJson: String, tag: String, nowMs: Long): Pair<String, Boolean> {
        val list = parse(existingJson).toMutableList()
        // Deduplicate identical tags by keeping latest timestamp.
        list.removeAll { it.tag == tag }
        list.add(PendingSyncWrite(tag = tag, createdAtMs = nowMs))
        var overflowed = false
        if (list.size > MAX_QUEUE_SIZE) {
            overflowed = true
            val dropCount = list.size - MAX_QUEUE_SIZE
            repeat(dropCount) { list.removeAt(0) }
        }
        val arr = JSONArray()
        for (item in list) {
            arr.put(JSONObject().put("tag", item.tag).put("createdAtMs", item.createdAtMs))
        }
        return arr.toString() to overflowed
    }

    fun parse(json: String): List<PendingSyncWrite> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        return runCatching {
            val arr = JSONArray(trimmed)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val tag = obj.optString("tag")
                    if (tag.isNotBlank()) {
                        add(PendingSyncWrite(tag = tag, createdAtMs = obj.optLong("createdAtMs", 0L)))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun enqueue(prefs: SharedPreferences, tag: String, nowMs: Long = System.currentTimeMillis()): Int {
        val (updated, overflowed) = enqueueJsonWithOverflow(
            prefs.getString(PREF_KEY, "[]").orEmpty(),
            tag,
            nowMs
        )
        prefs.edit {
            putString(PREF_KEY, updated)
            if (overflowed) putBoolean(KEY_QUEUE_OVERFLOW, true)
        }
        return parse(updated).size
    }

    fun hasOverflowed(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(KEY_QUEUE_OVERFLOW, false)

    fun pendingCount(prefs: SharedPreferences): Int =
        parse(prefs.getString(PREF_KEY, "[]").orEmpty()).size

    fun clear(prefs: SharedPreferences) {
        prefs.edit {
            putString(PREF_KEY, "[]")
            putBoolean(KEY_QUEUE_OVERFLOW, false)
        }
    }

    /**
     * Flushes queued items through [uploader]. Clears the queue only when [uploader] returns true.
     */
    suspend fun flush(
        prefs: SharedPreferences,
        uploader: suspend (List<PendingSyncWrite>) -> Boolean
    ): Int {
        val pending = parse(prefs.getString(PREF_KEY, "[]").orEmpty())
        if (pending.isEmpty()) return 0
        val ok = uploader(pending)
        return if (ok) {
            clear(prefs)
            0
        } else {
            pending.size
        }
    }
}

/**
 * Google Drive `appDataFolder` cloud sync engine (`lockedin_sync.json`).
 * Reuses the existing Google Drive OAuth token managed by [AccountMigrationManager].
 */
object SyncRepository {

    const val PREFS_NAME = "lockedin_drive_sync_v1"
    const val DRIVE_SYNC_FILE_NAME = "lockedin_sync.json"
    internal const val PREFS_FOCUS = "lockedin_native_focus"

    private const val KEY_AUTO_SYNC = "auto_sync_enabled"
    private const val KEY_LAST_SYNC_MS = "last_sync_at_ms"
    private const val KEY_LOCAL_MODIFIED_MS = "local_modified_at_ms"
    private const val KEY_DRIVE_FILE_ID = "drive_sync_file_id"

    private const val DEBOUNCE_MS = 5_000L
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private var debounceJob: Job? = null

    private val _uiState = MutableStateFlow(DriveSyncUiState())
    val uiState: StateFlow<DriveSyncUiState> = _uiState.asStateFlow()

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAutoSyncEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_SYNC, true)

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_AUTO_SYNC, enabled) }
        refreshUiState(context)
        if (enabled && SyncOfflineQueue.pendingCount(prefs(context)) > 0) {
            scheduleDebouncedSync(context)
        }
    }

    fun getLastSyncAtMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_SYNC_MS, 0L)

    fun refreshUiState(context: Context) {
        val ctx = context.applicationContext
        val p = prefs(ctx)
        val email = AccountMigrationManager.getSignedInEmail(ctx).trim()
        val token = AccountMigrationManager.getCachedDriveAccessToken(ctx)
        val lastSync = p.getLong(KEY_LAST_SYNC_MS, 0L)
        val autoSync = p.getBoolean(KEY_AUTO_SYNC, true)
        val pending = SyncOfflineQueue.pendingCount(p)
        val isOnline = !OfflineStateManager.isOffline.value

        val current = _uiState.value
        val (kind, msg) = when {
            email.isBlank() || AccountMigrationManager.isGuestMode(ctx) ->
                DriveSyncStatusKind.NOT_SIGNED_IN to "Not signed in"
            current.conflict != null ->
                DriveSyncStatusKind.CONFLICT to "Conflict detected"
            current.kind == DriveSyncStatusKind.SYNCING ->
                DriveSyncStatusKind.SYNCING to "Syncing..."
            !isOnline ->
                DriveSyncStatusKind.OFFLINE to "Offline"
            token.isBlank() ->
                DriveSyncStatusKind.IDLE to "Authorize Drive to sync"
            lastSync > 0L ->
                DriveSyncStatusKind.SYNCED to "Synced · ${formatRelativeAgo(lastSync)}"
            else ->
                DriveSyncStatusKind.IDLE to "Ready to sync"
        }
        _uiState.value = DriveSyncUiState(
            kind = kind,
            autoSyncEnabled = autoSync,
            lastSyncAtMs = lastSync,
            pendingQueueSize = pending,
            signedInEmail = email,
            message = msg,
            conflict = current.conflict
        )
    }

    /**
     * Called after local mutations (session, attempt, mistake, card, formula, syllabus, streak).
     * Buffers writes in `sync_pending_queue` and debounces Drive upload by 5 seconds.
     */
    fun notifyLocalWrite(context: Context, tag: String) {
        val ctx = context.applicationContext
        val now = System.currentTimeMillis()
        val p = prefs(ctx)
        p.edit { putLong(KEY_LOCAL_MODIFIED_MS, now) }
        SyncOfflineQueue.enqueue(p, tag, now)
        refreshUiState(ctx)
        if (isAutoSyncEnabled(ctx)) {
            scheduleDebouncedSync(ctx)
        }
    }

    fun onConnectivityRestored(context: Context) {
        val ctx = context.applicationContext
        if (SyncOfflineQueue.pendingCount(prefs(ctx)) > 0 && isAutoSyncEnabled(ctx)) {
            scheduleDebouncedSync(ctx, delayMs = 1_000L)
        } else {
            refreshUiState(ctx)
        }
    }

    fun clearSyncStateOnSignOut(context: Context) {
        debounceJob?.cancel()
        debounceJob = null
        val p = prefs(context)
        p.edit {
            remove(KEY_LAST_SYNC_MS)
            remove(KEY_DRIVE_FILE_ID)
            remove(KEY_LOCAL_MODIFIED_MS)
            putString(SyncOfflineQueue.PREF_KEY, "[]")
        }
        _uiState.value = DriveSyncUiState(
            kind = DriveSyncStatusKind.NOT_SIGNED_IN,
            autoSyncEnabled = isAutoSyncEnabled(context),
            message = "Not signed in"
        )
    }

    private fun scheduleDebouncedSync(context: Context, delayMs: Long = DEBOUNCE_MS) {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(delayMs)
            syncNow(context, userInitiated = false)
        }
    }

    suspend fun syncNow(
        context: Context,
        userInitiated: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        val email = AccountMigrationManager.getSignedInEmail(ctx).trim()
        if (email.isBlank() || AccountMigrationManager.isGuestMode(ctx)) {
            refreshUiState(ctx)
            return@withContext Result.failure(IllegalStateException("Not signed in"))
        }
        val token = AccountMigrationManager.getCachedDriveAccessToken(ctx)
        if (token.isBlank()) {
            refreshUiState(ctx)
            return@withContext Result.failure(IllegalStateException("Drive access not authorized"))
        }
        if (OfflineStateManager.isOffline.value) {
            _uiState.value = _uiState.value.copy(
                kind = DriveSyncStatusKind.OFFLINE,
                message = "Offline"
            )
            return@withContext Result.failure(IllegalStateException("Offline — queued for reconnect"))
        }

        syncMutex.withLock {
            _uiState.value = _uiState.value.copy(
                kind = DriveSyncStatusKind.SYNCING,
                message = "Syncing..."
            )
            runCatching {
                val p = prefs(ctx)
                val lastSyncMs = p.getLong(KEY_LAST_SYNC_MS, 0L)
                val localModifiedMs = p.getLong(KEY_LOCAL_MODIFIED_MS, 0L)
                val localPayload = buildLocalPayload(ctx, localModifiedMs.takeIf { it > 0L } ?: System.currentTimeMillis())

                val remoteMeta = findSyncFile(ctx, token)
                if (remoteMeta != null) {
                    val cloudJson = downloadFileContent(ctx, token, remoteMeta.first)
                    val cloudPayload = SyncSerializer.deserialize(cloudJson)

                    val hasLocalData = hasMeaningfulLocalData(localPayload)
                    // N17: first sync with localModifiedMs == 0 AND existing local data must conflict instead of overwriting.
                    val isFirstSyncConflict = localModifiedMs == 0L && hasLocalData && cloudPayload.updatedAtMs > 0L
                    if (isFirstSyncConflict || SyncConflictResolver.hasConflict(localModifiedMs, cloudPayload.updatedAtMs, lastSyncMs)) {
                        _uiState.value = _uiState.value.copy(
                            kind = DriveSyncStatusKind.CONFLICT,
                            message = "Conflict detected",
                            conflict = SyncConflictInfo(
                                localModifiedAtMs = localModifiedMs,
                                cloudUpdatedAtMs = cloudPayload.updatedAtMs,
                                lastSyncAtMs = lastSyncMs,
                                cloudPayload = cloudPayload
                            )
                        )
                        return@runCatching "Conflict detected — choose Use cloud, Use local, or Merge"
                    }

                    if (cloudPayload.updatedAtMs > localModifiedMs && localModifiedMs <= lastSyncMs) {
                        val hadOverflow = SyncOfflineQueue.hasOverflowed(p)
                        applyPayloadToLocalPrefs(ctx, cloudPayload)
                        val now = System.currentTimeMillis()
                        p.edit {
                            putLong(KEY_LAST_SYNC_MS, now)
                            putString(KEY_DRIVE_FILE_ID, remoteMeta.first)
                        }
                        SyncOfflineQueue.clear(p)
                        _uiState.value = _uiState.value.copy(
                            kind = DriveSyncStatusKind.SYNCED,
                            lastSyncAtMs = now,
                            pendingQueueSize = 0,
                            message = if (hadOverflow) {
                                "Synced · some changes may not have synced"
                            } else {
                                "Synced · just now"
                            },
                            conflict = null,
                            queueOverflowed = hadOverflow
                        )
                        return@runCatching "Downloaded latest cloud sync"
                    }
                }

                val hadOverflow = SyncOfflineQueue.hasOverflowed(p)
                val json = SyncSerializer.serialize(localPayload)
                val payloadBytes = json.toByteArray(Charsets.UTF_8).size.toLong()
                // N18: reject oversized payloads before upload to prevent OOM / broken Drive writes.
                if (payloadBytes > MAX_SAFE_PAYLOAD_BYTES) {
                    val mb = String.format(java.util.Locale.US, "%.1f", payloadBytes / (1024.0 * 1024.0))
                    error("Sync payload too large ($mb MB). Limit is 5.0 MB — archive old revision decks or attachments.")
                }
                val uploadedFileId = uploadOrUpdateFile(ctx, token, remoteMeta?.first, json)
                val now = System.currentTimeMillis()
                p.edit {
                    putLong(KEY_LAST_SYNC_MS, now)
                    putLong(KEY_LOCAL_MODIFIED_MS, localPayload.updatedAtMs)
                    putString(KEY_DRIVE_FILE_ID, uploadedFileId)
                }
                SyncOfflineQueue.clear(p)
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.SYNCED,
                    lastSyncAtMs = now,
                    pendingQueueSize = 0,
                    message = if (hadOverflow) {
                        "Synced · some changes may not have synced"
                    } else {
                        "Synced · just now"
                    },
                    conflict = null,
                    lastPayloadBytes = payloadBytes,
                    queueOverflowed = hadOverflow
                )
                "Synced ${payloadBytes / 1024 + 1} KB to Google Drive"
            }.onFailure { err ->
                // N2: Always surface failure in state so UI shows "Sync failed — retry" and never flips to SYNCED.
                val detail = err.message?.takeIf { it.isNotBlank() } ?: "Unknown error"
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.ERROR,
                    message = "Sync failed — retry ($detail)"
                )
                if (!userInitiated) {
                    runCatching { android.util.Log.w("SyncRepository", "Auto-sync failed: $detail") }
                }
            }
        }
    }

    suspend fun resolveConflict(
        context: Context,
        choice: ConflictResolutionChoice
    ): Result<String> = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        val conflict = _uiState.value.conflict
            ?: return@withContext Result.failure(IllegalStateException("No active conflict"))
        val token = AccountMigrationManager.getCachedDriveAccessToken(ctx)
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Drive access not authorized"))
        }

        syncMutex.withLock {
            runCatching {
                val p = prefs(ctx)
                val now = System.currentTimeMillis()
                val localPayload = buildLocalPayload(ctx, conflict.localModifiedAtMs.takeIf { it > 0L } ?: now)
                val chosen = when (choice) {
                    ConflictResolutionChoice.USE_CLOUD -> conflict.cloudPayload
                    ConflictResolutionChoice.USE_LOCAL -> localPayload
                    ConflictResolutionChoice.MERGE -> SyncConflictResolver.merge(localPayload, conflict.cloudPayload, now)
                }
                applyPayloadToLocalPrefs(ctx, chosen)
                if (choice != ConflictResolutionChoice.USE_CLOUD) {
                    val existingId = p.getString(KEY_DRIVE_FILE_ID, null) ?: findSyncFile(ctx, token)?.first
                    val fileId = uploadOrUpdateFile(ctx, token, existingId, SyncSerializer.serialize(chosen))
                    p.edit { putString(KEY_DRIVE_FILE_ID, fileId) }
                }
                p.edit {
                    putLong(KEY_LAST_SYNC_MS, now)
                    putLong(KEY_LOCAL_MODIFIED_MS, now)
                }
                SyncOfflineQueue.clear(p)
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.SYNCED,
                    lastSyncAtMs = now,
                    pendingQueueSize = 0,
                    message = "Synced · just now",
                    conflict = null
                )
                "Conflict resolved (${choice.name.lowercase().replace('_', ' ')})"
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.ERROR,
                    message = "Sync failed — retry (${err.message ?: "Unknown error"})"
                )
            }
        }
    }

    suspend fun forceRedownloadFromCloud(context: Context): Result<String> = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        val token = AccountMigrationManager.getCachedDriveAccessToken(ctx)
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Drive access not authorized"))
        }
        syncMutex.withLock {
            _uiState.value = _uiState.value.copy(
                kind = DriveSyncStatusKind.SYNCING,
                message = "Syncing..."
            )
            runCatching {
                val remoteMeta = findSyncFile(ctx, token)
                    ?: error("No lockedin_sync.json found in Drive appDataFolder.")
                val cloudJson = downloadFileContent(ctx, token, remoteMeta.first)
                val cloudPayload = SyncSerializer.deserialize(cloudJson)
                applyPayloadToLocalPrefs(ctx, cloudPayload, replaceRoom = true)
                val now = System.currentTimeMillis()
                prefs(ctx).edit {
                    putLong(KEY_LAST_SYNC_MS, now)
                    putLong(KEY_LOCAL_MODIFIED_MS, cloudPayload.updatedAtMs)
                    putString(KEY_DRIVE_FILE_ID, remoteMeta.first)
                }
                SyncOfflineQueue.clear(prefs(ctx))
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.SYNCED,
                    lastSyncAtMs = now,
                    pendingQueueSize = 0,
                    message = "Synced · just now",
                    conflict = null
                )
                "Restored from cloud (${cloudJson.length / 1024 + 1} KB)"
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.ERROR,
                    message = err.message ?: "Download failed"
                )
            }
        }
    }

    fun formatRelativeAgo(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return "never"
        val deltaSec = ((nowMs - timestampMs) / 1000L).coerceAtLeast(0L)
        return when {
            deltaSec < 60L -> "just now"
            deltaSec < 3600L -> "${deltaSec / 60L} min ago"
            deltaSec < 86_400L -> "${deltaSec / 3600L}h ago"
            else -> "${deltaSec / 86_400L}d ago"
        }
    }

    private suspend fun buildLocalPayload(context: Context, updatedAtMs: Long): SyncPayload {
        val focusPrefs = context.getSharedPreferences(PREFS_FOCUS, Context.MODE_PRIVATE)
        val filteredPrefs = SyncSerializer.filterSyncablePrefs(focusPrefs.all)
        val streakDays = StreakStateProvider.load(context).current
        val mergedPrefs = filteredPrefs.toMutableMap()
        mergedPrefs["streakDays"] = streakDays

        val streakRecord = SyncEntityRecord(
            id = "streak_singleton",
            updatedAtMs = updatedAtMs,
            payloadJson = JSONObject()
                .put("id", "streak_singleton")
                .put("streakDays", streakDays)
                .put("updatedAtMs", updatedAtMs)
                .toString()
        )
        val data = linkedMapOf<String, List<SyncEntityRecord>>(
            "streak_state" to listOf(streakRecord)
        )
        // N2: Never swallow Room export failures — abort upload rather than overwriting cloud with near-empty JSON.
        data.putAll(SyncRoomBridge.exportAll(context, fallbackUpdatedAtMs = updatedAtMs))
        return SyncPayload(
            version = SyncSerializer.SCHEMA_VERSION,
            exportedAtMs = System.currentTimeMillis(),
            updatedAtMs = updatedAtMs,
            data = data,
            prefs = mergedPrefs
        )
    }

    internal const val MAX_SAFE_PAYLOAD_BYTES = 5L * 1024L * 1024L

    internal fun hasMeaningfulLocalData(payload: SyncPayload): Boolean {
        val ignoredKeys = setOf("streak_state", "focus_goals")
        return payload.data.any { (key, list) -> key !in ignoredKeys && list.isNotEmpty() }
    }

    /**
     * N2 testable pipeline helper: ensures exceptions from [exportFn] or [applyFn] propagate
     * without uploading, flipping state to SYNCED, or clearing the offline queue.
     */
    internal suspend fun runPropagatingSyncStep(
        exportFn: suspend () -> SyncPayload,
        uploadFn: suspend (SyncPayload) -> Unit,
        applyFn: suspend (SyncPayload) -> Unit,
        markSyncedFn: () -> Unit,
        clearQueueFn: () -> Unit
    ): Result<Unit> = runCatching {
        val payload = exportFn()
        applyFn(payload)
        uploadFn(payload)
        clearQueueFn()
        markSyncedFn()
    }

    private suspend fun applyPayloadToLocalPrefs(
        context: Context,
        payload: SyncPayload,
        replaceRoom: Boolean = false
    ) {
        // N2: Apply Room FIRST and propagate failures before touching prefs or marking synced.
        SyncRoomBridge.applyAll(context, payload, replace = replaceRoom)
        val focusPrefs = context.getSharedPreferences(PREFS_FOCUS, Context.MODE_PRIVATE)
        focusPrefs.edit {
            for ((key, value) in SyncSerializer.filterSyncablePrefs(payload.prefs)) {
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Double -> putFloat(key, value.toFloat())
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                }
            }
        }
    }

    private fun findSyncFile(context: Context, token: String): Pair<String, Long>? {
        val listUrl =
            "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder" +
                "&q=name%3D%27$DRIVE_SYNC_FILE_NAME%27" +
                "&fields=files(id,modifiedTime)&orderBy=modifiedTime%20desc&pageSize=1"
        val conn = (URL(listUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = CONNECT_TIMEOUT_MS
        }
        return try {
            val code = conn.responseCode
            if (code == 401) {
                AccountMigrationManager.clearDriveAccessToken(context)
                error("Re-authorize Google Drive (HTTP 401).")
            }
            if (code !in 200..299) error("Drive list failed (HTTP $code)")
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val files = json.optJSONArray("files") ?: return null
            if (files.length() == 0) return null
            val first = files.optJSONObject(0) ?: return null
            val id = first.optString("id").ifBlank { return null }
            id to System.currentTimeMillis()
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFileContent(context: Context, token: String, fileId: String): String {
        val conn = (URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
        }
        return try {
            val code = conn.responseCode
            if (code == 401) {
                AccountMigrationManager.clearDriveAccessToken(context)
                error("Re-authorize Google Drive (HTTP 401).")
            }
            if (code !in 200..299) error("Drive download failed (HTTP $code)")
            conn.inputStream.bufferedReader().readText()
        } finally {
            conn.disconnect()
        }
    }

    private fun uploadOrUpdateFile(
        context: Context,
        token: String,
        existingFileId: String?,
        contentJson: String
    ): String {
        val boundary = "lockedin_sync_${System.currentTimeMillis()}"
        val metadata = JSONObject().apply {
            put("name", DRIVE_SYNC_FILE_NAME)
            if (existingFileId == null) {
                put("parents", JSONArray(listOf("appDataFolder")))
            }
        }.toString()

        val bytes = contentJson.toByteArray(Charsets.UTF_8)
        val body = ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n".toByteArray())
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray())
            write(bytes)
            write("\r\n--$boundary--\r\n".toByteArray())
        }.toByteArray()

        val url = if (existingFileId != null) {
            "https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=multipart"
        } else {
            "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = if (existingFileId != null) "PATCH" else "POST"
            doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
        }
        return try {
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            if (code == 401) {
                AccountMigrationManager.clearDriveAccessToken(context)
                error("Re-authorize Google Drive (HTTP 401).")
            }
            if (code !in 200..299) error("Drive upload failed (HTTP $code)")
            val resp = JSONObject(conn.inputStream.bufferedReader().readText())
            resp.optString("id").ifBlank { existingFileId.orEmpty() }
        } finally {
            conn.disconnect()
        }
    }
}
