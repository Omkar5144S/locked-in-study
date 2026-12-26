package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import java.util.UUID

/**
 * v3.5.0 (G1): OIIX stroke ID helpers and bidirectional stroke ↔ block binding.
 *
 * Keeps [SharedStroke.id] as a `String` for backward compatibility with Firebase room sync,
 * legacy split IDs, and existing unit tests, while providing canonical [UUID] resolution,
 * parallel `LinkedHashMap<UUID, SharedStroke>` indexing, and lazy migration from legacy
 * index-based block references (`strokeIndices`) or missing stroke IDs.
 */
object OiiXBinding {
    /** Version stamped onto new per-page snapshots written by `NotesStorage.snapshotPage`. */
    const val SNAPSHOT_SCHEMA_VERSION = 2

    /** Parses a strict UUID string or returns null if blank/malformed. */
    fun parseUuidOrNull(raw: String?): UUID? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return null
        return try {
            UUID.fromString(clean)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * Converts any stroke ID string to a stable canonical [UUID].
     * - Valid UUID strings parse verbatim.
     * - Non-empty legacy IDs map deterministically via UUID v3 (`nameUUIDFromBytes`).
     * - Blank IDs generate a new random UUID.
     */
    fun toUUID(raw: String?): UUID {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return UUID.randomUUID()
        return parseUuidOrNull(clean)
            ?: UUID.nameUUIDFromBytes("lockedin-stroke:$clean".toByteArray(Charsets.UTF_8))
    }

    /** Canonical lowercase UUID string for serialization and cross-layer binding. */
    fun toUUIDString(raw: String?): String = toUUID(raw).toString()

    /**
     * Lazy-load migration helper for stroke deserialization:
     * - Preserves existing non-blank IDs verbatim (UUIDs stay identical; legacy IDs stay room/test-safe).
     * - Assigns a fresh random UUID when an old note/snapshot omitted `"id"` or left it blank.
     */
    fun migrateStrokeId(rawId: String?): String {
        val clean = rawId?.trim().orEmpty()
        return clean.ifEmpty { UUID.randomUUID().toString() }
    }

    /**
     * Builds an insertion-ordered parallel index mapping each stroke's canonical [UUID]
     * to the [SharedStroke] instance without replacing the page's `List<SharedStroke>`.
     */
    fun indexStrokesById(strokes: List<SharedStroke>): LinkedHashMap<UUID, SharedStroke> {
        val map = LinkedHashMap<UUID, SharedStroke>(strokes.size)
        for (stroke in strokes) {
            map[toUUID(stroke.id)] = stroke
        }
        return map
    }

    /** Resolves block `strokeIds` back to live [SharedStroke] objects, preserving order. */
    fun resolveStrokes(ids: List<UUID>, strokes: List<SharedStroke>): List<SharedStroke> {
        if (ids.isEmpty() || strokes.isEmpty()) return emptyList()
        val byId = indexStrokesById(strokes)
        return ids.mapNotNull { byId[it] }
    }

    /** Maps legacy 0-based `strokeIndices` to canonical stroke [UUID]s, dropping out-of-range indices. */
    fun resolveStrokeIdsFromIndices(
        indices: List<Int>,
        strokes: List<SharedStroke>
    ): List<UUID> {
        if (indices.isEmpty() || strokes.isEmpty()) return emptyList()
        val seen = LinkedHashSet<UUID>(indices.size)
        for (idx in indices) {
            if (idx in strokes.indices) {
                seen.add(toUUID(strokes[idx].id))
            }
        }
        return seen.toList()
    }
}

/** Returns this stroke's canonical [UUID] (verbatim if already UUID, deterministic otherwise). */
fun SharedStroke.toUUID(): UUID = OiiXBinding.toUUID(id)

/** Returns this stroke's canonical UUID string. */
fun SharedStroke.toUUIDString(): String = OiiXBinding.toUUIDString(id)

/** Returns this renderer stroke's canonical [UUID]. */
fun InkStrokeData.toUUID(): UUID = OiiXBinding.toUUID(id)

/** Returns this renderer stroke's canonical UUID string. */
fun InkStrokeData.toUUIDString(): String = OiiXBinding.toUUIDString(id)
