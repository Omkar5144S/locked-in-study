package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Verifies [BodyReminderScheduler.shouldFireReminder] skips firing when today's row exists.
 */
@RunWith(RobolectricTestRunner::class)
class BodyReminderSkipTest {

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
        context.getSharedPreferences(BodyReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun tearDown() {
        BodyRepository.dbProviderOverride = null
        BodyRepository.xpDeltaSinkOverride = null
        BodyRepository.notifyLocalWriteOverride = null
        db.close()
    }

    @Test
    fun reminderSkipsIfTodayRowExists(): Unit = runBlocking {
        val today = "2026-12-23"
        // Disabled -> never fires
        assertFalse(BodyReminderScheduler.shouldFireReminder(context, today))

        // Enabled and no row -> fires
        context.getSharedPreferences(BodyReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(BodyReminderScheduler.KEY_REMINDER_ENABLED, true).commit()
        assertTrue(BodyReminderScheduler.shouldFireReminder(context, today))

        // Today row logged -> skips
        BodyRepository.upsertCheckIn(context, today, 7f, 8, 30)
        assertFalse(BodyReminderScheduler.shouldFireReminder(context, today))
    }
}
