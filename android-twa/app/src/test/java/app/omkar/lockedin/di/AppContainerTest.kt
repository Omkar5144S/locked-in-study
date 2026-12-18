package app.omkar.lockedin.di

import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class AppContainerTest {
    private fun inMemoryDb(): AppDatabase =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    @Test
    fun databaseBuildsAndAllDasAndRepositoriesAreObtainable() = runBlocking {
        val db = inMemoryDb()
        val container = AppContainer(RuntimeEnvironment.getApplication(), db)
        assertNotNull(container.database)
        assertNotNull(db.sessionEntityDao())
        assertNotNull(db.mistakeEntityDao())
        assertNotNull(db.pyqAttemptEntityDao())
        assertNotNull(db.syllabusSubjectDao())
        assertNotNull(db.syllabusChapterDao())
        assertNotNull(db.syllabusTopicDao())
        assertNotNull(db.cardEntityDao())
        assertNotNull(db.mockTestDao())
        assertNotNull(db.mockResultDao())

        assertNotNull(container.sessionRepository)
        assertNotNull(container.mistakeRepository)
        assertNotNull(container.pyqAttemptRepository)
        assertNotNull(container.syllabusRepository)
        assertNotNull(container.cardRepository)
        assertNotNull(container.mockTestRepository)
        assertNotNull(container.mockResultRepository)
        assertNotNull(container.applicationScope)

        assertEquals(0, container.sessionRepository.count())
        assertEquals(0, container.mistakeRepository.count())
        assertEquals(0, container.syllabusRepository.subjectCount())
        db.close()
    }

    @Test
    fun defaultContainerBuildsDatabaseAndExposesAllDasAndRepositories() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        app.deleteDatabase(AppDatabase.DB_NAME)
        val container = AppContainer(app)
        val db = container.database

        assertNotNull(db.sessionEntityDao())
        assertNotNull(db.mistakeEntityDao())
        assertNotNull(db.pyqAttemptEntityDao())
        assertNotNull(db.syllabusSubjectDao())
        assertNotNull(db.syllabusChapterDao())
        assertNotNull(db.syllabusTopicDao())
        assertNotNull(db.cardEntityDao())
        assertNotNull(db.mockTestDao())
        assertNotNull(db.mockResultDao())
        assertNotNull(container.sessionRepository)
        assertNotNull(container.mistakeRepository)
        assertNotNull(container.pyqAttemptRepository)
        assertNotNull(container.syllabusRepository)
        assertNotNull(container.cardRepository)
        assertNotNull(container.mockTestRepository)
        assertNotNull(container.mockResultRepository)
        assertEquals(0, container.sessionRepository.count())

        db.close()
        app.deleteDatabase(AppDatabase.DB_NAME)
        Unit
    }

    @Test
    fun repositoriesWriteThroughToRoom() = runBlocking {
        val db = inMemoryDb()
        val container = AppContainer(RuntimeEnvironment.getApplication(), db)
        container.syllabusRepository.insertSubjects(
            listOf(
                app.omkar.lockedin.data.db.SyllabusSubjectEntity(
                    id = "s1",
                    examId = "jee-main",
                    name = "Physics",
                    order = 1
                )
            )
        )
        assertEquals(1, container.syllabusRepository.subjectCount())
        assertEquals("Physics", container.syllabusRepository.getSubjects().single().name)
        db.close()
    }
}
