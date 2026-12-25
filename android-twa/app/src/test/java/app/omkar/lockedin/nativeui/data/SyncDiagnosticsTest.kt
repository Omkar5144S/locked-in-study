package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncDiagnosticsTest {

    @Test
    fun honestStatusNeverClaimsSyncedOnFailure() {
        val failed = SyncRunResult(
            attempted = 5,
            succeeded = 3,
            failed = 2,
            lastErrorCode = "PERMISSION_DENIED",
            lastErrorMessage = "Missing or insufficient permissions.",
            finishedAtMs = 1_000L
        )
        val status = SyncDiagnostics.formatStatus(failed)
        assertFalse(status.startsWith("Synced"))
        assertTrue(status.contains("Sync paused"))
        assertTrue(status.contains("saved locally"))
        assertFalse(status.contains("App Check"))
    }

    @Test
    fun honestStatusHandlesZeroAttemptedAndSuccessCounts() {
        assertEquals(
            "Nothing to sync · just now",
            SyncDiagnostics.formatStatus(SyncRunResult(attempted = 0, succeeded = 0, failed = 0))
        )
        assertEquals(
            "Synced · 7 docs · just now",
            SyncDiagnostics.formatStatus(SyncRunResult(attempted = 7, succeeded = 7, failed = 0))
        )
    }

    @Test
    fun extractErrorCodeRecognizesPermissionDenied() {
        assertEquals(
            "PERMISSION_DENIED",
            SyncDiagnostics.extractErrorCode(IllegalStateException("FAILED: PERMISSION_DENIED on users/x"))
        )
        assertEquals(
            "UNAVAILABLE",
            SyncDiagnostics.extractErrorCode(RuntimeException("UNAVAILABLE: offline"))
        )
    }
}
