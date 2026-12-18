package app.omkar.lockedin.data.db

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class ChapterStatsDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: ChapterStatsDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.chapterStatsDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun upsertGetAndGetAll() = runBlocking {
        dao.upsert(
            ChapterStatsEntity(
                subject = "Physics",
                chapter = "Electrostatics",
                correctCount = 3,
                totalCount = 5,
                lastUpdatedMs = 1_000L
            )
        )
        dao.upsert(
            ChapterStatsEntity(
                subject = "Maths",
                chapter = "Integration",
                correctCount = 1,
                totalCount = 2,
                lastUpdatedMs = 2_000L
            )
        )
        assertEquals(3, dao.get("Physics", "Electrostatics")?.correctCount)
        assertNull(dao.get("Physics", "Missing"))
        assertEquals(2, dao.getAll().size)
        assertEquals(listOf("Maths", "Physics"), dao.getAll().map { it.subject })
        assertEquals(2, dao.count())

        dao.upsert(
            ChapterStatsEntity(
                subject = "Physics",
                chapter = "Electrostatics",
                correctCount = 4,
                totalCount = 6,
                lastUpdatedMs = 3_000L
            )
        )
        assertEquals(4, dao.get("Physics", "Electrostatics")?.correctCount)
        assertEquals(6, dao.get("Physics", "Electrostatics")?.totalCount)
        assertEquals(2, dao.count())
    }

    @Test
    fun incrementCreatesThenAccumulates() = runBlocking {
        dao.increment("Physics", "Kinematics", correct = true, nowMs = 10L)
        val afterCorrect = dao.get("Physics", "Kinematics")!!
        assertEquals(1, afterCorrect.correctCount)
        assertEquals(1, afterCorrect.totalCount)
        assertEquals(10L, afterCorrect.lastUpdatedMs)

        dao.increment("Physics", "Kinematics", correct = false, nowMs = 20L)
        val afterWrong = dao.get("Physics", "Kinematics")!!
        assertEquals(1, afterWrong.correctCount)
        assertEquals(2, afterWrong.totalCount)
        assertEquals(20L, afterWrong.lastUpdatedMs)
    }

    @Test
    fun clearRemovesAllRows() = runBlocking {
        dao.increment("Chemistry", "Kinetics", correct = true, nowMs = 1L)
        assertEquals(1, dao.count())
        dao.clear()
        assertEquals(0, dao.count())
        assertNull(dao.get("Chemistry", "Kinetics"))
    }
}
