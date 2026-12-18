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
class ChapterAliasDaoTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build() }
    @After fun tearDown() = db.close()

    @Test fun aliasCrudAndCompositeKey() = runBlocking {
        val dao = db.chapterAliasDao()
        val rows = listOf(ChapterAliasEntity("Physics", "Kinematics", "kinematics"), ChapterAliasEntity("Chemistry", "Kinematics", "chem_kin"))
        dao.upsertAll(rows)
        assertEquals("kinematics", dao.getByFreeChapter("Physics", "Kinematics")?.canonicalChapterId)
        assertEquals(2, dao.getAll().size)
        dao.deleteAllBySubject("Physics")
        assertNull(dao.getByFreeChapter("Physics", "Kinematics"))
        assertEquals(1, dao.getAll().size)
    }
}
