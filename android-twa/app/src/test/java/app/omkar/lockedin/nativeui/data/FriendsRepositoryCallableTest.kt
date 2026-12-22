package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.data.db.FriendRequestEntity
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
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class FriendsRepositoryCallableTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("lockedin_friends_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        FriendsRepository.currentUidOverride = { "me_uid" }
        FriendsRepository.isOfflineOverride = { false }
    }

    @After
    fun tearDown() {
        FriendsRepository.callableClientOverride = null
        FriendsRepository.currentUidOverride = null
        FriendsRepository.isOfflineOverride = null
        context.getSharedPreferences("lockedin_friends_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun acceptSuccessClearsPendingQueue() = runBlocking {
        var acceptedFrom: String? = null
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> {
                acceptedFrom = fromUid
                return Result.success(Unit)
            }

            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)

            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }
        val req = FriendRequestEntity("friend_1", "Riya", "RIY123", sentAt = 1_000L, status = "PENDING")
        val res = FriendsRepository.acceptRequest(context, req)
        assertEquals(FriendActionResult.Completed, res)
        assertEquals("friend_1", acceptedFrom)
        assertFalse(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_ACCEPT_REQUEST, "friend_1"))
    }

    @Test
    fun acceptTransientFailureKeepsQueuedAndPending() = runBlocking {
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> =
                Result.failure(RuntimeException("network timeout"))

            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)

            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }
        val req = FriendRequestEntity("friend_2", "Kabir", "KAB123", sentAt = 2_000L, status = "PENDING")
        val res = FriendsRepository.acceptRequest(context, req)
        assertTrue(res is FriendActionResult.Failed)
        assertTrue(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_ACCEPT_REQUEST, "friend_2"))
    }

    @Test
    fun acceptPermissionDeniedReturnsErrorWithoutQueueing() = runBlocking {
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> =
                Result.failure(IllegalStateException("PERMISSION_DENIED: auth required"))

            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)

            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }
        val req = FriendRequestEntity("friend_3", "Ananya", "ANA123", sentAt = 3_000L, status = "PENDING")
        val res = FriendsRepository.acceptRequest(context, req)
        assertTrue(res is FriendActionResult.Failed)
        assertTrue(FriendsRepository.isPermissionOrAuthError((res as FriendActionResult.Failed).cause))
        assertFalse(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_ACCEPT_REQUEST, "friend_3"))
    }

    @Test
    fun removeFailureKeepsQueuedAndPending() = runBlocking {
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)
            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)
            override suspend fun removeFriend(friendUid: String): Result<Unit> =
                Result.failure(RuntimeException("service unavailable"))
        }
        val res = FriendsRepository.removeFriend(context, "friend_4")
        assertTrue(res is FriendActionResult.Failed)
        assertTrue(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_REMOVE_FRIEND, "friend_4"))
    }
}
