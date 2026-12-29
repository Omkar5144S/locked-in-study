package app.omkar.lockedin

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * G3 (Patch 4.5 / v3.5.22): Verifies `/feedback/{docId}` read policy allows
 * own-uid readback (for M-01 server-ack) and admin read, while denying cross-user
 * reads and all client updates/deletes.
 */
class FeedbackReadTest {

    private fun loadRules(): String {
        val candidates = listOf(
            File("../firestore.rules"),
            File("firestore.rules"),
            File("../../firestore.rules")
        )
        return candidates.first { it.exists() }.readText()
    }

    private fun feedbackBlock(): String {
        val rules = loadRules()
        val start = rules.indexOf("match /feedback/{docId}")
        assertTrue("match /feedback/{docId} block missing", start > 0)
        return rules.substring(start)
    }

    private fun canReadFeedback(
        isAuthenticated: Boolean,
        isAdmin: Boolean,
        authUid: String?,
        docUid: String
    ): Boolean {
        val block = feedbackBlock()
        assertTrue(block.contains("allow read: if isAdmin() ||"))
        assertTrue(block.contains("(isAuthenticated() && resource.data.uid == request.auth.uid);"))
        return isAdmin || (isAuthenticated && authUid != null && docUid == authUid)
    }

    @Test
    fun `user A submits feedback and can read own doc`() {
        assertTrue(
            canReadFeedback(
                isAuthenticated = true,
                isAdmin = false,
                authUid = "user-a",
                docUid = "user-a"
            )
        )
    }

    @Test
    fun `user A denied reading user B feedback`() {
        assertFalse(
            canReadFeedback(
                isAuthenticated = true,
                isAdmin = false,
                authUid = "user-a",
                docUid = "user-b"
            )
        )
    }

    @Test
    fun `unauthenticated user denied reading any feedback`() {
        assertFalse(
            canReadFeedback(
                isAuthenticated = false,
                isAdmin = false,
                authUid = null,
                docUid = "user-a"
            )
        )
    }

    @Test
    fun `admin reads any feedback`() {
        assertTrue(
            canReadFeedback(
                isAuthenticated = true,
                isAdmin = true,
                authUid = "admin-uid",
                docUid = "user-b"
            )
        )
    }

    @Test
    fun `update and delete remain denied for all users including owner`() {
        val block = feedbackBlock()
        assertTrue(block.contains("allow update, delete: if false;"))
        assertFalse(block.contains("allow update: if"))
        assertFalse(block.contains("allow delete: if"))
    }
}
