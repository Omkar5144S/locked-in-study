package app.omkar.lockedin.data.db

import androidx.room.Room
import kotlinx.coroutines.runBlocking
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
class MistakeEntityDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: MistakeEntityDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.mistakeEntityDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertQueryByDateKeyAndCount() = runBlocking {
        val m1 = MistakeEntity(
            id = "k1",
            dateKey = "2026-12-18",
            subject = "Physics",
            note = "[Concept] Rotational inertia direction",
            timestampMs = 1000L,
            isResolved = false,
            errorClass = "CONCEPT",
            photoPath = "/files/photo.jpg",
            audioPath = null
        )
        val m2 = MistakeEntity(
            id = "k2",
            dateKey = "2026-12-18",
            subject = "Chemistry",
            note = "[Units] Mole conversion",
            timestampMs = 2000L,
            isResolved = true,
            errorClass = "UNITS",
            photoPath = null,
            audioPath = "/files/audio.m4a"
        )
        val m3 = MistakeEntity(
            id = "k3",
            dateKey = "2026-12-17",
            subject = "Maths",
            note = "[Algebra] Sign slip",
            timestampMs = 500L,
            isResolved = false,
            errorClass = "ALGEBRA",
            photoPath = null,
            audioPath = null
        )
        dao.insert(m1)
        dao.insertAll(listOf(m2, m3))

        assertEquals(3, dao.count())
        val day = dao.getByDateKey("2026-12-18")
        assertEquals(listOf("k2", "k1"), day.map { it.id })
        val stored = day.first { it.id == "k1" }
        assertEquals("Physics", stored.subject)
        assertFalse(stored.isResolved)
        assertEquals("/files/photo.jpg", stored.photoPath)
        assertNull(stored.audioPath)
        assertNull(stored.pyqId)
        assertTrue(dao.getAll().first { it.id == "k2" }.isResolved)
    }
}
