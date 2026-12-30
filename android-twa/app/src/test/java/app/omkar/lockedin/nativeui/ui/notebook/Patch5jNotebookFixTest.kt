package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ink.PageTemplate
import app.omkar.lockedin.nativeui.ink.PageTemplateGeometry
import app.omkar.lockedin.nativeui.ink.SelectionHandleMetrics
import app.omkar.lockedin.nativeui.ink.TemplateDrawCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Patch 5j (v3.5.34) unit tests:
 * - G4: Sync error classification ("Auth expired", "PERMISSION_DENIED", "Network unavailable")
 *       and exact status label surfacing.
 * - G3: Infinite vs bounded A4 page template geometry.
 * - G2: Selection handle visual size (10-12dp diameter), 24dp touch target, and hide-during-drag.
 */
class Patch5jNotebookFixTest {

    @Test
    fun syncErrorClassifierReturnsExactReasons() {
        assertEquals("Auth expired", NotesPowerSync.classifySyncError(httpCode = 401))
        assertEquals("Auth expired", NotesPowerSync.classifySyncError(authExpired = true))
        assertEquals(
            "Auth expired",
            NotesPowerSync.classifySyncError(IllegalStateException("Re-authorize Cloud account (session expired, HTTP 401)"))
        )
        assertEquals("PERMISSION_DENIED", NotesPowerSync.classifySyncError(httpCode = 403))
        assertEquals(
            "PERMISSION_DENIED",
            NotesPowerSync.classifySyncError(SecurityException("PERMISSION_DENIED: missing scope"))
        )
        assertEquals("Network unavailable", NotesPowerSync.classifySyncError(UnknownHostException("googleapis.com")))
        assertEquals("Network unavailable", NotesPowerSync.classifySyncError(ConnectException("refused")))
        assertEquals("Network unavailable", NotesPowerSync.classifySyncError(SocketTimeoutException("timed out")))
        assertEquals("Network unavailable", NotesPowerSync.classifySyncError(IOException("broken pipe")))
        assertEquals(
            "Quota exceeded",
            NotesPowerSync.classifySyncError(IllegalStateException("Quota exceeded"))
        )
    }

    @Test
    fun statusLabelSurfacesOfflineFailureReason() {
        val authStatus = NotesSyncStatus(NotesSyncState.OFFLINE, message = "Auth expired")
        val netStatus = NotesSyncStatus(NotesSyncState.OFFLINE, message = "Network unavailable")
        val permStatus = NotesSyncStatus(NotesSyncState.OFFLINE, message = "PERMISSION_DENIED")
        val blankOffline = NotesSyncStatus(NotesSyncState.OFFLINE, message = "")
        val synced = NotesSyncStatus(NotesSyncState.SYNCED, lastSyncedAtMs = 1_000L, message = "ok")

        assertEquals("Auth expired", NotesPowerSync.statusLabel(authStatus))
        assertEquals("Network unavailable", NotesPowerSync.statusLabel(netStatus))
        assertEquals("PERMISSION_DENIED", NotesPowerSync.statusLabel(permStatus))
        assertEquals("Offline", NotesPowerSync.statusLabel(blankOffline))
        assertEquals("Synced", NotesPowerSync.statusLabel(synced))
    }

    @Test
    fun infinitePageTemplateTilesAcrossNegativeAndExtendedViewport() {
        val cmds = PageTemplateGeometry.computeCommands(
            template = PageTemplate.RULED,
            widthPx = 400f,
            heightPx = 800f,
            density = 1f,
            vpLeft = -200f,
            vpTop = -100f,
            vpRight = 1000f,
            vpBottom = 1200f,
            infiniteMode = true
        )
        assertTrue(cmds.isNotEmpty())
        val lines = cmds.filterIsInstance<TemplateDrawCommand.Line>()
        assertTrue("infinite ruled lines must span negative vpLeft", lines.any { it.x1 <= -200f && it.x2 >= 1000f })
        assertTrue("infinite ruled lines must tile above origin", lines.any { it.y1 < 0f })
        assertTrue("infinite ruled lines must tile past heightPx", lines.any { it.y1 > 800f })
    }

    @Test
    fun boundedA4PageTemplateStaysWithinSheetWidth() {
        val cmds = PageTemplateGeometry.computeCommands(
            template = PageTemplate.CORNELL,
            widthPx = 600f,
            heightPx = 848f,
            density = 1f,
            infiniteMode = false
        )
        val lines = cmds.filterIsInstance<TemplateDrawCommand.Line>()
        assertTrue(lines.isNotEmpty())
        assertTrue("A4 lines must remain within 0..widthPx", lines.all { it.x1 >= 0f && it.x2 <= 600f })
        assertTrue("A4 lines must remain within 0..heightPx", lines.all { it.y1 >= 0f && it.y2 <= 848f })
    }

    @Test
    fun selectionHandleMetricsEnforceCompactVisualsAndHideDuringDrag() {
        val rPhone = SelectionHandleMetrics.visualRadiusPx(densityPx = 2f, zoomScale = 1f)
        val rZoomOut = SelectionHandleMetrics.visualRadiusPx(densityPx = 2f, zoomScale = 0.5f)
        assertTrue("visual diameter should be 10-12dp (radius 10-12px @2x)", rPhone in 10f..12f)
        assertTrue("zoomed-out visual radius must stay capped at 6dp", rZoomOut in 10f..12f)

        val hitNorm = SelectionHandleMetrics.normalizedHitRadius(canvasMinDimPx = 800f, densityPx = 2f)
        assertTrue("hit target should stay generous", hitNorm in 0.035f..0.12f)

        assertTrue(SelectionHandleMetrics.shouldShowHandles(hasSelection = true, isDragging = false))
        assertFalse(SelectionHandleMetrics.shouldShowHandles(hasSelection = true, isDragging = true))
        assertFalse(SelectionHandleMetrics.shouldShowHandles(hasSelection = false, isDragging = false))
    }
}
