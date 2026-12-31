package app.omkar.lockedin.nativeui.sync

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import app.omkar.lockedin.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Tracks confirmed HLC sync watermarks for every known local replica.
 *
 * Tombstone GC refuses to hard-delete any record unless EVERY registered replica
 * has confirmed sync past that record's `deletedAtHlc`.
 */
object HlcSyncWatermarkStore {
    private const val PREFS_NAME = "lockedin_hlc_sync"
    private const val KEY_WATERMARKS_JSON = "replica_watermarks_json"
    private const val KEY_LAST_GC_MS = "last_tombstone_gc_ms"

    fun getReplicaWatermarks(context: Context): Map<String, String> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_WATERMARKS_JSON, null)
            ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val map = linkedMapOf<String, String>()
            val it = json.keys()
            while (it.hasNext()) {
                val key = it.next()
                val value = json.optString(key, "")
                if (key.isNotBlank() && HlcTimestamp.parse(value) != null) {
                    map[key] = value
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    /**
     * Records a confirmed sync watermark for [replicaId] strictly monotonically.
     */
    fun recordConfirmedWatermark(context: Context, replicaId: String, hlc: String) {
        if (replicaId.isBlank() || HlcTimestamp.parse(hlc) == null) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = getReplicaWatermarks(context).toMutableMap()
        val existing = current[replicaId]
        if (existing == null || HlcTimestamp.compareStrings(hlc, existing) > 0) {
            current[replicaId] = hlc
            val obj = JSONObject()
            for ((k, v) in current) obj.put(k, v)
            prefs.edit().putString(KEY_WATERMARKS_JSON, obj.toString()).apply()
        }
    }

    fun getLastGcRunMs(context: Context): Long =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_GC_MS, 0L)

    fun setLastGcRunMs(context: Context, timestampMs: Long) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_GC_MS, timestampMs)
            .apply()
    }
}

/** Outcome of a single Tombstone Garbage Collection pass. */
data class TombstoneGcResult(
    val skipped: Boolean,
    val reason: String,
    val ageCutoffHlc: String? = null,
    val confirmedSyncHlc: String? = null,
    val purgedByTable: Map<String, Int> = emptyMap()
) {
    val totalPurged: Int get() = purgedByTable.values.sum()
}

/**
 * Safely purges soft-deleted Room records (`deletedAtHlc IS NOT NULL`) ONLY when ALL hold:
 * 1. At least [minReplicaAckCount] distinct known replicas have confirmed sync (default 2 for
 *    multi-device safety, or dynamically raised to `maxOf(configuredMin, knownReplicaCount)`).
 * 2. `deletedAtHlc` is strictly older than the retention window (default 7 days), AND
 * 3. `deletedAtHlc <= min(confirmedReplicaHlcs)` proving every known replica has synced the deletion.
 *
 * Known Replica Invariant:
 * A replica is considered "known" once its `replicaId` has recorded at least one valid, strictly
 * monotonic HLC watermark in [HlcSyncWatermarkStore]. Unacknowledged, missing, or malformed
 * replica watermarks fail closed and prevent hard deletion of any tombstone.
 */
object TombstoneGarbageCollector {
    private const val TAG = "TombstoneGC"

    const val DEFAULT_RETENTION_MS: Long = 7L * 24L * 60L * 60L * 1000L
    const val DEFAULT_MIN_INTERVAL_MS: Long = 6L * 60L * 60L * 1000L
    const val DEFAULT_MIN_REPLICA_ACK_COUNT: Int = 2

    /**
     * Derives the effective minimum replica ack threshold from active known sync peers and
     * the configured floor (always at least 1, defaulting to [DEFAULT_MIN_REPLICA_ACK_COUNT]).
     */
    fun requiredReplicaAckCount(
        knownReplicaCount: Int,
        configuredMin: Int = DEFAULT_MIN_REPLICA_ACK_COUNT
    ): Int = maxOf(configuredMin.coerceAtLeast(1), knownReplicaCount.coerceAtLeast(0))

    /**
     * Pure calculation returning the lowest confirmed replica HLC watermark and age cutoff,
     * or `null` if purging is unsafe (empty/missing/invalid replica watermarks or fewer than
     * [minReplicaAckCount] confirmed replicas).
     */
    fun computeSafeBounds(
        nowMs: Long,
        confirmedReplicaHlcs: List<String?>,
        retentionMs: Long = DEFAULT_RETENTION_MS,
        minReplicaAckCount: Int = DEFAULT_MIN_REPLICA_ACK_COUNT
    ): Pair<String, String>? {
        val requiredAcks = minReplicaAckCount.coerceAtLeast(1)
        if (confirmedReplicaHlcs.size < requiredAcks) return null
        val parsedReplicas = mutableListOf<HlcTimestamp>()
        for (raw in confirmedReplicaHlcs) {
            val parsed = HlcTimestamp.parse(raw) ?: return null
            parsedReplicas.add(parsed)
        }
        if (parsedReplicas.size < requiredAcks) return null
        val minConfirmed = parsedReplicas.minOrNull() ?: return null
        val ageCutoffMs = (nowMs - retentionMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        val ageCutoffHlc = HlcTimestamp.cutoffString(ageCutoffMs)
        return ageCutoffHlc to minConfirmed.toHlcString()
    }

    /**
     * Evaluates whether a single tombstone HLC is eligible for safe hard-deletion.
     */
    fun isEligibleForPurge(
        deletedAtHlc: String?,
        nowMs: Long,
        confirmedReplicaHlcs: List<String?>,
        retentionMs: Long = DEFAULT_RETENTION_MS,
        minReplicaAckCount: Int = DEFAULT_MIN_REPLICA_ACK_COUNT
    ): Boolean {
        val deleted = HlcTimestamp.parse(deletedAtHlc) ?: return false
        val bounds = computeSafeBounds(nowMs, confirmedReplicaHlcs, retentionMs, minReplicaAckCount) ?: return false
        val ageCutoff = HlcTimestamp.parse(bounds.first) ?: return false
        val confirmed = HlcTimestamp.parse(bounds.second) ?: return false
        return deleted < ageCutoff && deleted <= confirmed
    }

    /**
     * Executes a single safe tombstone purge pass across all tombstoned Room tables.
     */
    suspend fun purgeNow(
        db: AppDatabase,
        nowMs: Long,
        confirmedReplicaHlcs: List<String?>,
        retentionMs: Long = DEFAULT_RETENTION_MS,
        minReplicaAckCount: Int = DEFAULT_MIN_REPLICA_ACK_COUNT
    ): TombstoneGcResult {
        val requiredAcks = minReplicaAckCount.coerceAtLeast(1)
        if (confirmedReplicaHlcs.size < requiredAcks) {
            return TombstoneGcResult(
                skipped = true,
                reason = "insufficient_replica_acks"
            )
        }
        val bounds = computeSafeBounds(nowMs, confirmedReplicaHlcs, retentionMs, requiredAcks)
            ?: return TombstoneGcResult(
                skipped = true,
                reason = "missing_or_unconfirmed_replica_watermarks"
            )
        val (ageCutoffHlc, confirmedSyncHlc) = bounds
        val counts = linkedMapOf<String, Int>()
        db.withTransaction {
            counts["sessions"] = db.sessionEntityDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["mistakes"] = db.mistakeEntityDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["pyq_attempts"] = db.pyqAttemptEntityDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["cards"] = db.cardEntityDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["mock_tests"] = db.mockTestDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["mock_results"] = db.mockResultDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["formula_bank"] = db.formulaBankDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["session_templates"] = db.sessionTemplateDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["bookmarks"] = db.bookmarkDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["lecture_checkpoints"] = db.lectureCheckpointDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["peer_pods"] = db.peerPodDao().purgePodTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["pod_checkins"] = db.peerPodDao().purgeCheckInTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["doubt_threads"] = db.doubtThreadDao().purgeThreadTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["doubt_messages"] = db.doubtThreadDao().purgeMessageTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["notebook_pages"] = db.notebookPageDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["definition_bank"] = db.definitionBankDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["lecture_recordings"] = db.lectureRecordingDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
            counts["body_checkins"] = db.bodyCheckInDao().purgeTombstonesBefore(ageCutoffHlc, confirmedSyncHlc)
        }
        return TombstoneGcResult(
            skipped = false,
            reason = "ok",
            ageCutoffHlc = ageCutoffHlc,
            confirmedSyncHlc = confirmedSyncHlc,
            purgedByTable = counts
        )
    }

    /**
     * App-resume trigger: runs at most once per [minIntervalMs] on [Dispatchers.IO].
     */
    suspend fun runIfDue(
        context: Context,
        db: AppDatabase,
        nowMs: Long = System.currentTimeMillis(),
        retentionMs: Long = DEFAULT_RETENTION_MS,
        minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
        minReplicaAckCount: Int = DEFAULT_MIN_REPLICA_ACK_COUNT
    ): TombstoneGcResult = withContext(Dispatchers.IO) {
        val lastRunMs = HlcSyncWatermarkStore.getLastGcRunMs(context)
        if (lastRunMs > 0L && nowMs - lastRunMs < minIntervalMs) {
            return@withContext TombstoneGcResult(skipped = true, reason = "throttled")
        }
        val watermarks = HlcSyncWatermarkStore.getReplicaWatermarks(context)
        if (watermarks.isEmpty()) {
            return@withContext TombstoneGcResult(
                skipped = true,
                reason = "no_confirmed_replica_watermarks"
            )
        }
        val effectiveMinAcks = requiredReplicaAckCount(
            knownReplicaCount = watermarks.size,
            configuredMin = minReplicaAckCount
        )
        val result = runCatching {
            purgeNow(db, nowMs, watermarks.values.toList(), retentionMs, effectiveMinAcks)
        }.getOrElse { err ->
            Log.w(TAG, "Tombstone GC skipped after error: ${err.message}")
            return@withContext TombstoneGcResult(skipped = true, reason = "error:${err.javaClass.simpleName}")
        }
        if (!result.skipped) {
            HlcSyncWatermarkStore.setLastGcRunMs(context, nowMs)
            if (result.totalPurged > 0) {
                Log.i(TAG, "Purged ${result.totalPurged} confirmed tombstones (cutoff=${result.ageCutoffHlc})")
            }
        }
        result
    }
}
