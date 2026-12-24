package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncDiagnosticsEnrichmentTest {

    @Test
    fun extractFailedCollectionReadsCollectionSyncException() {
        val err = CollectionSyncException("body_checkins", RuntimeException("PERMISSION_DENIED: missing permissions"))
        assertEquals("body_checkins", SyncDiagnostics.extractFailedCollection(err))
        assertEquals("PERMISSION_DENIED", SyncDiagnostics.extractErrorCode(err))
    }

    @Test
    fun permissionDeniedDetailContainsAppCheckGuidance() {
        assertTrue(SyncDiagnostics.HINT_PERMISSION_DENIED_DETAIL.contains("App Check"))
        assertTrue(SyncDiagnostics.HINT_PERMISSION_DENIED_DETAIL.contains("Console"))
    }

    @Test
    fun formatCollectionReportListsEveryCollectionStatus() {
        val report = SyncDiagnostics.formatCollectionReport(
            listOf(
                CollectionDiagnosticResult("sessions", "OK", "1 sampled"),
                CollectionDiagnosticResult("prefs", "PERMISSION_DENIED", "denied")
            )
        )
        assertTrue(report.contains("sessions: OK"))
        assertTrue(report.contains("prefs: PERMISSION_DENIED"))
    }
}
