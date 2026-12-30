package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ui.notebook.NotesPowerSync
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Patch 5k (v3.5.35) unit tests:
 * - G1: H-05 Step 5 — AccountSyncManager fallback unconditionally demoted.
 * - G2: SyncCursorEntity invariant — single-record push NEVER advances collection pull cursor.
 * - G3: classifySyncError walks wrapped cause chains (cycle-safe) for IOException / network errors.
 */
class Patch5kTest {

    @Test
    fun accountSyncFallbackAlwaysDisabled() {
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = true, consecutiveFirestoreFailures = 0))
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = true, consecutiveFirestoreFailures = 3))
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = true, consecutiveFirestoreFailures = 10))
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = false, consecutiveFirestoreFailures = 0))
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = false, consecutiveFirestoreFailures = 5))
    }

    @Test
    fun singleRecordPushDoesNotAdvanceCollectionPullCursor() {
        val existingCursor = 1_000_000L
        val pushedRecordServerMs = 2_000_000L

        // Push-only write (delta query did NOT run/merge) must leave pull cursor unchanged.
        assertEquals(
            existingCursor,
            FirestoreDeltaFilter.resolveCollectionPullCursor(
                existingCursorMs = existingCursor,
                deltaQueryMergedMaxServerMs = pushedRecordServerMs,
                deltaPullCompletedAndMerged = false
            )
        )

        // Push-only collection excluded from safe pull cursor map.
        val candidates = mapOf("sessions" to 2_000_000L, "economy" to 2_500_000L, "decks" to 3_000_000L)
        val filtered = FirestoreDeltaFilter.filterPullCursorsForMergedCollections(
            candidateCursors = candidates,
            mergedCollections = setOf("economy")
        )
        assertEquals(mapOf("economy" to 2_500_000L), filtered)
        assertTrue("sessions" !in filtered)
        assertTrue("decks" !in filtered)

        // Completed delta pull + merge DOES advance cursor monotonically (never regresses).
        assertEquals(
            2_500_000L,
            FirestoreDeltaFilter.resolveCollectionPullCursor(
                existingCursorMs = existingCursor,
                deltaQueryMergedMaxServerMs = 2_500_000L,
                deltaPullCompletedAndMerged = true
            )
        )
        assertEquals(
            existingCursor,
            FirestoreDeltaFilter.resolveCollectionPullCursor(
                existingCursorMs = existingCursor,
                deltaQueryMergedMaxServerMs = 500_000L,
                deltaPullCompletedAndMerged = true
            )
        )
    }

    @Test
    fun classifySyncErrorHandlesWrappedIoExceptionCauses() {
        assertEquals(
            "Network unavailable",
            NotesPowerSync.classifySyncError(RuntimeException("sync failed", UnknownHostException("googleapis.com")))
        )
        assertEquals(
            "Network unavailable",
            NotesPowerSync.classifySyncError(
                IllegalStateException("wrapper", RuntimeException(SocketTimeoutException("read timed out")))
            )
        )
        assertEquals(
            "Network unavailable",
            NotesPowerSync.classifySyncError(RuntimeException(IOException("broken pipe")))
        )

        // Wrapped HTTP/auth message inside inner cause
        assertEquals(
            "Auth expired",
            NotesPowerSync.classifySyncError(RuntimeException("outer", IllegalStateException("HTTP 401 session expired")))
        )
        assertEquals(
            "PERMISSION_DENIED",
            NotesPowerSync.classifySyncError(RuntimeException("outer", SecurityException("PERMISSION_DENIED")))
        )

        // Cycle-safe: cyclic cause chain must terminate and return wrapper message
        lateinit var cyclicA: RuntimeException
        val cyclicB = object : RuntimeException("inner") {
            override val cause: Throwable
                get() = cyclicA
        }
        cyclicA = object : RuntimeException("custom failure") {
            override val cause: Throwable
                get() = cyclicB
        }
        assertEquals("custom failure", NotesPowerSync.classifySyncError(cyclicA))
    }
}
