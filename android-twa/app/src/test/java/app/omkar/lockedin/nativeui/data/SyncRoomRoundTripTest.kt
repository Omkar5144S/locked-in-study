package app.omkar.lockedin.nativeui.data

import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.BookmarkEntity
import app.omkar.lockedin.data.db.CardEntity
import app.omkar.lockedin.data.db.ChapterAliasEntity
import app.omkar.lockedin.data.db.ChapterStatsEntity
import app.omkar.lockedin.data.db.DefinitionEntity
import app.omkar.lockedin.data.db.DoubtMessageEntity
import app.omkar.lockedin.data.db.DoubtThreadEntity
import app.omkar.lockedin.data.db.FormulaBankEntryEntity
import app.omkar.lockedin.data.db.LectureCheckpointEntity
import app.omkar.lockedin.data.db.LectureRecordingEntity
import app.omkar.lockedin.data.db.MistakeEntity
import app.omkar.lockedin.data.db.MockResultEntity
import app.omkar.lockedin.data.db.MockTestEntity
import app.omkar.lockedin.data.db.NotebookPageEntity
import app.omkar.lockedin.data.db.PyqAttemptEntity
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.data.db.SessionTemplateEntity
import app.omkar.lockedin.data.db.StudentContextEntity
import app.omkar.lockedin.data.db.SyllabusChapterEntity
import app.omkar.lockedin.data.db.SyllabusSubjectEntity
import app.omkar.lockedin.data.db.SyllabusTopicEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream

@RunWith(RobolectricTestRunner::class)
class SyncRoomRoundTripTest {

    private lateinit var sourceDb: AppDatabase
    private lateinit var targetDb: AppDatabase
    private lateinit var sourceDir: File
    private lateinit var targetDir: File

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        sourceDb = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        targetDb = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        sourceDir = Files.createTempDirectory("sync-src").toFile()
        targetDir = Files.createTempDirectory("sync-dst").toFile()
    }

    @After
    fun tearDown() {
        sourceDb.close()
        targetDb.close()
        sourceDir.deleteRecursively()
        targetDir.deleteRecursively()
    }

    @Test
    fun exportsAndRestoresAllRoomTablesAndGzipDecks() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val now = 1_700_000_000_000L

        sourceDb.sessionEntityDao().insert(
            SessionEntity("s1", "2026-12-20", 45, "Physics", "Pomodoro", now, 12, listOf("unit error"))
        )
        sourceDb.mistakeEntityDao().insert(
            MistakeEntity("m1", "2026-12-20", "Chemistry", "Forgot sign", now, false, "Sign", null, null, "q1")
        )
        sourceDb.pyqAttemptEntityDao().insert(
            PyqAttemptEntity("a1", "q1", "Physics", "Kinematics", true, 30_000L, now, null, "pyq")
        )
        sourceDb.chapterStatsDao().upsert(
            ChapterStatsEntity("Physics", "Kinematics", 3, 4, now)
        )
        sourceDb.chapterAliasDao().upsertAll(
            listOf(ChapterAliasEntity("Physics", "kinematics", "phy-kin"))
        )
        sourceDb.syllabusSubjectDao().insertAll(
            listOf(SyllabusSubjectEntity("sub-phy", "jee_main", "Physics", 1))
        )
        sourceDb.syllabusChapterDao().insertAll(
            listOf(SyllabusChapterEntity("phy-kin", "sub-phy", "Kinematics", "kinematics", 2.5f, 1))
        )
        sourceDb.syllabusTopicDao().insertAll(
            listOf(SyllabusTopicEntity("top-1", "phy-kin", "Projectile Motion", 1))
        )
        sourceDb.cardEntityDao().insert(
            CardEntity("c1", "pyq", "q1", "F=?", "ma", 2.5f, 1, 1, now + 86_400_000L, 0, 1.0f, 0.5f, now, now)
        )
        sourceDb.formulaBankDao().insertIgnore(
            FormulaBankEntryEntity("f1", "Physics", "Kinematics", "v = u + at", "src1", now)
        )
        sourceDb.mockTestDao().insert(
            MockTestEntity("mt1", "Full Mock 1", "JEE Main", 180, listOf("q1", "q2"), now, now + 60000L)
        )
        sourceDb.mockResultDao().insert(
            MockResultEntity("mr1", "mt1", 120, 300, "{}", listOf("q2"), "{}")
        )
        sourceDb.studentContextDao().upsert(
            StudentContextEntity("singleton", "{\"weak\":\"Optics\"}", now)
        )
        sourceDb.sessionTemplateDao().upsert(
            SessionTemplateEntity("st1", "Deep Work", "Maths", 50, 10, 2, now)
        )
        sourceDb.bookmarkDao().upsertAll(
            listOf(BookmarkEntity("q1", now))
        )
        sourceDb.lectureCheckpointDao().upsertAll(
            listOf(LectureCheckpointEntity("lc1", "2026-12-20", "Physics", "Key derivation", now))
        )
        sourceDb.doubtThreadDao().upsertThread(
            DoubtThreadEntity("dt1", "Physics", "Kinematics", "Range max", now, now + 1000L)
        )
        sourceDb.doubtThreadDao().insertMessage(
            DoubtMessageEntity("dm1", "dt1", "user", "Why 45 deg?", now + 1000L)
        )
        sourceDb.notebookPageDao().upsert(
            NotebookPageEntity("np1", "Maths", "Calculus", "d/dx sin x = cos x", now, "note1")
        )
        sourceDb.definitionBankDao().upsert(
            DefinitionEntity("def1", "Inertia", "Resistance to motion change", "Physics", "NLM", "manual", null, now)
        )
        sourceDb.lectureRecordingDao().upsert(
            LectureRecordingEntity("lr1", "Chemistry", "Thermo", "/tmp/a.m4a", 12_000L, "First law", now)
        )

        val deckDir = File(sourceDir, "revision-decks").apply { mkdirs() }
        val gzBytes = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { it.write("{\"deckId\":\"mistakes\",\"cards\":[]}".toByteArray()) }
            bos.toByteArray()
        }
        File(deckDir, "mistakes.json.gz").writeBytes(gzBytes)

        val exportedData = SyncRoomBridge.exportAll(app, sourceDb, sourceDir, now)
        val rawJson = SyncSerializer.serialize(
            SyncPayload(
                version = SyncSerializer.SCHEMA_VERSION,
                exportedAtMs = now,
                updatedAtMs = now,
                data = exportedData,
                prefs = mapOf("streakDays" to 7, FocusGoalLogic.PREFS_KEY_MINUTES to 900)
            )
        )
        val restoredPayload = SyncSerializer.deserialize(rawJson)
        SyncRoomBridge.applyAll(app, restoredPayload, replace = true, db = targetDb, filesDir = targetDir)

        assertEquals(1, targetDb.sessionEntityDao().count())
        assertEquals(1, targetDb.mistakeEntityDao().count())
        assertEquals(1, targetDb.pyqAttemptEntityDao().count())
        assertEquals(1, targetDb.chapterStatsDao().count())
        assertEquals(1, targetDb.chapterAliasDao().getAll().size)
        assertEquals(1, targetDb.syllabusSubjectDao().count())
        assertEquals(1, targetDb.syllabusChapterDao().count())
        assertEquals(1, targetDb.syllabusTopicDao().count())
        assertEquals(1, targetDb.cardEntityDao().count())
        assertEquals(1, targetDb.formulaBankDao().count())
        assertEquals(1, targetDb.mockTestDao().count())
        assertEquals(1, targetDb.mockResultDao().count())
        assertNotNull(targetDb.studentContextDao().get())
        assertEquals(1, targetDb.sessionTemplateDao().count())
        assertEquals(1, targetDb.bookmarkDao().count())
        assertEquals(1, targetDb.lectureCheckpointDao().count())
        assertEquals(1, targetDb.doubtThreadDao().listThreads().size)
        assertEquals(1, targetDb.doubtThreadDao().listAllMessages().size)
        assertEquals(1, targetDb.notebookPageDao().listAll().size)
        assertEquals(1, targetDb.definitionBankDao().listAll().size)
        assertEquals(1, targetDb.lectureRecordingDao().listAll().size)

        val restoredDeck = File(targetDir, "revision-decks/mistakes.json.gz")
        assertTrue(restoredDeck.exists())
        assertTrue(restoredDeck.readBytes().contentEquals(gzBytes))
    }
}
