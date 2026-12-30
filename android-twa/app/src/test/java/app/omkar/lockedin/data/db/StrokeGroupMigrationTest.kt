package app.omkar.lockedin.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * v3.5.38 G3: Verifies Room schema v18 (`stroke_groups`, `stroke_group_syllabus_xref`),
 * required indices, `MIGRATION_17_18` data preservation, and WAL journal mode.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class StrokeGroupMigrationTest {

    @Test
    fun freshDbSupportsStrokeGroupAndXrefDaoWithWalEnabled(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "wal_stroke_group_test.db"
        context.deleteDatabase(dbName)
        val db = AppDatabase.build(context, name = dbName)
        try {
            val cursor = db.openHelper.readableDatabase.query("PRAGMA journal_mode")
            cursor.use {
                assertTrue(it.moveToFirst())
                assertEquals("wal", it.getString(0).lowercase())
            }

            val dao = db.strokeGroupDao()
            val group = StrokeGroupEntity(
                id = "sg_1",
                pageId = "p1",
                notebookId = "nb1",
                kind = "DIAGRAM",
                left = 0.2f,
                top = 0.3f,
                right = 0.6f,
                bottom = 0.7f,
                strokeIdsCsv = "s1,s2",
                indexState = 0,
                detectedShapeTag = null,
                updatedAtMs = 1_000L
            )
            dao.upsertGroup(group)
            assertEquals(listOf(group), dao.getGroupsForPageByState("p1", 0))

            dao.updateShapeTag("sg_1", "PULLEY_CIRCLE", 1, 2_000L)
            val updated = dao.getGroupsForPage("p1").single()
            assertEquals("PULLEY_CIRCLE", updated.detectedShapeTag)
            assertEquals(1, updated.indexState)

            val xref = StrokeGroupSyllabusXrefEntity("sg_1", "phy.mechanics.pulley", 0.92f, 1, 2_000L)
            dao.upsertXref(xref)
            assertEquals(listOf(xref), dao.getXrefsForNode("phy.mechanics.pulley"))
            assertEquals(listOf(xref), dao.getXrefsForGroup("sg_1"))
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration17To18CreatesStrokeGroupTablesAndPreservesBodyCheckIns(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "migration_17_18_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(17) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        val schemaFile = listOf(
                            File("schemas/app.omkar.lockedin.data.db.AppDatabase/17.json"),
                            File("android-twa/app/schemas/app.omkar.lockedin.data.db.AppDatabase/17.json")
                        ).first { it.exists() }
                        val database = JSONObject(schemaFile.readText()).getJSONObject("database")
                        val entities = database.getJSONArray("entities")
                        for (i in 0 until entities.length()) {
                            val entity = entities.getJSONObject(i)
                            val tableName = entity.getString("tableName")
                            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", tableName))
                            val indices = entity.optJSONArray("indices")
                            if (indices != null) {
                                for (j in 0 until indices.length()) {
                                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName))
                                }
                            }
                        }
                        val setupQueries = database.optJSONArray("setupQueries")
                        if (setupQueries != null) {
                            for (i in 0 until setupQueries.length()) {
                                db.execSQL(setupQueries.getString(i))
                            }
                        }
                        db.execSQL("INSERT INTO `body_checkins` VALUES ('2026-12-30', 7.5, 8, 40, 20, 1000)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.close()

        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_17_18, AppDatabase.MIGRATION_18_19, AppDatabase.MIGRATION_19_20, AppDatabase.MIGRATION_20_21, AppDatabase.MIGRATION_21_22)
            .allowMainThreadQueries()
            .build()
        try {
            val preserved = upgraded.bodyCheckInDao().getByDate("2026-12-30")
            assertNotNull(preserved)
            assertEquals(7.5f, preserved!!.sleepHrs, 0.01f)

            val group = StrokeGroupEntity("sg_m1", "p2", "nb2", "TEXT_LINE", 0.1f, 0.2f, 0.4f, 0.25f, "s9", 0, null, 3_000L)
            upgraded.strokeGroupDao().upsertGroup(group)
            assertEquals(listOf(group), upgraded.strokeGroupDao().getGroupsForPage("p2"))
        } finally {
            upgraded.close()
            context.deleteDatabase(dbName)
        }
    }
}
