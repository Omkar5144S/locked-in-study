package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DedupeSyncTest {

    @Test
    fun accountSyncSkippedWhenFirestoreActiveAndHealthy() {
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = true, consecutiveFirestoreFailures = 0))
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = true, consecutiveFirestoreFailures = 1))
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = true, consecutiveFirestoreFailures = 2))
    }

    @Test
    fun accountSyncAlwaysDemotedEvenAfterConsecutiveFailures() {
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = true, consecutiveFirestoreFailures = 3))
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = true, consecutiveFirestoreFailures = 5))
    }

    @Test
    fun accountSyncAlwaysDemotedWhenFirestoreInactive() {
        assertFalse(AccountSyncManager.shouldRunFallback(firestoreActive = false, consecutiveFirestoreFailures = 0))
    }
}
