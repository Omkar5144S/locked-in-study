package app.omkar.lockedin.data

import android.content.Context
import android.content.SharedPreferences
import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class StorageMigratorTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var mainPrefs: SharedPreferences
    private lateinit var pyqPrefs: SharedPreferences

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
    fun emptySharedPreferencesIsNoOpAndSetsDoneFlag() = runBlocking {
        val report = StorageMigrator.migrate(context, db)

        assertFalse(report.skippedAlreadyDone)
        assertTrue(report.failedBlobs.isEmpty())
        assertEquals(0, db.sessionEntityDao().count())
        assertEquals(0, db.mistakeEntityDao().count())
        assertEquals(0, db.pyqAttemptEntityDao().count())
        assertEquals(0, db.cardEntityDao().count())
        assertTrue(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_DONE, false))
    }

    @Test
    fun validSessionBlobWritesSessionsAndMistakesPreservingBlobs() = runBlocking {
        val note1 = "[Concept] Free body diagram, normal force"
        val note2 = "[Units] Convert cm to m"
        val sessions = JSONObject()
            .put(
                "2026-12-18",
                JSONArray().put(
                    JSONObject()
                        .put("id", "s1")
                        .put("minutes", 25)
                        .put("subject", "Physics")
                        .put("mode", "Pomodoro")
                        .put("timestampMs", 1000L)
                        .put("questionsSolved", 5)
                        .put("mistakeNotes", JSONArray().put(note1).put(note2))
                )
            )
            .put(
                "2026-12-19",
                JSONArray().put(
                    JSONObject()
                        .put("id", "s2")
                        .put("minutes", 30)
                        .put("subject", "Maths")
                        .put("mode", "Deep Work")
                        .put("timestampMs", 2000L)
                        .put("questionsSolved", 2)
                )
            )
        val sessionsRaw = sessions.toString()
        mainPrefs.edit().putString(StorageMigrator.BLOB_STUDY_SESSIONS, sessionsRaw).commit()
        val resolvedKey = StudyHistoryStore.mistakeEntryKey("2026-12-18", 1000L, note2)
        mainPrefs.edit().putStringSet("resolved_mistakes_v1", setOf(resolvedKey)).commit()

        val bookmarksRaw = JSONArray().put("q1").put("q2").toString()
        pyqPrefs.edit().putString(StorageMigrator.BLOB_BOOKMARKS, bookmarksRaw).commit()

        val report = StorageMigrator.migrate(context, db)

        assertFalse(report.skippedAlreadyDone)
        assertTrue(report.failedBlobs.isEmpty())
        assertEquals(listOf(StorageMigrator.BLOB_STUDY_SESSIONS), report.migratedBlobs.filter { it == StorageMigrator.BLOB_STUDY_SESSIONS })
        assertEquals(2, report.sessionRows)
        assertEquals(2, report.mistakeRows)
        assertEquals(2, db.sessionEntityDao().count())
        assertEquals(2, db.mistakeEntityDao().count())
        assertTrue(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_DONE, false))
        assertTrue(
            mainPrefs.getBoolean(
                StorageMigrator.flagKey(StorageMigrator.BLOB_STUDY_SESSIONS),
                false
            )
        )

        val day = db.sessionEntityDao().getByDateKey("2026-12-18")
        assertEquals(1, day.size)
        assertEquals(listOf(note1, note2), day.single().mistakeNotes)
        assertEquals(5, day.single().questionsSolved)

        val mistakes = db.mistakeEntityDao().getByDateKey("2026-12-18")
        assertEquals(2, mistakes.size)
        val first = mistakes.first { it.note == note1 }
        assertEquals(MistakeErrorClass.CONCEPT.name, first.errorClass)
        assertFalse(first.isResolved)
        assertNull(first.photoPath)
        assertNull(first.audioPath)
        assertNull(first.pyqId)
        val second = mistakes.first { it.note == note2 }
        assertEquals(MistakeErrorClass.UNITS.name, second.errorClass)
        assertTrue(second.isResolved)

        // Original SharedPreferences blobs are preserved untouched.
        assertEquals(sessionsRaw, mainPrefs.getString(StorageMigrator.BLOB_STUDY_SESSIONS, null))
        assertEquals(bookmarksRaw, pyqPrefs.getString(StorageMigrator.BLOB_BOOKMARKS, null))
    }

    @Test
    fun corruptBlobIsSkippedAndPerBlobRetryFlagIsNotSet() = runBlocking {
        val corrupt = "{this is not valid json"
        mainPrefs.edit().putString(StorageMigrator.BLOB_STUDY_SESSIONS, corrupt).commit()

        val report = StorageMigrator.migrate(context, db)

        assertTrue(report.failedBlobs.contains(StorageMigrator.BLOB_STUDY_SESSIONS))
        assertEquals(0, db.sessionEntityDao().count())
        assertEquals(0, db.mistakeEntityDao().count())
        assertFalse(
            mainPrefs.getBoolean(
                StorageMigrator.flagKey(StorageMigrator.BLOB_STUDY_SESSIONS),
                false
            )
        )
        assertFalse(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_DONE, false))
        assertEquals(corrupt, mainPrefs.getString(StorageMigrator.BLOB_STUDY_SESSIONS, null))

        // Fix the blob; a later run retries it and completes the migration.
        val fixed = JSONObject().put(
            "2026-12-18",
            JSONArray().put(
                JSONObject()
                    .put("id", "s1")
                    .put("minutes", 20)
                    .put("subject", "Physics")
                    .put("mode", "Focus")
                    .put("timestampMs", 1000L)
            )
        ).toString()
        mainPrefs.edit().putString(StorageMigrator.BLOB_STUDY_SESSIONS, fixed).commit()

        val retry = StorageMigrator.migrate(context, db)
        assertTrue(retry.failedBlobs.isEmpty())
        assertEquals(1, db.sessionEntityDao().count())
        assertTrue(
            mainPrefs.getBoolean(
                StorageMigrator.flagKey(StorageMigrator.BLOB_STUDY_SESSIONS),
                true
            )
        )
        assertTrue(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_DONE, false))
    }

    @Test
    fun migrationIsIdempotent() = runBlocking {
        val raw = JSONObject().put(
            "2026-12-18",
            JSONArray().put(
                JSONObject()
                    .put("id", "s1")
                    .put("minutes", 25)
                    .put("subject", "Physics")
                    .put("mode", "Focus")
                    .put("timestampMs", 1000L)
            )
        ).toString()
        mainPrefs.edit().putString(StorageMigrator.BLOB_STUDY_SESSIONS, raw).commit()

        val first = StorageMigrator.migrate(context, db)
        assertFalse(first.skippedAlreadyDone)
        assertEquals(1, db.sessionEntityDao().count())

        val second = StorageMigrator.migrate(context, db)
        assertTrue(second.skippedAlreadyDone)
        assertEquals(1, db.sessionEntityDao().count())
        assertEquals(0, db.mistakeEntityDao().count())
    }

    @Test
    fun powerBreaksMigrateToSessionRows() = runBlocking {
        val raw = JSONObject().put(
            "2026-12-18",
            JSONArray().put(
                JSONObject()
                    .put("id", "brk_1")
                    .put("minutes", 10)
                    .put("subject", "Power Break")
                    .put("mode", "Power Break")
                    .put("timestampMs", 5000L)
            )
        ).toString()
        mainPrefs.edit().putString(StorageMigrator.BLOB_POWER_BREAKS, raw).commit()

        val report = StorageMigrator.migrate(context, db)
        assertTrue(report.failedBlobs.isEmpty())
        assertEquals(1, db.sessionEntityDao().count())
        val row = db.sessionEntityDao().getByDateKey("2026-12-18").single()
        assertEquals("brk_1", row.id)
        assertEquals("Power Break", row.mode)
        assertEquals(10, row.minutes)
        assertEquals(0, row.questionsSolved)
        assertTrue(row.mistakeNotes.isEmpty())
    }

    @Test
    fun remainingBlobsAreValidatedWithoutWritingRowsAndStayPreserved() = runBlocking {
        val checkpointsRaw = JSONObject().put(
            "2026-12-18",
            JSONArray().put(
                JSONObject()
                    .put("id", "chk1")
                    .put("subject", "Physics")
                    .put("elapsedLabel", "12:00")
                    .put("prompt", "Derive without replay")
                    .put("timestampMs", 1000L)
            )
        ).toString()
        val statsRaw = JSONObject()
            .put("q1", JSONObject().put("a", 2).put("c", 1))
            .toString()
        val bookmarksRaw = JSONArray().put("q1").put("q2").toString()
        mainPrefs.edit().putString(StorageMigrator.BLOB_LECTURE_CHECKPOINTS, checkpointsRaw).commit()
        pyqPrefs.edit()
            .putString(StorageMigrator.BLOB_STATS, statsRaw)
            .putString(StorageMigrator.BLOB_BOOKMARKS, bookmarksRaw)
            .commit()

        val report = StorageMigrator.migrate(context, db)

        assertTrue(report.failedBlobs.isEmpty())
        assertEquals(1, report.parsedEntryCounts[StorageMigrator.BLOB_LECTURE_CHECKPOINTS])
        assertEquals(1, report.parsedEntryCounts[StorageMigrator.BLOB_STATS])
        assertEquals(2, report.parsedEntryCounts[StorageMigrator.BLOB_BOOKMARKS])
        assertTrue(report.migratedBlobs.containsAll(listOf(
            StorageMigrator.BLOB_LECTURE_CHECKPOINTS,
            StorageMigrator.BLOB_STATS,
            StorageMigrator.BLOB_BOOKMARKS
        )))
        assertEquals(0, db.sessionEntityDao().count())
        assertEquals(0, db.mistakeEntityDao().count())
        assertEquals(0, db.pyqAttemptEntityDao().count())
        assertEquals(0, db.cardEntityDao().count())
        assertEquals(0, db.syllabusSubjectDao().count())
        assertEquals(0, db.mockTestDao().count())
        assertTrue(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_DONE, false))
        assertEquals(checkpointsRaw, mainPrefs.getString(StorageMigrator.BLOB_LECTURE_CHECKPOINTS, null))
        assertEquals(statsRaw, pyqPrefs.getString(StorageMigrator.BLOB_STATS, null))
        assertEquals(bookmarksRaw, pyqPrefs.getString(StorageMigrator.BLOB_BOOKMARKS, null))
    }

    @Test
    fun overRowLimitIsReportedAndNothingMigrated() = runBlocking {
        val arr = JSONArray()
        for (i in 0 until StorageMigrator.MAX_ROWS_PER_BLOB + 1) {
            arr.put(
                JSONObject()
                    .put("id", "s$i")
                    .put("minutes", 10)
                    .put("subject", "Physics")
                    .put("mode", "Focus")
                    .put("timestampMs", i.toLong())
            )
        }
        val raw = JSONObject().put("2026-12-18", arr).toString()
        mainPrefs.edit().putString(StorageMigrator.BLOB_STUDY_SESSIONS, raw).commit()

        val report = StorageMigrator.migrate(context, db)

        assertTrue(report.rowLimitExceeded.contains(StorageMigrator.BLOB_STUDY_SESSIONS))
        assertTrue(report.failedBlobs.contains(StorageMigrator.BLOB_STUDY_SESSIONS))
        assertEquals(0, db.sessionEntityDao().count())
        assertFalse(
            mainPrefs.getBoolean(
                StorageMigrator.flagKey(StorageMigrator.BLOB_STUDY_SESSIONS),
                false
            )
        )
        assertFalse(mainPrefs.getBoolean(StorageMigrator.KEY_MIGRATION_DONE, false))
        assertNotNull(mainPrefs.getString(StorageMigrator.BLOB_STUDY_SESSIONS, null))
    }
}
