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
class FriendsOfflineQueueTest {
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

    @Test
    fun offlineAcceptEnqueuesThenReconnectFlushesCallableOnce() = runBlocking {
        var callCount = 0
        val calledWith = mutableListOf<String>()
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> {
                callCount++
                calledWith.add(fromUid)
                return Result.success(Unit)
            }

            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)

            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }

        // Offline: should enqueue without firing callable
        FriendsRepository.isOfflineOverride = { true }
        val req = FriendRequestEntity("friend_off", "Dev", "DEV123", sentAt = 5_000L, status = "PENDING")
        val enqueueResult = FriendsRepository.acceptRequest(context, req)
        assertEquals(FriendActionResult.QueuedOffline, enqueueResult)
        assertEquals(0, callCount)
        assertTrue(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_ACCEPT_REQUEST, "friend_off"))

        // Reconnect: flushOfflineQueue fires callable once and clears queue
        FriendsRepository.isOfflineOverride = { false }
        val flushed = FriendsRepository.flushOfflineQueue(context)
        assertEquals(1, flushed)
        assertEquals(1, callCount)
        assertEquals(listOf("friend_off"), calledWith)
        assertFalse(FriendsRepository.hasPendingOp(context, FriendsLogic.OP_ACCEPT_REQUEST, "friend_off"))
        assertEquals(0, FriendsRepository.getPendingCount(context))
    }
}
