package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

/**
 * Verifies [BodyRepository.getRecent] returns the exact 7-day window across a month boundary.
 */
@RunWith(RobolectricTestRunner::class)
class BodyRecentRangeTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        BodyRepository.dbProviderOverride = { db }
        BodyRepository.xpDeltaSinkOverride = { }
        BodyRepository.notifyLocalWriteOverride = { _, _ -> }
    }

    @After
    fun tearDown() {
        BodyRepository.dbProviderOverride = null
        BodyRepository.xpDeltaSinkOverride = null
        BodyRepository.notifyLocalWriteOverride = null
        db.close()
    }

    @Test
    fun getRecent7CrossesMonthBoundary(): Unit = runBlocking {
        val today = LocalDate.of(2027, 1, 3)
        // Out of window
        BodyRepository.upsertCheckIn(context, "2026-12-27", 7f, 6, 20)
        // In window: 2026-12-28 .. 2027-01-03
        BodyRepository.upsertCheckIn(context, "2026-12-28", 7f, 6, 20)
        BodyRepository.upsertCheckIn(context, "2026-12-31", 8f, 8, 30)
        BodyRepository.upsertCheckIn(context, "2027-01-01", 6f, 4, 15)
        BodyRepository.upsertCheckIn(context, "2027-01-03", 7.5f, 9, 45)
        // Future (outside window)
        BodyRepository.upsertCheckIn(context, "2027-01-04", 8f, 8, 30)

        val recent = BodyRepository.getRecent(context, 7, today)
        assertEquals(
            listOf("2026-12-28", "2026-12-31", "2027-01-01", "2027-01-03"),
            recent.map { it.date }
        )
    }
}
