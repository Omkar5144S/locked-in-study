package app.omkar.lockedin.nativeui.sync

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

/**
 * Fixed-width Hybrid Logical Clock timestamp formatted as `<timestamp_ms_15d>-<counter_4h>-<nodeId>`.
 *
 * Fixed-width zero-padded decimal milliseconds (15 digits, valid past year 33,000 CE) and
 * 4-digit zero-padded hex counter ensure pure lexicographical string comparison matches
 * structural causal ordering.
 */
data class HlcTimestamp(
    val physicalMs: Long,
    val counter: Int,
    val nodeId: String
) : Comparable<HlcTimestamp> {

    init {
        require(physicalMs >= 0L) { "HLC physicalMs must be non-negative: $physicalMs" }
        require(counter in 0..MAX_COUNTER) { "HLC counter out of range 0..$MAX_COUNTER: $counter" }
        require(nodeId.isNotBlank() && '-' !in nodeId) { "HLC nodeId must be non-blank and free of '-': $nodeId" }
    }

    fun toHlcString(): String =
        String.format(Locale.US, "%015d-%04x-%s", physicalMs, counter, nodeId)

    override fun compareTo(other: HlcTimestamp): Int {
        val msCmp = physicalMs.compareTo(other.physicalMs)
        if (msCmp != 0) return msCmp
        val ctrCmp = counter.compareTo(other.counter)
        if (ctrCmp != 0) return ctrCmp
        return nodeId.compareTo(other.nodeId)
    }

    companion object {
        const val MAX_COUNTER: Int = 0xFFFF
        private val FORMAT_REGEX = Regex("""^(\d{15})-([0-9a-fA-F]{4})-([A-Za-z0-9_.:]+)$""")

        fun sanitizeNodeId(raw: String): String {
            val cleaned = raw.trim().replace(Regex("""[^A-Za-z0-9_.:]"""), "")
            return if (cleaned.isNotEmpty()) cleaned.take(32) else "local000"
        }

        fun parse(raw: String?): HlcTimestamp? {
            if (raw.isNullOrBlank()) return null
            val match = FORMAT_REGEX.matchEntire(raw.trim()) ?: return null
            val ms = match.groupValues[1].toLongOrNull() ?: return null
            val counter = match.groupValues[2].toIntOrNull(16) ?: return null
            val nodeId = match.groupValues[3]
            return if (ms >= 0L && counter in 0..MAX_COUNTER && nodeId.isNotEmpty()) {
                HlcTimestamp(ms, counter, nodeId)
            } else {
                null
            }
        }

        /**
         * Compares two nullable HLC strings safely. Invalid or null values sort before valid HLCs.
         */
        fun compareStrings(a: String?, b: String?): Int {
            val parsedA = parse(a)
            val parsedB = parse(b)
            return when {
                parsedA == null && parsedB == null -> (a ?: "").compareTo(b ?: "")
                parsedA == null -> -1
                parsedB == null -> 1
                else -> parsedA.compareTo(parsedB)
            }
        }

        /**
         * Builds a zero-counter boundary string suitable for SQLite `<` / `<=` age-threshold comparisons.
         * Uses `""` logically via `"0"` node sentinel (`"00000000"` sorts before typical node IDs;
         * for strict lower-bound cutoff callers should pass [physicalMs] directly).
         */
        fun cutoffString(physicalMs: Long): String =
            String.format(Locale.US, "%015d-%04x-%s", physicalMs.coerceAtLeast(0L), 0, "0")

        /**
         * A record is logically deleted when [deletedAtHlc] is valid and >= [updatedAtHlc].
         * Supports re-creation / un-delete if a record receives a strictly newer [updatedAtHlc].
         */
        fun isDeleted(deletedAtHlc: String?, updatedAtHlc: String?): Boolean {
            val del = parse(deletedAtHlc) ?: return false
            val upd = parse(updatedAtHlc) ?: return true
            return del >= upd
        }
    }
}

/**
 * Thread-safe Hybrid Logical Clock implementing Kulkarni et al. send (`now`) and `receive` rules.
 * Guarantees strict monotonicity even when wall-clock time regresses or multiple events share 1 ms.
 */
class HybridLogicalClock(
    rawNodeId: String,
    private val wallClockMs: () -> Long = System::currentTimeMillis
) {
    val nodeId: String = HlcTimestamp.sanitizeNodeId(rawNodeId)

    private val lock = Any()
    private var lastPhysicalMs: Long = 0L
    private var lastCounter: Int = 0

    fun current(): HlcTimestamp = synchronized(lock) {
        HlcTimestamp(lastPhysicalMs, lastCounter, nodeId)
    }

    /** Generates a strictly greater HLC timestamp for a local event. */
    fun now(): HlcTimestamp = synchronized(lock) {
        val pt = wallClockMs().coerceAtLeast(0L)
        if (pt > lastPhysicalMs) {
            lastPhysicalMs = pt
            lastCounter = 0
        } else {
            advanceCounterLocked()
        }
        HlcTimestamp(lastPhysicalMs, lastCounter, nodeId)
    }

    /** Advances local HLC upon observing a remote event timestamp. */
    fun receive(remote: HlcTimestamp): HlcTimestamp = synchronized(lock) {
        val pt = wallClockMs().coerceAtLeast(0L)
        val maxMs = maxOf(lastPhysicalMs, remote.physicalMs, pt)
        when {
            maxMs == lastPhysicalMs && maxMs == remote.physicalMs -> {
                val nextCounter = maxOf(lastCounter, remote.counter) + 1
                if (nextCounter > HlcTimestamp.MAX_COUNTER) {
                    lastPhysicalMs += 1L
                    lastCounter = 0
                } else {
                    lastCounter = nextCounter
                }
            }
            maxMs == lastPhysicalMs -> {
                advanceCounterLocked()
            }
            maxMs == remote.physicalMs -> {
                if (remote.counter >= HlcTimestamp.MAX_COUNTER) {
                    lastPhysicalMs = remote.physicalMs + 1L
                    lastCounter = 0
                } else {
                    lastPhysicalMs = remote.physicalMs
                    lastCounter = remote.counter + 1
                }
            }
            else -> {
                lastPhysicalMs = maxMs
                lastCounter = 0
            }
        }
        HlcTimestamp(lastPhysicalMs, lastCounter, nodeId)
    }

    /** Parses a remote HLC string and advances the clock; falls back to [now] if malformed. */
    fun receive(remoteHlc: String?): HlcTimestamp {
        val parsed = HlcTimestamp.parse(remoteHlc)
        return if (parsed != null) receive(parsed) else now()
    }

    /** Restores persisted high-water mark without moving the clock backwards. */
    fun seedFrom(persistedHlc: String?) {
        val parsed = HlcTimestamp.parse(persistedHlc) ?: return
        synchronized(lock) {
            if (parsed.physicalMs > lastPhysicalMs) {
                lastPhysicalMs = parsed.physicalMs
                lastCounter = parsed.counter
            } else if (parsed.physicalMs == lastPhysicalMs && parsed.counter > lastCounter) {
                lastCounter = parsed.counter
            }
        }
    }

    private fun advanceCounterLocked() {
        if (lastCounter >= HlcTimestamp.MAX_COUNTER) {
            lastPhysicalMs += 1L
            lastCounter = 0
        } else {
            lastCounter += 1
        }
    }
}

/** Provides a stable per-install 8-char hex node ID for HLC generation. */
object HlcNodeIdProvider {
    private const val PREFS_NAME = "lockedin_hlc_sync"
    private const val KEY_NODE_ID = "node_id"

    @Volatile
    private var cachedNodeId: String? = null

    fun getOrCreate(context: Context): String {
        cachedNodeId?.let { return it }
        synchronized(this) {
            cachedNodeId?.let { return it }
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_NODE_ID, null)?.takeIf { it.isNotBlank() }
            val resolved = existing ?: UUID.randomUUID().toString().replace("-", "").take(8).lowercase(Locale.US)
                .also { prefs.edit().putString(KEY_NODE_ID, it).apply() }
            cachedNodeId = resolved
            return resolved
        }
    }

    internal fun resetForTest() {
        cachedNodeId = null
    }
}

/** A single field value paired with the HLC string that last wrote it. */
data class HlcFieldValue(
    val value: Any?,
    val hlc: String
)

/** Result of a client-side field-level LWW merge between a local and remote record. */
data class FieldMergeResult(
    val merged: JSONObject,
    val fieldHlcs: Map<String, String>,
    val winningHlc: String,
    val localWonAny: Boolean,
    val remoteWonAny: Boolean
)

/**
 * Pure client-side field-level Last-Write-Wins (LWW) conflict resolver backed strictly by HLC comparisons.
 * Zero server-side logic or Cloud Functions required.
 */
object FieldLevelLwwResolver {

    const val FIELD_DELETED_AT_HLC = "deletedAtHlc"

    /**
     * Resolves a single field using HLC comparison.
     * - Non-null beats null.
     * - Strictly higher HLC (`physicalMs`, `counter`, `nodeId`) wins.
     * - On exact equal HLC, returns [remote] if values differ? No — equal HLC implies the same
     *   causal event ID; keeps [local] deterministically.
     */
    fun resolveField(
        local: HlcFieldValue?,
        remote: HlcFieldValue?,
        preferRemoteOnTie: Boolean = false
    ): HlcFieldValue? {
        if (local == null && remote == null) return null
        if (local != null && remote == null) return local
        if (local == null && remote != null) return remote
        val l = local!!
        val r = remote!!
        val cmp = HlcTimestamp.compareStrings(l.hlc, r.hlc)
        return when {
            cmp > 0 -> l
            cmp < 0 -> r
            preferRemoteOnTie -> r
            else -> l
        }
    }

    /**
     * Merges two flat field maps key-by-key. Unchanged fields from both replicas survive concurrently.
     */
    fun mergeFields(
        localFields: Map<String, HlcFieldValue>,
        remoteFields: Map<String, HlcFieldValue>
    ): Map<String, HlcFieldValue> {
        val result = linkedMapOf<String, HlcFieldValue>()
        val allKeys = (localFields.keys + remoteFields.keys).sorted()
        for (key in allKeys) {
            val l = localFields[key]
            val r = remoteFields[key]
            val winner = if (key == FIELD_DELETED_AT_HLC && l != null && r != null &&
                HlcTimestamp.compareStrings(l.hlc, r.hlc) == 0
            ) {
                // Deterministic delete-wins tie-break when two replicas share exact tombstone HLC.
                if (l.value != null) l else r
            } else {
                resolveField(l, r)
            }
            if (winner != null) {
                result[key] = winner
            }
        }
        return result
    }

    /**
     * Merges two JSON objects field-by-field using per-field HLC maps with optional document fallback HLCs.
     */
    fun mergeJsonObjects(
        localJson: JSONObject,
        localFieldHlcs: Map<String, String>,
        remoteJson: JSONObject,
        remoteFieldHlcs: Map<String, String>,
        fallbackLocalHlc: String = "",
        fallbackRemoteHlc: String = ""
    ): FieldMergeResult {
        val localKeys = buildSet {
            val it = localJson.keys()
            while (it.hasNext()) add(it.next())
            addAll(localFieldHlcs.keys)
        }
        val remoteKeys = buildSet {
            val it = remoteJson.keys()
            while (it.hasNext()) add(it.next())
            addAll(remoteFieldHlcs.keys)
        }
        val merged = JSONObject()
        val winningFieldHlcs = linkedMapOf<String, String>()
        var localWonAny = false
        var remoteWonAny = false
        var maxHlc = ""

        val allKeys = (localKeys + remoteKeys).sorted()
        for (key in allKeys) {
            val hasLocal = localJson.has(key) || localFieldHlcs.containsKey(key)
            val hasRemote = remoteJson.has(key) || remoteFieldHlcs.containsKey(key)
            val localVal = if (localJson.has(key)) jsonValue(localJson, key) else null
            val remoteVal = if (remoteJson.has(key)) jsonValue(remoteJson, key) else null
            val localHlc = localFieldHlcs[key] ?: fallbackLocalHlc
            val remoteHlc = remoteFieldHlcs[key] ?: fallbackRemoteHlc

            val lField = if (hasLocal) HlcFieldValue(localVal, localHlc) else null
            val rField = if (hasRemote) HlcFieldValue(remoteVal, remoteHlc) else null

            val cmp = when {
                lField != null && rField != null -> HlcTimestamp.compareStrings(lField.hlc, rField.hlc)
                lField != null -> 1
                else -> -1
            }
            val winnerIsRemote = when {
                lField == null -> true
                rField == null -> false
                cmp < 0 -> true
                cmp > 0 -> false
                key == FIELD_DELETED_AT_HLC -> when {
                    // Deterministic delete-wins tie-break when both share an exact tombstone HLC.
                    lField.value == null && rField.value != null -> false
                    lField.value != null && rField.value == null -> true
                    else -> valueKey(rField.value) > valueKey(lField.value)
                }
                // Deterministic convergence on equal HLCs (e.g. legacy fallback timestamps).
                else -> valueKey(rField.value) > valueKey(lField.value)
            }
            val winner = if (winnerIsRemote) rField!! else lField!!
            if (winner.value == null) {
                merged.put(key, JSONObject.NULL)
            } else {
                merged.put(key, winner.value)
            }
            winningFieldHlcs[key] = winner.hlc
            if (winnerIsRemote) {
                if (lField != null && winner.value != lField.value) remoteWonAny = true
                else if (lField == null) remoteWonAny = true
            } else {
                if (rField != null && winner.value != rField.value) localWonAny = true
                else if (rField == null) localWonAny = true
            }
            if (maxHlc.isEmpty() || HlcTimestamp.compareStrings(winner.hlc, maxHlc) > 0) {
                maxHlc = winner.hlc
            }
        }
        return FieldMergeResult(
            merged = merged,
            fieldHlcs = winningFieldHlcs,
            winningHlc = maxHlc,
            localWonAny = localWonAny,
            remoteWonAny = remoteWonAny
        )
    }

    private fun jsonValue(obj: JSONObject, key: String): Any? {
        val raw = obj.opt(key)
        return if (raw === JSONObject.NULL) null else raw
    }

    private fun valueKey(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "\u0000NULL"
        is JSONObject, is JSONArray -> value.toString()
        else -> value.toString()
    }

    /**
     * v3.6.13 G1: Stamps per-field HLCs onto a local record JSON payload.
     * - Unchanged fields keep their previous HLC (zero false conflicts).
     * - Changed/new fields receive a fresh HLC from [clock].
     * - First observation of a legacy field uses a deterministic HLC derived from [updatedAtMs].
     */
    fun stampFields(
        currentJson: JSONObject,
        previousValues: Map<String, String>,
        previousFieldHlcs: Map<String, String>,
        clock: HybridLogicalClock?,
        fallbackHlc: String
    ): Pair<Map<String, String>, Map<String, String>> {
        val newHlcs = linkedMapOf<String, String>()
        val newValues = linkedMapOf<String, String>()
        val keys = currentJson.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key == KEY_FIELD_HLCS || key == KEY_UPDATED_AT_HLC || key == "updatedAtMs") continue
            val value = valueKey(jsonValue(currentJson, key))
            newValues[key] = value
            val prevValue = previousValues[key]
            val prevHlc = previousFieldHlcs[key]
            val hlc = when {
                prevHlc != null && prevValue == value -> prevHlc
                prevHlc != null -> clock?.now()?.toHlcString() ?: fallbackHlc
                else -> fallbackHlc
            }
            if (hlc.isNotBlank()) newHlcs[key] = hlc
        }
        return newHlcs to newValues
    }

    /** v3.6.13 G1: Extracts the canonical value map for a record payload (excluding sync metadata). */
    fun extractFieldValues(obj: JSONObject): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key == KEY_FIELD_HLCS || key == KEY_UPDATED_AT_HLC || key == "updatedAtMs") continue
            out[key] = valueKey(jsonValue(obj, key))
        }
        return out
    }

    const val KEY_FIELD_HLCS = "fieldHlcs"
    const val KEY_UPDATED_AT_HLC = "updatedAtHlc"

    /** Extracts a per-field HLC map from a record JSON object's `fieldHlcs` sub-object. */
    fun extractFieldHlcs(obj: JSONObject): Map<String, String> {
        val sub = obj.optJSONObject(KEY_FIELD_HLCS) ?: return emptyMap()
        val out = linkedMapOf<String, String>()
        val it = sub.keys()
        while (it.hasNext()) {
            val k = it.next()
            val v = sub.optString(k, "")
            if (HlcTimestamp.parse(v) != null) out[k] = v
        }
        return out
    }

    /** Encodes a per-field HLC map into a JSONObject suitable for embedding or persistence. */
    fun encodeFieldHlcs(fieldHlcs: Map<String, String>): JSONObject {
        val out = JSONObject()
        for ((k, v) in fieldHlcs) {
            if (HlcTimestamp.parse(v) != null) out.put(k, v)
        }
        return out
    }
}

/**
 * v3.6.6 G3: Persistent store for `FieldLevelLwwResolver` per-record per-field HLC maps.
 * Key format: `"<bucket>|<recordId>"` -> `{ "title": "<hlc>", "body": "<hlc>", ... }`.
 */
object HlcFieldMapStore {
    private const val PREFS_NAME = "lockedin_hlc_sync"
    private const val KEY_FIELD_HLC_MAPS = "record_field_hlc_maps_json"
    private const val KEY_FIELD_VALUE_MAPS = "record_field_value_maps_json"
    internal const val MAX_RECORDS = 5_000

    fun recordKey(bucket: String, id: String): String = "$bucket|$id"

    fun loadAll(context: Context): MutableMap<String, Map<String, String>> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FIELD_HLC_MAPS, null)
            ?: return mutableMapOf()
        return runCatching {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, Map<String, String>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val rk = keys.next()
                val obj = root.optJSONObject(rk) ?: continue
                val fieldMap = linkedMapOf<String, String>()
                val fk = obj.keys()
                while (fk.hasNext()) {
                    val f = fk.next()
                    val hlc = obj.optString(f, "")
                    if (HlcTimestamp.parse(hlc) != null) fieldMap[f] = hlc
                }
                if (fieldMap.isNotEmpty()) result[rk] = fieldMap
            }
            result
        }.getOrDefault(mutableMapOf())
    }

    fun get(context: Context, bucket: String, id: String): Map<String, String> =
        loadAll(context)[recordKey(bucket, id)].orEmpty()

    /** v3.6.13 G1: Loads last-stamped field values used to detect per-field local edits. */
    fun loadAllValues(context: Context): MutableMap<String, Map<String, String>> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FIELD_VALUE_MAPS, null)
            ?: return mutableMapOf()
        return runCatching {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, Map<String, String>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val rk = keys.next()
                val obj = root.optJSONObject(rk) ?: continue
                val valueMap = linkedMapOf<String, String>()
                val fk = obj.keys()
                while (fk.hasNext()) {
                    val f = fk.next()
                    valueMap[f] = obj.optString(f, "")
                }
                if (valueMap.isNotEmpty()) result[rk] = valueMap
            }
            result
        }.getOrDefault(mutableMapOf())
    }

    /** v3.6.13 G1: Persists last-stamped field values alongside their HLC maps. */
    fun putAllValues(context: Context, updates: Map<String, Map<String, String>>) {
        if (updates.isEmpty()) return
        val existing = loadAllValues(context)
        for ((k, v) in updates) {
            if (v.isNotEmpty()) existing[k] = v
        }
        val root = JSONObject()
        for ((k, valueMap) in existing) {
            val obj = JSONObject()
            for ((f, v) in valueMap) obj.put(f, v)
            root.put(k, obj)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FIELD_VALUE_MAPS, root.toString())
            .apply()
    }

    fun putAll(context: Context, updates: Map<String, Map<String, String>>) {
        if (updates.isEmpty()) return
        val existing = loadAll(context)
        for ((k, v) in updates) {
            if (v.isNotEmpty()) existing[k] = v
        }
        val capped = if (existing.size <= MAX_RECORDS) {
            existing
        } else {
            existing.entries
                .sortedByDescending { entry -> entry.value.values.maxOrNull().orEmpty() }
                .take(MAX_RECORDS)
                .associate { it.key to it.value }
        }
        val root = JSONObject()
        for ((k, fieldMap) in capped) {
            root.put(k, FieldLevelLwwResolver.encodeFieldHlcs(fieldMap))
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FIELD_HLC_MAPS, root.toString())
            .apply()
    }
}

/**
 * Immutable append-only economy ledger entry. Balances MUST be derived by summing entries,
 * never by overwriting mutable balance rows directly.
 */
data class EconomyLedgerEntry(
    val id: String,
    val deltaCoins: Int,
    val deltaTotalXp: Int,
    val deltaPetXp: Int,
    val deltaStreakFreezes: Int = 0,
    val reason: String,
    val hlc: String,
    val nodeId: String,
    val createdAtMs: Long,
    val syncedAtHlc: String? = null,
    val deletedAtHlc: String? = null
)

/** Computed read-only projection derived from append-only [EconomyLedgerEntry] rows. */
data class EconomyBalance(
    val coins: Int,
    val totalXp: Int,
    val petXp: Int,
    val streakFreezes: Int,
    val entryCount: Int
)

/** Pure append-only ledger derivation and validation helpers. */
object EconomyLedgerLogic {

    /**
     * Derives the current economy balance by summing distinct, non-tombstoned append-only entries
     * ordered canonically by HLC then entry ID. Duplicate entry IDs are ignored (idempotent replay).
     */
    fun deriveBalance(
        entries: List<EconomyLedgerEntry>,
        startingCoins: Int = 0,
        startingTotalXp: Int = 0,
        startingPetXp: Int = 0,
        startingStreakFreezes: Int = 0
    ): EconomyBalance {
        val distinct = LinkedHashMap<String, EconomyLedgerEntry>()
        for (entry in entries) {
            if (entry.deletedAtHlc != null) continue
            distinct.putIfAbsent(entry.id, entry)
        }
        val ordered = distinct.values.sortedWith { a, b ->
            val cmp = HlcTimestamp.compareStrings(a.hlc, b.hlc)
            if (cmp != 0) cmp else a.id.compareTo(b.id)
        }
        var coins = startingCoins
        var totalXp = startingTotalXp
        var petXp = startingPetXp
        var freezes = startingStreakFreezes
        for (e in ordered) {
            coins += e.deltaCoins
            totalXp += e.deltaTotalXp
            petXp += e.deltaPetXp
            freezes += e.deltaStreakFreezes
        }
        return EconomyBalance(
            coins = coins.coerceAtLeast(0),
            totalXp = totalXp.coerceAtLeast(0),
            petXp = petXp.coerceAtLeast(0),
            streakFreezes = freezes.coerceAtLeast(0),
            entryCount = ordered.size
        )
    }

    /** Creates an immutable delta entry from a before/after state transition. */
    fun createDeltaEntry(
        deltaCoins: Int,
        deltaTotalXp: Int,
        deltaPetXp: Int,
        deltaStreakFreezes: Int = 0,
        reason: String,
        clock: HybridLogicalClock,
        nowMs: Long = System.currentTimeMillis(),
        id: String = UUID.randomUUID().toString()
    ): EconomyLedgerEntry? {
        if (deltaCoins == 0 && deltaTotalXp == 0 && deltaPetXp == 0 && deltaStreakFreezes == 0) {
            return null
        }
        val ts = clock.now()
        return EconomyLedgerEntry(
            id = id,
            deltaCoins = deltaCoins,
            deltaTotalXp = deltaTotalXp,
            deltaPetXp = deltaPetXp,
            deltaStreakFreezes = deltaStreakFreezes,
            reason = reason.ifBlank { "ECONOMY_DELTA" },
            hlc = ts.toHlcString(),
            nodeId = ts.nodeId,
            createdAtMs = nowMs
        )
    }
}
