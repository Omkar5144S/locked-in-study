package app.omkar.lockedin.nativeui.data

/**
 * Pure, Android-free model for multi-device account sync (R? — Account Sync & Cloud Persistence).
 *
 * Everything in this file is stdlib-only so the merge rules can be unit-tested on a plain JVM.
 * Network / `SharedPreferences` / `org.json` work lives in [AccountSyncManager].
 *
 * Conflict policy:
 *  - Study data (daily minutes, sessions, vocabulary of mistakes, checkpoints) is **additive**:
 *    it is unioned by id and never replaced, so no device can erase another device's progress.
 *  - Per-day minutes use `max(local, remote)`; a stale or empty device can never zero a day.
 *  - Settings and the economy snapshot use **last-write-wins per key by wall-clock stamp**.
 *  - When the local device has no meaningful data yet ("pristine", e.g. a fresh install),
 *    the cloud copy wins so cloud data is never overwritten with local defaults.
 */

/** A single preference value with the wall-clock time it last changed on this device. */
data class StampedValue(
    val value: String,
    val updatedAtMs: Long
)

/** One serialized study record (session, power break or lecture checkpoint). */
data class SyncEntry(
    val id: String,
    val timestampMs: Long,
    val payload: String
)

data class StudySyncData(
    val updatedAtMs: Long = 0L,
    val dailyMinutes: Map<String, Int> = emptyMap(),
    val sessions: Map<String, List<SyncEntry>> = emptyMap(),
    val powerBreaks: Map<String, List<SyncEntry>> = emptyMap(),
    val checkpoints: Map<String, List<SyncEntry>> = emptyMap(),
    val resolvedMistakes: Set<String> = emptySet()
) {
    /** True when this device holds study history worth protecting from an overwrite. */
    val hasProgress: Boolean
        get() = dailyMinutes.values.any { it > 0 } ||
            sessions.values.any { it.isNotEmpty() } ||
            powerBreaks.values.any { it.isNotEmpty() } ||
            checkpoints.values.any { it.isNotEmpty() } ||
            resolvedMistakes.isNotEmpty()
}

data class EconomySyncData(
    val updatedAtMs: Long = 0L,
    /** `lockedin_backup_v1` JSON from [EconomyAndPetStore.exportBackupJson], or blank. */
    val backupJson: String = "",
    /** Coins + XP, used only to decide whether local progress exists. */
    val progressPoints: Int = 0
) {
    val hasProgress: Boolean get() = progressPoints > 0
}

data class AccountSyncSnapshot(
    val uid: String = "",
    val deviceId: String = "",
    val updatedAtMs: Long = 0L,
    val study: StudySyncData = StudySyncData(),
    val settings: Map<String, StampedValue> = emptyMap(),
    val economy: EconomySyncData = EconomySyncData(),
    /** Schema version inside payload: 1 = legacy (with embedded study), 2 = slim (settings/economy only). */
    val schemaVersion: Int = AccountSyncMerge.SCHEMA_VERSION_SLIM
)

data class AccountMergeOutcome(
    val snapshot: AccountSyncSnapshot,
    val studyEntriesAdded: Int,
    val settingsChanged: Int,
    val economySource: String
) {
    val remoteContributed: Boolean
        get() = studyEntriesAdded > 0 || settingsChanged > 0 || economySource == "remote"
}

object AccountSyncMerge {
    const val SCHEMA = "lockedin_account_sync_v1"
    const val SCHEMA_VERSION_LEGACY = 1
    const val SCHEMA_VERSION_SLIM = 2

    /** Extracts legacy snapshot study sessions as Firestore `sessions` records for M-13 migration. */
    fun extractLegacyStudyRecords(snapshot: AccountSyncSnapshot): List<SyncEntityRecord> {
        val out = mutableListOf<SyncEntityRecord>()
        for ((_, entries) in snapshot.study.sessions) {
            for (entry in entries) {
                val safeId = entry.id.trim()
                if (safeId.isBlank()) continue
                val ts = if (entry.timestampMs > 0L) entry.timestampMs else snapshot.study.updatedAtMs
                out.add(SyncEntityRecord(id = safeId, updatedAtMs = ts, payloadJson = entry.payload))
            }
        }
        return out
    }

    /** Settings keys are namespaced by preferences file so two files cannot collide. */
    const val SETTING_KEY_SEPARATOR = "|"

    private const val SET_JOINER = "\u001F"

    // ---------- tagged preference values (pure) ----------

    fun encodeString(value: String): String = "s:$value"
    fun encodeInt(value: Int): String = "i:$value"
    fun encodeLong(value: Long): String = "l:$value"
    fun encodeBoolean(value: Boolean): String = "b:$value"
    fun encodeFloat(value: Float): String = "f:$value"

    fun encodeStringSet(values: Set<String>): String =
        "ss:" + values.sorted().joinToString(SET_JOINER)

    fun decodeString(raw: String): String? = raw.removePrefixIfPresent("s:")
    fun decodeInt(raw: String): Int? = raw.removePrefixIfPresent("i:")?.toIntOrNull()
    fun decodeLong(raw: String): Long? = raw.removePrefixIfPresent("l:")?.toLongOrNull()
    fun decodeBoolean(raw: String): Boolean? = raw.removePrefixIfPresent("b:")?.toBooleanStrictOrNull()
    fun decodeFloat(raw: String): Float? = raw.removePrefixIfPresent("f:")?.toFloatOrNull()

    fun decodeStringSet(raw: String): Set<String> {
        val body = raw.removePrefixIfPresent("ss:") ?: return emptySet()
        if (body.isEmpty()) return emptySet()
        return body.split(SET_JOINER).filter { it.isNotEmpty() }.toSet()
    }

    /** True when [raw] is a tagged value this schema understands. */
    fun isSupportedValue(raw: String): Boolean {
        if (raw.startsWith("ss:")) return true
        val prefix = raw.take(2)
        if (prefix !in setOf("s:", "i:", "l:", "b:", "f:")) return false
        return when (prefix) {
            "s:" -> true
            "i:" -> decodeInt(raw) != null
            "l:" -> decodeLong(raw) != null
            "b:" -> decodeBoolean(raw) != null
            "f:" -> decodeFloat(raw) != null
            else -> false
        }
    }

    fun settingKey(prefsFile: String, key: String): String =
        "$prefsFile$SETTING_KEY_SEPARATOR$key"

    fun splitSettingKey(composite: String): Pair<String, String>? {
        val idx = composite.lastIndexOf(SETTING_KEY_SEPARATOR)
        if (idx <= 0 || idx >= composite.length - 1) return null
        return composite.substring(0, idx) to composite.substring(idx + 1)
    }

    // ---------- merge ----------

    fun hasMeaningfulLocalData(snapshot: AccountSyncSnapshot): Boolean =
        snapshot.study.hasProgress || snapshot.economy.hasProgress

    /**
     * Merges [remote] into [local]. When [localPristine] is true the device has no study or
     * economy progress yet, so cloud settings/economy win instead of local defaults.
     */
    fun merge(
        local: AccountSyncSnapshot,
        remote: AccountSyncSnapshot?,
        nowMs: Long,
        localPristine: Boolean = hasMeaningfulLocalData(local).not()
    ): AccountMergeOutcome {
        if (remote == null) {
            return AccountMergeOutcome(
                snapshot = local.copy(updatedAtMs = nowMs),
                studyEntriesAdded = 0,
                settingsChanged = 0,
                economySource = "local"
            )
        }

        val (study, entriesAdded) = mergeStudy(local.study, remote.study)
        val (settings, settingsChanged) = mergeSettings(local.settings, remote.settings, localPristine)
        val (economy, economySource) = mergeEconomy(local.economy, remote.economy, localPristine)

        return AccountMergeOutcome(
            snapshot = AccountSyncSnapshot(
                uid = local.uid.ifBlank { remote.uid },
                deviceId = local.deviceId.ifBlank { remote.deviceId },
                updatedAtMs = nowMs,
                study = study,
                settings = settings,
                economy = economy
            ),
            studyEntriesAdded = entriesAdded,
            settingsChanged = settingsChanged,
            economySource = economySource
        )
    }

    fun mergeStudy(local: StudySyncData, remote: StudySyncData): Pair<StudySyncData, Int> {
        var added = 0
        val dailyMinutes = (local.dailyMinutes.keys + remote.dailyMinutes.keys).associateWith { date ->
            maxOf(local.dailyMinutes[date] ?: 0, remote.dailyMinutes[date] ?: 0)
        }

        val (sessions, sessionAdded) = mergeDateMap(local.sessions, remote.sessions)
        added += sessionAdded
        val (powerBreaks, breakAdded) = mergeDateMap(local.powerBreaks, remote.powerBreaks)
        added += breakAdded
        val (checkpoints, checkpointAdded) = mergeDateMap(local.checkpoints, remote.checkpoints)
        added += checkpointAdded

        return StudySyncData(
            updatedAtMs = maxOf(local.updatedAtMs, remote.updatedAtMs),
            dailyMinutes = dailyMinutes,
            sessions = sessions,
            powerBreaks = powerBreaks,
            checkpoints = checkpoints,
            resolvedMistakes = local.resolvedMistakes + remote.resolvedMistakes
        ) to added
    }

    fun mergeDateMap(
        local: Map<String, List<SyncEntry>>,
        remote: Map<String, List<SyncEntry>>
    ): Pair<Map<String, List<SyncEntry>>, Int> {
        var added = 0
        val dates = (local.keys + remote.keys).sorted()
        val merged = LinkedHashMap<String, List<SyncEntry>>()
        for (date in dates) {
            val (entries, addedHere) = mergeEntries(local[date].orEmpty(), remote[date].orEmpty())
            added += addedHere
            if (entries.isNotEmpty()) merged[date] = entries
        }
        return merged to added
    }

    /** Union by id; an id collision keeps the record with the later timestamp. */
    fun mergeEntries(local: List<SyncEntry>, remote: List<SyncEntry>): Pair<List<SyncEntry>, Int> {
        val byId = LinkedHashMap<String, SyncEntry>()
        for (entry in local) byId[entry.id] = entry
        var added = 0
        for (entry in remote) {
            val current = byId[entry.id]
            if (current == null) {
                byId[entry.id] = entry
                added++
            } else if (entry.timestampMs > current.timestampMs) {
                byId[entry.id] = entry
            }
        }
        val sorted = byId.values.sortedWith(compareBy({ it.timestampMs }, { it.id }))
        return sorted to added
    }

    fun mergeSettings(
        local: Map<String, StampedValue>,
        remote: Map<String, StampedValue>,
        localPristine: Boolean = false
    ): Pair<Map<String, StampedValue>, Int> {
        if (localPristine && remote.isNotEmpty()) {
            val changed = remote.entries.count { (key, value) -> local[key]?.value != value.value }
            return remote to changed
        }
        val merged = LinkedHashMap<String, StampedValue>()
        merged.putAll(local)
        var changed = 0
        for ((key, remoteValue) in remote) {
            val localValue = local[key]
            if (localValue == null) {
                merged[key] = remoteValue
                changed++
                continue
            }
            if (localValue.value == remoteValue.value) {
                merged[key] = StampedValue(localValue.value, maxOf(localValue.updatedAtMs, remoteValue.updatedAtMs))
                continue
            }
            val remoteWins = remoteValue.updatedAtMs > localValue.updatedAtMs
            merged[key] = if (remoteWins) remoteValue else localValue
            changed++
        }
        return merged to changed
    }

    fun mergeEconomy(
        local: EconomySyncData,
        remote: EconomySyncData,
        localPristine: Boolean = false
    ): Pair<EconomySyncData, String> {
        if (remote.backupJson.isBlank()) return local to "local"
        if (local.backupJson.isBlank()) return remote to "remote"
        if (localPristine) return remote to "remote"
        val remoteWins = remote.updatedAtMs > local.updatedAtMs
        return (if (remoteWins) remote else local) to if (remoteWins) "remote" else "local"
    }

    /**
     * Drops the oldest study day from the snapshot so an oversized cloud payload can be
     * re-encoded. Returns null when there is nothing left to drop.
     */
    fun dropOldestStudyDay(snapshot: AccountSyncSnapshot): AccountSyncSnapshot? {
        val dates = (snapshot.study.sessions.keys +
            snapshot.study.powerBreaks.keys +
            snapshot.study.checkpoints.keys +
            snapshot.study.dailyMinutes.keys).toSet()
        if (dates.isEmpty()) return null
        val oldest = dates.minByOrNull { date ->
            val sessionMax = snapshot.study.sessions[date]?.maxOfOrNull { it.timestampMs } ?: 0L
            val breakMax = snapshot.study.powerBreaks[date]?.maxOfOrNull { it.timestampMs } ?: 0L
            val checkpointMax = snapshot.study.checkpoints[date]?.maxOfOrNull { it.timestampMs } ?: 0L
            maxOf(sessionMax, breakMax, checkpointMax, dateMillisHint(date))
        } ?: return null
        val study = snapshot.study
        return snapshot.copy(
            study = study.copy(
                dailyMinutes = study.dailyMinutes - oldest,
                sessions = study.sessions - oldest,
                powerBreaks = study.powerBreaks - oldest,
                checkpoints = study.checkpoints - oldest
            )
        )
    }

    /** yyyy-MM-dd sorts correctly as a string, but older records may use other shapes. */
    private fun dateMillisHint(date: String): Long =
        if (date.length == 10 && date[4] == '-' && date[7] == '-') {
            runCatching { java.time.LocalDate.parse(date).toEpochDay() }.getOrDefault(0L)
        } else {
            0L
        }

    private fun String.removePrefixIfPresent(prefix: String): String? =
        if (startsWith(prefix)) removePrefix(prefix) else null
}
