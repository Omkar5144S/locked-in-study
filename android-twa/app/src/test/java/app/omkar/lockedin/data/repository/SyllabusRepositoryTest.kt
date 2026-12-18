package app.omkar.lockedin.data.repository

import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.ChapterAliasEntity
import app.omkar.lockedin.data.db.ChapterStatsEntity
import app.omkar.lockedin.data.db.SyllabusChapterEntity
import app.omkar.lockedin.data.db.SyllabusSubjectEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class SyllabusRepositoryTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build() }
    @After fun tearDown() = db.close()

    @Test fun completionCountsCanonicalChaptersWithAttempts() = runBlocking {
        val repo = SyllabusRepository(db.syllabusSubjectDao(), db.syllabusChapterDao(), db.syllabusTopicDao(), db.chapterAliasDao(), db.chapterStatsDao())
        repo.insertSubjects(listOf(SyllabusSubjectEntity("physics", "jee_main", "Physics", 0)))
        repo.insertChapters(listOf(SyllabusChapterEntity("kin", "physics", "Kinematics", "kin", 1f, 0), SyllabusChapterEntity("dyn", "physics", "Dynamics", "dyn", 1f, 1)))
        db.chapterAliasDao().upsertAll(listOf(ChapterAliasEntity("Physics", "Kinematics", "kin"), ChapterAliasEntity("Physics", "Dynamics", "dyn")))
        db.chapterStatsDao().upsert(ChapterStatsEntity("Physics", "Kinematics", 1, 2, 1))
        val result = repo.getCompletion("physics")
        assertEquals(2, result.totalChapters)
        assertEquals(1, result.coveredChapters)
        assertEquals(50f, result.masteryPercent)
        assertEquals(listOf("dyn"), result.uncoveredChapterIds)
    }
}
