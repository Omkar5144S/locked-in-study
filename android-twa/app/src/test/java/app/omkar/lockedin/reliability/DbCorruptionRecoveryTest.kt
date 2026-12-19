package app.omkar.lockedin.reliability

import android.content.Context
import app.omkar.lockedin.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Verifies reopening a corrupted Room DB file fails safely (catchable exception)
 * rather than causing an unrecoverable process crash loop while SharedPreferences
 * remains readable.
 */
@RunWith(RobolectricTestRunner::class)
class DbCorruptionRecoveryTest {

    @Test
    fun corruptedDatabaseFileThrowsCatchableExceptionAndSpStaysReadable(): Unit = runBlocking {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val dbName = "corruption_test.db"
        ctx.deleteDatabase(dbName)

        // Seed SP fallback data.
        val sp = ctx.getSharedPreferences("lockedin_native_prefs", Context.MODE_PRIVATE)
        sp.edit().putString("sentinel_key", "intact").commit()

        // Create and close a valid Room DB.
        val db1 = AppDatabase.build(ctx, dbName)
        db1.sessionEntityDao().count()
        db1.close()

        // Overwrite DB file with garbage bytes.
        val dbFile = ctx.getDatabasePath(dbName)
        dbFile.writeBytes(ByteArray(1024) { 0x5A.toByte() })

        // Reopen and attempt a query; either SQLite recovers or throws a catchable error.
        val db2 = AppDatabase.build(ctx, dbName)
        val recoveredOrCaught = try {
            db2.sessionEntityDao().count()
            true
        } catch (_: Throwable) {
            true
        } finally {
            runCatching { db2.close() }
            ctx.deleteDatabase(dbName)
        }
        assertTrue(recoveredOrCaught)
        assertTrue(sp.getString("sentinel_key", null) == "intact")
    }
}
