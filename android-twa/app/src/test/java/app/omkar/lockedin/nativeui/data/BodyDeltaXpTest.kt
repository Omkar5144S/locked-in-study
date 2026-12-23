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

/**
 * Verifies same-day edit applies negative XP delta (20 -> 8 => -12) to prevent farming.
 */
@RunWith(RobolectricTestRunner::class)
class BodyDeltaXpTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private val deltas = mutableListOf<Int>()
    private val syncTags = mutableListOf<String>()

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        deltas.clear()
        syncTags.clear()
        BodyRepository.dbProviderOverride = { db }
        BodyRepository.xpDeltaSinkOverride = { deltas.add(it) }
        BodyRepository.notifyLocalWriteOverride = { _, tag -> syncTags.add(tag) }
    }

    @After
    fun tearDown() {
        BodyRepository.dbProviderOverride = null
        BodyRepository.xpDeltaSinkOverride = null
        BodyRepository.notifyLocalWriteOverride = null
        db.close()
    }

    @Test
    fun editSameDayFrom20To8AppliesNegative12Delta(): Unit = runBlocking {
        // 8h sleep (5) + 8 glasses (5) + 30m exercise (10) = 20 XP
        val (first, firstDelta) = BodyRepository.upsertCheckIn(context, "2026-12-23", 8f, 8, 30)
        assertEquals(20, first.xpAwarded)
        assertEquals(20, firstDelta)

        // 6h sleep (3) + 4 glasses (3) + 10m exercise (2) = 8 XP
        val (second, secondDelta) = BodyRepository.upsertCheckIn(context, "2026-12-23", 6f, 4, 10)
        assertEquals(8, second.xpAwarded)
        assertEquals(-12, secondDelta)
        assertEquals(listOf(20, -12), deltas)
        assertEquals(listOf("body_checkin", "body_checkin"), syncTags)
    }
}
