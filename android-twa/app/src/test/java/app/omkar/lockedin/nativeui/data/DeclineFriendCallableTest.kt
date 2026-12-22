package app.omkar.lockedin.nativeui.data

import android.content.Context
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
class DeclineFriendCallableTest {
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
    fun declineSuccessCallsCallableAndClearsQueue() = runBlocking {
        var declinedFrom: String? = null
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)
            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> {
                declinedFrom = fromUid
                return Result.success(Unit)
            }
            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }
        val res = FriendsRepository.declineRequest(context, "req_1")
        assertEquals(FriendActionResult.Completed, res)
        assertEquals("req_1", declinedFrom)
        assertFalse(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_DECLINE_REQUEST, "req_1"))
    }

    @Test
    fun declineTransientFailureKeepsQueuedAndPending() = runBlocking {
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)
            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> =
                Result.failure(RuntimeException("timeout"))
            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }
        val res = FriendsRepository.declineRequest(context, "req_2")
        assertTrue(res is FriendActionResult.Failed)
        assertTrue(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_DECLINE_REQUEST, "req_2"))
    }

    @Test
    fun declinePermissionDeniedReturnsErrorWithoutQueueing() = runBlocking {
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)
            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> =
                Result.failure(IllegalStateException("PERMISSION_DENIED: auth required"))
            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }
        val res = FriendsRepository.declineRequest(context, "req_3")
        assertTrue(res is FriendActionResult.Failed)
        assertTrue(FriendsRepository.isPermissionOrAuthError((res as FriendActionResult.Failed).cause))
        assertFalse(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_DECLINE_REQUEST, "req_3"))
    }

    @Test
    fun offlineDeclineThenReconnectFlushesCallableOnce() = runBlocking {
        var calls = 0
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)
            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> {
                calls++
                return Result.success(Unit)
            }
            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }
        FriendsRepository.isOfflineOverride = { true }
        assertEquals(FriendActionResult.QueuedOffline, FriendsRepository.declineRequest(context, "req_off"))
        assertEquals(0, calls)
        assertTrue(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_DECLINE_REQUEST, "req_off"))

        FriendsRepository.isOfflineOverride = { false }
        assertEquals(1, FriendsRepository.flushOfflineQueue(context))
        assertEquals(1, calls)
        assertFalse(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_DECLINE_REQUEST, "req_off"))
    }
}
