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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class FriendsOfflineQueueAutoSyncOffTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("lockedin_friends_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(FirestoreSyncManager.PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(FirestoreSyncManager.KEY_AUTO_SYNC, false)
            .commit()
        FriendsRepository.currentUidOverride = { "me_uid" }
        AutoSyncTrigger.resetForTest()
    }

    @After
    fun tearDown() {
        FriendsRepository.callableClientOverride = null
        FriendsRepository.currentUidOverride = null
        FriendsRepository.isOfflineOverride = null
        context.getSharedPreferences("lockedin_friends_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        AutoSyncTrigger.resetForTest()
    }

    @Test
    fun onAvailableFlushesPendingFriendsQueueEvenWhenAutoSyncDisabled() = runBlocking {
        val latch = CountDownLatch(1)
        val calls = AtomicInteger(0)
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> {
                calls.incrementAndGet()
                latch.countDown()
                return Result.success(Unit)
            }
            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)
            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }

        // Seed 1 pending accept while offline
        FriendsRepository.isOfflineOverride = { true }
        val req = FriendRequestEntity("queued_uid", "Meera", "MEE123", sentAt = 1_000L, status = "PENDING")
        assertEquals(FriendActionResult.QueuedOffline, FriendsRepository.acceptRequest(context, req))
        assertFalse(FriendsRepository.isFriendsQueueEmpty(context))

        // Auto-sync is OFF; reconnect should still flush friends queue directly
        assertFalse(FirestoreSyncManager.isAutoSyncEnabled(context))
        FriendsRepository.isOfflineOverride = { false }
        AutoSyncTrigger.onNetworkAvailable(context)

        assertTrue("Expected pending friends queue to flush", latch.await(5, TimeUnit.SECONDS))
        // Allow queue persistence to finish right after callable returns
        var waited = 0
        while (!FriendsRepository.isFriendsQueueEmpty(context) && waited < 40) {
            Thread.sleep(25)
            waited++
        }
        assertEquals(1, calls.get())
        assertTrue(FriendsRepository.isFriendsQueueEmpty(context))
    }

    @Test
    fun rapidColdStartAuthReadyCallbacksFlushFriendsQueueOnce() = runBlocking {
        val latch = CountDownLatch(1)
        val calls = AtomicInteger(0)
        FriendsRepository.callableClientOverride = object : FriendsCallableClient {
            override suspend fun acceptFriendRequest(fromUid: String): Result<Unit> {
                calls.incrementAndGet()
                latch.countDown()
                return Result.success(Unit)
            }
            override suspend fun declineFriendRequest(fromUid: String): Result<Unit> = Result.success(Unit)
            override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
        }

        FriendsRepository.isOfflineOverride = { true }
        val req = FriendRequestEntity("cold_uid", "Aarav", "AAR123", sentAt = 2_000L, status = "PENDING")
        assertEquals(FriendActionResult.QueuedOffline, FriendsRepository.acceptRequest(context, req))

        assertFalse(FirestoreSyncManager.isAutoSyncEnabled(context))
        FriendsRepository.isOfflineOverride = { false }
        AutoSyncTrigger.onColdStartAuthReady(context, "me_uid")
        AutoSyncTrigger.onColdStartAuthReady(context, "me_uid")

        assertTrue("Expected cold-start flush", latch.await(5, TimeUnit.SECONDS))
        var waited = 0
        while (!FriendsRepository.isFriendsQueueEmpty(context) && waited < 40) {
            Thread.sleep(25)
            waited++
        }
        assertEquals(1, calls.get())
    }
}
