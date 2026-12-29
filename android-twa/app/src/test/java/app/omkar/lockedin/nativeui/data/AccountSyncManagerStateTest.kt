package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountSyncManagerStateTest {

    @Test
    fun signedInWithEmailReturnsWaitingToSync() {
        assertEquals(
            "Waiting to sync",
            AccountSyncManager.resolveStatusMessage(
                hasUser = true,
                isAnonymous = false,
                email = "student@example.com"
            )
        )
    }

    @Test
    fun noUserReturnsNotSignedIn() {
        assertEquals(
            "Not signed in",
            AccountSyncManager.resolveStatusMessage(
                hasUser = false,
                isAnonymous = false,
                email = null
            )
        )
    }

    @Test
    fun anonymousUserReturnsGuestMode() {
        assertEquals(
            "Guest mode · local only",
            AccountSyncManager.resolveStatusMessage(
                hasUser = true,
                isAnonymous = true,
                email = null
            )
        )
    }

    @Test
    fun nonAnonymousWithoutEmailReturnsNotSignedIn() {
        assertEquals(
            "Not signed in",
            AccountSyncManager.resolveStatusMessage(
                hasUser = true,
                isAnonymous = false,
                email = "   "
            )
        )
    }

    @Test
    fun shouldIncludePrefInSnapshotEnforcesCanonicalSyncableFilter() {
        val studyFile = StudyHistoryStore.PREFS_NAME
        val focusFile = "lockedin_native_focus"

        // H-05 Step 2: secrets & device-local keys rejected regardless of prefs file.
        assertFalse(AccountSyncManager.shouldIncludePrefInSnapshot(focusFile, "ai_key_gemini"))
        assertFalse(AccountSyncManager.shouldIncludePrefInSnapshot(studyFile, "ai_key_openai"))
        assertFalse(AccountSyncManager.shouldIncludePrefInSnapshot(focusFile, "ai_provider_selected"))
        assertFalse(AccountSyncManager.shouldIncludePrefInSnapshot(focusFile, "theme"))
        assertFalse(AccountSyncManager.shouldIncludePrefInSnapshot(focusFile, "haptics"))
        assertFalse(AccountSyncManager.shouldIncludePrefInSnapshot(focusFile, "sound_effects"))

        // Study-owned and device-local keys remain excluded.
        assertFalse(AccountSyncManager.shouldIncludePrefInSnapshot(studyFile, StudyHistoryStore.KEY_SESSIONS_JSON))
        assertFalse(AccountSyncManager.shouldIncludePrefInSnapshot(studyFile, StudyHistoryStore.KEY_STREAK_DAYS))

        // Canonical syncable keys remain allowed.
        assertTrue(AccountSyncManager.shouldIncludePrefInSnapshot(focusFile, "exam_label"))
        assertTrue(AccountSyncManager.shouldIncludePrefInSnapshot(focusFile, "daily_reminder_morning"))
        assertTrue(AccountSyncManager.shouldIncludePrefInSnapshot(focusFile, "streakDays"))
    }
}
