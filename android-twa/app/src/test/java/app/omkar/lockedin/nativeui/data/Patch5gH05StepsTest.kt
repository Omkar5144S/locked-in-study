package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Patch 5g (v3.5.31) H-05 Step 1 unit tests:
 * Verifies ProgressSyncCoordinator skips blind LWW `applyProgressSnapshot` when
 * FirestoreSyncManager is active (preventing streak/focus-minute regression).
 */
class Patch5gH05StepsTest {

    @Test
    fun shouldApplyProgressStudySnapshotSkippedWhenFirestoreActive() {
        assertFalse(ProgressSyncCoordinator.shouldApplyProgressStudySnapshot(firestoreActive = true))
    }

    @Test
    fun shouldApplyProgressStudySnapshotAllowedWhenFirestoreInactive() {
        assertTrue(ProgressSyncCoordinator.shouldApplyProgressStudySnapshot(firestoreActive = false))
    }
}
