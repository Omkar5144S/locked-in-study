package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.data.db.FriendRequestEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class FriendsRepositoryResultTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("lockedin_friends_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        FriendsRepository.currentUidOverride = { "me_uid" }
    }

    @After
    fun tearDown() {
        FriendsRepository.callableClientOverride = null
        FriendsRepository.currentUidOverride = null
        FriendsRepository.isOfflineOverride = null
        context.getSharedPreferences("lockedin_friends_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun stubClient(
        accept: Result<Unit> = Result.success(Unit),
        decline: Result<Unit> = Result.success(Unit),
        remove: Result<Unit> = Result.success(Unit)
    ): FriendsCallableClient = object : FriendsCallableClient {
        override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> = accept
        override suspend fun declineFriendRequest(fromUid: String): Result<Unit> = decline
        override suspend fun removeFriend(friendUid: String): Result<Unit> = remove
    }

    @Test
    fun offlineAcceptReturnsQueuedOffline() = runBlocking {
        FriendsRepository.callableClientOverride = stubClient()
        FriendsRepository.isOfflineOverride = { true }
        val req = FriendRequestEntity("u_off", "Riya", "RIY123", sentAt = 1_000L, status = "PENDING")
        assertEquals(FriendActionResult.QueuedOffline, FriendsRepository.acceptRequest(context, req))
    }

    @Test
    fun onlineAcceptReturnsCompleted() = runBlocking {
        FriendsRepository.callableClientOverride = stubClient()
        FriendsRepository.isOfflineOverride = { false }
        val req = FriendRequestEntity("u_on", "Kabir", "KAB123", sentAt = 1_000L, status = "PENDING")
        assertEquals(FriendActionResult.Completed, FriendsRepository.acceptRequest(context, req))
    }

    @Test
    fun permissionDeniedReturnsFailedWithCode() = runBlocking {
        FriendsRepository.callableClientOverride = stubClient(
            accept = Result.failure(IllegalStateException("PERMISSION_DENIED"))
        )
        FriendsRepository.isOfflineOverride = { false }
        val req = FriendRequestEntity("u_perm", "Dev", "DEV123", sentAt = 1_000L, status = "PENDING")
        val res = FriendsRepository.acceptRequest(context, req)
        assertTrue(res is FriendActionResult.Failed)
        assertEquals("PERMISSION_DENIED", (res as FriendActionResult.Failed).code)
    }

    @Test
    fun declineAndRemoveDistinguishOfflineVsOnline() = runBlocking {
        FriendsRepository.callableClientOverride = stubClient()
        FriendsRepository.isOfflineOverride = { true }
        assertEquals(FriendActionResult.QueuedOffline, FriendsRepository.declineRequest(context, "u1"))
        assertEquals(FriendActionResult.QueuedOffline, FriendsRepository.removeFriend(context, "u2"))

        FriendsRepository.isOfflineOverride = { false }
        assertEquals(FriendActionResult.Completed, FriendsRepository.declineRequest(context, "u1"))
        assertEquals(FriendActionResult.Completed, FriendsRepository.removeFriend(context, "u2"))
    }
}
