package app.omkar.lockedin.data

import android.content.Context
import android.content.SharedPreferences
import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.nativeui.data.PyqQuestion
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
class StorageMigratorV2Test {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var mainPrefs: SharedPreferences
    private lateinit var pyqPrefs: SharedPreferences

    private val questions = listOf(
        PyqQuestion(
            id = "q1",
            subject = "Physics",
            chapter = "Kinematics",
            exam = "JEE Main",
            difficulty = "medium",
            q = "Q1",
            opts = listOf("A", "B", "C", "D"),
            ans = 0,
            solution = "S",
            trap = "T",
            tags = listOf("tag"),
            source = "original"
        ),
        PyqQuestion(
            id = "q2",
            subject = "Physics",
            chapter = "Kinematics",
            exam = "JEE Main",
            difficulty = "medium",
            q = "Q2",
            opts = listOf("A", "B", "C", "D"),
            ans = 0,
            solution = "S",
            trap = "T",
            tags = listOf("tag"),
            source = "original"
        ),
        PyqQuestion(
            id = "q3",
            subject = "Maths",
            chapter = "Integration",
            exam = "JEE Main",
            difficulty = "medium",
            q = "Q3",
            opts = listOf("A", "B", "C", "D"),
            ans = 0,
            solution = "S",
            trap = "T",
            tags = listOf("tag"),
            source = "original"
        )
    )

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        mainPrefs = context.getSharedPreferences(StorageMigrator.PREFS_MAIN, Context.MODE_PRIVATE)
        pyqPrefs = context.getSharedPreferences(StorageMigrator.PREFS_PYQ, Context.MODE_PRIVATE)
        mainPrefs.edit().clear().commit()
        pyqPrefs.edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        mainPrefs.edit().clear().commit()
        pyqPrefs.edit().clear().commit()
    }

    @Test
    fun seedsChapterStatsFromStatsJsonJoinedWithBank() = runBlocking {
        val raw = JSONObject()
            .put("q1", JSONObject().put("a", 3).put("c", 2))
            .put("q2", JSONObject().put("a", 2).put("c", 2))
            .put("q3", JSONObject().put("a", 4).put("c", 1))
            .put("unknown-id", JSONObject().put("a", 9).put("c", 9))
            .toString()
        pyqPrefs.edit().putString(StorageMigrator.BLOB_STATS, raw).commit()

        val report = StorageMigrator.migrateV2(context, db, questions)

        assertEquals(2, report.rows)
        assertEquals(1, report.skippedQuestionIds)
        assertFalse(report.skippedAlreadyDone)
        val dao = db.chapterStatsDao()
        val kinematics = dao.get("Physics", "Kinematics")!!
        assertEquals(5, kinematics.totalCount)
        assertEquals(4, kinematics.correctCount)
        val integration = dao.get("Maths", "Integration")!!
        assertEquals(4, integration.totalCount)
        assertEquals(1, integration.correctCount)
        // Legacy blob preserved.
        assertEquals(raw, pyqPrefs.getString(StorageMigrator.BLOB_STATS, null))
        assertTrue(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_V2_DONE, false))
        assertTrue(mainPrefs.getBoolean(StorageMigrator.v2FlagKey(StorageMigrator.BLOB_V2_STATS), false))
    }

    @Test
    fun secondRunIsIdempotentAndSkips() = runBlocking {
        val raw = JSONObject()
            .put("q1", JSONObject().put("a", 1).put("c", 1))
            .toString()
        pyqPrefs.edit().putString(StorageMigrator.BLOB_STATS, raw).commit()

        val first = StorageMigrator.migrateV2(context, db, questions)
        assertEquals(1, first.rows)
        val second = StorageMigrator.migrateV2(context, db, questions)

        assertTrue(second.skippedAlreadyDone)
        assertEquals(0, second.rows)
        assertEquals(1, db.chapterStatsDao().count())
        assertEquals(1, db.chapterStatsDao().get("Physics", "Kinematics")?.totalCount)
    }

    @Test
    fun corruptStatsJsonIsSafeAndRetriedLater() = runBlocking {
        pyqPrefs.edit().putString(StorageMigrator.BLOB_STATS, "{not valid json").commit()

        val report = StorageMigrator.migrateV2(context, db, questions)

        assertEquals(0, report.rows)
        assertFalse(report.skippedAlreadyDone)
        assertEquals(0, db.chapterStatsDao().count())
        assertFalse(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_V2_DONE, false))
        assertFalse(mainPrefs.getBoolean(StorageMigrator.v2FlagKey(StorageMigrator.BLOB_V2_STATS), false))
    }

    @Test
    fun emptyOrMissingStatsIsSafeAndSetsFlags() = runBlocking {
        val report = StorageMigrator.migrateV2(context, db, questions)

        assertEquals(0, report.rows)
        assertFalse(report.skippedAlreadyDone)
        assertEquals(0, db.chapterStatsDao().count())
        assertTrue(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_V2_DONE, false))
        assertNull(db.chapterStatsDao().get("Physics", "Kinematics"))

        // Zeros/missing 'a' produce no rows.
        pyqPrefs.edit().putString(
            StorageMigrator.BLOB_STATS,
            JSONObject().put("q1", JSONObject().put("a", 0).put("c", 0)).toString()
        ).commit()
        mainPrefs.edit()
            .remove(StorageMigrator.KEY_MIGRATION_V2_DONE)
            .remove(StorageMigrator.v2FlagKey(StorageMigrator.BLOB_V2_STATS))
            .commit()
        val zeroReport = StorageMigrator.migrateV2(context, db, questions)
        assertEquals(0, zeroReport.rows)
        assertEquals(0, db.chapterStatsDao().count())
        assertTrue(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_V2_DONE, false))
    }

    @Test
    fun existingMigrationV1DoneFlagDoesNotBlockV2() = runBlocking {
        // Simulate a device that already completed Phase 1 migration before this release.
        mainPrefs.edit()
            .putBoolean(StorageMigrator.KEY_MIGRATION_DONE, true)
            .commit()
        val raw = JSONObject()
            .put("q1", JSONObject().put("a", 2).put("c", 1))
            .toString()
        pyqPrefs.edit().putString(StorageMigrator.BLOB_STATS, raw).commit()

        val report = StorageMigrator.migrate(context, db, questions)

        assertTrue(report.skippedAlreadyDone)
        assertEquals(1, report.chapterStatsRows)
        assertFalse(report.skippedAlreadyDoneV2)
        assertEquals(1, db.chapterStatsDao().get("Physics", "Kinematics")?.totalCount)
        assertEquals(1, db.chapterStatsDao().get("Physics", "Kinematics")?.correctCount)
        // SP blob untouched.
        assertEquals(raw, pyqPrefs.getString(StorageMigrator.BLOB_STATS, null))
    }
}
