package app.omkar.lockedin.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Verifies fresh v17 creation and MIGRATION_16_17 for `body_checkins`.
 */
@RunWith(RobolectricTestRunner::class)
class BodyMigrationTest {

    @Test
    fun freshDbSupportsBodyCheckInDao(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.bodyCheckInDao()
            val row = BodyCheckInEntity("2026-12-23", 7.5f, 8, 35, 20, 1_000L)
            dao.upsert(row)
            assertEquals(row, dao.getByDate("2026-12-23"))
            assertEquals(listOf(row), dao.getRange("2026-12-01", "2026-12-31"))
            assertEquals(listOf(row), dao.getRecent(7))
            dao.deleteByDate("2026-12-23")
            assertNull(dao.getByDate("2026-12-23"))
        } finally {
            db.close()
        }
    }

    @Test
    fun migration16To17CreatesBodyCheckInsTableAndPreservesGuilds(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "migration_16_17_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(16) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        val schemaFile = listOf(
                            File("schemas/app.omkar.lockedin.data.db.AppDatabase/16.json"),
                            File("android-twa/app/schemas/app.omkar.lockedin.data.db.AppDatabase/16.json")
                        ).first { it.exists() }
                        val database = JSONObject(schemaFile.readText()).getJSONObject("database")
                        val entities = database.getJSONArray("entities")
                        for (i in 0 until entities.length()) {
                            val entity = entities.getJSONObject(i)
                            val tableName = entity.getString("tableName")
                            val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
                            db.execSQL(createSql)
                            val indices = entity.optJSONArray("indices")
                            if (indices != null) {
                                for (j in 0 until indices.length()) {
                                    val idxSql = indices.getJSONObject(j)
                                        .getString("createSql")
                                        .replace("\${TABLE_NAME}", tableName)
                                    db.execSQL(idxSql)
                                }
                            }
                        }
                        val setupQueries = database.optJSONArray("setupQueries")
                        if (setupQueries != null) {
                            for (i in 0 until setupQueries.length()) {
                                db.execSQL(setupQueries.getString(i))
                            }
                        }
                        db.execSQL(
                            "INSERT INTO `guilds` VALUES ('g1', 'Alpha', 'u1', 'JEE', '12', 600, 100, 'ABC123', 100)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.close()

        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_16_17, AppDatabase.MIGRATION_17_18, AppDatabase.MIGRATION_18_19, AppDatabase.MIGRATION_19_20, AppDatabase.MIGRATION_20_21, AppDatabase.MIGRATION_21_22)
            .allowMainThreadQueries()
            .build()
        try {
            val guild = upgraded.guildDao().getGuild("g1")
            assertNotNull(guild)
            assertEquals("Alpha", guild?.name)

            val entry = BodyCheckInEntity("2026-12-23", 8f, 9, 45, 20, 2_000L)
            upgraded.bodyCheckInDao().upsert(entry)
            assertEquals(entry, upgraded.bodyCheckInDao().getByDate("2026-12-23"))
        } finally {
            upgraded.close()
            context.deleteDatabase(dbName)
        }
    }
}
