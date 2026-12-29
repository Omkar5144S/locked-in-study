package app.omkar.lockedin.nativeui.data

import android.app.Application
import android.content.Context
import app.omkar.lockedin.nativeui.ui.notebook.BATCH4_DOCK_TOOL_LABELS
import app.omkar.lockedin.nativeui.ui.notebook.BATCH4_INSERT_ITEM_LABELS
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Patch 5b (v3.5.26) unit tests:
 * - G1 (H-02): Full REST-only account deletion covers all 33 user subcollections,
 *   friends list, leaderboard daily/weekly/all_time, native_presence, public_profiles,
 *   deletes parent `users/{uid}` last, respects quota cap, and reports orphaned-by-rules collections.
 * - G2 (Rec #1): Prefs dirty merge guard skips cloud prefs when local prefs are dirty.
 * - G3 (Batch 4): Portrait 5-tool dock parity and consolidated Insert flyout items.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class Patch5bTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        ProgressSyncRepository.resetDeleteHooksForTest()
    }

    @After
    fun tearDown() {
        ProgressSyncRepository.resetDeleteHooksForTest()
    }

    // ---------- G1: H-02 Full Account Deletion ----------

    @Test
    fun deleteAllCloudDataEnumeratesAllCollectionsAndDeletesParentLast() = runBlocking {
        val listed = mutableListOf<String>()
        val deleted = mutableListOf<String>()

        ProgressSyncRepository.listDocsHook = { _, _, colPath ->
            listed.add(colPath)
            when {
                colPath.endsWith("/sessions") -> listOf("s1", "s2")
                colPath.endsWith("/notebook_pages") -> listOf("p1")
                colPath.endsWith("/sync") -> listOf("state")
                colPath.endsWith("/list") -> listOf("friend_1")
                else -> emptyList()
            }
        }
        ProgressSyncRepository.deleteDocHook = { _, _, path ->
            deleted.add(path)
            true
        }

        val ok = ProgressSyncRepository.deleteAllCloudData(context, "uid123", "tok")
        assertTrue(ok)

        val expectedSubcols = (FirestoreDocCodec.COLLECTIONS + listOf("progress", "private", "referrals", "sync")).distinct()
        assertEquals(33, expectedSubcols.size)
        for (col in expectedSubcols) {
            assertTrue("Must enumerate users/uid123/$col", listed.contains("users/uid123/$col"))
        }
        assertTrue(listed.contains("friends/uid123/list"))

        assertTrue(deleted.contains("users/uid123/sessions/s1"))
        assertTrue(deleted.contains("users/uid123/sessions/s2"))
        assertTrue(deleted.contains("users/uid123/notebook_pages/p1"))
        assertTrue(deleted.contains("users/uid123/sync/state"))
        assertTrue(deleted.contains("friends/uid123/list/friend_1"))
        assertTrue(deleted.contains("leaderboard/daily/entries/uid123"))
        assertTrue(deleted.contains("leaderboard/weekly/entries/uid123"))
        assertTrue(deleted.contains("leaderboard/all_time/entries/uid123"))
        assertTrue(deleted.contains("native_presence/uid123"))
        assertTrue(deleted.contains("public_profiles/uid123"))
        // Parent users/{uid} must be deleted LAST.
        assertEquals("users/uid123", deleted.last())

        val telemetry = ProgressSyncRepository.deletionTelemetry()
        assertEquals(deleted.size.toLong(), telemetry["deleted_docs"])
        assertEquals(0L, telemetry["remaining_docs"])
    }

    @Test
    fun deleteAllCloudDataDocumentsOrphanedByRulesCollections() {
        assertTrue(ProgressSyncRepository.ORPHANED_BY_RULES_COLLECTIONS.contains("feedback"))
        assertTrue(ProgressSyncRepository.ORPHANED_BY_RULES_COLLECTIONS.contains("friend_requests"))
        assertTrue(ProgressSyncRepository.ORPHANED_BY_RULES_COLLECTIONS.contains("wall_of_shame"))
    }

    // ---------- G2: Rec #1 Prefs Dirty Merge Guard ----------

    @Test
    fun effectiveCloudPrefsSkipsCloudWhenLocalPrefsDirty() {
        val cloudPrefs = mapOf("theme" to "light", "dailyGoal" to 240)
        // Local prefs dirty (localModifiedAtMs > lastSyncAtMs) -> omit cloud prefs.
        assertTrue(
            FirestoreSyncManager.effectiveCloudPrefsForMerge(
                cloudPrefs = cloudPrefs,
                localModifiedAtMs = 5_000L,
                lastSyncAtMs = 3_000L
            ).isEmpty()
        )
        // Local prefs clean (localModifiedAtMs <= lastSyncAtMs) -> allow cloud prefs.
        assertEquals(
            cloudPrefs,
            FirestoreSyncManager.effectiveCloudPrefsForMerge(
                cloudPrefs = cloudPrefs,
                localModifiedAtMs = 3_000L,
                lastSyncAtMs = 3_000L
            )
        )
    }

    // ---------- G3: Batch 4 Portrait 5-Tool Dock + Insert Flyout ----------

    @Test
    fun batch4PortraitDockHasExactFiveToolsMatchingLandscapeParity() {
        assertEquals(5, BATCH4_DOCK_TOOL_LABELS.size)
        assertEquals(listOf("Pen", "Hi", "Erase", "Lasso", "Insert"), BATCH4_DOCK_TOOL_LABELS)
        assertFalse(BATCH4_DOCK_TOOL_LABELS.contains("Shapes ▾"))
    }

    @Test
    fun batch4InsertFlyoutConsolidatesShapesGridAndAllInsertItems() {
        assertEquals(11, BATCH4_INSERT_ITEM_LABELS.size)
        assertTrue(BATCH4_INSERT_ITEM_LABELS.contains("△ Shapes ▾"))
        assertTrue(BATCH4_INSERT_ITEM_LABELS.contains("⊞ Paper / Grid"))
        assertTrue(BATCH4_INSERT_ITEM_LABELS.contains("Text block"))
        assertTrue(BATCH4_INSERT_ITEM_LABELS.contains("Image / OCR"))
    }
}
