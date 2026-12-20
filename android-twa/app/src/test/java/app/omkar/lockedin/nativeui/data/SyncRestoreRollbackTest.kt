package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit
import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.PeerPodEntity
import app.omkar.lockedin.data.db.PodCheckInEntity
import app.omkar.lockedin.data.db.PodMembershipEntity
import app.omkar.lockedin.data.db.SessionEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
class SyncRestoreRollbackTest {

    private lateinit var db: AppDatabase
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        tempDir = Files.createTempDirectory("sync-rollback").toFile()
    }

    @After
    fun tearDown() {
        db.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun applyAllRollsBackCompletelyOnMidTransactionFailure() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        db.sessionEntityDao().insert(
            SessionEntity("existing-1", "2026-12-20", 60, "Physics", "Deep", 1000L, 10, emptyList())
        )

        val failed = runCatching {
            SyncRoomBridge.applyAll(
                context = app,
                payload = SyncPayload(updatedAtMs = 2000L, data = emptyMap()),
                replace = true,
                db = db,
                filesDir = tempDir,
                afterClearHook = { error("Simulated mid-apply crash") }
            )
        }

        assertTrue(failed.isFailure)
        val remaining = db.sessionEntityDao().getAll()
        assertEquals(1, remaining.size)
        assertEquals("existing-1", remaining.first().id)
    }

    @Test
    fun focusGoalsAndPeerPodsRoundTrip() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences(SyncRepository.PREFS_FOCUS, Context.MODE_PRIVATE)
        prefs.edit {
            putInt(FocusGoalLogic.PREFS_KEY_MINUTES, 1800)
            putString(FocusGoalLogic.PREFS_KEY_MODE, FocusGoalLogic.MODE_ADAPTIVE)
        }
        db.peerPodDao().upsertPod(PeerPodEntity("p1", "JEE Squad", "ABC123", "u1", 1000L, true))
        db.peerPodDao().upsertMembership(PodMembershipEntity("p1", "u1", "Omkar", 1000L, 7, 300))
        db.peerPodDao().upsertCheckIn(PodCheckInEntity("c1", "p1", "u1", "2026-12-20", 45, 20, 1000L))

        val exported = SyncRoomBridge.exportAll(app, db = db, filesDir = tempDir, fallbackUpdatedAtMs = 2000L)
        assertTrue(exported.containsKey("focus_goals"))
        assertEquals(1, exported["peer_pods"]?.size)
        assertEquals(1, exported["pod_memberships"]?.size)
        assertEquals(1, exported["pod_checkins"]?.size)

        val dstDb = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            prefs.edit { putInt(FocusGoalLogic.PREFS_KEY_MINUTES, 600) }
            SyncRoomBridge.applyAll(app, SyncPayload(updatedAtMs = 2000L, data = exported), replace = true, db = dstDb, filesDir = tempDir)
            assertEquals(1800, prefs.getInt(FocusGoalLogic.PREFS_KEY_MINUTES, 0))
            assertEquals(1, dstDb.peerPodDao().listAllPods().size)
            assertEquals(1, dstDb.peerPodDao().listAllMemberships().size)
            assertEquals(1, dstDb.peerPodDao().listAllCheckIns().size)
        } finally {
            dstDb.close()
        }
    }

    @Test
    fun replaceModeClearsOmittedBuckets() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        db.sessionEntityDao().insert(
            SessionEntity("stale-1", "2026-12-20", 25, "Maths", "Focus", 500L, 5, emptyList())
        )
        // Cloud payload intentionally omits "sessions" bucket.
        SyncRoomBridge.applyAll(
            context = app,
            payload = SyncPayload(updatedAtMs = 2000L, data = emptyMap()),
            replace = true,
            db = db,
            filesDir = tempDir
        )
        assertEquals(0, db.sessionEntityDao().getAll().size)
    }
}
