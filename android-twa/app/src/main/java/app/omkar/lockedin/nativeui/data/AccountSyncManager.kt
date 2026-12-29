package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.ui.rooms.FirestoreQuotaGuard
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import androidx.core.content.edit

enum class AccountSyncState { GUEST, IDLE, SYNCING, SYNCED, OFFLINE, ERROR }

data class AccountSyncStatus(
    val state: AccountSyncState = AccountSyncState.GUEST,
    val lastSyncedAtMs: Long = 0L,
    val message: String = "Guest mode · local only"
)

data class AccountSyncOutcome(
    val pushed: Boolean,
    val pulled: Boolean,
    val studyEntriesMerged: Int,
    val message: String
)

/**
 * Multi-device account sync + guest-to-account migration over Firestore REST.
 *
 * One document per account: `users/{uid}/sync/state`, holding a gzipped+base64
 * [AccountSyncSnapshot]. The merge rules live in [AccountSyncMerge] (pure, unit-tested);
 * this object only moves bytes and rewrites `SharedPreferences`.
 *
 * Guarantees:
 *  - Study history is additive, so a device can never erase another device's sessions.
 *  - A fresh install (no local progress) adopts the cloud copy instead of overwriting it
 *    with local defaults.
 *  - Guest data present before sign-in is merged into the account document on the first
 *    successful sync after auth, then pushed on every later local change.
 *  - Offline / rate-limited devices keep working from local state; the next tick retries.
 */
object AccountSyncManager {

    private const val PREFS_SYNC = "lockedin_account_sync_v1"
    private const val PREFS_FOCUS = "lockedin_native_focus"
    private const val PREFS_ECONOMY = "lockedin_economy_store"

    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_STAMPS = "setting_stamps_json"
    private const val KEY_SEEN = "setting_seen_json"
    private const val KEY_ECONOMY_STAMP = "economy_stamp_ms"
    private const val KEY_ECONOMY_SEEN = "economy_seen_json"
    private const val KEY_LAST_UID = "last_sync_uid"
    private const val KEY_LAST_SYNC_AT = "last_sync_at_ms"
    private const val KEY_LAST_MESSAGE = "last_sync_message"
    private const val KEY_LAST_STATE = "last_sync_state"
    private const val KEY_LEGACY_MIGRATION_OFFSET = "legacy_migration_offset"
    private const val KEY_LEGACY_MIGRATION_PENDING = "legacy_migration_pending"
    private const val KEY_LEGACY_MIGRATED_COUNT = "legacy_sessions_migrated"
    private const val KEY_LEGACY_PENDING_COUNT = "legacy_sessions_pending"
    internal const val LEGACY_MIGRATION_CHUNK_SIZE = 200

    private const val PROJECT_ID = FirebaseRoomsRepositoryProjectId.PROJECT_ID
    private const val WEB_API_KEY = FirebaseRoomsRepositoryProjectId.WEB_API_KEY
    private const val DOC_COLLECTION = "sync"
    private const val DOC_ID = "state"

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val POLL_INTERVAL_MS = 45_000L
    internal const val FIRESTORE_FAILURE_THRESHOLD = 3
    private const val REQUEST_DEBOUNCE_MS = 1_500L
    private const val MAX_PAYLOAD_CHARS = 800_000

    // Study-owned keys handled by the structured study section (not as flat settings).
    private val STUDY_OWNED_KEYS = setOf(
        StudyHistoryStore.KEY_DAILY_MINUTES_JSON,
        StudyHistoryStore.KEY_SESSIONS_JSON,
        StudyHistoryStore.KEY_BREAK_SESSIONS_JSON,
        StudyHistoryStore.KEY_LECTURE_CHECKPOINTS_JSON,
        StudyHistoryStore.KEY_RESOLVED_MISTAKES,
        "mistake_media_v1"
    )

    // Device-local only: live timer anchor, derived streak/today values, local caches.
    private val DEVICE_LOCAL_KEYS = setOf(
        "focus_session_anchor",
        StudyHistoryStore.KEY_TODAY_MINUTES,
        StudyHistoryStore.KEY_TODAY_DATE,
        StudyHistoryStore.KEY_STREAK_DAYS,
        StudyHistoryStore.KEY_LAST_STREAK_DATE
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private var loopJob: Job? = null
    private var requestJob: Job? = null
    private var onApplied: (() -> Unit)? = null
    private var appContext: Context? = null

    private val _status = MutableStateFlow(AccountSyncStatus())
    val status: StateFlow<AccountSyncStatus> = _status.asStateFlow()

    // ---------- public entry points ----------

    /** Hotfix Rec #2: True while a chunked legacy study migration has pending sessions. */
    fun isLegacyMigrationPending(context: Context): Boolean =
        syncPrefs(context).getBoolean(KEY_LEGACY_MIGRATION_PENDING, false)

    /** Hotfix Rec #2: Non-PII migration progress telemetry counters. */
    fun legacyMigrationTelemetry(context: Context): Map<String, Long> {
        val p = syncPrefs(context)
        return mapOf(
            "sessions_migrated" to p.getLong(KEY_LEGACY_MIGRATED_COUNT, 0L),
            "sessions_pending" to p.getLong(KEY_LEGACY_PENDING_COUNT, 0L)
        )
    }

    /** Returns the next chunk of sorted legacy records and the updated offset. */
    internal fun nextMigrationChunk(
        records: List<SyncEntityRecord>,
        offset: Int,
        chunkSize: Int = LEGACY_MIGRATION_CHUNK_SIZE
    ): Pair<List<SyncEntityRecord>, Int> {
        val sorted = records.sortedBy { it.id }
        val safeOffset = offset.coerceIn(0, sorted.size)
        val chunk = sorted.drop(safeOffset).take(chunkSize.coerceAtLeast(1))
        return chunk to (safeOffset + chunk.size)
    }

    /** True only when AccountSyncManager should act as fallback (Firestore inactive or failed 3x). */
    internal fun shouldRunFallback(
        firestoreActive: Boolean,
        consecutiveFirestoreFailures: Int
    ): Boolean = !firestoreActive || consecutiveFirestoreFailures >= FIRESTORE_FAILURE_THRESHOLD

    /** True only for a signed-in (non-guest) Firebase user. */
    fun isSyncEnabled(context: Context): Boolean {
        if (AccountMigrationManager.isGuestMode(context)) return false
        if (AccountMigrationManager.getSignedInEmail(context).isBlank()) return false
        return PresenceAuth.getUid(context).isNotBlank() || PresenceAuth.getIdToken(context).isNotBlank()
    }

    /**
     * Starts the foreground sync loop. [onApplied] runs on the main thread whenever a pull
     * changed local state, so the dashboard can refresh without a manual reload.
     */
    fun start(context: Context, onApplied: (() -> Unit)? = null) {
        val ctx = context.applicationContext
        appContext = ctx
        this.onApplied = onApplied
        if (loopJob?.isActive == true) {
            scope.launch { syncOnce(ctx) }
            return
        }
        loopJob = scope.launch {
            while (isActive) {
                val active = appContext ?: break
                syncOnce(active)
                delay(if (isSyncEnabled(active)) POLL_INTERVAL_MS else 60_000L)
            }
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
    }

    /**
     * Debounced sync after a local write (session saved, settings changed, ...).
     *
     * Sprint 1 quarantine: sync reads SharedPreferences directly. Room is
     * source of truth for app reads (Phases 1-4a). Multi-device merge and
     * sync-from-Room migration are Phase 6 (Sprint 2) work. Do not modify
     * sync behavior in Sprint 1.
     */
    fun requestSync(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!isSyncEnabled(ctx)) return
        if (!shouldRunFallback(
                FirestoreSyncManager.isFirestoreActiveForDedupe(ctx),
                FirestoreSyncManager.consecutiveFailureCount()
            )
        ) return
        requestJob?.cancel()
        requestJob = scope.launch {
            delay(REQUEST_DEBOUNCE_MS)
            syncOnce(ctx)
        }
    }

    /** Runs after a successful sign-in or guest-to-Google link. */
    fun onSignedIn(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!shouldRunFallback(
                FirestoreSyncManager.isFirestoreActiveForDedupe(ctx),
                FirestoreSyncManager.consecutiveFailureCount()
            )
        ) return
        requestJob?.cancel()
        requestJob = scope.launch {
            delay(500L)
            syncOnce(ctx)
        }
    }

    fun onSignedOut() {
        stop()
        requestJob?.cancel()
        requestJob = null
        _status.value = AccountSyncStatus()
    }

    internal fun resolveStatusMessage(
        hasUser: Boolean,
        isAnonymous: Boolean,
        email: String?
    ): String = when {
        hasUser && !isAnonymous && !email.isNullOrBlank() -> "Waiting to sync"
        !hasUser -> "Not signed in"
        hasUser && isAnonymous -> "Guest mode · local only"
        else -> "Not signed in"
    }

    private fun resolveCurrentAuthFallbackMessage(): String {
        val user = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        }.getOrNull()
        return resolveStatusMessage(
            hasUser = user != null,
            isAnonymous = user?.isAnonymous == true,
            email = user?.email
        )
    }

    fun lastStatus(context: Context): AccountSyncStatus {
        val p = syncPrefs(context)
        val state = runCatching {
            AccountSyncState.valueOf(p.getString(KEY_LAST_STATE, null) ?: AccountSyncState.GUEST.name)
        }.getOrDefault(AccountSyncState.GUEST)
        val storedMsg = p.getString(KEY_LAST_MESSAGE, null)
        val fallbackMsg = resolveCurrentAuthFallbackMessage()
        val message = when {
            storedMsg.isNullOrBlank() -> fallbackMsg
            storedMsg.contains("Guest mode", ignoreCase = true) && fallbackMsg == "Waiting to sync" -> fallbackMsg
            else -> storedMsg
        }
        return AccountSyncStatus(
            state = state,
            lastSyncedAtMs = p.getLong(KEY_LAST_SYNC_AT, 0L),
            message = message
        )
    }

    // ---------- sync cycle ----------

    private suspend fun syncOnce(context: Context) {
        if (!isSyncEnabled(context)) {
            publish(context, AccountSyncState.GUEST, resolveCurrentAuthFallbackMessage())
            return
        }
        if (!shouldRunFallback(
                FirestoreSyncManager.isFirestoreActiveForDedupe(context),
                FirestoreSyncManager.consecutiveFailureCount()
            )
        ) {
            return
        }
        val result = syncNow(context)
        result.onFailure { error ->
            val message = error.localizedMessage ?: "Cloud sync unavailable"
            publish(context, AccountSyncState.OFFLINE, message)
        }
    }

    /** One read-merge-write cycle. Safe to call concurrently (single-flight). */
    suspend fun syncNow(context: Context): Result<AccountSyncOutcome> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                if (!isSyncEnabled(context)) {
                    publish(context, AccountSyncState.GUEST, resolveCurrentAuthFallbackMessage())
                    error("Sign in to sync your account.")
                }
                if (PresenceAuth.getApiKey(context).isBlank()) {
                    PresenceAuth.configure(context, WEB_API_KEY)
                }
                val (token, uid) = PresenceAuth.getTokenAndUid(context)
                if (token.isNullOrBlank() || uid.isBlank()) {
                    publish(context, AccountSyncState.OFFLINE, "Offline · will retry")
                    error("Cloud sync needs a network connection and a signed-in account.")
                }
                publish(context, AccountSyncState.SYNCING, "Syncing…")

                val quota = FirestoreQuotaGuard(context)
                if (!quota.tryConsume(isRead = true)) {
                    publish(context, AccountSyncState.OFFLINE, FirestoreQuotaGuard.SAVED_MESSAGE)
                    error(FirestoreQuotaGuard.SAVED_MESSAGE)
                }

                val remote = fetchRemote(context, token, uid).getOrThrow()
                // M-13 + Hotfix Rec #2: Chunked, resumable migration of legacy study sessions into `sessions`.
                val legacyRecords = if (remote != null && remote.schemaVersion < AccountSyncMerge.SCHEMA_VERSION_SLIM) {
                    AccountSyncMerge.extractLegacyStudyRecords(remote)
                } else {
                    emptyList()
                }
                var migrationStillPending = false
                if (legacyRecords.isNotEmpty()) {
                    val p = syncPrefs(context)
                    val offset = p.getInt(KEY_LEGACY_MIGRATION_OFFSET, 0)
                    val (chunk, nextOffset) = nextMigrationChunk(legacyRecords, offset)
                    if (chunk.isNotEmpty()) {
                        val migratedCount = FirestoreSyncManager.migrateLegacySessions(context, uid, chunk)
                        if (migratedCount == 0) {
                            p.edit {
                                putBoolean(KEY_LEGACY_MIGRATION_PENDING, true)
                                putLong(KEY_LEGACY_PENDING_COUNT, (legacyRecords.size - offset).coerceAtLeast(0).toLong())
                            }
                            migrationStillPending = true
                            publish(context, AccountSyncState.SYNCING, "Legacy migration paused — will retry next sync")
                        } else {
                            val remaining = (legacyRecords.size - nextOffset).coerceAtLeast(0)
                            migrationStillPending = remaining > 0
                            p.edit {
                                putInt(KEY_LEGACY_MIGRATION_OFFSET, if (remaining > 0) nextOffset else 0)
                                putBoolean(KEY_LEGACY_MIGRATION_PENDING, remaining > 0)
                                putLong(KEY_LEGACY_MIGRATED_COUNT, nextOffset.toLong())
                                putLong(KEY_LEGACY_PENDING_COUNT, remaining.toLong())
                            }
                            publish(
                                context,
                                AccountSyncState.SYNCING,
                                "Migrated $nextOffset/${legacyRecords.size} legacy session(s)"
                            )
                        }
                    } else {
                        p.edit {
                            putInt(KEY_LEGACY_MIGRATION_OFFSET, 0)
                            putBoolean(KEY_LEGACY_MIGRATION_PENDING, false)
                            putLong(KEY_LEGACY_MIGRATED_COUNT, legacyRecords.size.toLong())
                            putLong(KEY_LEGACY_PENDING_COUNT, 0L)
                        }
                    }
                } else if (isLegacyMigrationPending(context)) {
                    syncPrefs(context).edit {
                        putInt(KEY_LEGACY_MIGRATION_OFFSET, 0)
                        putBoolean(KEY_LEGACY_MIGRATION_PENDING, false)
                        putLong(KEY_LEGACY_PENDING_COUNT, 0L)
                    }
                }

                val studySignatureAtBuild = studySignature(context)
                val local = buildLocalSnapshot(context).copy(
                    uid = uid,
                    deviceId = deviceId(context),
                    schemaVersion = AccountSyncMerge.SCHEMA_VERSION_SLIM
                )
                val previousUid = syncPrefs(context).getString(KEY_LAST_UID, "").orEmpty()
                val pristine = !AccountSyncMerge.hasMeaningfulLocalData(local) ||
                    (previousUid.isNotBlank() && previousUid != uid && !hasLocalStudy(local))

                val outcome = AccountSyncMerge.merge(
                    local = local,
                    remote = remote,
                    nowMs = System.currentTimeMillis(),
                    localPristine = pristine
                )
                val merged = outcome.snapshot.copy(schemaVersion = AccountSyncMerge.SCHEMA_VERSION_SLIM)
                val mergedFingerprint = fingerprint(merged)

                val localChanged = fingerprint(local) != mergedFingerprint
                // Never clobber a session that was recorded while this cycle was in flight:
                // if local study data changed after the snapshot was taken, wait for next tick.
                val applied = localChanged && studySignature(context) == studySignatureAtBuild
                if (applied) applySnapshot(context, merged)

                val remoteNeedsSlimUpgrade = remote != null &&
                    remote.schemaVersion < AccountSyncMerge.SCHEMA_VERSION_SLIM &&
                    !migrationStillPending
                val remoteStale = (remote == null || remoteNeedsSlimUpgrade || fingerprint(remote) != mergedFingerprint) &&
                    !migrationStillPending
                var pushed = false
                if (remoteStale && quota.tryConsume(isRead = false)) {
                    pushRemote(context, token, uid, merged).getOrThrow()
                    pushed = true
                }

                val nowMs = System.currentTimeMillis()
                syncPrefs(context).edit { putString(KEY_LAST_UID, uid); putLong(KEY_LAST_SYNC_AT, nowMs) }

                val message = when {
                    pushed && applied -> "Synced · merged ${outcome.studyEntriesAdded} record(s)"
                    pushed -> "Synced to cloud"
                    applied -> "Restored from cloud"
                    else -> "Up to date"
                }
                publish(context, AccountSyncState.SYNCED, message)

                if (applied) withContext(Dispatchers.Main.immediate) { onApplied?.invoke() }

                AccountSyncOutcome(
                    pushed = pushed,
                    pulled = applied,
                    studyEntriesMerged = outcome.studyEntriesAdded,
                    message = message
                )
            }.onFailure { error ->
                if (error is IllegalStateException && error.message == FirestoreQuotaGuard.SAVED_MESSAGE) {
                    // Already published; keep local-first behaviour.
                }
            }
        }
    }

    private fun hasLocalStudy(snapshot: AccountSyncSnapshot): Boolean = snapshot.study.hasProgress

    /** Cheap fingerprint of the study blobs, used to detect writes that race a sync cycle. */
    private fun studySignature(context: Context): String {
        val prefs = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        val checkpointsMap = readCheckpointsFromRoom(context)
        return buildString {
            append(prefs.getString(StudyHistoryStore.KEY_DAILY_MINUTES_JSON, null).orEmpty())
            append('|')
            append(prefs.getString(StudyHistoryStore.KEY_SESSIONS_JSON, null).orEmpty())
            append('|')
            append(prefs.getString(StudyHistoryStore.KEY_BREAK_SESSIONS_JSON, null).orEmpty())
            append('|')
            append(checkpointsMap.size)
            append('|')
            append(prefs.getStringSet(StudyHistoryStore.KEY_RESOLVED_MISTAKES, emptySet())?.sorted().orEmpty())
        }
    }

    private fun publish(context: Context, state: AccountSyncState, message: String) {
        _status.value = AccountSyncStatus(
            state = state,
            lastSyncedAtMs = System.currentTimeMillis(),
            message = message
        )
        if (state == AccountSyncState.SYNCING) return
        syncPrefs(context).edit { putString(KEY_LAST_STATE, state.name); putString(KEY_LAST_MESSAGE, message) }
    }

    // ---------- local snapshot ----------

    /**
     * H-05 Step 2 (v3.5.31): Defense-in-depth prefs filter for fallback snapshots using
     * canonical [SyncSerializer.isPrefKeySyncable] in addition to study/device-local exclusions.
     */
    internal fun shouldIncludePrefInSnapshot(file: String, key: String): Boolean {
        if (file == StudyHistoryStore.PREFS_NAME && key in STUDY_OWNED_KEYS) return false
        if (file == StudyHistoryStore.PREFS_NAME && key in DEVICE_LOCAL_KEYS) return false
        return SyncSerializer.isPrefKeySyncable(key)
    }

    fun buildLocalSnapshot(context: Context): AccountSyncSnapshot {
        val nowMs = System.currentTimeMillis()
        val syncPrefs = syncPrefs(context)
        val stamps = readJsonMap(syncPrefs.getString(KEY_STAMPS, null))
        val seen = readStringMap(syncPrefs.getString(KEY_SEEN, null))
        val newStamps = stamps.toMutableMap()
        val newSeen = seen.toMutableMap()

        val nativePrefs = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        val focusPrefs = context.getSharedPreferences(PREFS_FOCUS, Context.MODE_PRIVATE)
        val settings = LinkedHashMap<String, StampedValue>()

        for ((file, prefs) in listOf(
            StudyHistoryStore.PREFS_NAME to nativePrefs,
            PREFS_FOCUS to focusPrefs
        )) {
            val storedValues = prefs.getAll()
            for (key in storedValues.keys) {
                val value = storedValues[key] ?: continue
                if (!shouldIncludePrefInSnapshot(file, key)) continue
                val encoded = encodePrefValue(value) ?: continue
                val composite = AccountSyncMerge.settingKey(file, key)
                val unchanged = seen[composite] == encoded
                val stamp = if (unchanged) stamps[composite] ?: nowMs else nowMs
                newStamps[composite] = stamp
                newSeen[composite] = encoded
                settings[composite] = StampedValue(encoded, stamp)
            }
        }
        newStamps.keys.retainAll(settings.keys)
        newSeen.keys.retainAll(settings.keys)
        syncPrefs.edit()
            .putString(KEY_STAMPS, writeJsonMap(newStamps))
            .putString(KEY_SEEN, writeStringMap(newSeen))
            .apply()

        // `exportedAtMs` changes on every export, so it is stripped before comparing/merging.
        // Without this the local economy blob would look "newer" on every pass.
        val economyJson = normalizeEconomyJson(
            runCatching { EconomyAndPetStore.exportBackupJson(context) }.getOrDefault("")
        )
        val economySeen = syncPrefs.getString(KEY_ECONOMY_SEEN, "").orEmpty()
        val economyStamp = if (economySeen == economyJson) {
            syncPrefs.getLong(KEY_ECONOMY_STAMP, nowMs)
        } else {
            nowMs.also {
                syncPrefs.edit { putString(KEY_ECONOMY_SEEN, economyJson); putLong(KEY_ECONOMY_STAMP, it) }
            }
        }

        val study = StudySyncData(
            updatedAtMs = nowMs,
            dailyMinutes = parseIntMap(nativePrefs.getString(StudyHistoryStore.KEY_DAILY_MINUTES_JSON, null)),
            sessions = parseEntryMap(nativePrefs.getString(StudyHistoryStore.KEY_SESSIONS_JSON, null)),
            powerBreaks = parseEntryMap(nativePrefs.getString(StudyHistoryStore.KEY_BREAK_SESSIONS_JSON, null)),
            checkpoints = readCheckpointsFromRoom(context),
            resolvedMistakes = nativePrefs
                .getStringSet(StudyHistoryStore.KEY_RESOLVED_MISTAKES, emptySet())
                ?.toSet() ?: emptySet()
        )

        return AccountSyncSnapshot(
            uid = PresenceAuth.getUid(context),
            deviceId = deviceId(context),
            updatedAtMs = nowMs,
            study = study,
            settings = settings,
            economy = EconomySyncData(
                updatedAtMs = economyStamp,
                backupJson = economyJson,
                progressPoints = economyProgressPoints(economyJson)
            )
        )
    }

    // ---------- Room lecture checkpoints (Milestone F15) ----------

    private fun readCheckpointsFromRoom(context: Context): Map<String, List<SyncEntry>> {
        val dao = (context.applicationContext as? app.omkar.lockedin.Application)
            ?.getContainer()?.database?.lectureCheckpointDao() ?: return emptyMap()
        return runCatching {
            kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                dao.getAll().groupBy { it.dateKey }.mapValues { (_, rows) ->
                    rows.map { row ->
                        SyncEntry(
                            id = row.id,
                            timestampMs = row.timestampMs,
                            payload = JSONObject()
                                .put("subject", row.subject)
                                .put("note", row.note)
                                .put("ts", row.timestampMs)
                                .toString()
                        )
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun writeCheckpointsToRoom(context: Context, checkpoints: Map<String, List<SyncEntry>>) {
        val dao = (context.applicationContext as? app.omkar.lockedin.Application)
            ?.getContainer()?.database?.lectureCheckpointDao() ?: return
        runCatching {
            val entities = checkpoints.flatMap { (dateKey, items) ->
                items.mapNotNull { entry ->
                    runCatching {
                        val obj = JSONObject(entry.payload)
                        val subject = obj.optString("subject", "General")
                        val note = obj.optString("note", "")
                        val ts = if (entry.timestampMs > 0L) entry.timestampMs else obj.optLong("ts", obj.optLong("timestampMs", 0L))
                        app.omkar.lockedin.data.db.LectureCheckpointEntity(
                            id = entry.id.ifBlank { "$dateKey:$ts:${note.hashCode()}" },
                            dateKey = dateKey,
                            subject = subject,
                            note = note,
                            timestampMs = ts
                        )
                    }.getOrNull()
                }
            }
            if (entities.isNotEmpty()) {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                    dao.upsertAll(entities)
                }
            }
        }
    }

    // ---------- local apply ----------

    fun applySnapshot(context: Context, snapshot: AccountSyncSnapshot) {
        val nativePrefs = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        val today = StudyHistoryStore.todayKey()
        val todayMinutes = snapshot.study.dailyMinutes[today] ?: 0
        val streak = StudyHistoryStore.computeCurrentStreak(snapshot.study.dailyMinutes, today)

        nativePrefs.edit()
            .putString(StudyHistoryStore.KEY_DAILY_MINUTES_JSON, writeIntMap(snapshot.study.dailyMinutes))
            .putString(StudyHistoryStore.KEY_SESSIONS_JSON, writeEntryMap(snapshot.study.sessions))
            .putString(StudyHistoryStore.KEY_BREAK_SESSIONS_JSON, writeEntryMap(snapshot.study.powerBreaks))
            .remove(StudyHistoryStore.KEY_LECTURE_CHECKPOINTS_JSON)
            .putStringSet(StudyHistoryStore.KEY_RESOLVED_MISTAKES, snapshot.study.resolvedMistakes)
            .putString(StudyHistoryStore.KEY_TODAY_DATE, today)
            .putInt(StudyHistoryStore.KEY_TODAY_MINUTES, todayMinutes)
            .putInt(StudyHistoryStore.KEY_STREAK_DAYS, streak)
            .apply()

        if (snapshot.study.checkpoints.isNotEmpty()) {
            writeCheckpointsToRoom(context, snapshot.study.checkpoints)
        }

        if (snapshot.economy.backupJson.isNotBlank()) {
            runCatching { EconomyAndPetStore.importBackupJson(context, snapshot.economy.backupJson) }
        }

        val byFile = snapshot.settings.entries
            .mapNotNull { (composite, stamped) ->
                AccountSyncMerge.splitSettingKey(composite)?.let { (file, key) ->
                    Triple(file, key, stamped)
                }
            }
            .groupBy { it.first }

        for ((file, entries) in byFile) {
            val prefs = context.getSharedPreferences(file, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            for ((_, key, stamped) in entries) {
                applyPrefValue(editor, key, stamped.value)
            }
            editor.apply()
        }

        // Persist the merged stamps/values as the new local baseline. Without this, every pass
        // would rebuild different stamps and re-push an unchanged snapshot forever.
        val stamps = LinkedHashMap<String, Long>()
        val seen = LinkedHashMap<String, String>()
        for ((key, stamped) in snapshot.settings) {
            stamps[key] = stamped.updatedAtMs
            seen[key] = stamped.value
        }
        syncPrefs(context).edit()
            .putString(KEY_STAMPS, writeJsonMap(stamps))
            .putString(KEY_SEEN, writeStringMap(seen))
            .putString(KEY_ECONOMY_SEEN, snapshot.economy.backupJson)
            .putLong(KEY_ECONOMY_STAMP, snapshot.economy.updatedAtMs)
            .apply()
    }

    /** Removes the volatile export timestamp so the blob is comparable across exports. */
    private fun normalizeEconomyJson(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(raw)
            obj.remove("exportedAtMs")
            obj.toString()
        }.getOrDefault(raw)
    }

    // ---------- transport ----------

    private fun docUrl(uid: String): String =
        "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents" +
            "/users/${URLEncoder.encode(uid, "UTF-8")}/$DOC_COLLECTION/$DOC_ID"

    private fun fetchRemote(
        context: Context,
        token: String,
        uid: String
    ): Result<AccountSyncSnapshot?> = runCatching {
        val (code, body) = http("GET", "${docUrl(uid)}?key=${URLEncoder.encode(WEB_API_KEY, "UTF-8")}", null, token)
        when {
            code == 404 -> null
            code == 401 || code == 403 -> {
                PresenceAuth.invalidateToken(context)
                error("Session expired. Sign in again to sync.")
            }
            code !in 200..299 -> error("Cloud read failed (HTTP $code)")
            else -> {
                val payload = JSONObject(body)
                    .optJSONObject("fields")
                    ?.optJSONObject("payload")
                    ?.optString("stringValue")
                    .orEmpty()
                if (payload.isBlank()) null else decodeSnapshot(payload)
            }
        }
    }

    private fun pushRemote(
        context: Context,
        token: String,
        uid: String,
        snapshot: AccountSyncSnapshot
    ): Result<Unit> = runCatching {
        val encoded = encodeSnapshot(context, snapshot)
        val fields = JSONObject().apply {
            put("schema", JSONObject().put("stringValue", AccountSyncMerge.SCHEMA))
            put("payload", JSONObject().put("stringValue", encoded))
            put("updatedAtMs", JSONObject().put("integerValue", snapshot.updatedAtMs.toString()))
            put("deviceId", JSONObject().put("stringValue", snapshot.deviceId.take(80)))
            put("uid", JSONObject().put("stringValue", snapshot.uid.take(128)))
        }
        val url = "${docUrl(uid)}?key=${URLEncoder.encode(WEB_API_KEY, "UTF-8")}"
        val (code, body) = http("PATCH", url, JSONObject().put("fields", fields).toString(), token)
        when {
            code == 401 || code == 403 -> {
                PresenceAuth.invalidateToken(context)
                error("Session expired. Sign in again to sync.")
            }
            code !in 200..299 -> error("Cloud write failed (HTTP $code ${body.take(120)})")
            else -> Unit
        }
    }

    /** gzip+base64, dropping the oldest study days until the document fits the field limit. */
    private fun encodeSnapshot(context: Context, snapshot: AccountSyncSnapshot): String {
        // M-13: Do not silently drop study days. Snapshot v2 keeps settings/economy only;
        // study history lives in the `sessions` Firestore collection.
        val raw = snapshotToJson(snapshot).toString()
        val encoded = Base64.encodeToString(
            NotesStorage.gzipCompress(raw),
            Base64.NO_WRAP
        )
        if (encoded.length > MAX_PAYLOAD_CHARS) {
            error("Account snapshot exceeds limit (${encoded.length}/$MAX_PAYLOAD_CHARS chars) without study history.")
        }
        return encoded
    }

    private fun decodeSnapshot(payload: String): AccountSyncSnapshot {
        val gz = Base64.decode(payload, Base64.NO_WRAP)
        val raw = NotesStorage.gzipDecompress(gz)
        return snapshotFromJson(JSONObject(raw))
    }

    private fun http(
        method: String,
        urlString: String,
        body: String?,
        token: String
    ): Pair<Int, String> {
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
                    outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { input ->
                val buffer = ByteArrayOutputStream()
                input.copyTo(buffer)
                buffer.toString("UTF-8")
            }.orEmpty()
            code to text
        } finally {
            conn?.disconnect()
        }
    }

    // ---------- JSON mapping ----------

    internal fun encodeSnapshotForTest(snapshot: AccountSyncSnapshot): String {
        val raw = snapshotToJson(snapshot).toString()
        if (raw.length > MAX_PAYLOAD_CHARS) {
            error("Account snapshot exceeds limit (${raw.length}/$MAX_PAYLOAD_CHARS chars) without study history.")
        }
        return raw
    }

    internal fun snapshotToJson(snapshot: AccountSyncSnapshot): JSONObject = JSONObject().apply {
        put("schema", AccountSyncMerge.SCHEMA)
        put("schemaVersion", snapshot.schemaVersion)
        put("uid", snapshot.uid)
        put("deviceId", snapshot.deviceId)
        put("updatedAtMs", snapshot.updatedAtMs)
        // M-13: Slim snapshots (v2+) omit study history; legacy v1 keeps it for compat.
        if (snapshot.schemaVersion < AccountSyncMerge.SCHEMA_VERSION_SLIM) {
            put("study", JSONObject().apply {
                put("updatedAtMs", snapshot.study.updatedAtMs)
                put("dailyMinutes", JSONObject().apply {
                    for ((date, minutes) in snapshot.study.dailyMinutes) put(date, minutes)
                })
                put("sessions", entryMapToJson(snapshot.study.sessions))
                put("powerBreaks", entryMapToJson(snapshot.study.powerBreaks))
                put("checkpoints", entryMapToJson(snapshot.study.checkpoints))
                put("resolvedMistakes", JSONArray(snapshot.study.resolvedMistakes.sorted()))
            })
        }
        put("settings", JSONObject().apply {
            for ((key, value) in snapshot.settings) {
                put(key, JSONObject().put("v", value.value).put("t", value.updatedAtMs))
            }
        })
        put("economy", JSONObject().apply {
            put("updatedAtMs", snapshot.economy.updatedAtMs)
            put("backupJson", snapshot.economy.backupJson)
            put("progressPoints", snapshot.economy.progressPoints)
        })
    }

    internal fun snapshotFromJson(json: JSONObject): AccountSyncSnapshot {
        if (json.optString("schema") != AccountSyncMerge.SCHEMA) {
            error("Unsupported cloud snapshot schema.")
        }
        val studyJson = json.optJSONObject("study") ?: JSONObject()
        val settingsJson = json.optJSONObject("settings") ?: JSONObject()
        val economyJson = json.optJSONObject("economy") ?: JSONObject()
        val settings = LinkedHashMap<String, StampedValue>()
        val settingKeys = settingsJson.keys()
        while (settingKeys.hasNext()) {
            val key = settingKeys.next()
            val item = settingsJson.optJSONObject(key) ?: continue
            val value = item.optString("v", "")
            if (!AccountSyncMerge.isSupportedValue(value)) continue
            settings[key] = StampedValue(
                value = value,
                updatedAtMs = item.optLong("t", 0L)
            )
        }
        val schemaVersion = json.optInt("schemaVersion", AccountSyncMerge.SCHEMA_VERSION_LEGACY)
        return AccountSyncSnapshot(
            uid = json.optString("uid", ""),
            deviceId = json.optString("deviceId", ""),
            updatedAtMs = json.optLong("updatedAtMs", 0L),
            study = StudySyncData(
                updatedAtMs = studyJson.optLong("updatedAtMs", 0L),
                dailyMinutes = optIntMap(studyJson.optJSONObject("dailyMinutes")),
                sessions = optEntryMap(studyJson.optJSONObject("sessions")),
                powerBreaks = optEntryMap(studyJson.optJSONObject("powerBreaks")),
                checkpoints = optEntryMap(studyJson.optJSONObject("checkpoints")),
                resolvedMistakes = optStringSet(studyJson.optJSONArray("resolvedMistakes"))
            ),
            settings = settings,
            economy = EconomySyncData(
                updatedAtMs = economyJson.optLong("updatedAtMs", 0L),
                backupJson = economyJson.optString("backupJson", ""),
                progressPoints = economyJson.optInt("progressPoints", 0)
            ),
            schemaVersion = schemaVersion
        )
    }

    /** Content hash of everything that matters for merge equality (ignores clock/device fields). */
    private fun fingerprint(snapshot: AccountSyncSnapshot): String {
        val json = snapshotToJson(snapshot)
        json.remove("uid")
        json.remove("deviceId")
        json.remove("updatedAtMs")
        json.remove("schemaVersion")
        json.remove("study")
        return json.toString()
    }

    private fun entryMapToJson(map: Map<String, List<SyncEntry>>): JSONObject = JSONObject().apply {
        for ((date, entries) in map) {
            put(date, JSONArray().apply {
                for (entry in entries) {
                    put(JSONObject().apply {
                        put("id", entry.id)
                        put("timestampMs", entry.timestampMs)
                        put("payload", entry.payload)
                    })
                }
            })
        }
    }

    private fun optEntryMap(json: JSONObject?): Map<String, List<SyncEntry>> {
        if (json == null) return emptyMap()
        val out = LinkedHashMap<String, List<SyncEntry>>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val date = keys.next()
            val arr = json.optJSONArray(date) ?: continue
            val entries = mutableListOf<SyncEntry>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id", "").ifBlank { "${date}_$i" }
                entries.add(
                    SyncEntry(
                        id = id,
                        timestampMs = item.optLong("timestampMs", 0L),
                        payload = item.optString("payload", "")
                    )
                )
            }
            if (entries.isNotEmpty()) out[date] = entries
        }
        return out
    }

    private fun parseEntryMap(raw: String?): Map<String, List<SyncEntry>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { optEntryMap(JSONObject(raw)) }.getOrDefault(emptyMap())
    }

    private fun writeEntryMap(map: Map<String, List<SyncEntry>>): String {
        val root = JSONObject()
        for ((date, entries) in map) {
            val arr = JSONArray()
            for (entry in entries) {
                val parsed = runCatching { JSONObject(entry.payload) }.getOrNull() ?: continue
                arr.put(parsed)
            }
            root.put(date, arr)
        }
        return root.toString()
    }

    private fun parseIntMap(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { optIntMap(JSONObject(raw)) }.getOrDefault(emptyMap())
    }

    private fun optIntMap(json: JSONObject?): Map<String, Int> {
        if (json == null) return emptyMap()
        val out = LinkedHashMap<String, Int>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = json.optInt(key, 0)
            if (value > 0) out[key] = value
        }
        return out
    }

    private fun writeIntMap(map: Map<String, Int>): String = JSONObject().apply {
        for ((key, value) in map) put(key, value)
    }.toString()

    private fun optStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        return buildSet {
            for (i in 0 until arr.length()) {
                val value = arr.optString(i, "").trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    }

    private fun economyProgressPoints(backupJson: String): Int {
        if (backupJson.isBlank()) return 0
        return runCatching {
            JSONObject(backupJson).let { it.optInt("coins", 0) + it.optInt("totalXp", 0) }
        }.getOrDefault(0)
    }

    // ---------- preference helpers ----------

    private fun syncPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE)

    private fun deviceId(context: Context): String {
        val p = syncPrefs(context)
        val existing = p.getString(KEY_DEVICE_ID, "").orEmpty()
        if (existing.isNotBlank()) return existing
        val generated = UUID.randomUUID().toString().replace("-", "").substring(0, 16)
        p.edit { putString(KEY_DEVICE_ID, generated) }
        return generated
    }

    private fun readJsonMap(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = LinkedHashMap<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                out[key] = obj.optLong(key, 0L)
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun writeJsonMap(map: Map<String, Long>): String = JSONObject().apply {
        for ((key, value) in map) put(key, value)
    }.toString()

    private fun readStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = LinkedHashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                out[key] = obj.optString(key, "")
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun writeStringMap(map: Map<String, String>): String = JSONObject().apply {
        for ((key, value) in map) put(key, value)
    }.toString()

    private fun encodePrefValue(value: Any): String? = when (value) {
        is String -> AccountSyncMerge.encodeString(value)
        is Boolean -> AccountSyncMerge.encodeBoolean(value)
        is Int -> AccountSyncMerge.encodeInt(value)
        is Long -> AccountSyncMerge.encodeLong(value)
        is Float -> AccountSyncMerge.encodeFloat(value)
        is Set<*> -> {
            val strings = value.filterIsInstance<String>().toSet()
            if (strings.isEmpty()) null else AccountSyncMerge.encodeStringSet(strings)
        }
        else -> null
    }

    private fun applyPrefValue(editor: SharedPreferences.Editor, key: String, raw: String) {
        when {
            raw.startsWith("ss:") -> editor.putStringSet(key, AccountSyncMerge.decodeStringSet(raw))
            raw.startsWith("i:") -> AccountSyncMerge.decodeInt(raw)?.let { editor.putInt(key, it) }
            raw.startsWith("l:") -> AccountSyncMerge.decodeLong(raw)?.let { editor.putLong(key, it) }
            raw.startsWith("b:") -> AccountSyncMerge.decodeBoolean(raw)?.let { editor.putBoolean(key, it) }
            raw.startsWith("f:") -> AccountSyncMerge.decodeFloat(raw)?.let { editor.putFloat(key, it) }
            raw.startsWith("s:") -> editor.putString(key, AccountSyncMerge.decodeString(raw))
        }
    }
}

/**
 * Project identifiers already used by the REST-only Firebase clients in this app.
 * Kept in one place so the sync layer never hardcodes a second copy.
 */
internal object FirebaseRoomsRepositoryProjectId {
    const val PROJECT_ID = app.omkar.lockedin.nativeui.ui.rooms.FirebaseRoomsRepository.PROJECT_ID
    const val WEB_API_KEY = app.omkar.lockedin.nativeui.ui.rooms.FirebaseRoomsRepository.WEB_API_KEY
}
