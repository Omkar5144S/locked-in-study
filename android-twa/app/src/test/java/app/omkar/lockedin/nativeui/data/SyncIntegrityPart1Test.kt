package app.omkar.lockedin.nativeui.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sync Integrity Part 1 unit tests:
 * - M-13: Snapshot slim (v2 omits study history; legacy v1 still readable; migration extraction).
 * - H-06: Server-timestamp delta cursor + dual-query dedup + clock-skew-safe LWW.
 */
class SyncIntegrityPart1Test {

    private fun sampleSnapshot(schemaVersion: Int): AccountSyncSnapshot = AccountSyncSnapshot(
        uid = "u1",
        deviceId = "d1",
        updatedAtMs = 1_000L,
        schemaVersion = schemaVersion,
        study = StudySyncData(
            updatedAtMs = 1_000L,
            dailyMinutes = mapOf("2025-01-01" to 120),
            sessions = mapOf(
                "2025-01-01" to listOf(
                    SyncEntry(
                        id = "s1",
                        timestampMs = 1_000L,
                        payload = """{"id":"s1","minutes":120}"""
                    )
                )
            )
        ),
        settings = mapOf("prefs|theme" to StampedValue("s:dark", 1_000L)),
        economy = EconomySyncData(updatedAtMs = 1_000L, backupJson = """{"coins":50}""", progressPoints = 50)
    )

    // ---------- M-13: Snapshot Slim ----------

    @Test
    fun slimSnapshotV2OmitsStudyHistory() {
        val json = AccountSyncManager.snapshotToJson(sampleSnapshot(AccountSyncMerge.SCHEMA_VERSION_SLIM))
        assertEquals(AccountSyncMerge.SCHEMA_VERSION_SLIM, json.getInt("schemaVersion"))
        assertFalse("v2 slim snapshot must omit study block", json.has("study"))
        assertTrue(json.has("settings"))
        assertTrue(json.has("economy"))
    }

    @Test
    fun legacySnapshotV1WithoutSchemaVersionStillReadable() {
        val legacyJson = JSONObject()
            .put("schema", AccountSyncMerge.SCHEMA)
            .put("uid", "u1")
            .put("deviceId", "d1")
            .put("updatedAtMs", 1_000L)
            .put(
                "study",
                JSONObject()
                    .put("updatedAtMs", 1_000L)
                    .put("dailyMinutes", JSONObject().put("2024-01-01", 90))
                    .put(
                        "sessions",
                        JSONObject().put(
                            "2024-01-01",
                            org.json.JSONArray().put(
                                JSONObject()
                                    .put("id", "old_s1")
                                    .put("timestampMs", 500L)
                                    .put("payload", """{"id":"old_s1","minutes":90}""")
                            )
                        )
                    )
            )
            .put("settings", JSONObject())
            .put("economy", JSONObject().put("updatedAtMs", 0L).put("backupJson", "").put("progressPoints", 0))

        val parsed = AccountSyncManager.snapshotFromJson(legacyJson)
        assertEquals(AccountSyncMerge.SCHEMA_VERSION_LEGACY, parsed.schemaVersion)
        assertEquals(90, parsed.study.dailyMinutes["2024-01-01"])
        val extracted = AccountSyncMerge.extractLegacyStudyRecords(parsed)
        assertEquals(1, extracted.size)
        assertEquals("old_s1", extracted[0].id)
        assertEquals(500L, extracted[0].updatedAtMs)
    }

    @Test(expected = IllegalStateException::class)
    fun oversizedSlimSnapshotFailsInsteadOfSilentlyDroppingStudyDays() {
        val hugeSetting = "s:" + "x".repeat(850_000)
        val snap = sampleSnapshot(AccountSyncMerge.SCHEMA_VERSION_SLIM).copy(
            settings = mapOf("prefs|big" to StampedValue(hugeSetting, 1_000L))
        )
        AccountSyncManager.encodeSnapshotForTest(snap)
    }

    @Test
    fun restorePathExtractsLegacyStudyRecordsForSessionsCollection() {
        val records = AccountSyncMerge.extractLegacyStudyRecords(sampleSnapshot(AccountSyncMerge.SCHEMA_VERSION_LEGACY))
        assertEquals(1, records.size)
        assertEquals("s1", records[0].id)
        assertTrue(records[0].payloadJson.contains("\"minutes\":120"))
    }

    // ---------- H-06: Clock Skew + Server Timestamps ----------

    @Test
    fun dualQueryDedupUnionsAndPrefersServerTimestampedDoc() {
        val serverDocs = listOf(
            "doc_both" to mapOf("id" to "doc_both", "updatedAtMs" to 1_000L, "updatedAtServer" to 5_000L),
            "doc_server_only" to mapOf("id" to "doc_server_only", "updatedAtMs" to 900L, "updatedAtServer" to 5_500L)
        )
        val clientDocs = listOf(
            "doc_both" to mapOf("id" to "doc_both", "updatedAtMs" to 99_999L),
            "doc_legacy_only" to mapOf("id" to "doc_legacy_only", "updatedAtMs" to 2_000L)
        )
        val merged = FirestoreDeltaFilter.dualQueryDedup(serverDocs, clientDocs)
        assertEquals(3, merged.size)
        val byId = merged.associateBy({ it.first }, { it.second })
        // Server-timestamped copy must win over skewed client-only copy.
        assertEquals(5_000L, byId["doc_both"]?.get("updatedAtServer"))
        assertTrue(byId.containsKey("doc_server_only"))
        assertTrue(byId.containsKey("doc_legacy_only"))
    }

    @Test
    fun clockSkewedClientsBothPulledWithServerCursor() {
        // Device A clock +10 min (600_000 ms), Device B correct clock.
        val lastServerCursor = 10_000L
        val lastClientCursor = 610_000L // Poisoned by A's fast clock

        // B writes later at server time 12_000L, but B's client clock is 12_000L (< 610_000L!).
        assertTrue(
            "B's write must be pulled despite A's fast client cursor",
            FirestoreDeltaFilter.shouldDownloadWithServerCursor(
                docServerMs = 12_000L,
                docClientMs = 12_000L,
                lastServerCursorMs = lastServerCursor,
                lastClientCursorMs = lastClientCursor
            )
        )

        // Already-synced server doc must NOT be re-pulled.
        assertFalse(
            FirestoreDeltaFilter.shouldDownloadWithServerCursor(
                docServerMs = 10_000L,
                docClientMs = 610_000L,
                lastServerCursorMs = lastServerCursor,
                lastClientCursorMs = lastClientCursor
            )
        )

        // Legacy doc (no server ts) falls back to client cursor.
        assertTrue(
            FirestoreDeltaFilter.shouldDownloadWithServerCursor(
                docServerMs = 0L,
                docClientMs = 620_000L,
                lastServerCursorMs = lastServerCursor,
                lastClientCursorMs = lastClientCursor
            )
        )
    }

    @Test
    fun conflictResolutionUsesServerTimestampDeterministically() {
        val localSkewedFuture = SyncEntityRecord("r1", updatedAtMs = 9_999_999L, payloadJson = """{"v":"local"}""")
        val cloudNewerOnServer = SyncEntityRecord("r1", updatedAtMs = 1_000L, payloadJson = """{"v":"cloud"}""")

        // Cloud server time (2000) > Local server time (1000) -> PULL_CLOUD despite local client clock being +10min.
        val (action, chosen) = FirestoreConflictEngine.resolveRecordWithServerCursor(
            collection = "sessions",
            local = localSkewedFuture,
            cloud = cloudNewerOnServer,
            localServerMs = 1_000L,
            cloudServerMs = 2_000L
        )
        assertEquals(FirestoreSyncAction.PULL_CLOUD, action)
        assertEquals("""{"v":"cloud"}""", chosen?.payloadJson)

        // Legacy local doc (serverMs=0) always loses to server-timestamped cloud doc.
        val (legacyAction, _) = FirestoreConflictEngine.resolveRecordWithServerCursor(
            collection = "sessions",
            local = localSkewedFuture,
            cloud = cloudNewerOnServer,
            localServerMs = 0L,
            cloudServerMs = 500L
        )
        assertEquals(FirestoreSyncAction.PULL_CLOUD, legacyAction)
    }
}
