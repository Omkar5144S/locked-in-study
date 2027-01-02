package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.memoryCacheSettings
import com.google.firebase.firestore.SetOptions
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Pure Firestore document codec for round-trip serialization across all synced collections.
 */
object FirestoreDocCodec {

    const val COLLECTION_PREFS = "prefs"
    const val COLLECTION_FOCUS_GOAL = "focus_goal"
    const val COLLECTION_DECKS = "decks"
    const val COLLECTION_ECONOMY = "economy"
    const val DOC_PREFS_SINGLETON = "settings"
    const val DOC_FOCUS_GOAL_SINGLETON = "default"
    const val DOC_STREAK_SINGLETON = "current"
    const val DOC_ECONOMY_SINGLETON = "state"

    val COLLECTIONS: List<String> = listOf(
        "sessions",
        "session_retros",
        "cards",
        "student_context",
        "lecture_checkpoints",
        "pyq_attempts",
        "chapter_stats",
        "chapter_aliases",
        "syllabus_subjects",
        "syllabus_chapters",
        "syllabus_topics",
        "formula_bank",
        "mistakes",
        "doubt_threads",
        "doubt_messages",
        "mock_tests",
        "mock_results",
        "definition_bank",
        "focus_goal",
        "session_templates",
        "notebook_pages",
        "bookmarks",
        "lecture_recordings",
        "peer_pods",
        "pod_memberships",
        "pod_checkins",
        "body_checkins",
        "decks",
        "prefs",
        "economy"
    )

    const val MAX_DOC_BYTES = 800 * 1024
    const val SPLIT_DOC_SUFFIX = "__p"
    const val FIELD_SPLIT = "split"
    const val FIELD_PART_INDEX = "partIndex"
    const val FIELD_PART_COUNT = "partCount"
    const val FIELD_BASE_ID = "baseId"
    const val FIELD_PART_CHUNK = "payloadChunk"
    /** H-06: Server-authoritative timestamp field (additive; legacy `updatedAtMs` kept for compat). */
    const val FIELD_UPDATED_AT_SERVER = "updatedAtServer"

    data class DocWrite(val docId: String, val data: Map<String, Any?>, val overwrite: Boolean = false)

    fun estimateDocBytes(map: Map<String, Any?>): Int =
        JSONObject(map).toString().toByteArray(Charsets.UTF_8).size

    /** Splits text into chunks that fit the UTF-8 byte budget without breaking surrogate pairs. */
    fun chunkUtf8(text: String, maxBytes: Int): List<String> {
        val limit = maxBytes.coerceAtLeast(256)
        val chunks = mutableListOf<String>()
        val sb = StringBuilder()
        var bytes = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val charCount = Character.charCount(cp)
            val cpBytes = when {
                cp <= 0x7F -> 1
                cp <= 0x7FF -> 2
                cp <= 0xFFFF -> 3
                else -> 4
            }
            if (bytes + cpBytes > limit && sb.isNotEmpty()) {
                chunks.add(sb.toString())
                sb.setLength(0)
                bytes = 0
            }
            sb.appendCodePoint(cp)
            bytes += cpBytes
            i += charCount
        }
        if (sb.isNotEmpty()) chunks.add(sb.toString())
        if (chunks.isEmpty()) chunks.add("")
        return chunks
    }

    /**
     * T3: Plans Firestore writes for one record, splitting oversized documents (e.g. large
     * base64 GZIP revision decks) into `{id}__p{i}` chunk docs below the 1 MiB document limit.
     */
    fun recordToWrites(record: SyncEntityRecord, maxBytes: Int = MAX_DOC_BYTES): List<DocWrite> {
        val safeId = record.id.replace("/", "_").ifBlank { "doc" }
        val map = recordToMap(record)
        if (estimateDocBytes(map) <= maxBytes) {
            return listOf(DocWrite(safeId, map + (FIELD_SPLIT to false)))
        }
        // JSON escaping of quotes/backslashes can double the serialized chunk size; budget for 2x.
        val chunkBudget = ((maxBytes - 2048) / 2).coerceAtLeast(256)
        val chunks = chunkUtf8(record.payloadJson, chunkBudget)
        val count = chunks.size
        val writes = mutableListOf<DocWrite>()
        writes.add(
            DocWrite(
                docId = safeId,
                data = linkedMapOf(
                    "id" to record.id,
                    "updatedAtMs" to record.updatedAtMs,
                    FIELD_SPLIT to true,
                    FIELD_PART_COUNT to count
                ),
                overwrite = true
            )
        )
        chunks.forEachIndexed { idx, chunk ->
            writes.add(
                DocWrite(
                    docId = "$safeId$SPLIT_DOC_SUFFIX$idx",
                    data = linkedMapOf(
                        "id" to record.id,
                        "updatedAtMs" to record.updatedAtMs,
                        FIELD_SPLIT to true,
                        FIELD_BASE_ID to safeId,
                        FIELD_PART_INDEX to idx,
                        FIELD_PART_COUNT to count,
                        FIELD_PART_CHUNK to chunk
                    ),
                    overwrite = true
                )
            )
        }
        return writes
    }

    /** Returns stale `{safeId}__p{i}` part doc ids when a split deck shrinks. */
    fun stalePartDocIds(safeId: String, previousPartCount: Int, newPartCount: Int): List<String> =
        if (previousPartCount > newPartCount) {
            (newPartCount until previousPartCount).map { "$safeId$SPLIT_DOC_SUFFIX$it" }
        } else {
            emptyList()
        }

    /** T3: Reassembles split chunk docs back into a single record; ignores stale/incomplete parts. */
    fun assembleRecords(docs: List<Pair<String, Map<String, Any?>>>): List<SyncEntityRecord> {
        val splitBases = linkedMapOf<String, Map<String, Any?>>()
        val partsByBase = linkedMapOf<String, MutableList<Pair<String, Map<String, Any?>>>>()
        val plain = mutableListOf<Pair<String, Map<String, Any?>>>()
        for ((docId, data) in docs) {
            val isSplit = data[FIELD_SPLIT] == true
            val partIdx = (data[FIELD_PART_INDEX] as? Number)?.toInt()
            if (isSplit && partIdx != null) {
                val baseId = data[FIELD_BASE_ID] as? String ?: docId.substringBeforeLast(SPLIT_DOC_SUFFIX)
                partsByBase.getOrPut(baseId) { mutableListOf() }.add(docId to data)
            } else if (isSplit) {
                splitBases[docId] = data
            } else {
                plain.add(docId to data)
            }
        }
        val result = mutableListOf<SyncEntityRecord>()
        val plainDocIds = plain.map { it.first }.toSet()
        for ((docId, data) in plain) result.add(mapToRecord(docId, data))
        for ((baseId, baseDoc) in splitBases) {
            if (baseId in plainDocIds) continue
            val count = (baseDoc[FIELD_PART_COUNT] as? Number)?.toInt() ?: continue
            if (count <= 0) continue
            val parts = partsByBase[baseId] ?: continue
            if (parts.size != count) continue
            val ordered = parts.sortedBy { (it.second[FIELD_PART_INDEX] as Number).toInt() }
            val indexes = ordered.map { (it.second[FIELD_PART_INDEX] as Number).toInt() }
            if (indexes != (0 until count).toList()) continue
            val joined = StringBuilder()
            var ok = true
            for ((_, part) in ordered) {
                val chunk = part[FIELD_PART_CHUNK] as? String
                if (chunk == null) {
                    ok = false
                    break
                }
                joined.append(chunk)
            }
            if (!ok) continue
            val updatedAtMs = (baseDoc["updatedAtMs"] as? Number)?.toLong() ?: 0L
            val id = (baseDoc["id"] as? String)?.takeIf { it.isNotBlank() } ?: baseId
            result.add(SyncEntityRecord(id = id, updatedAtMs = updatedAtMs, payloadJson = joined.toString()))
        }
        return result
    }

    /** Maps legacy Drive bucket names to Firestore subcollection names. */
    fun bucketToCollection(bucket: String): String = when (bucket) {
        "focus_goals" -> COLLECTION_FOCUS_GOAL
        "revision_decks" -> COLLECTION_DECKS
        else -> bucket
    }

    /** Maps Firestore subcollection names back to SyncRoomBridge bucket names. */
    fun collectionToBucket(collection: String): String = when (collection) {
        COLLECTION_FOCUS_GOAL -> "focus_goals"
        COLLECTION_DECKS -> "revision_decks"
        else -> collection
    }

    fun recordToMap(record: SyncEntityRecord): Map<String, Any?> {
        val out = linkedMapOf<String, Any?>()
        out["id"] = record.id
        out["updatedAtMs"] = record.updatedAtMs
        out["payloadJson"] = record.payloadJson
        runCatching {
            val json = JSONObject(record.payloadJson)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key == "updatedAtMs" || key == "payloadJson") continue
                val value = json.get(key)
                if (value != JSONObject.NULL) {
                    out[key] = jsonToFirestoreValue(value)
                }
            }
        }
        return out
    }

    fun mapToRecord(docId: String, data: Map<String, Any?>): SyncEntityRecord {
        val updatedAtMs = (data["updatedAtMs"] as? Number)?.toLong() ?: 0L
        val rawPayload = data["payloadJson"] as? String
        val payloadJson = if (!rawPayload.isNullOrBlank()) {
            rawPayload
        } else {
            val json = JSONObject()
            for ((k, v) in data) {
                if (v != null) json.put(k, firestoreValueToJson(v))
            }
            if (!json.has("id")) json.put("id", docId)
            json.put("updatedAtMs", updatedAtMs)
            json.toString()
        }
        val id = (data["id"] as? String)?.takeIf { it.isNotBlank() } ?: docId
        return SyncEntityRecord(id = id, updatedAtMs = updatedAtMs, payloadJson = payloadJson)
    }

    private fun jsonToFirestoreValue(value: Any?): Any? = when (value) {
        is JSONObject -> {
            val map = linkedMapOf<String, Any?>()
            val keys = value.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = value.get(k)
                if (v != JSONObject.NULL) map[k] = jsonToFirestoreValue(v)
            }
            map
        }
        is JSONArray -> buildList {
            for (i in 0 until value.length()) {
                val v = value.get(i)
                if (v != JSONObject.NULL) add(jsonToFirestoreValue(v))
            }
        }
        else -> value
    }

    private fun firestoreValueToJson(value: Any?): Any? = when (value) {
        is Map<*, *> -> JSONObject().apply {
            for ((k, v) in value) {
                if (k != null && v != null) put(k.toString(), firestoreValueToJson(v))
            }
        }
        is List<*> -> JSONArray().apply {
            for (item in value) {
                if (item != null) put(firestoreValueToJson(item))
            }
        }
        else -> value
    }
}

enum class FirestoreSyncAction {
    PUSH_LOCAL,
    PULL_CLOUD,
    KEEP_LOCAL
}

/**
 * Pure delta-filter and deck-read helpers for Firestore sync (JVM-testable).
 */
object FirestoreDeltaFilter {
    const val PREF_COL_SYNC_PREFIX = "col_last_sync_"
    const val PREF_COL_SERVER_SYNC_PREFIX = "col_last_server_sync_"
    const val PREF_COL_SCHEMA_PREFIX = "col_schema_version_"
    /** Schema version 1 confirms every doc in a collection carries updatedAtMs > 0. */
    const val SCHEMA_VERSION_UPDATED_AT = 1

    fun collectionLastSyncKey(collection: String): String = "$PREF_COL_SYNC_PREFIX$collection"

    fun collectionLastServerSyncKey(collection: String): String = "$PREF_COL_SERVER_SYNC_PREFIX$collection"

    fun collectionSchemaVersionKey(collection: String): String = "$PREF_COL_SCHEMA_PREFIX$collection"

    /** Extracts epoch millis from a Firestore `updatedAtServer` field (Timestamp, Date, or Number). */
    fun extractServerTimestampMs(raw: Any?): Long = when (raw) {
        is Timestamp -> raw.toDate().time
        is Date -> raw.time
        is Number -> raw.toLong()
        else -> 0L
    }

    /**
     * H-06: Unions and deduplicates results from the dual delta query
     * (`updatedAtServer > lastServerCursor` and `updatedAtMs > lastClientCursor`).
     * When a doc appears in both, the server-timestamped copy wins; otherwise higher timestamp wins.
     */
    fun dualQueryDedup(
        serverDocs: List<Pair<String, Map<String, Any?>>>,
        clientDocs: List<Pair<String, Map<String, Any?>>>
    ): List<Pair<String, Map<String, Any?>>> {
        val byId = linkedMapOf<String, Map<String, Any?>>()
        fun mergeDoc(docId: String, candidate: Map<String, Any?>) {
            val existing = byId[docId]
            if (existing == null) {
                byId[docId] = candidate
                return
            }
            val cServer = extractServerTimestampMs(candidate[FirestoreDocCodec.FIELD_UPDATED_AT_SERVER])
            val eServer = extractServerTimestampMs(existing[FirestoreDocCodec.FIELD_UPDATED_AT_SERVER])
            val replace = when {
                cServer > 0L && eServer == 0L -> true
                cServer == 0L && eServer > 0L -> false
                cServer > 0L && eServer > 0L -> cServer >= eServer
                else -> {
                    val cClient = (candidate["updatedAtMs"] as? Number)?.toLong() ?: 0L
                    val eClient = (existing["updatedAtMs"] as? Number)?.toLong() ?: 0L
                    cClient >= eClient
                }
            }
            if (replace) byId[docId] = candidate
        }
        for ((docId, data) in serverDocs) mergeDoc(docId, data)
        for ((docId, data) in clientDocs) mergeDoc(docId, data)
        return byId.entries.map { it.key to it.value }
    }

    /**
     * H-06: Clock-skew-safe download check. Prefers server timestamp when present;
     * falls back to client `updatedAtMs` only for legacy docs lacking `updatedAtServer`.
     */
    fun shouldDownloadWithServerCursor(
        docServerMs: Long,
        docClientMs: Long,
        lastServerCursorMs: Long,
        lastClientCursorMs: Long
    ): Boolean = when {
        lastServerCursorMs <= 0L && lastClientCursorMs <= 0L -> true
        docServerMs > 0L -> lastServerCursorMs <= 0L || docServerMs > lastServerCursorMs
        else -> lastClientCursorMs <= 0L || docClientMs > lastClientCursorMs
    }

    /**
     * Effective delta cursor for a collection.
     * Forces a full pull (0L) when forceFull is requested or before schema_version confirms
     * every document in the collection has a valid updatedAtMs field.
     */
    fun effectiveCursorMs(
        storedCursorMs: Long,
        storedSchemaVersion: Int,
        forceFull: Boolean = false
    ): Long = if (forceFull || storedSchemaVersion < SCHEMA_VERSION_UPDATED_AT) 0L else storedCursorMs.coerceAtLeast(0L)

    /** Returns true if any fetched document lacks a numeric updatedAtMs > 0. */
    fun hasMissingUpdatedAtMs(docs: List<Pair<String, Map<String, Any?>>>): Boolean =
        docs.any { (_, data) ->
            val raw = data["updatedAtMs"]
            raw !is Number || raw.toLong() <= 0L
        }

    /**
     * Computes the next per-collection schema version after a pull.
     * Only promotes to SCHEMA_VERSION_UPDATED_AT when all observed docs have updatedAtMs > 0.
     */
    fun nextSchemaVersion(allDocsHaveUpdatedAtMs: Boolean): Int =
        if (allDocsHaveUpdatedAtMs) SCHEMA_VERSION_UPDATED_AT else 0

    /** First sync (lastSyncedAtMs <= 0) pulls all docs; steady-state pulls only updatedAtMs > lastSyncedAtMs. */
    fun shouldDownload(docUpdatedAtMs: Long, lastSyncedAtMs: Long): Boolean =
        lastSyncedAtMs <= 0L || docUpdatedAtMs > lastSyncedAtMs

    /**
     * v3.5.35 G2 (SyncCursorEntity invariant): NEVER advance a collection's pull cursor
     * solely because a single-record online write succeeded. Only advance after a delta
     * query (`updatedAtServer > cursor`) finishes cleanly and merges all returned snapshots.
     */
    fun resolveCollectionPullCursor(
        existingCursorMs: Long,
        deltaQueryMergedMaxServerMs: Long,
        deltaPullCompletedAndMerged: Boolean
    ): Long {
        if (!deltaPullCompletedAndMerged) return existingCursorMs
        if (deltaQueryMergedMaxServerMs <= 0L) return existingCursorMs
        return maxOf(existingCursorMs, deltaQueryMergedMaxServerMs)
    }

    /**
     * Filters candidate collection pull cursors strictly to collections whose delta pull
     * completed cleanly and merged into local storage (never push-only collections).
     */
    fun filterPullCursorsForMergedCollections(
        candidateCursors: Map<String, Long>,
        mergedCollections: Set<String>
    ): Map<String, Long> = candidateCursors.filter { (col, ts) ->
        ts > 0L && col in mergedCollections
    }

    /** Max updatedAtMs observed in a downloaded cloud payload (0 if empty). */
    fun maxCloudUpdatedAtMs(
        recordsByBucket: Map<String, List<SyncEntityRecord>>,
        prefsUpdatedAtMs: Long = 0L
    ): Long {
        var maxTs = prefsUpdatedAtMs.coerceAtLeast(0L)
        for (list in recordsByBucket.values) {
            for (rec in list) {
                if (rec.updatedAtMs > maxTs) maxTs = rec.updatedAtMs
            }
        }
        return maxTs
    }

    /** Single-pass map from deck docId -> previous split partCount (replaces N+1 per-deck .get()). */
    fun buildDeckPartCountMap(docs: List<Pair<String, Map<String, Any?>>>): Map<String, Int> {
        val out = hashMapOf<String, Int>()
        for ((docId, data) in docs) {
            val count = (data[FirestoreDocCodec.FIELD_PART_COUNT] as? Number)?.toInt() ?: 0
            if (count > 0 && data[FirestoreDocCodec.FIELD_PART_INDEX] == null) {
                out[docId] = count
            }
        }
        return out
    }
}

/**
 * Pure conflict resolution engine for Firestore LWW sync.
 */
object FirestoreConflictEngine {

    const val MAX_BATCH_OPS = 500

    fun resolveRecord(
        collection: String,
        local: SyncEntityRecord?,
        cloud: SyncEntityRecord?
    ): Pair<FirestoreSyncAction, SyncEntityRecord?> =
        resolveRecordWithServerCursor(collection, local, cloud, localServerMs = 0L, cloudServerMs = 0L)

    /**
     * H-06: Server-timestamp-aware LWW resolution.
     * - If both have server timestamps: higher server timestamp wins (immune to client clock skew).
     * - If only one has a server timestamp: server-timestamped doc wins (legacy docs treated as older floor).
     * - If neither has a server timestamp: falls back to client `updatedAtMs` LWW.
     */
    fun resolveRecordWithServerCursor(
        collection: String,
        local: SyncEntityRecord?,
        cloud: SyncEntityRecord?,
        localServerMs: Long,
        cloudServerMs: Long
    ): Pair<FirestoreSyncAction, SyncEntityRecord?> {
        if (local == null && cloud == null) return FirestoreSyncAction.KEEP_LOCAL to null
        if (local != null && cloud == null) return FirestoreSyncAction.PUSH_LOCAL to local
        if (local == null && cloud != null) return FirestoreSyncAction.PULL_CLOUD to cloud
        val l = local!!
        val c = cloud!!
        return when {
            localServerMs > 0L && cloudServerMs > 0L -> when {
                localServerMs > cloudServerMs -> FirestoreSyncAction.PUSH_LOCAL to l
                cloudServerMs > localServerMs -> FirestoreSyncAction.PULL_CLOUD to c
                else -> FirestoreSyncAction.KEEP_LOCAL to l
            }
            cloudServerMs > 0L && localServerMs <= 0L -> FirestoreSyncAction.PULL_CLOUD to c
            localServerMs > 0L && cloudServerMs <= 0L -> FirestoreSyncAction.PUSH_LOCAL to l
            l.updatedAtMs > c.updatedAtMs -> FirestoreSyncAction.PUSH_LOCAL to l
            c.updatedAtMs > l.updatedAtMs -> FirestoreSyncAction.PULL_CLOUD to c
            else -> FirestoreSyncAction.KEEP_LOCAL to l
        }
    }

    /**
     * Hotfix Rec #1: Dirty-aware LWW conflict resolution preventing offline local edits
     * from being silently overwritten by older server-timestamped cloud docs.
     * - Brand-new local record (no cloud doc) -> PUSH_LOCAL.
     * - Brand-new cloud record (no local doc) -> PULL_CLOUD.
     * - Both present:
     *   * `localIsDirty = local.updatedAtMs > 0L && local.updatedAtMs > localLastSyncedServerMs`.
     *   * If `localIsDirty` -> PUSH_LOCAL (unsynced local edit survives regardless of cloudServerMs).
     *   * Else if `cloudServerMs > 0L` -> PULL_CLOUD when `cloudServerMs > localLastSyncedServerMs`,
     *     otherwise KEEP_LOCAL.
     *   * Else -> fall back to [resolveRecordWithServerCursor].
     */
    fun resolveRecordDirtyAware(
        collection: String,
        local: SyncEntityRecord?,
        cloud: SyncEntityRecord?,
        localLastSyncedServerMs: Long,
        cloudServerMs: Long
    ): Pair<FirestoreSyncAction, SyncEntityRecord?> {
        if (local == null && cloud == null) return FirestoreSyncAction.KEEP_LOCAL to null
        if (local != null && cloud == null) return FirestoreSyncAction.PUSH_LOCAL to local
        if (local == null && cloud != null) return FirestoreSyncAction.PULL_CLOUD to cloud
        val l = local!!
        val c = cloud!!
        val localIsDirty = l.updatedAtMs > 0L && l.updatedAtMs > localLastSyncedServerMs
        if (localIsDirty) return FirestoreSyncAction.PUSH_LOCAL to l
        if (cloudServerMs > 0L) {
            return if (localLastSyncedServerMs <= 0L || cloudServerMs > localLastSyncedServerMs) {
                FirestoreSyncAction.PULL_CLOUD to c
            } else {
                FirestoreSyncAction.KEEP_LOCAL to l
            }
        }
        return resolveRecordWithServerCursor(collection, l, c, localLastSyncedServerMs, cloudServerMs)
    }

    /**
     * Hotfix 5a.5.5 (Rec #2): Filters a cloud payload down to only the records in [toPull]
     * so `SyncConflictResolver.merge` never re-touches or overwrites `PUSH_LOCAL` dirty edits.
     */
    fun buildPullOnlyPayload(
        cloudPayload: SyncPayload,
        toPull: Map<String, List<SyncEntityRecord>>
    ): SyncPayload = cloudPayload.copy(data = toPull)

    fun mergeStreakRecord(local: SyncEntityRecord, cloud: SyncEntityRecord): SyncEntityRecord {
        val localJson = runCatching { JSONObject(local.payloadJson) }.getOrElse { JSONObject() }
        val cloudJson = runCatching { JSONObject(cloud.payloadJson) }.getOrElse { JSONObject() }
        val merged = JSONObject(localJson.toString())
        val streakKeys = listOf("streakDays", "currentStreak", "longestStreak", "streak_freezes_available", "cleanDaysSinceLastFreeze")
        for (key in streakKeys) {
            val lVal = localJson.optInt(key, 0)
            val cVal = cloudJson.optInt(key, 0)
            if (localJson.has(key) || cloudJson.has(key)) {
                merged.put(key, maxOf(lVal, cVal))
            }
        }
        val ts = maxOf(local.updatedAtMs, cloud.updatedAtMs)
        merged.put("updatedAtMs", ts)
        if (!merged.has("id")) merged.put("id", local.id.ifBlank { FirestoreDocCodec.DOC_STREAK_SINGLETON })
        return SyncEntityRecord(
            id = local.id.ifBlank { FirestoreDocCodec.DOC_STREAK_SINGLETON },
            updatedAtMs = ts,
            payloadJson = merged.toString()
        )
    }

    fun <T> chunkForBatch(items: List<T>, maxOps: Int = MAX_BATCH_OPS): List<List<T>> {
        if (items.isEmpty()) return emptyList()
        return items.chunked(maxOps.coerceIn(1, MAX_BATCH_OPS))
    }

    enum class InitialMigrationDecision {
        SEED_LOCAL_TO_CLOUD,
        PULL_AND_MERGE_FROM_CLOUD,
        NO_OP_BOTH_EMPTY
    }

    fun decideInitialMigration(
        localHasData: Boolean,
        cloudHasData: Boolean
    ): InitialMigrationDecision = when {
        localHasData && !cloudHasData -> InitialMigrationDecision.SEED_LOCAL_TO_CLOUD
        cloudHasData -> InitialMigrationDecision.PULL_AND_MERGE_FROM_CLOUD
        else -> InitialMigrationDecision.NO_OP_BOTH_EMPTY
    }

    fun canSync(firebaseUid: String?): Boolean = !firebaseUid.isNullOrBlank()
}

/**
 * Firestore-backed cloud sync engine (`users/{uid}/{collection}/{docId}`).
 * Replaces active Google Drive auto-sync while leaving manual Drive backup untouched.
 */
object FirestoreSyncManager {

    const val PREFS_NAME = "lockedin_firestore_sync_v1"
    const val KEY_AUTO_SYNC = "auto_sync_enabled"
    const val KEY_LAST_SYNC_MS = "last_sync_at_ms"
    const val KEY_LOCAL_MODIFIED_MS = "local_modified_at_ms"
    const val KEY_MIGRATION_V1_DONE = "firestore_sync_v1_done"
    const val KEY_ECONOMY_MIGRATION_DONE = "economy_migration_from_progress_v1_done"
    const val KEY_RECORD_LAST_SYNCED_SERVER_MS = "record_last_synced_server_ms_json"
    internal const val MAX_SYNC_STATE_ENTRIES = 5_000

    private const val DEBOUNCE_MS = SyncDiagnostics.LOCAL_WRITE_DEBOUNCE_MS
    private const val META_DOC_ID = "sync_meta"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private var debounceJob: Job? = null
    private var metaListener: ListenerRegistration? = null
    @Volatile
    private var persistenceConfigured = false
    @Volatile
    private var consecutiveFailures: Int = 0

    internal fun consecutiveFailureCount(): Int = consecutiveFailures

    internal fun isFirestoreActiveForDedupe(context: Context): Boolean =
        isAutoSyncEnabled(context) && canSync(context)

    internal fun getCollectionLastSyncMs(context: Context, collection: String): Long =
        prefs(context).getLong(FirestoreDeltaFilter.collectionLastSyncKey(collection), 0L)

    internal fun getCollectionLastServerSyncMs(context: Context, collection: String): Long =
        prefs(context).getLong(FirestoreDeltaFilter.collectionLastServerSyncKey(collection), 0L)

    internal fun getCollectionSchemaVersion(context: Context, collection: String): Int =
        prefs(context).getInt(FirestoreDeltaFilter.collectionSchemaVersionKey(collection), 0)

    internal fun recordSyncKey(collection: String, id: String): String = "$collection|$id"

    internal fun loadLastSyncedServerMsMap(context: Context): MutableMap<String, Long> {
        val raw = prefs(context).getString(KEY_RECORD_LAST_SYNCED_SERVER_MS, null) ?: return mutableMapOf()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optLong(k, 0L)
                if (v > 0L) out[k] = v
            }
            out
        }.getOrDefault(mutableMapOf())
    }

    /**
     * Hotfix 5a.5.5 (Rec #1): Prunes `record_last_synced_server_ms_json` by dropping entries
     * for unknown/removed collections and capping total entries at [maxEntries] (keeping newest).
     */
    internal fun pruneLastSyncedServerMsMap(
        map: Map<String, Long>,
        validCollections: Set<String> = FirestoreDocCodec.COLLECTIONS.toSet(),
        maxEntries: Int = MAX_SYNC_STATE_ENTRIES
    ): Map<String, Long> {
        val filtered = map.filter { (key, ts) ->
            ts > 0L && key.contains("|") && key.substringBefore("|") in validCollections
        }
        val cap = maxEntries.coerceAtLeast(1)
        if (filtered.size <= cap) return filtered
        return filtered.entries
            .sortedByDescending { it.value }
            .take(cap)
            .associate { it.key to it.value }
    }

    internal fun saveLastSyncedServerMsMap(context: Context, map: Map<String, Long>) {
        val pruned = pruneLastSyncedServerMsMap(map)
        val obj = JSONObject()
        for ((k, v) in pruned) {
            if (v > 0L) obj.put(k, v)
        }
        prefs(context).edit { putString(KEY_RECORD_LAST_SYNCED_SERVER_MS, obj.toString()) }
    }

    private val _uiState = MutableStateFlow(DriveSyncUiState())
    val uiState: StateFlow<DriveSyncUiState> = _uiState.asStateFlow()

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAutoSyncEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_SYNC, true)

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_AUTO_SYNC, enabled) }
        refreshUiState(context)
        if (enabled && canSync(context)) {
            scheduleDebouncedSync(context)
        }
    }

    fun getLastSyncAtMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_SYNC_MS, 0L)

    fun isMigrationDone(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MIGRATION_V1_DONE, false)

    fun isEconomyMigrationDone(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ECONOMY_MIGRATION_DONE, false)

    internal fun setEconomyMigrationDone(context: Context, done: Boolean) {
        prefs(context).edit { putBoolean(KEY_ECONOMY_MIGRATION_DONE, done) }
    }

    fun canSync(context: Context): Boolean =
        resolveSyncUid(FirebaseAuth.getInstance().currentUser?.uid, AccountMigrationManager.isGuestMode(context)) != null

    internal fun resolveSyncUid(firebaseAuthUid: String?, isGuest: Boolean): String? =
        firebaseAuthUid?.trim()?.takeIf { it.isNotEmpty() && !isGuest }

    fun latestRunFailed(lastRun: SyncRunResult, lastSuccessfulSyncMs: Long): Boolean =
        lastRun.failed > 0 && lastRun.finishedAtMs > 0L && lastRun.finishedAtMs >= lastSuccessfulSyncMs

    internal fun shouldTriggerPullFromMeta(
        cloudUpdatedAtMs: Long,
        localLastSyncAtMs: Long,
        autoSyncEnabled: Boolean
    ): Boolean = autoSyncEnabled && cloudUpdatedAtMs > localLastSyncAtMs

    internal fun shouldPushPrefs(
        localModifiedAtMs: Long,
        lastSyncAtMs: Long,
        localHasPrefs: Boolean,
        cloudHasPrefs: Boolean
    ): Boolean = localHasPrefs && (localModifiedAtMs > lastSyncAtMs || !cloudHasPrefs)

    /**
     * Rec #1 (from v3.5.25): When local prefs have unsynced edits (`localModifiedAtMs > lastSyncAtMs`),
     * omit cloud prefs from merge so dirty local prefs are never overwritten by a pull.
     */
    internal fun effectiveCloudPrefsForMerge(
        cloudPrefs: Map<String, Any?>,
        localModifiedAtMs: Long,
        lastSyncAtMs: Long
    ): Map<String, Any?> = if (localModifiedAtMs > lastSyncAtMs) emptyMap() else cloudPrefs

    internal const val FIREBASE_AUTH_REQUIRED_MESSAGE =
        "Firebase Auth not signed in — sign in again"

    /**
     * v3.5.44 G2: Explicitly disables Firestore persistent disk cache via `memoryCacheSettings {}`
     * so Room remains the sole offline source of truth. Safe to call repeatedly before first query.
     */
    fun ensureMemoryCacheConfigured(): Boolean = firestoreOrNull() != null

    private fun firestoreOrNull(): FirebaseFirestore? = runCatching {
        val db = FirebaseFirestore.getInstance()
        if (!persistenceConfigured) {
            synchronized(this) {
                if (!persistenceConfigured) {
                    runCatching {
                        db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(memoryCacheSettings {})
                            .build()
                    }
                    persistenceConfigured = true
                }
            }
        }
        db
    }.getOrNull()

    fun startMetaListener(context: Context) {
        val ctx = context.applicationContext
        val uid = resolveSyncUid(FirebaseAuth.getInstance().currentUser?.uid, AccountMigrationManager.isGuestMode(ctx))
        if (uid == null) {
            stopMetaListener()
            return
        }
        val db = firestoreOrNull() ?: return
        stopMetaListener()
        metaListener = runCatching {
            db.collection("users").document(uid)
                .collection(FirestoreDocCodec.COLLECTION_PREFS)
                .document(META_DOC_ID)
                .addSnapshotListener { snap, _ ->
                    if (snap != null && snap.exists()) {
                        val cloudMs = snap.getLong("updatedAtMs") ?: 0L
                        val localMs = prefs(ctx).getLong(KEY_LAST_SYNC_MS, 0L)
                        if (shouldTriggerPullFromMeta(cloudMs, localMs, isAutoSyncEnabled(ctx)) &&
                            _uiState.value.kind != DriveSyncStatusKind.SYNCING
                        ) {
                            // Do not advance KEY_LAST_SYNC_MS here; only mark synced after a real pull+merge.
                            scheduleDebouncedSync(ctx, delayMs = SyncDiagnostics.RECONNECT_DEBOUNCE_MS)
                        }
                        refreshUiState(ctx)
                    }
                }
        }.getOrNull()
    }

    fun stopMetaListener() {
        runCatching { metaListener?.remove() }
        metaListener = null
    }

    /**
     * Pure status resolver distinguishing local-only saves, pending uploads, offline state,
     * sync failures, and confirmed cloud convergence.
     */
    internal fun resolveSyncStatusDisplay(
        firebaseUid: String,
        isGuest: Boolean,
        isSyncing: Boolean,
        latestRunFailed: Boolean,
        lastRun: SyncRunResult,
        isOnline: Boolean,
        lastSyncAtMs: Long,
        localModifiedAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<DriveSyncStatusKind, String> = when {
        firebaseUid.isBlank() || isGuest ->
            DriveSyncStatusKind.ERROR to FIREBASE_AUTH_REQUIRED_MESSAGE
        isSyncing ->
            DriveSyncStatusKind.SYNCING to "Syncing..."
        latestRunFailed ->
            DriveSyncStatusKind.ERROR to SyncDiagnostics.formatStatus(lastRun)
        !isOnline ->
            DriveSyncStatusKind.OFFLINE to "Offline · Saved locally"
        localModifiedAtMs > lastSyncAtMs && localModifiedAtMs > 0L ->
            DriveSyncStatusKind.IDLE to "Pending... · Saved locally"
        lastSyncAtMs > 0L ->
            DriveSyncStatusKind.SYNCED to "Synced to Cloud · ${formatRelativeAgo(lastSyncAtMs, nowMs)}"
        else ->
            DriveSyncStatusKind.IDLE to "Saved locally · Ready to sync"
    }

    fun refreshUiState(context: Context) {
        val ctx = context.applicationContext
        val p = prefs(ctx)
        val email = AccountMigrationManager.getSignedInEmail(ctx).trim()
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        val lastSync = p.getLong(KEY_LAST_SYNC_MS, 0L)
        val localModified = p.getLong(KEY_LOCAL_MODIFIED_MS, 0L)
        val autoSync = p.getBoolean(KEY_AUTO_SYNC, true)
        val isOnline = !OfflineStateManager.isOffline.value
        val current = _uiState.value
        val lastRun = SyncDiagnostics.read(ctx)
        val latestRunFailed = latestRunFailed(lastRun, lastSync)

        val (kind, msg) = resolveSyncStatusDisplay(
            firebaseUid = uid,
            isGuest = AccountMigrationManager.isGuestMode(ctx),
            isSyncing = current.kind == DriveSyncStatusKind.SYNCING,
            latestRunFailed = latestRunFailed,
            lastRun = lastRun,
            isOnline = isOnline,
            lastSyncAtMs = lastSync,
            localModifiedAtMs = localModified
        )
        _uiState.value = DriveSyncUiState(
            kind = kind,
            autoSyncEnabled = autoSync,
            lastSyncAtMs = lastSync,
            localModifiedAtMs = localModified,
            pendingQueueSize = if (localModified > lastSync && localModified > 0L) 1 else 0,
            signedInEmail = email,
            firebaseAuthUid = uid,
            message = msg,
            conflict = null
        )
    }

    fun notifyLocalWrite(context: Context, @Suppress("UNUSED_PARAMETER") tag: String) {
        val ctx = context.applicationContext
        val now = System.currentTimeMillis()
        prefs(ctx).edit { putLong(KEY_LOCAL_MODIFIED_MS, now) }
        refreshUiState(ctx)
        if (isAutoSyncEnabled(ctx) && canSync(ctx)) {
            scheduleDebouncedSync(ctx)
        }
        FriendsRepository.schedulePublicProfileWrite(ctx)
    }

    fun onConnectivityRestored(context: Context) {
        val ctx = context.applicationContext
        refreshUiState(ctx)
        if (isAutoSyncEnabled(ctx) && canSync(ctx)) {
            startMetaListener(ctx)
            scheduleDebouncedSync(ctx, delayMs = SyncDiagnostics.RECONNECT_DEBOUNCE_MS)
        }
    }

    fun onSignedIn(context: Context) {
        val ctx = context.applicationContext
        refreshUiState(ctx)
        if (canSync(ctx)) {
            startMetaListener(ctx)
            if (isAutoSyncEnabled(ctx)) {
                scheduleDebouncedSync(ctx, delayMs = 1_500L)
            }
        }
    }

    fun clearSyncStateOnSignOut(context: Context) {
        debounceJob?.cancel()
        debounceJob = null
        stopMetaListener()
        prefs(context).edit {
            remove(KEY_LAST_SYNC_MS)
            remove(KEY_LOCAL_MODIFIED_MS)
            remove(KEY_MIGRATION_V1_DONE)
            remove(KEY_RECORD_LAST_SYNCED_SERVER_MS)
            for (collection in FirestoreDocCodec.COLLECTIONS) {
                remove(FirestoreDeltaFilter.collectionLastSyncKey(collection))
                remove(FirestoreDeltaFilter.collectionLastServerSyncKey(collection))
                remove(FirestoreDeltaFilter.collectionSchemaVersionKey(collection))
            }
        }
        consecutiveFailures = 0
        SyncDiagnostics.record(context, SyncRunResult())
        _uiState.value = DriveSyncUiState(
            kind = DriveSyncStatusKind.NOT_SIGNED_IN,
            autoSyncEnabled = isAutoSyncEnabled(context),
            message = "Not signed in"
        )
    }

    internal fun scheduleDebouncedSync(context: Context, delayMs: Long = DEBOUNCE_MS) {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(delayMs)
            syncNow(context, userInitiated = false)
        }
    }

    suspend fun syncNow(
        context: Context,
        @Suppress("UNUSED_PARAMETER") userInitiated: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        val uid = resolveSyncUid(FirebaseAuth.getInstance().currentUser?.uid, AccountMigrationManager.isGuestMode(ctx))
        android.util.Log.d("SyncAuth", "uid=${uid ?: "null"} project=${com.google.firebase.FirebaseApp.getInstance().options.projectId}")
        if (uid == null) {
            val message = FIREBASE_AUTH_REQUIRED_MESSAGE
            _uiState.value = _uiState.value.copy(kind = DriveSyncStatusKind.ERROR, message = message)
            return@withContext Result.failure(IllegalStateException(message))
        }
        AccountMigrationManager.setFirebaseUid(ctx, uid)
        val db = firestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Firestore unavailable"))

        syncMutex.withLock {
            _uiState.value = _uiState.value.copy(
                kind = DriveSyncStatusKind.SYNCING,
                message = "Syncing..."
            )
            runCatching {
                val now = System.currentTimeMillis()
                val localModifiedMs = prefs(ctx).getLong(KEY_LOCAL_MODIFIED_MS, now).takeIf { it > 0L } ?: now
                val localPayload = buildLocalPayload(ctx, localModifiedMs)
                val download = downloadAllCollections(ctx, db, uid, forceFull = !isMigrationDone(ctx))
                // H-05 Step 4 (v3.5.33): One-time lazy import from legacy `users/{uid}/progress/state`
                // into authoritative `users/{uid}/economy/state` when `economy/state` is absent.
                val rawCloudPayload = download.payload
                val cloudEcoRec = rawCloudPayload.data[FirestoreDocCodec.COLLECTION_ECONOMY]
                    ?.firstOrNull { it.id == FirestoreDocCodec.DOC_ECONOMY_SINGLETON }
                val cloudPayload = if (
                    EconomySyncLogic.shouldRunLazyEconomyImport(cloudEcoRec, isEconomyMigrationDone(ctx))
                ) {
                    val progressSnap = runCatching {
                        awaitTask {
                            db.collection("users").document(uid)
                                .collection(EconomySyncLogic.COLLECTION_PROGRESS)
                                .document(EconomySyncLogic.DOC_PROGRESS_SINGLETON)
                                .get()
                        }
                    }.getOrNull()
                    val cloudProgressRec = progressSnap?.takeIf { it.exists() }?.data?.let {
                        EconomySyncLogic.mapProgressDocToRecord(EconomySyncLogic.DOC_PROGRESS_SINGLETON, it)
                    }
                    val localEcoRec = localPayload.data[FirestoreDocCodec.COLLECTION_ECONOMY]
                        ?.firstOrNull { it.id == FirestoreDocCodec.DOC_ECONOMY_SINGLETON }
                    val ecoKey = recordSyncKey(FirestoreDocCodec.COLLECTION_ECONOMY, FirestoreDocCodec.DOC_ECONOMY_SINGLETON)
                    val ecoServerMs = download.serverTimestamps[FirestoreDocCodec.COLLECTION_ECONOMY]
                        ?.get(FirestoreDocCodec.DOC_ECONOMY_SINGLETON) ?: 0L
                    val localEcoSyncedMs = loadLastSyncedServerMsMap(ctx)[ecoKey] ?: 0L
                    val decision = EconomySyncLogic.resolveLazyEconomyImport(
                        localEconomy = localEcoRec,
                        cloudEconomy = cloudEcoRec,
                        cloudProgress = cloudProgressRec,
                        cloudEconomyServerMs = ecoServerMs,
                        localLastSyncedServerMs = localEcoSyncedMs,
                        migrationAlreadyDone = isEconomyMigrationDone(ctx)
                    )
                    if (decision.recordToWrite != null) {
                        val recToWrite = decision.recordToWrite
                        val wrote = runCatching {
                            awaitTask {
                                db.collection("users").document(uid)
                                    .collection(FirestoreDocCodec.COLLECTION_ECONOMY)
                                    .document(FirestoreDocCodec.DOC_ECONOMY_SINGLETON)
                                    .set(
                                        FirestoreDocCodec.recordToMap(recToWrite) +
                                            (FirestoreDocCodec.FIELD_UPDATED_AT_SERVER to FieldValue.serverTimestamp()),
                                        SetOptions.merge()
                                    )
                            }
                            true
                        }.getOrDefault(false)
                        if (wrote && decision.markMigrationDone) {
                            setEconomyMigrationDone(ctx, true)
                        }
                        if (wrote && decision.shouldImport) {
                            rawCloudPayload.copy(
                                data = rawCloudPayload.data.toMutableMap().apply {
                                    put(FirestoreDocCodec.COLLECTION_ECONOMY, listOf(recToWrite))
                                }
                            )
                        } else {
                            rawCloudPayload
                        }
                    } else {
                        if (decision.markMigrationDone && progressSnap != null) {
                            setEconomyMigrationDone(ctx, true)
                        }
                        rawCloudPayload
                    }
                } else {
                    if (cloudEcoRec != null && !isEconomyMigrationDone(ctx)) {
                        setEconomyMigrationDone(ctx, true)
                    }
                    rawCloudPayload
                }
                val observedReplicaHlcs = mergeReplicaWatermarks(
                    collectReplicaWatermarks(cloudPayload),
                    collectReplicaWatermarks(localPayload)
                )
                val colCursors = download.colCursors
                val colServerCursors = download.colServerCursors
                val colSchemaVersions = download.colSchemaVersions

                val localHasData = localPayload.data.values.any { it.isNotEmpty() } || localPayload.prefs.isNotEmpty()
                val cloudHasData = cloudPayload.data.values.any { it.isNotEmpty() } || cloudPayload.prefs.isNotEmpty()

                val message = if (!isMigrationDone(ctx)) {
                    when (FirestoreConflictEngine.decideInitialMigration(localHasData, cloudHasData)) {
                        FirestoreConflictEngine.InitialMigrationDecision.SEED_LOCAL_TO_CLOUD -> {
                            val written = pushPayloadBatched(db, uid, localPayload, now)
                            val runResult = SyncRunResult(attempted = written, succeeded = written, failed = 0, finishedAtMs = now)
                            // v3.5.35 G2 invariant: push-only seed must NEVER advance pull cursors.
                            markSyncComplete(
                                ctx, now, runResult,
                                colCursors = emptyMap(),
                                colSchemaVersions = colSchemaVersions,
                                colServerCursors = emptyMap(),
                                confirmedReplicaHlcs = observedReplicaHlcs
                            )
                            SyncDiagnostics.formatStatus(runResult)
                        }
                        FirestoreConflictEngine.InitialMigrationDecision.PULL_AND_MERGE_FROM_CLOUD -> {
                            val persistedFieldHlcs = app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.loadAll(ctx)
                            val updatedFieldHlcs = linkedMapOf<String, Map<String, String>>()
                            val merged = SyncConflictResolver.merge(
                                local = localPayload,
                                cloud = cloudPayload,
                                nowMs = now,
                                localFieldHlcMaps = persistedFieldHlcs,
                                onMergedFieldHlcs = { bucket, id, map ->
                                    updatedFieldHlcs[app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.recordKey(bucket, id)] = map
                                }
                            )
                            val mergedFieldValues = extractFieldValueBaselines(merged)
                            val mergedFieldHlcs = extractFieldHlcBaselines(merged, updatedFieldHlcs)
                            if (mergedFieldHlcs.isNotEmpty()) {
                                app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAll(ctx, mergedFieldHlcs)
                            }
                            if (mergedFieldValues.isNotEmpty()) {
                                app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAllValues(ctx, mergedFieldValues)
                            }
                            applyMergedPayload(ctx, merged)
                            // v3.6.17 G1: Record confirmed watermarks & baselines right after pull+merge,
                            // even if the subsequent push fails during a network handoff.
                            val mergedReplicaHlcs = mergeReplicaWatermarks(
                                observedReplicaHlcs,
                                collectReplicaWatermarks(merged)
                            )
                            recordConfirmedReplicaWatermarks(ctx, mergedReplicaHlcs, now)
                            val initLastSynced = loadLastSyncedServerMsMap(ctx)
                            for ((bucket, recs) in merged.data) {
                                val col = FirestoreDocCodec.bucketToCollection(bucket)
                                val cloudServerMsById = download.serverTimestamps[bucket].orEmpty()
                                for (rec in recs) {
                                    val key = recordSyncKey(col, rec.id)
                                    val stamp = maxOf(rec.updatedAtMs, cloudServerMsById[rec.id] ?: 0L, initLastSynced[key] ?: 0L)
                                    if (stamp > 0L) initLastSynced[key] = stamp
                                }
                            }
                            saveLastSyncedServerMsMap(ctx, initLastSynced)
                            val written = pushPayloadBatched(db, uid, merged, now)
                            val runResult = SyncRunResult(attempted = written, succeeded = written, failed = 0, finishedAtMs = now)
                            markSyncComplete(ctx, now, runResult, colCursors, colSchemaVersions, colServerCursors, mergedReplicaHlcs)
                            SyncDiagnostics.formatStatus(runResult)
                        }
                        FirestoreConflictEngine.InitialMigrationDecision.NO_OP_BOTH_EMPTY -> {
                            val runResult = SyncRunResult(attempted = 0, succeeded = 0, failed = 0, finishedAtMs = now)
                            markSyncComplete(ctx, now, runResult, colCursors, colSchemaVersions, colServerCursors, observedReplicaHlcs)
                            SyncDiagnostics.formatStatus(runResult)
                        }
                    }
                } else {
                    val lastSyncedMap = loadLastSyncedServerMsMap(ctx)
                    val toPush = linkedMapOf<String, List<SyncEntityRecord>>()
                    val toPull = linkedMapOf<String, List<SyncEntityRecord>>()
                    val persistedFieldHlcs = app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.loadAll(ctx)
                    val preMergeFieldHlcs = persistedFieldHlcs.toMutableMap()
                    val updatedFieldHlcs = linkedMapOf<String, Map<String, String>>()
                    val updatedFieldValues = linkedMapOf<String, Map<String, String>>()

                    val allBuckets = (localPayload.data.keys + cloudPayload.data.keys).toSet()
                    for (bucket in allBuckets) {
                        val collection = FirestoreDocCodec.bucketToCollection(bucket)
                        val localById = localPayload.data[bucket].orEmpty().associateBy { it.id }
                        val cloudById = cloudPayload.data[bucket].orEmpty().associateBy { it.id }
                        val cloudServerMsById = download.serverTimestamps[bucket].orEmpty()
                        val allIds = localById.keys + cloudById.keys
                        val pushList = mutableListOf<SyncEntityRecord>()
                        val pullList = mutableListOf<SyncEntityRecord>()
                        for (id in allIds) {
                            val key = recordSyncKey(collection, id)
                            val localRec = localById[id]
                            val cloudRec = cloudById[id]
                            // v3.6.13 G1: field-level HLC merge whenever both replicas have the record.
                            if (localRec != null && cloudRec != null) {
                                val recordKey = app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.recordKey(bucket, id)
                                val hlcMerged = SyncConflictResolver.mergeRecordWithFieldLww(
                                    bucket = bucket,
                                    localRec = localRec,
                                    cloudRec = cloudRec,
                                    externalLocalFieldHlcs = persistedFieldHlcs[recordKey].orEmpty()
                                )
                                if (hlcMerged != null) {
                                    val (mergedRec, fieldHlcs) = hlcMerged
                                    updatedFieldHlcs[recordKey] = fieldHlcs
                                    updatedFieldValues[recordKey] = runCatching {
                                        app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver
                                            .extractFieldValues(JSONObject(mergedRec.payloadJson))
                                    }.getOrDefault(emptyMap())
                                    val mergedText = mergedRec.payloadJson
                                    if (!canonicalPayloadEquals(mergedText, localRec.payloadJson)) {
                                        pullList.add(mergedRec)
                                        val stamp = maxOf(
                                            mergedRec.updatedAtMs,
                                            cloudServerMsById[id] ?: 0L,
                                            lastSyncedMap[key] ?: 0L
                                        )
                                        if (stamp > 0L) lastSyncedMap[key] = stamp
                                    }
                                    if (!canonicalPayloadEquals(mergedText, cloudRec.payloadJson)) {
                                        pushList.add(mergedRec)
                                    }
                                    continue
                                }
                            }
                            val (action, chosen) = FirestoreConflictEngine.resolveRecordDirtyAware(
                                collection = collection,
                                local = localRec,
                                cloud = cloudRec,
                                localLastSyncedServerMs = lastSyncedMap[key] ?: 0L,
                                cloudServerMs = cloudServerMsById[id] ?: 0L
                            )
                            when (action) {
                                FirestoreSyncAction.PUSH_LOCAL -> chosen?.let { pushList.add(it) }
                                FirestoreSyncAction.PULL_CLOUD -> chosen?.let {
                                    pullList.add(it)
                                    val stamp = maxOf(it.updatedAtMs, cloudServerMsById[id] ?: 0L, lastSyncedMap[key] ?: 0L)
                                    if (stamp > 0L) lastSyncedMap[key] = stamp
                                }
                                FirestoreSyncAction.KEEP_LOCAL -> Unit
                            }
                        }
                        if (pushList.isNotEmpty()) toPush[bucket] = pushList
                        if (pullList.isNotEmpty()) toPull[bucket] = pullList
                    }
                    if (updatedFieldHlcs.isNotEmpty()) {
                        app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAll(ctx, updatedFieldHlcs)
                        app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAllValues(ctx, updatedFieldValues)
                        persistedFieldHlcs.putAll(updatedFieldHlcs)
                    }

                    val lastSyncMs = prefs(ctx).getLong(KEY_LAST_SYNC_MS, 0L)
                    val mergeCloudPrefs = effectiveCloudPrefsForMerge(cloudPayload.prefs, localModifiedMs, lastSyncMs)
                    val mergedPullCollections = linkedSetOf<String>()
                    if (toPull.isNotEmpty() || mergeCloudPrefs.isNotEmpty()) {
                        // Hotfix 5a.5.5 (Rec #2) + Patch 5b (Rec #1) + v3.6.17 G1: explicitly run
                        // FieldLevelLwwResolver.mergeJsonObjects on the pull path and persist baselines/watermarks.
                        val reconciledPullData = toPull.mapValues { (bucket, recs) ->
                            val localById = localPayload.data[bucket].orEmpty().associateBy { it.id }
                            recs.map { pulledRec ->
                                val localRec = localById[pulledRec.id]
                                if (localRec != null) {
                                    val rk = app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.recordKey(bucket, pulledRec.id)
                                    mergePulledRecordWithFieldLww(
                                        localRec = localRec,
                                        pulledRec = pulledRec,
                                        localFieldHlcs = preMergeFieldHlcs[rk].orEmpty()
                                    ) ?: pulledRec
                                } else {
                                    pulledRec
                                }
                            }
                        }
                        val pullOnlyCloud = cloudPayload.copy(data = reconciledPullData, prefs = mergeCloudPrefs)
                        val mergeFieldHlcs = linkedMapOf<String, Map<String, String>>()
                        val merged = SyncConflictResolver.merge(
                            local = localPayload,
                            cloud = pullOnlyCloud,
                            nowMs = now,
                            localFieldHlcMaps = preMergeFieldHlcs,
                            onMergedFieldHlcs = { bucket, id, map ->
                                mergeFieldHlcs[app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.recordKey(bucket, id)] = map
                            }
                        )
                        val allMergedFieldHlcs = extractFieldHlcBaselines(
                            merged.copy(data = reconciledPullData),
                            mergeFieldHlcs
                        )
                        val allMergedFieldValues = extractFieldValueBaselines(
                            merged.copy(data = reconciledPullData)
                        )
                        if (allMergedFieldHlcs.isNotEmpty()) {
                            app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAll(ctx, allMergedFieldHlcs)
                        }
                        if (allMergedFieldValues.isNotEmpty()) {
                            app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAllValues(ctx, allMergedFieldValues)
                        }
                        applyMergedPayload(ctx, merged)
                        // Persist pull watermarks & record baselines immediately before push attempt.
                        val pullWatermarks = mergeReplicaWatermarks(
                            observedReplicaHlcs,
                            collectReplicaWatermarks(merged)
                        )
                        recordConfirmedReplicaWatermarks(ctx, pullWatermarks, now)
                        saveLastSyncedServerMsMap(ctx, lastSyncedMap)
                        reconciledPullData.keys.forEach { bucket ->
                            mergedPullCollections.add(FirestoreDocCodec.bucketToCollection(bucket))
                        }
                        if (mergeCloudPrefs.isNotEmpty()) {
                            mergedPullCollections.add(FirestoreDocCodec.COLLECTION_PREFS)
                        }
                    }
                    val syncableLocalPrefs = SyncSerializer.filterSyncablePrefs(localPayload.prefs)
                    val pushPrefs = if (shouldPushPrefs(
                            localModifiedAtMs = localModifiedMs,
                            lastSyncAtMs = lastSyncMs,
                            localHasPrefs = syncableLocalPrefs.isNotEmpty(),
                            cloudHasPrefs = cloudPayload.prefs.isNotEmpty()
                        )
                    ) {
                        syncableLocalPrefs
                    } else {
                        emptyMap()
                    }
                    val pushPayload = SyncPayload(
                        version = SyncSerializer.SCHEMA_VERSION,
                        exportedAtMs = now,
                        updatedAtMs = now,
                        data = toPush,
                        prefs = pushPrefs
                    )
                    val written = if (toPush.isNotEmpty() || pushPayload.prefs.isNotEmpty()) {
                        pushPayloadBatched(db, uid, pushPayload, now)
                    } else 0
                    // Per-record dirty baseline only (never advances collection pull cursors).
                    if (written > 0) {
                        for ((bucket, records) in toPush) {
                            val collection = FirestoreDocCodec.bucketToCollection(bucket)
                            for (rec in records) {
                                val key = recordSyncKey(collection, rec.id)
                                lastSyncedMap[key] = maxOf(rec.updatedAtMs, now, lastSyncedMap[key] ?: 0L)
                            }
                        }
                    }
                    saveLastSyncedServerMsMap(ctx, lastSyncedMap)
                    val runResult = SyncRunResult(attempted = written, succeeded = written, failed = 0, finishedAtMs = now)
                    // v3.5.35 G2 invariant: advance collection pull cursors ONLY for collections
                    // whose delta query returned and merged snapshots into local storage.
                    val safePullCursors = FirestoreDeltaFilter.filterPullCursorsForMergedCollections(colCursors, mergedPullCollections)
                    val safePullServerCursors = FirestoreDeltaFilter.filterPullCursorsForMergedCollections(colServerCursors, mergedPullCollections)
                    markSyncComplete(ctx, now, runResult, safePullCursors, colSchemaVersions, safePullServerCursors, observedReplicaHlcs)
                    SyncDiagnostics.formatStatus(runResult)
                }
                consecutiveFailures = 0
                startMetaListener(ctx)
                runCatching { FriendsRepository.flushOfflineQueue(ctx) }
                runCatching { GuildRepository.flushOfflineQueue(ctx) }
                message
            }.onFailure { err ->
                consecutiveFailures++
                val now = System.currentTimeMillis()
                val errCode = SyncDiagnostics.extractErrorCode(err)
                val failedCol = SyncDiagnostics.extractFailedCollection(err)
                val errMsg = if (failedCol.isNotBlank() && !err.message.orEmpty().contains(failedCol)) {
                    "[$failedCol] ${err.message.orEmpty()}"
                } else {
                    err.message.orEmpty()
                }
                val runResult = SyncRunResult(
                    attempted = 1,
                    succeeded = 0,
                    failed = 1,
                    lastErrorCode = errCode,
                    lastErrorMessage = errMsg,
                    lastFailedCollection = failedCol,
                    finishedAtMs = now
                )
                SyncDiagnostics.record(ctx, runResult)
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.ERROR,
                    message = SyncDiagnostics.formatStatus(runResult)
                )
            }
        }
    }

    suspend fun forceRedownloadFromCloud(context: Context): Result<String> = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        val uid = resolveSyncUid(FirebaseAuth.getInstance().currentUser?.uid, AccountMigrationManager.isGuestMode(ctx))
        if (uid == null) {
            val message = FIREBASE_AUTH_REQUIRED_MESSAGE
            _uiState.value = _uiState.value.copy(kind = DriveSyncStatusKind.ERROR, message = message)
            return@withContext Result.failure(IllegalStateException(message))
        }
        AccountMigrationManager.setFirebaseUid(ctx, uid)
        val db = firestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Firestore unavailable"))

        syncMutex.withLock {
            _uiState.value = _uiState.value.copy(kind = DriveSyncStatusKind.SYNCING, message = "Downloading...")
            runCatching {
                val download = downloadAllCollections(ctx, db, uid, forceFull = true)
                val cloudPayload = download.payload
                val colCursors = download.colCursors
                val colServerCursors = download.colServerCursors
                val colSchemaVersions = download.colSchemaVersions
                val cloudHasData = cloudPayload.data.values.any { it.isNotEmpty() } || cloudPayload.prefs.isNotEmpty()
                if (!cloudHasData) {
                    throw IllegalStateException("No Firestore backup found for this account")
                }
                applyMergedPayload(ctx, cloudPayload, replace = true)
                val restoredHlcs = extractFieldHlcBaselines(cloudPayload, emptyMap())
                val restoredValues = extractFieldValueBaselines(cloudPayload)
                if (restoredHlcs.isNotEmpty()) {
                    app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAll(ctx, restoredHlcs)
                }
                if (restoredValues.isNotEmpty()) {
                    app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAllValues(ctx, restoredValues)
                }
                val restoredWatermarks = collectReplicaWatermarks(cloudPayload)
                val now = System.currentTimeMillis()
                consecutiveFailures = 0
                markSyncComplete(
                    ctx,
                    now,
                    colCursors = colCursors,
                    colSchemaVersions = colSchemaVersions,
                    colServerCursors = colServerCursors,
                    confirmedReplicaHlcs = restoredWatermarks
                )
                "Restored from Firestore"
            }.onFailure { err ->
                consecutiveFailures++
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.ERROR,
                    message = err.message ?: "Download failed"
                )
            }
        }
    }

    internal fun canonicalPayloadEquals(a: String, b: String): Boolean = runCatching {
        canonicalJsonValue(JSONObject(a)) == canonicalJsonValue(JSONObject(b))
    }.getOrDefault(a == b)

    private fun canonicalJsonValue(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> {
            val keys = value.keys().asSequence()
                .filter { it != app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_FIELD_HLCS &&
                    it != app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_UPDATED_AT_HLC &&
                    it != "updatedAtMs" }
                .sorted().toList()
            keys.joinToString(prefix = "{", postfix = "}") { k ->
                JSONObject.quote(k) + ":" + canonicalJsonValue(value.opt(k))
            }
        }
        is org.json.JSONArray -> (0 until value.length()).joinToString(prefix = "[", postfix = "]") { i ->
            canonicalJsonValue(value.opt(i))
        }
        else -> value.toString()
    }

    internal fun collectReplicaWatermarks(payload: SyncPayload): Map<String, String> {
        val out = linkedMapOf<String, String>()
        fun observe(rawHlc: String?) {
            val parsed = app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(rawHlc) ?: return
            val hlc = parsed.toHlcString()
            val existing = out[parsed.nodeId]
            if (existing == null ||
                app.omkar.lockedin.nativeui.sync.HlcTimestamp.compareStrings(hlc, existing) > 0
            ) {
                out[parsed.nodeId] = hlc
            }
        }
        for (recs in payload.data.values) {
            for (rec in recs) {
                val json = runCatching { JSONObject(rec.payloadJson) }.getOrNull() ?: continue
                observe(json.optString(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_UPDATED_AT_HLC, ""))
                val fieldHlcs = app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.extractFieldHlcs(json)
                for (hlc in fieldHlcs.values) observe(hlc)
            }
        }
        return out
    }

    internal fun mergeReplicaWatermarks(
        first: Map<String, String>,
        second: Map<String, String>
    ): Map<String, String> {
        val out = linkedMapOf<String, String>()
        out.putAll(first)
        for ((nodeId, hlc) in second) {
            val existing = out[nodeId]
            if (existing == null ||
                app.omkar.lockedin.nativeui.sync.HlcTimestamp.compareStrings(hlc, existing) > 0
            ) {
                out[nodeId] = hlc
            }
        }
        return out
    }

    /**
     * v3.6.17 G1: Explicitly runs [FieldLevelLwwResolver.mergeJsonObjects] on the pull path
     * whenever either replica carries HLC metadata, ensuring deterministic convergence before
     * applying pulled records to Room.
     */
    internal fun mergePulledRecordWithFieldLww(
        localRec: SyncEntityRecord,
        pulledRec: SyncEntityRecord,
        localFieldHlcs: Map<String, String> = emptyMap()
    ): SyncEntityRecord? {
        val localJson = runCatching { JSONObject(localRec.payloadJson) }.getOrNull() ?: return null
        val cloudJson = runCatching { JSONObject(pulledRec.payloadJson) }.getOrNull() ?: return null
        val mergedLocalHlcs = linkedMapOf<String, String>().apply {
            putAll(localFieldHlcs)
            putAll(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.extractFieldHlcs(localJson))
        }
        val cloudHlcs = app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.extractFieldHlcs(cloudJson)
        val localRawFallback = localJson.optString(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_UPDATED_AT_HLC, "")
        val cloudRawFallback = cloudJson.optString(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_UPDATED_AT_HLC, "")
        val hasAnyHlc = mergedLocalHlcs.isNotEmpty() || cloudHlcs.isNotEmpty() ||
            app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(localRawFallback) != null ||
            app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(cloudRawFallback) != null
        if (!hasAnyHlc) return null
        val fallbackLocalHlc = if (app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(localRawFallback) != null) {
            localRawFallback
        } else if (localRec.updatedAtMs > 0L) {
            app.omkar.lockedin.nativeui.sync.HlcTimestamp(localRec.updatedAtMs, 0, "legacy00").toHlcString()
        } else ""
        val fallbackCloudHlc = if (app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(cloudRawFallback) != null) {
            cloudRawFallback
        } else if (pulledRec.updatedAtMs > 0L) {
            app.omkar.lockedin.nativeui.sync.HlcTimestamp(pulledRec.updatedAtMs, 0, "legacy00").toHlcString()
        } else ""
        val localData = JSONObject(localJson.toString()).apply {
            remove(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_FIELD_HLCS)
        }
        val cloudData = JSONObject(cloudJson.toString()).apply {
            remove(app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_FIELD_HLCS)
        }
        val mergedResult = app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.mergeJsonObjects(
            localJson = localData,
            localFieldHlcs = mergedLocalHlcs,
            remoteJson = cloudData,
            remoteFieldHlcs = cloudHlcs,
            fallbackLocalHlc = fallbackLocalHlc,
            fallbackRemoteHlc = fallbackCloudHlc
        )
        val outJson = mergedResult.merged
        outJson.put(
            app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_FIELD_HLCS,
            app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.encodeFieldHlcs(mergedResult.fieldHlcs)
        )
        if (mergedResult.winningHlc.isNotBlank()) {
            outJson.put(
                app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_UPDATED_AT_HLC,
                mergedResult.winningHlc
            )
        }
        val mergedUpdatedAtMs = maxOf(localRec.updatedAtMs, pulledRec.updatedAtMs)
        outJson.put("updatedAtMs", mergedUpdatedAtMs)
        return SyncEntityRecord(
            id = localRec.id,
            updatedAtMs = mergedUpdatedAtMs,
            payloadJson = outJson.toString()
        )
    }

    private fun extractFieldHlcBaselines(
        payload: SyncPayload,
        overrideMap: Map<String, Map<String, String>>
    ): Map<String, Map<String, String>> {
        val out = linkedMapOf<String, Map<String, String>>()
        payload.data.forEach { (bucket, recs) ->
            recs.forEach { rec ->
                val rk = app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.recordKey(bucket, rec.id)
                val hlcs = overrideMap[rk]?.takeIf { it.isNotEmpty() } ?: runCatching {
                    app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.extractFieldHlcs(JSONObject(rec.payloadJson))
                }.getOrDefault(emptyMap())
                if (hlcs.isNotEmpty()) out[rk] = hlcs
            }
        }
        return out
    }

    private fun extractFieldValueBaselines(payload: SyncPayload): Map<String, Map<String, String>> {
        val out = linkedMapOf<String, Map<String, String>>()
        payload.data.forEach { (bucket, recs) ->
            recs.forEach { rec ->
                val rk = app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.recordKey(bucket, rec.id)
                val vals = runCatching {
                    app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.extractFieldValues(JSONObject(rec.payloadJson))
                }.getOrDefault(emptyMap())
                if (vals.isNotEmpty()) out[rk] = vals
            }
        }
        return out
    }

    /**
     * Records confirmed replica HLC watermarks monotonically in [HlcSyncWatermarkStore].
     * Called after every successful pull+merge AND after every successful push.
     */
    internal fun recordConfirmedReplicaWatermarks(
        context: Context,
        confirmedReplicaHlcs: Map<String, String>,
        nowMs: Long
    ) {
        if (nowMs <= 0L) return
        runCatching {
            val nodeId = app.omkar.lockedin.nativeui.sync.HlcNodeIdProvider.getOrCreate(context)
            var maxHlc = app.omkar.lockedin.nativeui.sync.HlcTimestamp(nowMs, 0, nodeId).toHlcString()
            for ((replicaId, hlc) in confirmedReplicaHlcs) {
                if (hlc.isNotBlank()) {
                    if (app.omkar.lockedin.nativeui.sync.HlcTimestamp.compareStrings(hlc, maxHlc) > 0) {
                        maxHlc = hlc
                    }
                    app.omkar.lockedin.nativeui.sync.HlcSyncWatermarkStore
                        .recordConfirmedWatermark(context, replicaId, hlc)
                }
            }
            val localParsed = app.omkar.lockedin.nativeui.sync.HlcTimestamp.parse(maxHlc)
            val localWatermark = if (localParsed != null) {
                app.omkar.lockedin.nativeui.sync.HlcTimestamp(
                    maxOf(localParsed.physicalMs, nowMs),
                    if (localParsed.physicalMs >= nowMs) localParsed.counter else 0,
                    nodeId
                ).toHlcString()
            } else maxHlc
            app.omkar.lockedin.nativeui.sync.HlcSyncWatermarkStore
                .recordConfirmedWatermark(context, nodeId, localWatermark)
        }
    }

    private fun markSyncComplete(
        context: Context,
        nowMs: Long,
        result: SyncRunResult = SyncRunResult(finishedAtMs = nowMs),
        colCursors: Map<String, Long> = emptyMap(),
        colSchemaVersions: Map<String, Int> = emptyMap(),
        colServerCursors: Map<String, Long> = emptyMap(),
        confirmedReplicaHlcs: Map<String, String> = emptyMap()
    ) {
        SyncDiagnostics.record(context, result)
        prefs(context).edit {
            putLong(KEY_LAST_SYNC_MS, nowMs)
            putBoolean(KEY_MIGRATION_V1_DONE, true)
            for ((col, ts) in colCursors) {
                if (ts > 0L) putLong(FirestoreDeltaFilter.collectionLastSyncKey(col), ts)
            }
            for ((col, sts) in colServerCursors) {
                val existing = getCollectionLastServerSyncMs(context, col)
                val next = FirestoreDeltaFilter.resolveCollectionPullCursor(
                    existingCursorMs = existing,
                    deltaQueryMergedMaxServerMs = sts,
                    deltaPullCompletedAndMerged = sts > 0L
                )
                if (next > existing) {
                    putLong(FirestoreDeltaFilter.collectionLastServerSyncKey(col), next)
                }
            }
            for ((col, schemaVer) in colSchemaVersions) {
                putInt(FirestoreDeltaFilter.collectionSchemaVersionKey(col), schemaVer)
            }
        }
        _uiState.value = _uiState.value.copy(
            kind = if (result.failed > 0) DriveSyncStatusKind.ERROR else DriveSyncStatusKind.SYNCED,
            lastSyncAtMs = nowMs,
            localModifiedAtMs = if (result.failed == 0) {
                minOf(prefs(context).getLong(KEY_LOCAL_MODIFIED_MS, nowMs), nowMs)
            } else {
                prefs(context).getLong(KEY_LOCAL_MODIFIED_MS, 0L)
            },
            pendingQueueSize = 0,
            message = SyncDiagnostics.formatStatus(result),
            conflict = null
        )
        // v3.6.6 G3 + v3.6.13 G1 + v3.6.17 G1: Record confirmed HLC watermarks for the active device and
        // every remote replica whose writes were pulled/merged during this successful sync.
        if (result.failed == 0 && nowMs > 0L) {
            recordConfirmedReplicaWatermarks(context, confirmedReplicaHlcs, nowMs)
        }
    }

    suspend fun runPerCollectionDiagnostic(context: Context): List<CollectionDiagnosticResult> = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        val uid = resolveSyncUid(FirebaseAuth.getInstance().currentUser?.uid, AccountMigrationManager.isGuestMode(ctx))
            ?: return@withContext listOf(
                CollectionDiagnosticResult("auth", "UNAUTHENTICATED", "Sign in required")
            )
        val db = firestoreOrNull()
            ?: return@withContext listOf(
                CollectionDiagnosticResult("firestore", "UNAVAILABLE", "Firestore instance unavailable")
            )
        val userRef = db.collection("users").document(uid)
        FirestoreDocCodec.COLLECTIONS.map { collection ->
            runCatching {
                if (collection == FirestoreDocCodec.COLLECTION_PREFS) {
                    val snap = awaitTask {
                        userRef.collection(collection).document(FirestoreDocCodec.DOC_PREFS_SINGLETON).get()
                    }
                    CollectionDiagnosticResult(collection, "OK", if (snap.exists()) "1 doc" else "0 docs")
                } else {
                    val snap = awaitTask { userRef.collection(collection).limit(1).get() }
                    CollectionDiagnosticResult(collection, "OK", "${snap.size()} sampled")
                }
            }.getOrElse { err ->
                val code = SyncDiagnostics.extractErrorCode(err)
                CollectionDiagnosticResult(collection, code, err.message.orEmpty().take(80))
            }
        }
    }

    /** M-13: Migrates legacy study session records from `/sync/state` into the `sessions` collection. */
    internal suspend fun migrateLegacySessions(
        context: Context,
        uid: String,
        records: List<SyncEntityRecord>
    ): Int = withContext(Dispatchers.IO) {
        if (records.isEmpty() || uid.isBlank()) return@withContext 0
        val db = firestoreOrNull() ?: return@withContext 0
        val now = System.currentTimeMillis()
        val payload = SyncPayload(
            version = SyncSerializer.SCHEMA_VERSION,
            exportedAtMs = now,
            updatedAtMs = now,
            data = mapOf("sessions" to records),
            prefs = emptyMap()
        )
        runCatching { pushPayloadBatched(db, uid, payload, now) }.getOrDefault(0)
    }

    private data class DownloadResult(
        val payload: SyncPayload,
        val colCursors: Map<String, Long>,
        val colServerCursors: Map<String, Long>,
        val colSchemaVersions: Map<String, Int>,
        val serverTimestamps: Map<String, Map<String, Long>>
    )

    private suspend fun downloadAllCollections(
        context: Context,
        db: FirebaseFirestore,
        uid: String,
        forceFull: Boolean = false
    ): DownloadResult {
        val userRef = db.collection("users").document(uid)
        val dataMap = linkedMapOf<String, List<SyncEntityRecord>>()
        val prefsMap = linkedMapOf<String, Any?>()
        val updatedCursors = linkedMapOf<String, Long>()
        val updatedServerCursors = linkedMapOf<String, Long>()
        val updatedSchemaVersions = linkedMapOf<String, Int>()
        val serverTimestampsByBucket = linkedMapOf<String, Map<String, Long>>()
        var prefsUpdatedAtMs = 0L

        for (collection in FirestoreDocCodec.COLLECTIONS) {
            try {
                val lastColSyncMs = FirestoreDeltaFilter.effectiveCursorMs(
                    storedCursorMs = getCollectionLastSyncMs(context, collection),
                    storedSchemaVersion = getCollectionSchemaVersion(context, collection),
                    forceFull = forceFull
                )
                val lastServerSyncMs = if (forceFull) 0L else getCollectionLastServerSyncMs(context, collection)
                if (collection == FirestoreDocCodec.COLLECTION_PREFS) {
                    val snap = awaitTask {
                        userRef.collection(collection).document(FirestoreDocCodec.DOC_PREFS_SINGLETON).get()
                    }
                    val snapData = snap.data
                    val docTs = (snapData?.get("updatedAtMs") as? Number)?.toLong() ?: 0L
                    val docServerTs = FirestoreDeltaFilter.extractServerTimestampMs(snapData?.get(FirestoreDocCodec.FIELD_UPDATED_AT_SERVER))
                    if (docTs > prefsUpdatedAtMs) prefsUpdatedAtMs = docTs
                    if (FirestoreDeltaFilter.shouldDownloadWithServerCursor(docServerTs, docTs, lastServerSyncMs, lastColSyncMs)) {
                        snapData?.forEach { (k, v) ->
                            if (k != "updatedAtMs" && k != FirestoreDocCodec.FIELD_UPDATED_AT_SERVER &&
                                SyncSerializer.isPrefKeySyncable(k) && v != null
                            ) {
                                prefsMap[k] = v
                            }
                        }
                    }
                    if (docTs > 0L) updatedCursors[collection] = maxOf(lastColSyncMs, docTs)
                    if (docServerTs > 0L) updatedServerCursors[collection] = maxOf(lastServerSyncMs, docServerTs)
                    val allHaveTs = !snap.exists() || snapData == null ||
                        !FirestoreDeltaFilter.hasMissingUpdatedAtMs(listOf(FirestoreDocCodec.DOC_PREFS_SINGLETON to snapData))
                    updatedSchemaVersions[collection] = FirestoreDeltaFilter.nextSchemaVersion(allHaveTs)
                    continue
                }
                val colRef = userRef.collection(collection)
                // H-06: Dual-query delta fetch (server timestamp + legacy updatedAtMs), union + dedup by doc id.
                val docs: List<Pair<String, Map<String, Any?>>> = if (lastServerSyncMs > 0L || lastColSyncMs > 0L) {
                    val serverDocs = if (lastServerSyncMs > 0L) {
                        awaitTask {
                            colRef.whereGreaterThan(
                                FirestoreDocCodec.FIELD_UPDATED_AT_SERVER,
                                Timestamp(Date(lastServerSyncMs))
                            ).get()
                        }.documents.mapNotNull { doc -> doc.data?.let { doc.id to it } }
                    } else emptyList()
                    val clientDocs = if (lastColSyncMs > 0L) {
                        awaitTask {
                            colRef.whereGreaterThan("updatedAtMs", lastColSyncMs).get()
                        }.documents.mapNotNull { doc -> doc.data?.let { doc.id to it } }
                    } else emptyList()
                    FirestoreDeltaFilter.dualQueryDedup(serverDocs, clientDocs)
                } else {
                    awaitTask { colRef.get() }.documents.mapNotNull { doc -> doc.data?.let { doc.id to it } }
                }
                if (docs.isNotEmpty()) {
                    val bucket = FirestoreDocCodec.collectionToBucket(collection)
                    val allHaveTs = !FirestoreDeltaFilter.hasMissingUpdatedAtMs(docs)
                    updatedSchemaVersions[collection] = FirestoreDeltaFilter.nextSchemaVersion(allHaveTs)
                    val docServerTsMap = linkedMapOf<String, Long>()
                    for ((docId, data) in docs) {
                        val sts = FirestoreDeltaFilter.extractServerTimestampMs(data[FirestoreDocCodec.FIELD_UPDATED_AT_SERVER])
                        if (sts > 0L) docServerTsMap[docId] = sts
                    }
                    if (docServerTsMap.isNotEmpty()) serverTimestampsByBucket[bucket] = docServerTsMap
                    val records = if (collection == FirestoreDocCodec.COLLECTION_DECKS) {
                        FirestoreDocCodec.assembleRecords(docs)
                    } else {
                        docs.map { (docId, data) -> FirestoreDocCodec.mapToRecord(docId, data) }
                    }.filter { rec ->
                        val docServerMs = docServerTsMap[rec.id] ?: docServerTsMap[rec.id.replace("/", "_")] ?: 0L
                        FirestoreDeltaFilter.shouldDownloadWithServerCursor(
                            docServerMs = docServerMs,
                            docClientMs = rec.updatedAtMs,
                            lastServerCursorMs = lastServerSyncMs,
                            lastClientCursorMs = lastColSyncMs
                        )
                    }
                    if (records.isNotEmpty()) {
                        dataMap[bucket] = records
                        val maxTs = records.maxOf { it.updatedAtMs }
                        if (maxTs > 0L) updatedCursors[collection] = maxOf(lastColSyncMs, maxTs)
                        val maxServerTs = docServerTsMap.values.maxOrNull() ?: 0L
                        if (maxServerTs > 0L) updatedServerCursors[collection] = maxOf(lastServerSyncMs, maxServerTs)
                    }
                } else if (lastColSyncMs == 0L && lastServerSyncMs == 0L) {
                    updatedSchemaVersions[collection] = FirestoreDeltaFilter.SCHEMA_VERSION_UPDATED_AT
                }
            } catch (err: Throwable) {
                throw CollectionSyncException(collection, err)
            }
        }
        val cloudUpdatedAtMs = FirestoreDeltaFilter.maxCloudUpdatedAtMs(dataMap, prefsUpdatedAtMs)
        return DownloadResult(
            payload = SyncPayload(
                version = SyncSerializer.SCHEMA_VERSION,
                exportedAtMs = cloudUpdatedAtMs,
                updatedAtMs = cloudUpdatedAtMs,
                data = dataMap,
                prefs = prefsMap
            ),
            colCursors = updatedCursors,
            colServerCursors = updatedServerCursors,
            colSchemaVersions = updatedSchemaVersions,
            serverTimestamps = serverTimestampsByBucket
        )
    }

    private suspend fun pushPayloadBatched(
        db: FirebaseFirestore,
        uid: String,
        payload: SyncPayload,
        nowMs: Long
    ): Int {
        require(uid.isNotBlank()) { "Auth uid must be non-null/non-blank before writing to Firestore." }
        data class WriteOp(
            val collection: String,
            val docId: String,
            val data: Map<String, Any?>,
            val overwrite: Boolean = false,
            val delete: Boolean = false
        )
        val ops = mutableListOf<WriteOp>()
        val userRef = db.collection("users").document(uid)
        // Batch-read existing deck part counts once (eliminates N+1 per-deck .get()).
        val hasDeckRecords = payload.data.any { (bucket, recs) ->
            FirestoreDocCodec.bucketToCollection(bucket) == FirestoreDocCodec.COLLECTION_DECKS && recs.isNotEmpty()
        }
        val deckPrevPartCounts: Map<String, Int> = if (hasDeckRecords) {
            runCatching {
                val snap = awaitTask { userRef.collection(FirestoreDocCodec.COLLECTION_DECKS).get() }
                FirestoreDeltaFilter.buildDeckPartCountMap(
                    snap.documents.mapNotNull { doc -> doc.data?.let { doc.id to it } }
                )
            }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        for ((bucket, records) in payload.data) {
            val collection = FirestoreDocCodec.bucketToCollection(bucket)
            for (record in records) {
                if (collection == FirestoreDocCodec.COLLECTION_DECKS) {
                    // T3: Split oversized decks into chunk docs under the Firestore document limit.
                    val safeId = record.id.replace("/", "_").ifBlank { "doc" }
                    val writes = FirestoreDocCodec.recordToWrites(record)
                    val newPartCount = writes.firstOrNull()?.data?.let { data ->
                        if (data[FirestoreDocCodec.FIELD_SPLIT] == true) {
                            (data[FirestoreDocCodec.FIELD_PART_COUNT] as? Number)?.toInt() ?: 0
                        } else {
                            0
                        }
                    } ?: 0
                    val previousPartCount = deckPrevPartCounts[safeId] ?: 0
                    for (staleId in FirestoreDocCodec.stalePartDocIds(safeId, previousPartCount, newPartCount)) {
                        ops.add(WriteOp(collection, staleId, emptyMap(), delete = true))
                    }
                    for (write in writes) {
                        ops.add(WriteOp(collection, write.docId, write.data + (FirestoreDocCodec.FIELD_UPDATED_AT_SERVER to FieldValue.serverTimestamp()), write.overwrite))
                    }
                } else {
                    val safeId = record.id.replace("/", "_").ifBlank { "doc_${ops.size}" }
                    ops.add(WriteOp(collection, safeId, FirestoreDocCodec.recordToMap(record) + (FirestoreDocCodec.FIELD_UPDATED_AT_SERVER to FieldValue.serverTimestamp())))
                }
            }
        }

        val syncablePrefs = SyncSerializer.filterSyncablePrefs(payload.prefs).toMutableMap()
        if (syncablePrefs.isNotEmpty()) {
            syncablePrefs["updatedAtMs"] = nowMs
            syncablePrefs[FirestoreDocCodec.FIELD_UPDATED_AT_SERVER] = FieldValue.serverTimestamp()
            ops.add(WriteOp(FirestoreDocCodec.COLLECTION_PREFS, FirestoreDocCodec.DOC_PREFS_SINGLETON, syncablePrefs))
        }
        ops.add(
            WriteOp(
                FirestoreDocCodec.COLLECTION_PREFS,
                META_DOC_ID,
                mapOf(
                    "updatedAtMs" to nowMs,
                    FirestoreDocCodec.FIELD_UPDATED_AT_SERVER to FieldValue.serverTimestamp()
                )
            )
        )

        // T3: Also cap each batch at 8 MiB total so split deck parts fit the Firestore batch limit.
        val batchChunks = mutableListOf<MutableList<WriteOp>>()
        var currentChunk = mutableListOf<WriteOp>()
        var currentBytes = 0
        for (op in ops) {
            val opBytes = FirestoreDocCodec.estimateDocBytes(
                op.data.filterValues { it !is FieldValue }
            )
            if (currentChunk.isNotEmpty() &&
                (currentChunk.size >= FirestoreConflictEngine.MAX_BATCH_OPS ||
                    currentBytes + opBytes > 8 * 1024 * 1024)
            ) {
                batchChunks.add(currentChunk)
                currentChunk = mutableListOf()
                currentBytes = 0
            }
            currentChunk.add(op)
            currentBytes += opBytes
        }
        if (currentChunk.isNotEmpty()) batchChunks.add(currentChunk)
        for (chunk in batchChunks) {
            val batch = db.batch()
            for (op in chunk) {
                val ref = userRef.collection(op.collection).document(op.docId)
                when {
                    op.delete -> batch.delete(ref)
                    op.overwrite -> batch.set(ref, op.data)
                    else -> batch.set(ref, op.data, SetOptions.merge())
                }
            }
            awaitTask { batch.commit() }
        }
        return ops.size
    }

    private suspend fun buildLocalPayload(context: Context, updatedAtMs: Long): SyncPayload {
        val focusPrefs = context.getSharedPreferences(SyncRepository.PREFS_FOCUS, Context.MODE_PRIVATE)
        val syncablePrefs = SyncSerializer.filterSyncablePrefs(focusPrefs.all)
        val roomData = runCatching { SyncRoomBridge.exportAll(context) }.getOrDefault(emptyMap()).toMutableMap()
        // H-05 Step 3 (v3.5.32): Dual-write economy snapshot into `users/{uid}/economy/state`
        // via dirty-aware + server-timestamp LWW path (isAdminUnlimited deliberately excluded).
        val ecoState = runCatching { EconomyAndPetStore.state.value }.getOrNull()
        if (ecoState != null && (ecoState.updatedAtMs > 0L || ecoState.coins > 0 || ecoState.petXp > 0)) {
            val rec = EconomySyncLogic.buildEconomyRecord(
                state = ecoState,
                streakDays = StudyHistoryStore.getStreakDays(context),
                totalFocusMinutes = StudyHistoryStore.getTotalFocusMinutes(context),
                lastStudyDate = StudyHistoryStore.getLastStudyDate(context),
                updatedAtMs = ecoState.updatedAtMs.takeIf { it > 0L } ?: updatedAtMs
            )
            roomData[FirestoreDocCodec.COLLECTION_ECONOMY] = listOf(rec)
        }
        val nodeId = app.omkar.lockedin.nativeui.sync.HlcNodeIdProvider.getOrCreate(context)
        val storedFieldHlcs = app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.loadAll(context)
        val storedFieldValues = app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.loadAllValues(context)
        val maxStoredHlc = storedFieldHlcs.values.flatMap { it.values }.maxOrNull()
        val maxWatermarkHlc = runCatching {
            app.omkar.lockedin.nativeui.sync.HlcSyncWatermarkStore.getReplicaWatermarks(context).values.maxOrNull()
        }.getOrNull()
        val clock = app.omkar.lockedin.nativeui.sync.HybridLogicalClock(nodeId).apply {
            seedFrom(maxStoredHlc)
            seedFrom(maxWatermarkHlc)
        }
        val stampedHlcs = linkedMapOf<String, Map<String, String>>()
        val stampedValues = linkedMapOf<String, Map<String, String>>()
        val stampedData = roomData.mapValues { (bucket, records) ->
            records.map { rec ->
                val json = runCatching { JSONObject(rec.payloadJson) }.getOrNull()
                if (json == null) {
                    rec
                } else {
                    val recordKey = app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.recordKey(bucket, rec.id)
                    val fallbackHlc = app.omkar.lockedin.nativeui.sync.HlcTimestamp(
                        rec.updatedAtMs.coerceAtLeast(0L), 0, nodeId
                    ).toHlcString()
                    val (fieldHlcs, fieldValues) =
                        app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.stampFields(
                            currentJson = json,
                            previousValues = storedFieldValues[recordKey].orEmpty(),
                            previousFieldHlcs = storedFieldHlcs[recordKey].orEmpty(),
                            clock = clock,
                            fallbackHlc = fallbackHlc
                        )
                    if (fieldHlcs.isNotEmpty()) {
                        json.put(
                            app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_FIELD_HLCS,
                            app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.encodeFieldHlcs(fieldHlcs)
                        )
                        val winningHlc = fieldHlcs.values.maxOrNull().orEmpty()
                        if (winningHlc.isNotBlank()) {
                            json.put(
                                app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver.KEY_UPDATED_AT_HLC,
                                winningHlc
                            )
                        }
                        stampedHlcs[recordKey] = fieldHlcs
                        stampedValues[recordKey] = fieldValues
                        rec.copy(payloadJson = json.toString())
                    } else {
                        rec
                    }
                }
            }
        }
        if (stampedHlcs.isNotEmpty()) {
            app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAll(context, stampedHlcs)
            app.omkar.lockedin.nativeui.sync.HlcFieldMapStore.putAllValues(context, stampedValues)
        }
        return SyncPayload(
            version = SyncSerializer.SCHEMA_VERSION,
            exportedAtMs = updatedAtMs,
            updatedAtMs = updatedAtMs,
            data = stampedData,
            prefs = syncablePrefs
        )
    }

    private suspend fun applyMergedPayload(
        context: Context,
        payload: SyncPayload,
        replace: Boolean = false
    ) {
        val focusPrefs = context.getSharedPreferences(SyncRepository.PREFS_FOCUS, Context.MODE_PRIVATE)
        focusPrefs.edit {
            for ((key, value) in SyncSerializer.filterSyncablePrefs(payload.prefs)) {
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Double -> putInt(key, value.toInt())
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                }
            }
        }
        payload.data[FirestoreDocCodec.COLLECTION_ECONOMY]
            ?.firstOrNull { it.id == FirestoreDocCodec.DOC_ECONOMY_SINGLETON }
            ?.let { ecoRecord ->
                val parsed = EconomySyncLogic.parseEconomyRecord(ecoRecord)
                if (parsed != null) {
                    val current = EconomyAndPetStore.state.value
                    val restored = parsed.toEconomyState(current)
                    if (restored != null) {
                        EconomyAndPetStore.updateFromSync(restored)
                    }
                }
            }
        runCatching { SyncRoomBridge.applyAll(context, payload, replace = replace) }
    }

    fun formatRelativeAgo(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String =
        SyncRepository.formatRelativeAgo(timestampMs, nowMs)

    private suspend fun <T> awaitTask(block: () -> com.google.android.gms.tasks.Task<T>): T =
        suspendCancellableCoroutine { cont ->
            block()
                .addOnSuccessListener { res -> if (cont.isActive) cont.resume(res) }
                .addOnFailureListener { err -> if (cont.isActive) cont.resumeWithException(err) }
        }
}

/**
 * H-05 Step 3+4 (v3.5.32–v3.5.33): Authoritative economy sync & one-time lazy importer.
 * Primary source: `users/{uid}/economy/state`.
 * Read preference: `users/{uid}/economy/state` > `users/{uid}/progress/state` >
 * `users/{uid}/sync/state` (only if strictly newer than local).
 * `isAdminUnlimited` is deliberately excluded from all serialized payloads.
 */
object EconomySyncLogic {
    const val COLLECTION_PROGRESS = "progress"
    const val DOC_PROGRESS_SINGLETON = "state"

    enum class EconomySource {
        ECONOMY_STATE,
        PROGRESS_STATE,
        SYNC_STATE,
        NONE
    }

    data class LazyImportDecision(
        val shouldImport: Boolean,
        val recordToWrite: SyncEntityRecord? = null,
        val markMigrationDone: Boolean = false
    )

    fun resolveEconomyReadSource(
        hasEconomyState: Boolean,
        hasProgressState: Boolean,
        hasSyncState: Boolean,
        syncStateUpdatedAtMs: Long,
        localUpdatedAtMs: Long
    ): EconomySource = when {
        hasEconomyState -> EconomySource.ECONOMY_STATE
        hasProgressState -> EconomySource.PROGRESS_STATE
        hasSyncState && syncStateUpdatedAtMs > localUpdatedAtMs -> EconomySource.SYNC_STATE
        else -> EconomySource.NONE
    }

    fun shouldRunLazyEconomyImport(
        cloudEconomyRecord: SyncEntityRecord?,
        migrationAlreadyDone: Boolean
    ): Boolean = !migrationAlreadyDone && cloudEconomyRecord == null

    /**
     * Resolves a one-time lazy migration from legacy `users/{uid}/progress/state` into
     * authoritative `users/{uid}/economy/state` using `resolveRecordDirtyAware`.
     * Never overwrites existing cloud `economy/state` or newer/dirty local economy state.
     */
    fun resolveLazyEconomyImport(
        localEconomy: SyncEntityRecord?,
        cloudEconomy: SyncEntityRecord?,
        cloudProgress: SyncEntityRecord?,
        cloudEconomyServerMs: Long = 0L,
        localLastSyncedServerMs: Long = 0L,
        migrationAlreadyDone: Boolean
    ): LazyImportDecision {
        if (migrationAlreadyDone) {
            return LazyImportDecision(shouldImport = false, markMigrationDone = true)
        }
        if (cloudEconomy != null) {
            return LazyImportDecision(shouldImport = false, markMigrationDone = true)
        }
        if (cloudProgress == null) {
            return LazyImportDecision(shouldImport = false, markMigrationDone = true)
        }
        val parsed = parseEconomyRecord(cloudProgress)
            ?: return LazyImportDecision(shouldImport = false, markMigrationDone = true)
        val importedRecord = buildEconomyRecordFromProgressData(
            data = parsed,
            updatedAtMs = maxOf(cloudProgress.updatedAtMs, parsed.updatedAtMs)
        )
        val (action, chosen) = FirestoreConflictEngine.resolveRecordDirtyAware(
            collection = FirestoreDocCodec.COLLECTION_ECONOMY,
            local = localEconomy,
            cloud = importedRecord,
            localLastSyncedServerMs = localLastSyncedServerMs,
            cloudServerMs = cloudEconomyServerMs
        )
        return when (action) {
            FirestoreSyncAction.PULL_CLOUD -> LazyImportDecision(
                shouldImport = chosen != null,
                recordToWrite = chosen,
                markMigrationDone = true
            )
            FirestoreSyncAction.PUSH_LOCAL -> LazyImportDecision(
                shouldImport = false,
                recordToWrite = chosen,
                markMigrationDone = true
            )
            FirestoreSyncAction.KEEP_LOCAL -> LazyImportDecision(
                shouldImport = false,
                recordToWrite = null,
                markMigrationDone = true
            )
        }
    }

    /** Maps a raw Firestore `users/{uid}/progress/state` document map to a [SyncEntityRecord]. */
    fun mapProgressDocToRecord(docId: String, docData: Map<String, Any?>): SyncEntityRecord? {
        if (docData.isEmpty()) return null
        val updatedAtMs = ((docData["updatedAtMs"] ?: docData["updatedAt"]) as? Number)
            ?.toLong()?.coerceAtLeast(0L) ?: 0L
        fun toStringArray(raw: Any?): JSONArray {
            val arr = JSONArray()
            if (raw is Iterable<*>) {
                for (item in raw) {
                    val s = item?.toString()?.trim().orEmpty()
                    if (s.isNotBlank()) arr.put(s)
                }
            }
            return arr
        }
        val coins = (docData["coins"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val petXp = (docData["petXp"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val payload = JSONObject().apply {
            put("coins", coins)
            put("petLevel", (1 + petXp / 100).coerceAtLeast(1))
            put("petXp", petXp)
            put("activeTheme", docData["activeTheme"]?.toString() ?: AppThemeId.MIDNIGHT_OBSIDIAN.id)
            put("activePet", docData["activePet"]?.toString() ?: StudyPetId.EMBER_FOX.id)
            put("unlockedThemes", toStringArray(docData["unlockedThemes"]))
            put("unlockedPets", toStringArray(docData["unlockedPets"]))
            put("unlockedAccessories", toStringArray(docData["unlockedAccessories"]))
            put("equippedAccessories", toStringArray(docData["equippedAccessories"]))
            put("streakDays", (docData["streakDays"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0)
            put("totalFocusMinutes", (docData["totalFocusMinutes"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0)
            put("lastStudyDate", docData["lastStudyDate"]?.toString().orEmpty())
            put("updatedAtMs", updatedAtMs)
        }
        return SyncEntityRecord(
            id = docId.ifBlank { DOC_PROGRESS_SINGLETON },
            updatedAtMs = updatedAtMs,
            payloadJson = payload.toString()
        )
    }

    fun buildEconomyRecord(
        state: EconomyState,
        streakDays: Int,
        totalFocusMinutes: Int,
        lastStudyDate: String,
        updatedAtMs: Long
    ): SyncEntityRecord {
        val safeUpdatedAt = updatedAtMs.coerceAtLeast(0L)
        val data = state.toProgressData(
            streakDays = streakDays,
            totalFocusMinutes = totalFocusMinutes,
            lastStudyDate = lastStudyDate,
            updatedAtMs = safeUpdatedAt
        )
        return buildEconomyRecordFromProgressData(data, safeUpdatedAt)
    }

    fun buildEconomyRecordFromProgressData(
        data: ProgressData,
        updatedAtMs: Long = data.updatedAtMs
    ): SyncEntityRecord {
        val safeUpdatedAt = updatedAtMs.coerceAtLeast(0L)
        val payload = JSONObject().apply {
            put("coins", data.coins)
            put("petLevel", (1 + data.petXp / 100).coerceAtLeast(1))
            put("petXp", data.petXp)
            put("activeTheme", data.activeTheme)
            put("activePet", data.activePet)
            put("unlockedThemes", JSONArray(data.unlockedThemes.toList()))
            put("unlockedPets", JSONArray(data.unlockedPets.toList()))
            put("unlockedAccessories", JSONArray(data.unlockedAccessories.toList()))
            put("equippedAccessories", JSONArray(data.equippedAccessories.toList()))
            put("streakDays", data.streakDays)
            put("totalFocusMinutes", data.totalFocusMinutes)
            put("lastStudyDate", data.lastStudyDate)
            put("updatedAtMs", safeUpdatedAt)
        }
        return SyncEntityRecord(
            id = FirestoreDocCodec.DOC_ECONOMY_SINGLETON,
            updatedAtMs = safeUpdatedAt,
            payloadJson = payload.toString()
        )
    }

    fun parseEconomyRecord(record: SyncEntityRecord): ProgressData? = runCatching {
        val o = JSONObject(record.payloadJson)
        fun readSet(key: String): Set<String> {
            val arr = o.optJSONArray(key) ?: return emptySet()
            return buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.isNotBlank()) add(v)
                }
            }
        }
        ProgressData(
            coins = o.optInt("coins", 0).coerceAtLeast(0),
            petXp = o.optInt("petXp", 0).coerceAtLeast(0),
            activeTheme = o.optString("activeTheme", AppThemeId.MIDNIGHT_OBSIDIAN.id),
            activePet = o.optString("activePet", StudyPetId.EMBER_FOX.id),
            unlockedThemes = readSet("unlockedThemes"),
            unlockedPets = readSet("unlockedPets"),
            unlockedAccessories = readSet("unlockedAccessories"),
            equippedAccessories = readSet("equippedAccessories"),
            streakDays = o.optInt("streakDays", 0).coerceAtLeast(0),
            totalFocusMinutes = o.optInt("totalFocusMinutes", 0).coerceAtLeast(0),
            lastStudyDate = o.optString("lastStudyDate", ""),
            updatedAtMs = o.optLong("updatedAtMs", record.updatedAtMs).coerceAtLeast(0L)
        )
    }.getOrNull()
}
