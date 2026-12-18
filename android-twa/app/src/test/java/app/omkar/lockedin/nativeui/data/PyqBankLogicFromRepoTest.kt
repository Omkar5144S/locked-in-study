package app.omkar.lockedin.nativeui.data

import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.repository.PyqAttemptRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class PyqBankLogicFromRepoTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: PyqAttemptRepository

    private fun question(id: String, subject: String, chapter: String) = PyqQuestion(
        id = id,
        subject = subject,
        chapter = chapter,
        exam = "JEE Main",
        difficulty = "medium",
        q = "Question $id",
        opts = listOf("A", "B", "C", "D"),
        ans = 0,
        solution = "Sol",
        trap = "Trap",
        tags = listOf("tag"),
        source = "original"
    )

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
    fun chapterAccuracyFromRepoReturnsSeededAccuracy() = runBlocking {
        repo.recordAttempt("q1", "Physics", "Kinematics", true, 10L, 1L, null, "PracticeMode")
        repo.recordAttempt("q1", "Physics", "Kinematics", false, 10L, 2L, null, "PracticeMode")
        repo.recordAttempt("q2", "Maths", "Integration", true, 10L, 3L, null, "PracticeMode")

        val questions = listOf(
            question("q1", "Physics", "Kinematics"),
            question("q2", "Maths", "Integration")
        )
        val accuracies = PyqBankLogic.chapterAccuracyFromRepo(repo, questions)

        assertEquals(2, accuracies.size)
        assertEquals("Kinematics", accuracies[0].chapter)
        assertEquals("Physics", accuracies[0].subject)
        assertEquals(2, accuracies[0].attempted)
        assertEquals(1, accuracies[0].correct)
        assertEquals(50, accuracies[0].accuracyPercent)
        assertEquals("Integration", accuracies[1].chapter)
        assertEquals(100, accuracies[1].accuracyPercent)
    }

    @Test
    fun chapterAccuracyFromRepoFiltersToQuestionBankChapters() = runBlocking {
        repo.recordAttempt("q1", "Physics", "Kinematics", true, 10L, 1L, null, "PracticeMode")
        repo.recordAttempt("q2", "Physics", "Old Removed Chapter", false, 10L, 2L, null, "PracticeMode")

        val accuracies = PyqBankLogic.chapterAccuracyFromRepo(
            repo,
            listOf(question("q1", "Physics", "Kinematics"))
        )

        assertEquals(1, accuracies.size)
        assertEquals("Kinematics", accuracies.single().chapter)

        // Empty question list => no bank filter, all rows returned.
        assertEquals(2, PyqBankLogic.chapterAccuracyFromRepo(repo, emptyList()).size)
    }

    @Test
    fun emptyRepoReturnsEmptyFromBothOverloads() = runBlocking {
        assertTrue(
            PyqBankLogic.chapterAccuracyFromRepo(
                repo,
                listOf(question("q1", "Physics", "Kinematics"))
            ).isEmpty()
        )
        assertTrue(PyqBankLogic.weakestChaptersFromRepo(repo, limit = 5).isEmpty())
    }

    @Test
    fun weakestChaptersFromRepoSortsLowestFirstAndLimits() = runBlocking {
        repo.recordAttempt("q1", "Physics", "Kinematics", false, 10L, 1L, null, "PracticeMode") // 0%
        repo.recordAttempt("q2", "Chemistry", "Kinetics", true, 10L, 2L, null, "PracticeMode")
        repo.recordAttempt("q2", "Chemistry", "Kinetics", false, 10L, 3L, null, "PracticeMode") // 50%
        repo.recordAttempt("q3", "Maths", "Integration", true, 10L, 4L, null, "PracticeMode") // 100%

        val weakest = PyqBankLogic.weakestChaptersFromRepo(repo, limit = 2)
        assertEquals(2, weakest.size)
        assertEquals(listOf("Kinematics", "Kinetics"), weakest.map { it.chapter })
        assertEquals(listOf(0, 50), weakest.map { it.accuracyPercent })
    }
}
