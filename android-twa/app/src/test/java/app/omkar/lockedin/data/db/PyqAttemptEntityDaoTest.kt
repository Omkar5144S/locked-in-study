package app.omkar.lockedin.data.db

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
class PyqAttemptEntityDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: PyqAttemptEntityDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.pyqAttemptEntityDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertQueryAndPreserveFreeformChapterVerbatim() = runBlocking {
        val chapter = "Rotational Motion — Rigid Body & Moment of Inertia (Part 2/3)"
        val attempt = PyqAttemptEntity(
            id = "a1",
            questionId = "q42",
            subject = "Physics",
            chapter = chapter,
            correct = false,
            timeMs = 71_500L,
            timestampMs = 1_700_000_000_000L,
            errorClass = "TIME_PRESSURE",
            sourceScreen = "PYQ Practice"
        )
        val other = PyqAttemptEntity(
            id = "a2",
            questionId = "q43",
            subject = "Maths",
            chapter = "Definite Integrals / Area",
            correct = true,
            timeMs = 45_000L,
            timestampMs = 1_700_000_100_000L,
            errorClass = null,
            sourceScreen = "CBT"
        )
        dao.insert(attempt)
        dao.insertAll(listOf(other))

        assertEquals(2, dao.count())
        val rows = dao.getByQuestionId("q42")
        assertEquals(1, rows.size)
        assertEquals(chapter, rows.single().chapter)
        assertFalse(rows.single().correct)
        assertEquals("TIME_PRESSURE", rows.single().errorClass)
        assertNull(dao.getByQuestionId("q43").single().errorClass)
        assertEquals(listOf("a2", "a1"), dao.getAll().map { it.id })
    }
}
