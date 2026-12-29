package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sync Hotfix (Patch 5a.5 / v3.5.24) unit tests:
 * - Rec #1: Dirty-aware LWW conflict resolution preventing offline local edits
 *   from being silently overwritten by older server-timestamped cloud docs.
 * - Rec #2: Chunked, resumable legacy migration progress for large accounts (> 500 sessions).
 */
class SyncHotfix5a5Test {

    @Test
    fun localDirtyEditBeatsCloudWithServerTimestamp() {
        // Previously synced at 1_000L; edited offline at 5_000L; cloud has serverMs = 2_000L.
        val local = SyncEntityRecord("n1", updatedAtMs = 5_000L, payloadJson = """{"text":"offline edit"}""")
        val cloud = SyncEntityRecord("n1", updatedAtMs = 2_000L, payloadJson = """{"text":"older cloud"}""")

        val (action, chosen) = FirestoreConflictEngine.resolveRecordDirtyAware(
            collection = "notebook_pages",
            local = local,
            cloud = cloud,
            localLastSyncedServerMs = 1_000L,
            cloudServerMs = 2_000L
        )
        assertEquals(FirestoreSyncAction.PUSH_LOCAL, action)
        assertEquals("""{"text":"offline edit"}""", chosen?.payloadJson)
    }

    @Test
    fun cleanLocalRecordPullsNewerCloudServerDoc() {
        // Previously synced at 1_000L; NO local edit (updatedAtMs == 1_000L); cloud updated at 2_500L.
        val local = SyncEntityRecord("n1", updatedAtMs = 1_000L, payloadJson = """{"text":"old"}""")
        val cloud = SyncEntityRecord("n1", updatedAtMs = 2_500L, payloadJson = """{"text":"fresh cloud"}""")

        val (action, chosen) = FirestoreConflictEngine.resolveRecordDirtyAware(
            collection = "notebook_pages",
            local = local,
            cloud = cloud,
            localLastSyncedServerMs = 1_000L,
            cloudServerMs = 2_500L
        )
        assertEquals(FirestoreSyncAction.PULL_CLOUD, action)
        assertEquals("""{"text":"fresh cloud"}""", chosen?.payloadJson)
    }

    @Test
    fun uneditedZeroTimestampRecordPullsCloud() {
        val local = SyncEntityRecord("n1", updatedAtMs = 0L, payloadJson = """{"text":"default"}""")
        val cloud = SyncEntityRecord("n1", updatedAtMs = 500L, payloadJson = """{"text":"cloud"}""")

        val (action, chosen) = FirestoreConflictEngine.resolveRecordDirtyAware(
            collection = "sessions",
            local = local,
            cloud = cloud,
            localLastSyncedServerMs = 0L,
            cloudServerMs = 500L
        )
        assertEquals(FirestoreSyncAction.PULL_CLOUD, action)
        assertEquals("""{"text":"cloud"}""", chosen?.payloadJson)
    }

    @Test
    fun brandNewLocalRecordPushesRegardless() {
        val local = SyncEntityRecord("new1", updatedAtMs = 1_234L, payloadJson = """{"text":"new"}""")

        val (action, chosen) = FirestoreConflictEngine.resolveRecordDirtyAware(
            collection = "sessions",
            local = local,
            cloud = null,
            localLastSyncedServerMs = 0L,
            cloudServerMs = 0L
        )
        assertEquals(FirestoreSyncAction.PUSH_LOCAL, action)
        assertEquals("new1", chosen?.id)
    }

    @Test
    fun offlineEditThenPushMarksRecordCleanOnNextSync() {
        // Sync 1: offline edit -> PUSH_LOCAL.
        val edited = SyncEntityRecord("n1", updatedAtMs = 5_000L, payloadJson = """{"text":"v2"}""")
        val staleCloud = SyncEntityRecord("n1", updatedAtMs = 1_000L, payloadJson = """{"text":"v1"}""")
        val (firstAction, _) = FirestoreConflictEngine.resolveRecordDirtyAware(
            collection = "notebook_pages",
            local = edited,
            cloud = staleCloud,
            localLastSyncedServerMs = 1_000L,
            cloudServerMs = 1_500L
        )
        assertEquals(FirestoreSyncAction.PUSH_LOCAL, firstAction)

        // Sync 2: push succeeded, so localLastSyncedServerMs advanced to 5_000L.
        // Remote now edits at serverMs = 6_000L -> clean local pulls remote cleanly.
        val newerCloud = SyncEntityRecord("n1", updatedAtMs = 6_000L, payloadJson = """{"text":"v3"}""")
        val (secondAction, chosen) = FirestoreConflictEngine.resolveRecordDirtyAware(
            collection = "notebook_pages",
            local = edited,
            cloud = newerCloud,
            localLastSyncedServerMs = 5_000L,
            cloudServerMs = 6_000L
        )
        assertEquals(FirestoreSyncAction.PULL_CLOUD, secondAction)
        assertEquals("""{"text":"v3"}""", chosen?.payloadJson)
    }

    @Test
    fun legacyMigrationChunksOver500SessionsDeterministically() {
        val records = (0 until 550).map { i ->
            SyncEntityRecord(
                id = "sess_%04d".format(549 - i), // intentionally unsorted input
                updatedAtMs = 1_000L + i,
                payloadJson = """{"id":"sess_$i"}"""
            )
        }
        val (chunk1, offset1) = AccountSyncManager.nextMigrationChunk(records, offset = 0, chunkSize = 200)
        val (chunk2, offset2) = AccountSyncManager.nextMigrationChunk(records, offset = offset1, chunkSize = 200)
        val (chunk3, offset3) = AccountSyncManager.nextMigrationChunk(records, offset = offset2, chunkSize = 200)
        val (chunk4, offset4) = AccountSyncManager.nextMigrationChunk(records, offset = offset3, chunkSize = 200)

        assertEquals(200, chunk1.size)
        assertEquals(200, offset1)
        assertEquals(200, chunk2.size)
        assertEquals(400, offset2)
        assertEquals(150, chunk3.size)
        assertEquals(550, offset3)
        assertTrue(chunk4.isEmpty())
        assertEquals(550, offset4)

        val allIds = (chunk1 + chunk2 + chunk3).map { it.id }
        assertEquals(550, allIds.toSet().size)
        assertEquals("sess_0000", allIds.first())
        assertEquals("sess_0549", allIds.last())
    }
}
