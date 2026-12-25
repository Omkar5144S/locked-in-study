package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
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
}
