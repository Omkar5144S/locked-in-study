package app.omkar.lockedin.nativeui.data

import org.json.JSONArray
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
    fun latestFailedRunOverridesOlderSuccessfulTimestamp() {
        assertTrue(
            FirestoreSyncManager.latestRunFailed(
                SyncRunResult(attempted = 1, succeeded = 0, failed = 1, lastErrorCode = "PERMISSION_DENIED", finishedAtMs = 2_000L),
                lastSuccessfulSyncMs = 1_000L
            )
        )
        assertFalse(
            FirestoreSyncManager.latestRunFailed(
                SyncRunResult(attempted = 1, succeeded = 1, failed = 0, finishedAtMs = 2_000L),
                lastSuccessfulSyncMs = 1_000L
            )
        )
        assertFalse(
            FirestoreSyncManager.latestRunFailed(
                SyncRunResult(attempted = 1, succeeded = 0, failed = 1, finishedAtMs = 900L),
                lastSuccessfulSyncMs = 1_000L
            )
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

    @Test
    fun deckOver800KbSplitsIntoChunkDocsAndReassemblesIdentical() {
        val cards = JSONArray()
        val bigBlob = "A".repeat(2400)
        for (i in 0 until 500) {
            cards.put(
                JSONObject()
                    .put("id", "card_$i")
                    .put("front", "Question number $i about Rotational Motion")
                    .put("back", "Answer $i with derivation steps")
                    .put("compressed", bigBlob)
            )
        }
        val payloadJson = JSONObject()
            .put("id", "deck_physics_500")
            .put("title", "Physics 500-card deck")
            .put("cards", cards)
            .toString()
        assertTrue("Deck payload should exceed 800 KB", payloadJson.toByteArray().size > FirestoreDocCodec.MAX_DOC_BYTES)
        val original = SyncEntityRecord(
            id = "deck_physics_500",
            updatedAtMs = 1_700_000_500_000L,
            payloadJson = payloadJson
        )

        val writes = FirestoreDocCodec.recordToWrites(original)
        assertTrue("Expected split into base + multiple parts, got ${writes.size}", writes.size >= 3)
        for (write in writes) {
            val size = FirestoreDocCodec.estimateDocBytes(write.data)
            assertTrue("Write ${write.docId} exceeds limit: $size", size <= FirestoreDocCodec.MAX_DOC_BYTES)
        }
        val base = writes.first()
        assertEquals("deck_physics_500", base.docId)
        assertTrue(base.overwrite)

        val persisted = writes.map { it.docId to it.data }
        val restored = FirestoreDocCodec.assembleRecords(persisted)
        assertEquals(1, restored.size)
        assertEquals(original.id, restored[0].id)
        assertEquals(original.updatedAtMs, restored[0].updatedAtMs)
        assertEquals(original.payloadJson, restored[0].payloadJson)
    }

    @Test
    fun splitDeckIgnoresStalePartDocsAfterShrink() {
        val bigPayload = """{"id":"deck_x","cards":"${"B".repeat(20000)}"}"""
        val original = SyncEntityRecord("deck_x", 123L, bigPayload)
        val splitWrites = FirestoreDocCodec.recordToWrites(original, maxBytes = 8192)
        assertTrue(splitWrites.size > 2)
        // Small write after shrink: non-split base doc.
        val small = SyncEntityRecord("deck_x", 200L, """{"id":"deck_x","cards":"[]"}""")
        val smallWrite = FirestoreDocCodec.recordToWrites(small, maxBytes = 8192).single()
        assertFalse(smallWrite.overwrite)
        // Stale split base + parts remain alongside the new non-split doc.
        val docs = splitWrites.map { it.docId to it.data } + (smallWrite.docId to smallWrite.data)
        val restored = FirestoreDocCodec.assembleRecords(docs)
        assertEquals(1, restored.size)
        assertEquals(200L, restored[0].updatedAtMs)
        assertTrue(restored[0].payloadJson.contains("[]"))
    }

    @Test
    fun stalePartDocIdsReturnsRemovedPartsOnShrink() {
        assertEquals(
            listOf("deck_x__p3", "deck_x__p4"),
            FirestoreDocCodec.stalePartDocIds("deck_x", 5, 3)
        )
    }

    @Test
    fun stalePartDocIdsReturnsEmptyWhenPartCountUnchanged() {
        assertEquals(
            emptyList<String>(),
            FirestoreDocCodec.stalePartDocIds("deck_x", 3, 3)
        )
    }

    @Test
    fun stalePartDocIdsReturnsEmptyOnGrowth() {
        assertEquals(
            emptyList<String>(),
            FirestoreDocCodec.stalePartDocIds("deck_x", 2, 4)
        )
    }

    @Test
    fun stalePartDocIdsReturnsP0WhenShrinkingToOneToZero() {
        assertEquals(
            listOf("deck_x__p0"),
            FirestoreDocCodec.stalePartDocIds("deck_x", 1, 0)
        )
    }

    @Test
    fun metaListenerTriggersPullOnlyWhenCloudIsNewerAndAutoSyncOn() {
        assertTrue(FirestoreSyncManager.shouldTriggerPullFromMeta(cloudUpdatedAtMs = 2000L, localLastSyncAtMs = 1000L, autoSyncEnabled = true))
        assertFalse(FirestoreSyncManager.shouldTriggerPullFromMeta(cloudUpdatedAtMs = 1000L, localLastSyncAtMs = 1000L, autoSyncEnabled = true))
        assertFalse(FirestoreSyncManager.shouldTriggerPullFromMeta(cloudUpdatedAtMs = 900L, localLastSyncAtMs = 1000L, autoSyncEnabled = true))
        assertFalse(FirestoreSyncManager.shouldTriggerPullFromMeta(cloudUpdatedAtMs = 2000L, localLastSyncAtMs = 1000L, autoSyncEnabled = false))
    }

    @Test
    fun shouldPushPrefsAvoidsOverwritingNewerCloudPrefsFromIdleDevice() {
        assertFalse(
            FirestoreSyncManager.shouldPushPrefs(
                localModifiedAtMs = 1000L,
                lastSyncAtMs = 2000L,
                localHasPrefs = true,
                cloudHasPrefs = true
            )
        )
        assertTrue(
            FirestoreSyncManager.shouldPushPrefs(
                localModifiedAtMs = 3000L,
                lastSyncAtMs = 2000L,
                localHasPrefs = true,
                cloudHasPrefs = true
            )
        )
        assertTrue(
            FirestoreSyncManager.shouldPushPrefs(
                localModifiedAtMs = 1000L,
                lastSyncAtMs = 2000L,
                localHasPrefs = true,
                cloudHasPrefs = false
            )
        )
        assertFalse(
            FirestoreSyncManager.shouldPushPrefs(
                localModifiedAtMs = 3000L,
                lastSyncAtMs = 2000L,
                localHasPrefs = false,
                cloudHasPrefs = false
            )
        )
    }
}
