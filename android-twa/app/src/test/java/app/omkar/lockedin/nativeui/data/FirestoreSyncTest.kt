package app.omkar.lockedin.nativeui.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreSyncTest {

    @Test
    fun roundTripAllCollectionsPreserveIdUpdatedAtAndPayload() {
        for (collection in FirestoreDocCodec.COLLECTIONS) {
            val payload = JSONObject()
                .put("id", "rec_$collection")
                .put("title", "Sample $collection")
                .put("count", 7)
                .put("active", true)
                .toString()
            val original = SyncEntityRecord(
                id = "rec_$collection",
                updatedAtMs = 1_700_000_123_000L,
                payloadJson = payload
            )
            val map = FirestoreDocCodec.recordToMap(original)
            val restored = FirestoreDocCodec.mapToRecord(original.id, map)
            assertEquals("id mismatch for $collection", original.id, restored.id)
            assertEquals("updatedAtMs mismatch for $collection", original.updatedAtMs, restored.updatedAtMs)
            assertEquals("payload mismatch for $collection", original.payloadJson, restored.payloadJson)
        }
    }

    @Test
    fun mapToRecordSynthesizesPayloadWhenRawPayloadMissing() {
        val data = mapOf<String, Any?>(
            "subject" to "Biology",
            "minutes" to 45L,
            "updatedAtMs" to 5000L
        )
        val record = FirestoreDocCodec.mapToRecord("sess_1", data)
        assertEquals("sess_1", record.id)
        assertEquals(5000L, record.updatedAtMs)
        val json = JSONObject(record.payloadJson)
        assertEquals("Biology", json.getString("subject"))
        assertEquals(45, json.getInt("minutes"))
    }

    @Test
    fun conflictResolutionPushesWhenLocalIsNewer() {
        val local = SyncEntityRecord("d1", 2000L, """{"id":"d1","v":"new"}""")
        val cloud = SyncEntityRecord("d1", 1000L, """{"id":"d1","v":"old"}""")
        val (action, chosen) = FirestoreConflictEngine.resolveRecord("sessions", local, cloud)
        assertEquals(FirestoreSyncAction.PUSH_LOCAL, action)
        assertEquals(local, chosen)
    }

    @Test
    fun conflictResolutionPullsWhenCloudIsNewer() {
        val local = SyncEntityRecord("d1", 1000L, """{"id":"d1","v":"old"}""")
        val cloud = SyncEntityRecord("d1", 3000L, """{"id":"d1","v":"new"}""")
        val (action, chosen) = FirestoreConflictEngine.resolveRecord("mistakes", local, cloud)
        assertEquals(FirestoreSyncAction.PULL_CLOUD, action)
        assertEquals(cloud, chosen)
    }

    @Test
    fun conflictResolutionHandlesSingleSidedRecords() {
        val local = SyncEntityRecord("only_local", 100L, "{}")
        val cloud = SyncEntityRecord("only_cloud", 200L, "{}")
        assertEquals(
            FirestoreSyncAction.PUSH_LOCAL,
            FirestoreConflictEngine.resolveRecord("bookmarks", local, null).first
        )
        assertEquals(
            FirestoreSyncAction.PULL_CLOUD,
            FirestoreConflictEngine.resolveRecord("bookmarks", null, cloud).first
        )
    }

    @Test
    fun streakStateAlwaysTakesMaxValues() {
        val local = SyncEntityRecord(
            "current",
            1000L,
            JSONObject()
                .put("id", "current")
                .put("streakDays", 12)
                .put("longestStreak", 20)
                .put("streak_freezes_available", 1)
                .toString()
        )
        val cloud = SyncEntityRecord(
            "current",
            2000L,
            JSONObject()
                .put("id", "current")
                .put("streakDays", 8)
                .put("longestStreak", 25)
                .put("streak_freezes_available", 3)
                .toString()
        )
        val (action, merged) = FirestoreConflictEngine.resolveRecord(
            FirestoreDocCodec.COLLECTION_STREAK_STATE,
            local,
            cloud
        )
        assertEquals(FirestoreSyncAction.MERGE_STREAK, action)
        assertNotNull(merged)
        val json = JSONObject(merged!!.payloadJson)
        assertEquals(12, json.getInt("streakDays"))
        assertEquals(25, json.getInt("longestStreak"))
        assertEquals(3, json.getInt("streak_freezes_available"))
        assertEquals(2000L, merged.updatedAtMs)
    }

    @Test
    fun batchChunkerSplitsAtFiveHundredOps() {
        val items = (1..1205).toList()
        val chunks = FirestoreConflictEngine.chunkForBatch(items)
        assertEquals(3, chunks.size)
        assertEquals(500, chunks[0].size)
        assertEquals(500, chunks[1].size)
        assertEquals(205, chunks[2].size)
    }

    @Test
    fun migrationPlannerSeedsLocalWhenCloudEmptyAndMergesWhenCloudHasData() {
        assertEquals(
            FirestoreConflictEngine.InitialMigrationDecision.SEED_LOCAL_TO_CLOUD,
            FirestoreConflictEngine.decideInitialMigration(localHasData = true, cloudHasData = false)
        )
        assertEquals(
            FirestoreConflictEngine.InitialMigrationDecision.PULL_AND_MERGE_FROM_CLOUD,
            FirestoreConflictEngine.decideInitialMigration(localHasData = true, cloudHasData = true)
        )
        assertEquals(
            FirestoreConflictEngine.InitialMigrationDecision.PULL_AND_MERGE_FROM_CLOUD,
            FirestoreConflictEngine.decideInitialMigration(localHasData = false, cloudHasData = true)
        )
        assertEquals(
            FirestoreConflictEngine.InitialMigrationDecision.NO_OP_BOTH_EMPTY,
            FirestoreConflictEngine.decideInitialMigration(localHasData = false, cloudHasData = false)
        )
    }

    @Test
    fun signInGateBlocksSyncWithoutFirebaseUid() {
        assertFalse(FirestoreConflictEngine.canSync(null))
        assertFalse(FirestoreConflictEngine.canSync(""))
        assertFalse(FirestoreConflictEngine.canSync("   "))
        assertTrue(FirestoreConflictEngine.canSync("uid_abc123"))
    }

    @Test
    fun syncUidUsesFirebaseAuthUidAndRejectsMissingSession() {
        // The SDK UID is the exact value passed into users/{uid}; a cached/email UID cannot
        // enter this resolver because syncNow only supplies FirebaseAuth.currentUser?.uid.
        assertEquals("firebase_sdk_uid", FirestoreSyncManager.resolveSyncUid(" firebase_sdk_uid ", false))
        assertNull(FirestoreSyncManager.resolveSyncUid(null, false))
        assertNull(FirestoreSyncManager.resolveSyncUid("firebase_sdk_uid", true))
        assertEquals(
            "Firebase Auth not signed in — sign in again",
            FirestoreSyncManager.FIREBASE_AUTH_REQUIRED_MESSAGE
        )
    }

    @Test
    fun bucketMappingAndNeetPrefsAllowlistWork() {
        assertEquals("focus_goal", FirestoreDocCodec.bucketToCollection("focus_goals"))
        assertEquals("decks", FirestoreDocCodec.bucketToCollection("revision_decks"))
        assertEquals("focus_goals", FirestoreDocCodec.collectionToBucket("focus_goal"))
        assertEquals("revision_decks", FirestoreDocCodec.collectionToBucket("decks"))
        assertTrue(SyncSerializer.isPrefKeySyncable("syllabus_imported_neet"))
        assertTrue(SyncSerializer.isPrefKeySyncable("student_exam_target"))
        assertTrue(SyncSerializer.isPrefKeySyncable("sensei_language"))
    }
}
