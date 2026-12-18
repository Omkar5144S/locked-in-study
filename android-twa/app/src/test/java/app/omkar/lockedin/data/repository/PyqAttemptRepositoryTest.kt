package app.omkar.lockedin.data.repository

import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class PyqAttemptRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: PyqAttemptRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PyqAttemptRepository(db.pyqAttemptEntityDao(), db.chapterStatsDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun recordAttemptWritesAttemptRowAndIncrementsChapterStats() = runBlocking {
        repo.recordAttempt(
            questionId = "q1",
            subject = "Physics",
            chapter = "Kinematics",
            correct = true,
            timeMs = 12_000L,
            timestampMs = 5_000L,
            errorClass = null,
            sourceScreen = "PracticeMode"
        )
        repo.recordAttempt(
            questionId = "q1",
            subject = "Physics",
            chapter = "Kinematics",
            correct = false,
            timeMs = 20_000L,
            timestampMs = 6_000L,
            errorClass = "CONCEPT",
            sourceScreen = "PracticeMode"
        )

        // DAO returns attempts newest-first (ORDER BY timestampMs DESC).
        val rows = repo.getByQuestionId("q1")
        assertEquals(2, rows.size)
        assertEquals(listOf(false, true), rows.map { it.correct })
        assertEquals(20_000L, rows.first().timeMs)
        assertEquals(12_000L, rows.last().timeMs)
        assertEquals("CONCEPT", rows.first().errorClass)
        assertNull(rows.last().errorClass)
        assertEquals("PracticeMode", rows.first().sourceScreen)

        val stat = repo.getChapterStats().single()
        assertEquals("Physics", stat.subject)
        assertEquals("Kinematics", stat.chapter)
        assertEquals(2, stat.totalCount)
        assertEquals(1, stat.correctCount)
        assertEquals(6_000L, stat.lastUpdatedMs)
    }

    @Test
    fun getChapterAccuracyAggregatesCorrectly() = runBlocking {
        repo.recordAttempt("q1", "Physics", "Kinematics", true, 100L, 1L, null, "PracticeMode")
        repo.recordAttempt("q2", "Physics", "Kinematics", false, 100L, 2L, "CONCEPT", "PracticeMode")
        repo.recordAttempt("q3", "Maths", "Integration", true, 100L, 3L, null, "PracticeMode")
        repo.recordAttempt("q3", "Maths", "Integration", true, 100L, 4L, null, "PracticeMode")

        val accuracies = repo.getChapterAccuracy()
        assertEquals(2, accuracies.size)
        // Sorted lowest accuracy first: Kinematics 50%, Integration 100%.
        assertEquals("Kinematics", accuracies[0].chapter)
        assertEquals(50, accuracies[0].accuracyPercent)
        assertEquals(2, accuracies[0].attempted)
        assertEquals(1, accuracies[0].correct)
        assertEquals("Integration", accuracies[1].chapter)
        assertEquals(100, accuracies[1].accuracyPercent)
    }

    @Test
    fun getWeakestChaptersSortsLowestFirstAndAppliesLimit() = runBlocking {
        repo.recordAttempt("q1", "Physics", "Electrostatics", true, 100L, 1L, null, "PracticeMode")
        repo.recordAttempt("q1", "Physics", "Electrostatics", true, 100L, 2L, null, "PracticeMode")
        repo.recordAttempt("q1", "Physics", "Electrostatics", true, 100L, 3L, null, "PracticeMode") // 100%
        repo.recordAttempt("q2", "Chemistry", "Kinetics", true, 100L, 4L, null, "PracticeMode")
        repo.recordAttempt("q2", "Chemistry", "Kinetics", false, 100L, 5L, null, "PracticeMode") // 50%
        repo.recordAttempt("q3", "Maths", "Integration", false, 100L, 6L, null, "PracticeMode") // 0%

        val weakest = repo.getWeakestChapters(limit = 2)
        assertEquals(2, weakest.size)
        assertEquals(listOf("Integration", "Kinetics"), weakest.map { it.chapter })
        assertEquals(0, weakest[0].accuracyPercent)
        assertEquals(50, weakest[1].accuracyPercent)
    }

    @Test
    fun emptyRepositoryReturnsEmptyAccuracyAndWeakest() = runBlocking {
        assertTrue(repo.getChapterStats().isEmpty())
        assertTrue(repo.getChapterAccuracy().isEmpty())
        assertTrue(repo.getWeakestChapters(limit = 5).isEmpty())
        assertNull(db.chapterStatsDao().get("Physics", "Kinematics"))
        assertEquals(0, repo.count())
    }
}
