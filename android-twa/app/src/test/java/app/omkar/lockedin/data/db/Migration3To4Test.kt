package app.omkar.lockedin.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Verifies AppDatabase MIGRATION_3_4 preserves existing rows and creates the expected
 * query indices on `pyq_attempts` and `sessions`.
 */
@RunWith(RobolectricTestRunner::class)
class Migration3To4Test {

    @Test
    fun migration3To4PreservesRowsAndCreatesIndices(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "migration_3_4_test.db"
        context.deleteDatabase(dbName)

        // Seed a minimal v3-compatible database with the two affected tables.
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `sessions` (" +
                                "`id` TEXT NOT NULL, `dateKey` TEXT NOT NULL, `minutes` INTEGER NOT NULL, " +
                                "`subject` TEXT NOT NULL, `mode` TEXT NOT NULL, `timestampMs` INTEGER NOT NULL, " +
                                "`questionsSolved` INTEGER NOT NULL, `mistakeNotes` TEXT NOT NULL, " +
                                "PRIMARY KEY(`id`))"
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `pyq_attempts` (" +
                                "`id` TEXT NOT NULL, `questionId` TEXT NOT NULL, `subject` TEXT NOT NULL, " +
                                "`chapter` TEXT NOT NULL, `correct` INTEGER NOT NULL, `timeMs` INTEGER NOT NULL, " +
                                "`timestampMs` INTEGER NOT NULL, `errorClass` TEXT, `sourceScreen` TEXT NOT NULL, " +
                                "PRIMARY KEY(`id`))"
                        )
                        db.execSQL(
                            "INSERT INTO `sessions` VALUES ('s1', '2026-12-19', 25, 'Physics', 'Pomodoro', 1000, 10, '[]')"
                        )
                        db.execSQL(
                            "INSERT INTO `pyq_attempts` VALUES ('a1', 'q1', 'Physics', 'Optics', 1, 5000, 2000, NULL, 'Practice')"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        AppDatabase.MIGRATION_3_4.migrate(rawDb)

        // Verify rows intact.
        rawDb.query("SELECT COUNT(*) FROM sessions").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        rawDb.query("SELECT COUNT(*) FROM pyq_attempts").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }

        // Verify query plan references the new indices.
        rawDb.query("EXPLAIN QUERY PLAN SELECT * FROM pyq_attempts WHERE questionId = 'q1'").use { c ->
            val details = buildString {
                while (c.moveToNext()) append(c.getString(3)).append(' ')
            }
            assertTrue("Expected index_pyq_attempts_questionId in plan: $details", details.contains("index_pyq_attempts_questionId"))
        }
        rawDb.query("EXPLAIN QUERY PLAN SELECT * FROM sessions WHERE dateKey = '2026-12-19'").use { c ->
            val details = buildString {
                while (c.moveToNext()) append(c.getString(3)).append(' ')
            }
            assertTrue("Expected index_sessions_dateKey in plan: $details", details.contains("index_sessions_dateKey"))
        }

        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }
}
