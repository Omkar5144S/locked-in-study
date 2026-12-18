package app.omkar.lockedin.data.repository

import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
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
class TransactionalRecordAttemptTest {
    private lateinit var db: AppDatabase
    @Before fun setUp() { db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build() }
    @After fun tearDown() = db.close()

    @Test fun failedChapterIncrementRollsBackAttemptInsert() = runBlocking {
        val repo = PyqAttemptRepository(db.pyqAttemptEntityDao(), db.chapterStatsDao(), db)
        db.openHelper.writableDatabase.execSQL("DROP TABLE chapter_stats")
        val result = runCatching { repo.recordAttempt("q", "Physics", "Kinematics", true, 20, 1, null, "test") }
        assertTrue(result.isFailure)
        assertEquals(0, db.pyqAttemptEntityDao().count())
    }
}
