package app.omkar.lockedin.data.db

import androidx.room.Room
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
class SessionEntityDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: SessionEntityDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.sessionEntityDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertQueryByDateKeyAndCount() = runBlocking {
        val a = SessionEntity(
            id = "s1",
            dateKey = "2026-12-18",
            minutes = 25,
            subject = "Physics",
            mode = "Pomodoro",
            timestampMs = 1000L,
            questionsSolved = 4,
            mistakeNotes = listOf("sign error, units", "path \\\\ force")
        )
        val b = SessionEntity(
            id = "s2",
            dateKey = "2026-12-19",
            minutes = 50,
            subject = "Maths",
            mode = "Deep Work",
            timestampMs = 2000L,
            questionsSolved = 0,
            mistakeNotes = emptyList()
        )
        val c = SessionEntity(
            id = "s3",
            dateKey = "2026-12-18",
            minutes = 10,
            subject = "Chemistry",
            mode = "Power Break",
            timestampMs = 3000L,
            questionsSolved = 1,
            mistakeNotes = emptyList()
        )
        dao.insert(a)
        dao.insertAll(listOf(b, c))

        assertEquals(3, dao.count())
        val day = dao.getByDateKey("2026-12-18")
        assertEquals(listOf("s3", "s1"), day.map { it.id })
        val stored = dao.getAll().first { it.id == "s1" }
        assertEquals(listOf("sign error, units", "path \\\\ force"), stored.mistakeNotes)
        assertEquals(4, stored.questionsSolved)
    }
}
