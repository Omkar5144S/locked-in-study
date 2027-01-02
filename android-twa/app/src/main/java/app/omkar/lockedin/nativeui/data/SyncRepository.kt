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
    val localModifiedAtMs: Long = 0L,
    val pendingQueueSize: Int = 0,
    val signedInEmail: String = "",
    val firebaseAuthUid: String = "",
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
        // Legacy sync bucket name; FirestoreSyncManager maps "focus_goals" -> COLLECTION_FOCUS_GOAL ("focus_goal").
        "focus_goals",
        "session_templates",
        "student_context",
        "bookmarks",
        "lecture_checkpoints",
        "lecture_recordings",
        "peer_pods",
        "pod_memberships",
        "pod_checkins",
        "body_checkins",
        "revision_decks"
    )

    val SYNCED_PREF_EXACT_KEYS: Set<String> = setOf(
        "streakDays",
        "streak_freezes_available",
        "cleanDaysSinceLastFreeze",
        "exam_date_key",
        "exam_label",
        "syllabus_imported_jee_main",
        "syllabus_imported_neet",
        "student_exam_target",
        "user_class_level",
        "user_coaching_batch",
        "show_all_classes",
        "sensei_language",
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
        nowMs: Long = maxOf(local.updatedAtMs, cloud.updatedAtMs),
        localFieldHlcMaps: Map<String, Map<String, String>> = emptyMap(),
        cloudFieldHlcMaps: Map<String, Map<String, String>> = emptyMap(),
        onMergedFieldHlcs: ((bucket: String, id: String, fieldHlcs: Map<String, String>) -> Unit)? = null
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
                if (existing == null) {
                    byId[cloudRec.id] = cloudRec
                    continue
                }
                val hlcMerged = mergeRecordWithFieldLww(
                    bucket = bucket,
                    localRec = existing,
                    cloudRec = cloudRec,
                    externalLocalFieldHlcs = localFieldHlcMaps["$bucket|${existing.id}"].orEmpty(),
                    externalCloudFieldHlcs = cloudFieldHlcMaps["$bucket|${cloudRec.id}"].orEmpty()
                )
                if (hlcMerged != null) {
                    byId[cloudRec.id] = hlcMerged.first
                    onMergedFieldHlcs?.invoke(bucket, cloudRec.id, hlcMerged.second)
                    continue
                }
                val shouldTakeCloud = when {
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

    /**
     * v3.6.6 G3: Performs field-level HLC LWW convergence for two records edited offline
     * on separate devices when either record carries per-field HLC maps or `updatedAtHlc`.
     * Returns `null` for legacy records lacking any HLC metadata so existing LWW stays unchanged.
     */
    internal fun mergeRecordWithFieldLww(
        @Suppress("UNUSED_PARAMETER") bucket: String,
        localRec: SyncEntityRecord,
        cloudRec: SyncEntityRecord,
        externalLocalFieldHlcs: Map<String, String> = emptyMap(),
        externalCloudFieldHlcs: Map<String, String> = emptyMap()
    ): Pair<SyncEntityRecord, Map<String, String>>? {
        val localJson = runCatching { JSONObject(localRec.payloadJson) }.getOrNull() ?: return null
        val cloudJson = runCatching { JSONObject(cloudRec.payloadJson) }.getOrNull() ?: return null

        val localHlcs = linkedMapOf<String, String>().apply {
            putAll(externalLocalFieldHlcs)
            putAll(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.extractFieldHlcs(localJson))
        }
        val cloudHlcs = linkedMapOf<String, String>().apply {
            putAll(externalCloudFieldHlcs)
            putAll(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.extractFieldHlcs(cloudJson))
        }
        val localRawFallback = localJson.optString(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_UPDATED_AT_HLC, "")
        val cloudRawFallback = cloudJson.optString(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_UPDATED_AT_HLC, "")
        val hasAnyHlc = localHlcs.isNotEmpty() || cloudHlcs.isNotEmpty() ||
            app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(localRawFallback) != null ||
            app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(cloudRawFallback) != null
        if (!hasAnyHlc) return null
        // Legacy records paired with HLC-stamped records get a deterministic fallback from updatedAtMs.
        val localFallbackHlc = if (app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(localRawFallback) != null) {
            localRawFallback
        } else if (localRec.updatedAtMs > 0L) {
            app.omkar.lockedin.nativeui.sync.HlcTimestamp(localRec.updatedAtMs, 0, "legacy00").toHlcString()
        } else ""
        val cloudFallbackHlc = if (app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(cloudRawFallback) != null) {
            cloudRawFallback
        } else if (cloudRec.updatedAtMs > 0L) {
            app.omkar.lockedin.nativeui.sync.HlcTimestamp(cloudRec.updatedAtMs, 0, "legacy00").toHlcString()
        } else ""

        // Strip nested metadata map so it isn't compared as a scalar field value.
        val localData = JSONObject(localJson.toString()).apply {
            remove(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_FIELD_HLCS)
        }
        val cloudData = JSONObject(cloudJson.toString()).apply {
            remove(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_FIELD_HLCS)
        }
        val result = app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.mergeJsonObjects(
            localJson = localData,
            localFieldHlcs = localHlcs,
            remoteJson = cloudData,
            remoteFieldHlcs = cloudHlcs,
            fallbackLocalHlc = localFallbackHlc,
            fallbackRemoteHlc = cloudFallbackHlc
        )
        val mergedJson = result.merged
        mergedJson.put(
            app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_FIELD_HLCS,
            app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.encodeFieldHlcs(result.fieldHlcs)
        )
        if (result.winningHlc.isNotBlank()) {
            mergedJson.put(
                app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_UPDATED_AT_HLC,
                result.winningHlc
            )
        }
        val mergedUpdatedAtMs = maxOf(localRec.updatedAtMs, cloudRec.updatedAtMs)
        mergedJson.put("updatedAtMs", mergedUpdatedAtMs)
        return SyncEntityRecord(
            id = localRec.id,
            updatedAtMs = mergedUpdatedAtMs,
            payloadJson = mergedJson.toString()
        ) to result.fieldHlcs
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
 * Facade delegating active cloud sync to [FirestoreSyncManager].
 * Old Google Drive auto-sync path retired in Milestone O (v3.2.3);
 * manual Drive backup remains available in [AccountMigrationManager].
 */
object SyncRepository {

    const val PREFS_NAME = FirestoreSyncManager.PREFS_NAME
    const val DRIVE_SYNC_FILE_NAME = "lockedin_sync.json"
    internal const val PREFS_FOCUS = "lockedin_native_focus"

    val uiState: StateFlow<DriveSyncUiState> get() = FirestoreSyncManager.uiState

    fun prefs(context: Context): SharedPreferences = FirestoreSyncManager.prefs(context)

    fun isAutoSyncEnabled(context: Context): Boolean = FirestoreSyncManager.isAutoSyncEnabled(context)

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) =
        FirestoreSyncManager.setAutoSyncEnabled(context, enabled)

    fun getLastSyncAtMs(context: Context): Long = FirestoreSyncManager.getLastSyncAtMs(context)

    fun refreshUiState(context: Context) = FirestoreSyncManager.refreshUiState(context)

    fun notifyLocalWrite(context: Context, tag: String) =
        FirestoreSyncManager.notifyLocalWrite(context, tag)

    fun onConnectivityRestored(context: Context) =
        FirestoreSyncManager.onConnectivityRestored(context)

    fun clearSyncStateOnSignOut(context: Context) =
        FirestoreSyncManager.clearSyncStateOnSignOut(context)

    suspend fun syncNow(
        context: Context,
        userInitiated: Boolean = true
    ): Result<String> = FirestoreSyncManager.syncNow(context, userInitiated)

    suspend fun forceRedownloadFromCloud(context: Context): Result<String> =
        FirestoreSyncManager.forceRedownloadFromCloud(context)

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

    internal const val MAX_SAFE_PAYLOAD_BYTES = 5L * 1024L * 1024L

    internal fun hasMeaningfulLocalData(payload: SyncPayload): Boolean {
        val ignoredKeys = setOf("streak_state", "focus_goals")
        return payload.data.any { (key, list) -> key !in ignoredKeys && list.isNotEmpty() }
    }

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
        markSyncedFn()
        clearQueueFn()
    }
}
