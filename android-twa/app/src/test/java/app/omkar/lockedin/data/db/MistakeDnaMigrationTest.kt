package app.omkar.lockedin.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.omkar.lockedin.nativeui.mistake.FailureMode
import app.omkar.lockedin.nativeui.mistake.MistakeDnaEwma
import app.omkar.lockedin.nativeui.mistake.UuidV7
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
 * v3.5.39 G1/G3: Verifies Room schema v19 (`mistake_events`, `dna_profile_local`),
 * required indices, `MIGRATION_18_19` preservation of v18 stroke groups & xrefs,
 * WAL mode, and atomic `replaceGroupsForPageWithXrefs` orphan cascade delete.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MistakeDnaMigrationTest {

    @Test
    fun freshDbV19EnablesWalAndSupportsMistakeDnaDaoAndAtomicStrokeGroupReplace(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "mistake_dna_v19_test.db"
        context.deleteDatabase(dbName)
        val db = AppDatabase.build(context, name = dbName)
        try {
            db.openHelper.readableDatabase.query("PRAGMA journal_mode").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("wal", cursor.getString(0).lowercase())
            }

            // Verify Mistake DNA indices exist.
            val indices = mutableSetOf<String>()
            db.openHelper.readableDatabase.query("PRAGMA index_list('mistake_events')").use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) indices.add(cursor.getString(nameCol))
            }
            assertTrue("Expected failureMode+timestampMs index, got $indices", indices.contains("index_mistake_events_failureMode_timestampMs"))
            assertTrue("Expected syncState index, got $indices", indices.contains("index_mistake_events_syncState"))
            assertTrue("Expected conceptId+timestampMs index, got $indices", indices.contains("index_mistake_events_conceptId_timestampMs"))

            // Insert and query mistake_events + dna_profile_local atomically.
            val dnaDao = db.mistakeDnaDao()
            val t0 = 1_735_550_000_000L
            val ev1 = MistakeEventEntity(
                id = UuidV7.generate(t0),
                questionId = "phy-1",
                conceptId = "work-energy",
                failureMode = FailureMode.SIGN_FLIP.bit,
                failureMask = FailureMode.SIGN_FLIP.mask,
                weight = 1.0f,
                sourceType = "SECTION_B",
                timestampMs = t0,
                syncState = 0
            )
            val profile = MistakeDnaEwma.applyFailure(null, FailureMode.SIGN_FLIP.bit, 1.0f, t0)
            dnaDao.recordFailureEventsAndProfiles(listOf(ev1), listOf(profile))

            assertEquals(1, dnaDao.countEvents())
            assertEquals(listOf(ev1), dnaDao.getEventsByModeSince(FailureMode.SIGN_FLIP.bit, t0 - 1))
            assertEquals(listOf(ev1), dnaDao.getEventsByConceptSince("work-energy", t0 - 1))
            assertEquals(listOf(ev1), dnaDao.getEventsBySyncState(0))
            dnaDao.updateSyncState(listOf(ev1.id), 1)
            assertTrue(dnaDao.getEventsBySyncState(0).isEmpty())
            assertEquals(1, dnaDao.getEventsBySyncState(1).size)

            dnaDao.markTripwireTriggered(FailureMode.SIGN_FLIP.bit, t0 + 5_000L)
            assertEquals(t0 + 5_000L, dnaDao.getProfile(FailureMode.SIGN_FLIP.bit)?.lastTriggeredMs)

            // G1: Verify atomic replaceGroupsForPageWithXrefs preserves remapped xrefs and deletes orphans.
            val sgDao = db.strokeGroupDao()
            val oldA = StrokeGroupEntity("sg_old_1", "p1", "nb1", "DIAGRAM", 0f, 0f, 0.5f, 0.5f, "s1,s2", 1, "PULLEY_CIRCLE", t0)
            val oldOrphan = StrokeGroupEntity("sg_old_orphan", "p1", "nb1", "TEXT_LINE", 0.6f, 0.6f, 0.8f, 0.7f, "s9", 1, null, t0)
            sgDao.replaceGroupsForPage("p1", listOf(oldA, oldOrphan))
            sgDao.upsertXrefs(
                listOf(
                    StrokeGroupSyllabusXrefEntity("sg_old_1", "phy.pulley", 0.90f, 1, t0),
                    StrokeGroupSyllabusXrefEntity("sg_old_orphan", "chem.old", 0.70f, 1, t0)
                )
            )
            val newMerged = StrokeGroupEntity("sg_new_1", "p1", "nb1", "DIAGRAM", 0f, 0f, 0.55f, 0.55f, "s1,s2,s3", 1, "PULLEY_CIRCLE", t0 + 1_000L)
            sgDao.replaceGroupsForPageWithXrefs(
                pageId = "p1",
                groups = listOf(newMerged),
                preservedXrefs = listOf(StrokeGroupSyllabusXrefEntity("sg_new_1", "phy.pulley", 0.90f, 1, t0 + 1_000L))
            )
            assertEquals(listOf(newMerged), sgDao.getGroupsForPage("p1"))
            assertTrue("Orphaned xref for removed group must be cascade-deleted", sgDao.getXrefsForGroup("sg_old_orphan").isEmpty())
            assertTrue("Old replaced group xref must be removed", sgDao.getXrefsForGroup("sg_old_1").isEmpty())
            assertEquals(1, sgDao.getXrefsForGroup("sg_new_1").size)
            assertEquals("phy.pulley", sgDao.getXrefsForGroup("sg_new_1").single().nodeId)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration18To19CreatesMistakeDnaTablesAndPreservesStrokeGroups(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "migration_18_19_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(18) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        val schemaFile = listOf(
                            File("schemas/app.omkar.lockedin.data.db.AppDatabase/18.json"),
                            File("android-twa/app/schemas/app.omkar.lockedin.data.db.AppDatabase/18.json")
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
                        db.execSQL(
                            "INSERT INTO `stroke_groups` VALUES ('sg_v18', 'p1', 'nb1', 'DIAGRAM', 0.1, 0.2, 0.5, 0.6, 's1,s2', 1, 'VECTOR', 1000)"
                        )
                        db.execSQL(
                            "INSERT INTO `stroke_group_syllabus_xref` VALUES ('sg_v18', 'phy.vectors', 0.88, 1, 1000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.close()

        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_18_19, AppDatabase.MIGRATION_19_20, AppDatabase.MIGRATION_20_21, AppDatabase.MIGRATION_21_22)
            .allowMainThreadQueries()
            .build()
        try {
            val preservedGroup = upgraded.strokeGroupDao().getGroupsForPage("p1").singleOrNull()
            assertNotNull(preservedGroup)
            assertEquals("sg_v18", preservedGroup?.id)
            assertEquals("VECTOR", preservedGroup?.detectedShapeTag)

            val preservedXref = upgraded.strokeGroupDao().getXrefsForGroup("sg_v18").singleOrNull()
            assertNotNull(preservedXref)
            assertEquals("phy.vectors", preservedXref?.nodeId)

            val profile = DnaProfileLocalEntity(
                failureMode = FailureMode.UNIT_MISMATCH_CGS_SI.bit,
                ewmaScore = 0.55f,
                cleanSolveStreak = 0,
                lastTriggeredMs = 0L,
                lastUpdatedMs = 2_000L
            )
            upgraded.mistakeDnaDao().upsertProfile(profile)
            assertEquals(profile, upgraded.mistakeDnaDao().getProfile(FailureMode.UNIT_MISMATCH_CGS_SI.bit))
        } finally {
            upgraded.close()
            context.deleteDatabase(dbName)
        }
    }
}
