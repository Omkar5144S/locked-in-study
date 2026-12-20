package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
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
    const val COLLECTION_STREAK_STATE = "streak_state"
    const val COLLECTION_DECKS = "decks"
    const val DOC_PREFS_SINGLETON = "settings"
    const val DOC_FOCUS_GOAL_SINGLETON = "default"
    const val DOC_STREAK_SINGLETON = "current"

    val COLLECTIONS: List<String> = listOf(
        "sessions",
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
        "decks",
        "prefs"
    )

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
    KEEP_LOCAL,
    MERGE_STREAK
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
    ): Pair<FirestoreSyncAction, SyncEntityRecord?> {
        if (local == null && cloud == null) return FirestoreSyncAction.KEEP_LOCAL to null
        if (local != null && cloud == null) return FirestoreSyncAction.PUSH_LOCAL to local
        if (local == null && cloud != null) return FirestoreSyncAction.PULL_CLOUD to cloud
        val l = local!!
        val c = cloud!!
        if (collection == FirestoreDocCodec.COLLECTION_STREAK_STATE) {
            return FirestoreSyncAction.MERGE_STREAK to mergeStreakRecord(l, c)
        }
        return when {
            l.updatedAtMs > c.updatedAtMs -> FirestoreSyncAction.PUSH_LOCAL to l
            c.updatedAtMs > l.updatedAtMs -> FirestoreSyncAction.PULL_CLOUD to c
            else -> FirestoreSyncAction.KEEP_LOCAL to l
        }
    }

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

    private const val DEBOUNCE_MS = 5_000L
    private const val META_DOC_ID = "sync_meta"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private var debounceJob: Job? = null
    private var metaListener: ListenerRegistration? = null
    @Volatile
    private var persistenceConfigured = false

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

    fun canSync(context: Context): Boolean =
        resolveSyncUid(FirebaseAuth.getInstance().currentUser?.uid, AccountMigrationManager.isGuestMode(context)) != null

    internal fun resolveSyncUid(firebaseAuthUid: String?, isGuest: Boolean): String? =
        firebaseAuthUid?.trim()?.takeIf { it.isNotEmpty() && !isGuest }

    internal const val FIREBASE_AUTH_REQUIRED_MESSAGE =
        "Firebase Auth not signed in — sign in again"

    private fun firestoreOrNull(): FirebaseFirestore? = runCatching {
        val db = FirebaseFirestore.getInstance()
        if (!persistenceConfigured) {
            synchronized(this) {
                if (!persistenceConfigured) {
                    runCatching {
                        db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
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
                        if (cloudMs > localMs) {
                            prefs(ctx).edit { putLong(KEY_LAST_SYNC_MS, cloudMs) }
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

    fun refreshUiState(context: Context) {
        val ctx = context.applicationContext
        val p = prefs(ctx)
        val email = AccountMigrationManager.getSignedInEmail(ctx).trim()
        val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        val lastSync = p.getLong(KEY_LAST_SYNC_MS, 0L)
        val autoSync = p.getBoolean(KEY_AUTO_SYNC, true)
        val isOnline = !OfflineStateManager.isOffline.value
        val current = _uiState.value

        val (kind, msg) = when {
            uid.isBlank() || AccountMigrationManager.isGuestMode(ctx) ->
                DriveSyncStatusKind.ERROR to FIREBASE_AUTH_REQUIRED_MESSAGE
            current.kind == DriveSyncStatusKind.SYNCING ->
                DriveSyncStatusKind.SYNCING to "Syncing..."
            !isOnline ->
                DriveSyncStatusKind.OFFLINE to "Offline · queued by Firestore"
            lastSync > 0L ->
                DriveSyncStatusKind.SYNCED to "Synced · ${formatRelativeAgo(lastSync)}"
            else ->
                DriveSyncStatusKind.IDLE to "Ready to sync"
        }
        _uiState.value = DriveSyncUiState(
            kind = kind,
            autoSyncEnabled = autoSync,
            lastSyncAtMs = lastSync,
            pendingQueueSize = 0,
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
    }

    fun onConnectivityRestored(context: Context) {
        val ctx = context.applicationContext
        refreshUiState(ctx)
        if (isAutoSyncEnabled(ctx) && canSync(ctx)) {
            scheduleDebouncedSync(ctx, delayMs = 1_000L)
        }
    }

    fun clearSyncStateOnSignOut(context: Context) {
        debounceJob?.cancel()
        debounceJob = null
        stopMetaListener()
        prefs(context).edit {
            remove(KEY_LAST_SYNC_MS)
            remove(KEY_LOCAL_MODIFIED_MS)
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
                val cloudPayload = downloadAllCollections(db, uid)

                val localHasData = localPayload.data.values.any { it.isNotEmpty() } || localPayload.prefs.isNotEmpty()
                val cloudHasData = cloudPayload.data.values.any { it.isNotEmpty() } || cloudPayload.prefs.isNotEmpty()

                val message = if (!isMigrationDone(ctx)) {
                    when (FirestoreConflictEngine.decideInitialMigration(localHasData, cloudHasData)) {
                        FirestoreConflictEngine.InitialMigrationDecision.SEED_LOCAL_TO_CLOUD -> {
                            pushPayloadBatched(db, uid, localPayload, now)
                            markSyncComplete(ctx, now)
                            "Initial seed uploaded to Firestore"
                        }
                        FirestoreConflictEngine.InitialMigrationDecision.PULL_AND_MERGE_FROM_CLOUD -> {
                            val merged = SyncConflictResolver.merge(localPayload, cloudPayload, now)
                            applyMergedPayload(ctx, merged)
                            pushPayloadBatched(db, uid, merged, now)
                            markSyncComplete(ctx, now)
                            "Migrated and merged with Firestore"
                        }
                        FirestoreConflictEngine.InitialMigrationDecision.NO_OP_BOTH_EMPTY -> {
                            markSyncComplete(ctx, now)
                            "Synced · just now"
                        }
                    }
                } else {
                    val toPush = linkedMapOf<String, List<SyncEntityRecord>>()
                    val toPull = linkedMapOf<String, List<SyncEntityRecord>>()

                    val allBuckets = (localPayload.data.keys + cloudPayload.data.keys).toSet()
                    for (bucket in allBuckets) {
                        val collection = FirestoreDocCodec.bucketToCollection(bucket)
                        val localById = localPayload.data[bucket].orEmpty().associateBy { it.id }
                        val cloudById = cloudPayload.data[bucket].orEmpty().associateBy { it.id }
                        val allIds = localById.keys + cloudById.keys
                        val pushList = mutableListOf<SyncEntityRecord>()
                        val pullList = mutableListOf<SyncEntityRecord>()
                        for (id in allIds) {
                            val (action, chosen) = FirestoreConflictEngine.resolveRecord(
                                collection = collection,
                                local = localById[id],
                                cloud = cloudById[id]
                            )
                            when (action) {
                                FirestoreSyncAction.PUSH_LOCAL -> chosen?.let { pushList.add(it) }
                                FirestoreSyncAction.PULL_CLOUD -> chosen?.let { pullList.add(it) }
                                FirestoreSyncAction.MERGE_STREAK -> chosen?.let {
                                    pushList.add(it)
                                    pullList.add(it)
                                }
                                FirestoreSyncAction.KEEP_LOCAL -> Unit
                            }
                        }
                        if (pushList.isNotEmpty()) toPush[bucket] = pushList
                        if (pullList.isNotEmpty()) toPull[bucket] = pullList
                    }

                    if (toPull.isNotEmpty() || cloudPayload.prefs.isNotEmpty()) {
                        val merged = SyncConflictResolver.merge(localPayload, cloudPayload, now)
                        applyMergedPayload(ctx, merged)
                    }
                    val pushPayload = SyncPayload(
                        version = SyncSerializer.SCHEMA_VERSION,
                        exportedAtMs = now,
                        updatedAtMs = now,
                        data = toPush,
                        prefs = SyncSerializer.filterSyncablePrefs(localPayload.prefs)
                    )
                    if (toPush.isNotEmpty() || pushPayload.prefs.isNotEmpty()) {
                        pushPayloadBatched(db, uid, pushPayload, now)
                    }
                    markSyncComplete(ctx, now)
                    "Synced · just now"
                }
                startMetaListener(ctx)
                message
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.ERROR,
                    message = err.message ?: "Firestore sync failed"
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
                val cloudPayload = downloadAllCollections(db, uid)
                val cloudHasData = cloudPayload.data.values.any { it.isNotEmpty() } || cloudPayload.prefs.isNotEmpty()
                if (!cloudHasData) {
                    throw IllegalStateException("No Firestore backup found for this account")
                }
                applyMergedPayload(ctx, cloudPayload, replace = true)
                val now = System.currentTimeMillis()
                markSyncComplete(ctx, now)
                "Restored from Firestore"
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    kind = DriveSyncStatusKind.ERROR,
                    message = err.message ?: "Download failed"
                )
            }
        }
    }

    private fun markSyncComplete(context: Context, nowMs: Long) {
        prefs(context).edit {
            putLong(KEY_LAST_SYNC_MS, nowMs)
            putBoolean(KEY_MIGRATION_V1_DONE, true)
        }
        _uiState.value = _uiState.value.copy(
            kind = DriveSyncStatusKind.SYNCED,
            lastSyncAtMs = nowMs,
            pendingQueueSize = 0,
            message = "Synced · just now",
            conflict = null
        )
    }

    private suspend fun downloadAllCollections(db: FirebaseFirestore, uid: String): SyncPayload {
        val userRef = db.collection("users").document(uid)
        val dataMap = linkedMapOf<String, List<SyncEntityRecord>>()
        val prefsMap = linkedMapOf<String, Any?>()

        for (collection in FirestoreDocCodec.COLLECTIONS) {
            if (collection == FirestoreDocCodec.COLLECTION_PREFS) {
                val snap = awaitTask {
                    userRef.collection(collection).document(FirestoreDocCodec.DOC_PREFS_SINGLETON).get()
                }
                snap.data?.forEach { (k, v) ->
                    if (k != "updatedAtMs" && SyncSerializer.isPrefKeySyncable(k) && v != null) {
                        prefsMap[k] = v
                    }
                }
                continue
            }
            val querySnap = awaitTask { userRef.collection(collection).get() }
            if (!querySnap.isEmpty) {
                val bucket = FirestoreDocCodec.collectionToBucket(collection)
                dataMap[bucket] = querySnap.documents.mapNotNull { doc ->
                    doc.data?.let { FirestoreDocCodec.mapToRecord(doc.id, it) }
                }
            }
        }
        return SyncPayload(
            version = SyncSerializer.SCHEMA_VERSION,
            exportedAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis(),
            data = dataMap,
            prefs = prefsMap
        )
    }

    private suspend fun pushPayloadBatched(
        db: FirebaseFirestore,
        uid: String,
        payload: SyncPayload,
        nowMs: Long
    ) {
        data class WriteOp(val collection: String, val docId: String, val data: Map<String, Any?>)
        val ops = mutableListOf<WriteOp>()

        for ((bucket, records) in payload.data) {
            val collection = FirestoreDocCodec.bucketToCollection(bucket)
            for (record in records) {
                val safeId = record.id.replace("/", "_").ifBlank { "doc_${ops.size}" }
                ops.add(WriteOp(collection, safeId, FirestoreDocCodec.recordToMap(record)))
            }
        }

        val syncablePrefs = SyncSerializer.filterSyncablePrefs(payload.prefs).toMutableMap()
        if (syncablePrefs.isNotEmpty()) {
            syncablePrefs["updatedAtMs"] = nowMs
            ops.add(WriteOp(FirestoreDocCodec.COLLECTION_PREFS, FirestoreDocCodec.DOC_PREFS_SINGLETON, syncablePrefs))
        }
        ops.add(WriteOp(FirestoreDocCodec.COLLECTION_PREFS, META_DOC_ID, mapOf("updatedAtMs" to nowMs)))

        val userRef = db.collection("users").document(uid)
        for (chunk in FirestoreConflictEngine.chunkForBatch(ops, FirestoreConflictEngine.MAX_BATCH_OPS)) {
            val batch = db.batch()
            for (op in chunk) {
                batch.set(userRef.collection(op.collection).document(op.docId), op.data, SetOptions.merge())
            }
            awaitTask { batch.commit() }
        }
    }

    private suspend fun buildLocalPayload(context: Context, updatedAtMs: Long): SyncPayload {
        val focusPrefs = context.getSharedPreferences(SyncRepository.PREFS_FOCUS, Context.MODE_PRIVATE)
        val syncablePrefs = SyncSerializer.filterSyncablePrefs(focusPrefs.all)
        val roomData = runCatching { SyncRoomBridge.exportAll(context) }.getOrDefault(emptyMap())
        return SyncPayload(
            version = SyncSerializer.SCHEMA_VERSION,
            exportedAtMs = updatedAtMs,
            updatedAtMs = updatedAtMs,
            data = roomData,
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
