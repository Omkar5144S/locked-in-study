package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeltaFilterTest {

    @Test
    fun docNewerThanCursorDownloads() {
        assertTrue(FirestoreDeltaFilter.shouldDownload(docUpdatedAtMs = 2000L, lastSyncedAtMs = 1000L))
    }

    @Test
    fun docOlderOrEqualToCursorSkipped() {
        assertFalse(FirestoreDeltaFilter.shouldDownload(docUpdatedAtMs = 999L, lastSyncedAtMs = 1000L))
        assertFalse(FirestoreDeltaFilter.shouldDownload(docUpdatedAtMs = 1000L, lastSyncedAtMs = 1000L))
    }

    @Test
    fun firstSyncDownloadsAll() {
        assertTrue(FirestoreDeltaFilter.shouldDownload(docUpdatedAtMs = 0L, lastSyncedAtMs = 0L))
        assertTrue(FirestoreDeltaFilter.shouldDownload(docUpdatedAtMs = 500L, lastSyncedAtMs = 0L))
        assertTrue(FirestoreDeltaFilter.shouldDownload(docUpdatedAtMs = 500L, lastSyncedAtMs = -1L))
    }

    @Test
    fun maxCloudUpdatedAtMsUsesPayloadNotClock() {
        val records = mapOf(
            "sessions" to listOf(
                SyncEntityRecord("s1", 1000L, "{}"),
                SyncEntityRecord("s2", 4500L, "{}")
            ),
            "mistakes" to listOf(
                SyncEntityRecord("m1", 3000L, "{}")
            )
        )
        assertEquals(4500L, FirestoreDeltaFilter.maxCloudUpdatedAtMs(records, prefsUpdatedAtMs = 2000L))
        assertEquals(6000L, FirestoreDeltaFilter.maxCloudUpdatedAtMs(records, prefsUpdatedAtMs = 6000L))
        assertEquals(0L, FirestoreDeltaFilter.maxCloudUpdatedAtMs(emptyMap(), prefsUpdatedAtMs = 0L))
    }

    @Test
    fun collectionLastSyncKeyIsNamespaced() {
        assertEquals(
            "col_last_sync_sessions",
            FirestoreDeltaFilter.collectionLastSyncKey("sessions")
        )
    }
}
