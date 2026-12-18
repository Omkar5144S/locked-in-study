package app.omkar.lockedin.data.db

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
class CardEntityDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: CardEntityDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.cardEntityDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun sm2FieldsPersistAndFsrsFieldsDefaultToZero() = runBlocking {
        val card = CardEntity(
            id = "card1",
            sourceType = "PYQ_WRONG",
            sourceId = "q42",
            front = "State the work-energy theorem",
            back = "Net work equals change in kinetic energy",
            ease = 2.5f,
            reps = 4,
            interval = 12,
            dueAt = 1_800_000_000_000L,
            lapses = 1,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_500_000L
        )
        dao.insert(card)

        val stored = dao.getById("card1")
        assertNotNull(stored)
        stored!!
        assertEquals("PYQ_WRONG", stored.sourceType)
        assertEquals("q42", stored.sourceId)
        assertEquals(2.5f, stored.ease, 0.0001f)
        assertEquals(4, stored.reps)
        assertEquals(12, stored.interval)
        assertEquals(1_800_000_000_000L, stored.dueAt)
        assertEquals(1, stored.lapses)
        assertEquals(0f, stored.stability, 0.0001f)
        assertEquals(0f, stored.difficulty, 0.0001f)
        assertEquals(1_700_000_000_000L, stored.createdAt)
        assertEquals(1_700_000_500_000L, stored.updatedAt)
    }

    @Test
    fun explicitFsrsFieldsAlsoPersist() = runBlocking {
        val card = CardEntity(
            id = "card2",
            sourceType = "MISTAKE",
            sourceId = "k1",
            front = "F",
            back = "B",
            ease = 1.3f,
            reps = 0,
            interval = 0,
            dueAt = 10L,
            lapses = 2,
            stability = 3.25f,
            difficulty = 7.5f,
            createdAt = 1L,
            updatedAt = 2L
        )
        dao.insert(card)
        val stored = dao.getById("card2")!!
        assertEquals(3.25f, stored.stability, 0.0001f)
        assertEquals(7.5f, stored.difficulty, 0.0001f)
        assertEquals(1, dao.count())
    }
}
