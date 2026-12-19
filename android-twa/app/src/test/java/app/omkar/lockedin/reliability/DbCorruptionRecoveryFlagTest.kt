package app.omkar.lockedin.reliability

import android.content.Context
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.DbCorruptionRecovery
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Milestone D10: corruption detection, recovery flag and one-time notice. */
@RunWith(RobolectricTestRunner::class)
class DbCorruptionRecoveryFlagTest {

    @Test
    fun corruptionClassification() {
        assertTrue(DbCorruptionRecovery.isCorruption(SQLiteDatabaseCorruptException("corrupt")))
        assertTrue(DbCorruptionRecovery.isCorruption(SQLiteException("file is not a database")))
        assertTrue(DbCorruptionRecovery.isCorruption(SQLiteException("database disk image is malformed")))
        assertFalse(DbCorruptionRecovery.isCorruption(IllegalStateException("nope")))
        assertFalse(DbCorruptionRecovery.isCorruption(SQLiteException("no such table: x")))
    }

    @Test
    fun corruptFileIsRebuiltAndFlagged(): Unit = runBlocking {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val dbName = "d10_corruption_test.db"
        ctx.deleteDatabase(dbName)
        ctx.getSharedPreferences(DbCorruptionRecovery.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        val sp = ctx.getSharedPreferences("lockedin_native_prefs", Context.MODE_PRIVATE)
        sp.edit().putString("d10_sentinel", "intact").commit()

        val db1 = AppDatabase.build(ctx, dbName)
        db1.sessionEntityDao().count()
        db1.close()
        ctx.getDatabasePath(dbName).writeBytes(ByteArray(1024) { 0x5A })

        val recovered = AppDatabase.build(ctx, dbName)
        try {
            assertEquals(0, recovered.sessionEntityDao().count())
            assertTrue(DbCorruptionRecovery.recoveredFlags(ctx).isNotEmpty())
            assertTrue(DbCorruptionRecovery.consumeNotice(ctx))
            assertFalse(DbCorruptionRecovery.consumeNotice(ctx))
            assertEquals("intact", sp.getString("d10_sentinel", null))
        } finally {
            recovered.close()
            ctx.deleteDatabase(dbName)
        }
    }
}
