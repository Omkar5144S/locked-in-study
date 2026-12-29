package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sync Hotfix 5a.5.5 (v3.5.25) unit tests:
 * - Rec #2: Two-record scenario (one PUSH_LOCAL dirty edit + one PULL_CLOUD newer record)
 *   verifies buildPullOnlyPayload keeps PUSH_LOCAL dirty edit untouched during merge.
 * - Rec #1: Prunes removed collections and caps overflow in record_last_synced_server_ms_json.
 */
class SyncHotfix5a55Test {

    @Test
    fun twoRecordMergePullsCloudWithoutTouchingPushLocalDirtyEdit() {
        // Note A: clean local, cloud has newer version -> PULL_CLOUD.
        // Note B: dirty offline edit with older client clock (5_000L < cloud's 9_999L) -> PUSH_LOCAL.
        val localNoteA = SyncEntityRecord("noteA", updatedAtMs = 1_000L, payloadJson = """{"text":"A old"}""")
        val cloudNoteA = SyncEntityRecord("noteA", updatedAtMs = 3_000L, payloadJson = """{"text":"A cloud"}""")

        val localNoteB = SyncEntityRecord("noteB", updatedAtMs = 5_000L, payloadJson = """{"text":"B offline edit"}""")
        val cloudNoteB = SyncEntityRecord("noteB", updatedAtMs = 9_999L, payloadJson = """{"text":"B stale cloud"}""")

        val localPayload = SyncPayload(
            version = SyncSerializer.SCHEMA_VERSION,
            exportedAtMs = 5_000L,
            updatedAtMs = 5_000L,
            data = mapOf("notebook_pages" to listOf(localNoteA, localNoteB)),
            prefs = emptyMap()
        )
        val cloudPayload = SyncPayload(
            version = SyncSerializer.SCHEMA_VERSION,
            exportedAtMs = 9_999L,
            updatedAtMs = 9_999L,
            data = mapOf("notebook_pages" to listOf(cloudNoteA, cloudNoteB)),
            prefs = emptyMap()
        )

        // Dirty-aware classification: A is clean (lastSynced=1_000) -> PULL_CLOUD; B is dirty (lastSynced=2_000) -> PUSH_LOCAL.
        val (actionA, chosenA) = FirestoreConflictEngine.resolveRecordDirtyAware(
            "notebook_pages", localNoteA, cloudNoteA, localLastSyncedServerMs = 1_000L, cloudServerMs = 3_000L
        )
        val (actionB, chosenB) = FirestoreConflictEngine.resolveRecordDirtyAware(
            "notebook_pages", localNoteB, cloudNoteB, localLastSyncedServerMs = 2_000L, cloudServerMs = 2_500L
        )
        assertEquals(FirestoreSyncAction.PULL_CLOUD, actionA)
        assertEquals(FirestoreSyncAction.PUSH_LOCAL, actionB)

        val toPull = mapOf("notebook_pages" to listOfNotNull(chosenA))
        val pullOnlyCloud = FirestoreConflictEngine.buildPullOnlyPayload(cloudPayload, toPull)
        val merged = SyncConflictResolver.merge(localPayload, pullOnlyCloud, nowMs = 10_000L)

        val mergedById = merged.data["notebook_pages"].orEmpty().associateBy { it.id }
        assertEquals("""{"text":"A cloud"}""", mergedById["noteA"]?.payloadJson)
        assertEquals("""{"text":"B offline edit"}""", mergedById["noteB"]?.payloadJson)
        assertEquals("noteB", chosenB?.id)
    }

    @Test
    fun pruneDropsRemovedCollectionsAndCapsAtMaxKeepingNewest() {
        val raw = linkedMapOf<String, Long>()
        raw["removed_collection|doc_old"] = 999_999L
        raw["malformed_key_no_pipe"] = 888_888L
        for (i in 1..10) {
            raw["sessions|s$i"] = i.toLong() * 100L
        }

        val pruned = FirestoreSyncManager.pruneLastSyncedServerMsMap(
            map = raw,
            validCollections = setOf("sessions"),
            maxEntries = 5
        )
        assertEquals(5, pruned.size)
        assertFalse(pruned.containsKey("removed_collection|doc_old"))
        assertFalse(pruned.containsKey("malformed_key_no_pipe"))
        for (i in 1..5) assertFalse("oldest s$i should be pruned", pruned.containsKey("sessions|s$i"))
        for (i in 6..10) assertTrue("newest s$i should be kept", pruned.containsKey("sessions|s$i"))
    }
}
