package app.omkar.lockedin.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.omkar.lockedin.nativeui.syllabus.SyllabusTreeLoader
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
 * v3.5.43 G2: Verifies Room schema v20 (`syllabus_nodes`, `syllabus_closure`,
 * `stroke_group_syllabus_xref` signal attribution columns, `stroke_groups.recognized_text`),
 * `MIGRATION_19_20` data preservation, closure table population from `data/syllabus-tree.json`,
 * and single-join roll-up query performance.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SyllabusTreeMigrationTest {

    private fun resolveSyllabusAsset(): File = listOf(
        File("../../data/syllabus-tree.json"),
        File("data/syllabus-tree.json")
    ).first { it.exists() }

    @Test
    fun freshDbV20CreatesSyllabusIndicesPopulatesClosureAndRollsUpFast(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "syllabus_v20_test.db"
        context.deleteDatabase(dbName)
        val db = AppDatabase.build(context, name = dbName)
        try {
            val readable = db.openHelper.readableDatabase

            fun indicesOf(table: String): Set<String> {
                val out = mutableSetOf<String>()
                readable.query("PRAGMA index_list('$table')").use { c ->
                    val col = c.getColumnIndexOrThrow("name")
                    while (c.moveToNext()) out.add(c.getString(col))
                }
                return out
            }

            val nodeIdx = indicesOf("syllabus_nodes")
            assertTrue("Expected parent_id index, got $nodeIdx", nodeIdx.contains("index_syllabus_nodes_parent_id"))
            assertTrue(
                "Expected exam+version+type index, got $nodeIdx",
                nodeIdx.contains("index_syllabus_nodes_exam_code_syllabus_version_node_type")
            )

            val closureIdx = indicesOf("syllabus_closure")
            assertTrue("Expected descendant_id index, got $closureIdx", closureIdx.contains("index_syllabus_closure_descendant_id"))
            assertTrue(
                "Expected ancestor_id+depth index, got $closureIdx",
                closureIdx.contains("index_syllabus_closure_ancestor_id_depth")
            )

            val xrefIdx = indicesOf("stroke_group_syllabus_xref")
            assertTrue("Expected node_id index, got $xrefIdx", xrefIdx.contains("index_stroke_group_syllabus_xref_node_id"))
            assertTrue(
                "Expected node_id+confidence index, got $xrefIdx",
                xrefIdx.contains("index_stroke_group_syllabus_xref_node_id_confidence")
            )

            // Populate official JEE Main + NEET UG tree from bundled asset.
            val loaded = SyllabusTreeLoader.loadFromFile(resolveSyllabusAsset())
            assertTrue("Expected >400 nodes across JEE+NEET, got ${loaded.nodes.size}", loaded.nodes.size > 400)
            assertTrue("Closure table must have self+ancestor rows", loaded.closures.size > loaded.nodes.size)

            val sDao = db.syllabusNodeDao()
            sDao.upsertTree(loaded.nodeEntities, loaded.closures)
            assertEquals(loaded.nodes.size, sDao.countNodes())
            assertEquals(loaded.closures.size, sDao.countClosures())

            // Verify ancestor chain and subtree descendant retrieval.
            val subtopicNode = loaded.nodeEntities.first { it.nodeType == SyllabusNodeType.SUBTOPIC && it.examCode == "JEE_MAIN" }
            val ancestors = sDao.getAncestors(subtopicNode.nodeId)
            assertTrue("Expected EXAM -> SUBJECT -> CHAPTER -> SUBTOPIC chain", ancestors.size >= 4)
            assertEquals("jee_main", ancestors.first().nodeId)
            assertEquals(subtopicNode.nodeId, ancestors.last().nodeId)

            val chapterId = subtopicNode.parentId!!
            val subjectId = sDao.getNodeById(chapterId)!!.parentId!!

            // Insert sample stroke groups & xrefs mapped to leaf subtopic + chapter.
            val sgDao = db.strokeGroupDao()
            sgDao.upsertGroups(
                listOf(
                    StrokeGroupEntity("sg_a", "p1", "nb1", "TEXT_LINE", 0f, 0f, 0.4f, 0.1f, "s1", 1, null, 100L, "Newton pulley tension"),
                    StrokeGroupEntity("sg_b", "p1", "nb1", "DIAGRAM", 0.1f, 0.2f, 0.5f, 0.6f, "s2", 1, "PULLEY_CIRCLE", 200L, null)
                )
            )
            sgDao.upsertXrefs(
                listOf(
                    StrokeGroupSyllabusXrefEntity(
                        strokeGroupId = "sg_a",
                        nodeId = subtopicNode.nodeId,
                        confidence = 0.90f,
                        sourceTier = 3,
                        updatedAtMs = 100L,
                        signalSource = XrefSignalSource.AHO_EXACT,
                        isUserConfirmed = false
                    ),
                    StrokeGroupSyllabusXrefEntity(
                        strokeGroupId = "sg_b",
                        nodeId = chapterId,
                        confidence = 0.72f,
                        sourceTier = 1,
                        updatedAtMs = 200L,
                        signalSource = XrefSignalSource.QDOLLAR_SHAPE,
                        isUserConfirmed = false
                    )
                )
            )

            // Single-join roll-up at subject & exam root.
            val startNs = System.nanoTime()
            val subjectRollup = sDao.getNodeRollup(subjectId)
            val examRollup = sDao.getNodeRollup("jee_main")
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

            assertEquals(2, subjectRollup.mappedGroupCount)
            assertEquals(2, examRollup.mappedGroupCount)
            assertEquals(0.90f, examRollup.maxConfidence, 0.001f)
            assertTrue("Expected single-join roll-up < 500ms, took ${elapsedMs}ms", elapsedMs < 500L)

            val batchRollups = sDao.getRollupsForAncestors(listOf(chapterId, subjectId, "jee_main"))
            assertEquals(3, batchRollups.size)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration19To20PreservesV19RowsAndAddsSyllabusAndOcrColumns(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "migration_19_20_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(19) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        val schemaFile = listOf(
                            File("schemas/app.omkar.lockedin.data.db.AppDatabase/19.json"),
                            File("android-twa/app/schemas/app.omkar.lockedin.data.db.AppDatabase/19.json")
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
                            "INSERT INTO `stroke_groups` VALUES ('sg_v19', 'p9', 'nb9', 'TEXT_LINE', 0.1, 0.2, 0.5, 0.3, 's1', 0, NULL, 9000)"
                        )
                        db.execSQL(
                            "INSERT INTO `stroke_group_syllabus_xref` VALUES ('sg_v19', 'jee_main.physics.laws_of_motion', 0.85, 1, 9000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.close()

        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_19_20, AppDatabase.MIGRATION_20_21, AppDatabase.MIGRATION_21_22)
            .allowMainThreadQueries()
            .build()
        try {
            val group = upgraded.strokeGroupDao().getGroupsForPage("p9").singleOrNull()
            assertNotNull(group)
            assertEquals("sg_v19", group?.id)
            assertEquals(null, group?.recognizedText)

            val xref = upgraded.strokeGroupDao().getXrefsForGroup("sg_v19").singleOrNull()
            assertNotNull(xref)
            assertEquals("jee_main.physics.laws_of_motion", xref?.nodeId)
            assertEquals(XrefSignalSource.QDOLLAR_SHAPE, xref?.signalSource)
            assertEquals(false, xref?.isUserConfirmed)
            assertEquals("sg_v19", xref?.groupId)

            val node = SyllabusNodeEntity(
                nodeId = "jee_main.physics.laws_of_motion",
                parentId = "jee_main.physics",
                examCode = "JEE_MAIN",
                syllabusVersion = "2026.1",
                nodeType = SyllabusNodeType.CHAPTER,
                title = "Laws of Motion",
                examWeightagePct = 4.0f,
                isActiveInExam = true
            )
            upgraded.syllabusNodeDao().upsertTree(
                nodes = listOf(node),
                closures = listOf(SyllabusClosureEntity(node.nodeId, node.nodeId, 0))
            )
            assertEquals(1, upgraded.syllabusNodeDao().getNodeRollup(node.nodeId).mappedGroupCount)
        } finally {
            upgraded.close()
            context.deleteDatabase(dbName)
        }
    }
}
