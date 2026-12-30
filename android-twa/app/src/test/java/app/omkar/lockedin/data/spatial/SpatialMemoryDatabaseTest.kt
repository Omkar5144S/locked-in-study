package app.omkar.lockedin.data.spatial

import android.content.Context
import androidx.room.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.omkar.lockedin.nativeui.spatial.SpatialMemorySearcher
import app.omkar.lockedin.nativeui.spatial.SpatialPoint
import app.omkar.lockedin.nativeui.spatial.SpatialStrokeBatch
import app.omkar.lockedin.nativeui.spatial.StrokeInputBatchCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v3.5.41 G2–G5 Robolectric test:
 * - Verifies `BundledSQLiteDriver` is active with WAL mode & PRAGMAs.
 * - Verifies vertically partitioned schema (`stroke_clusters`, `cluster_payloads`, `brushes`) and FK CASCADE delete.
 * - Verifies `cluster_rtree` (`rtree_i32`) exists and `trg_cluster_ai`/`au`/`ad` triggers fire properly.
 * - Verifies `loadPageClusters` fast path and two-stage `SpatialMemorySearcher` with lasso false-positive rejection.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SpatialMemoryDatabaseTest {

    private suspend fun querySingleString(db: SpatialMemoryDatabase, sql: String): String {
        var result = ""
        db.useReaderConnection { transactor ->
            transactor.usePrepared(sql) { stmt ->
                if (stmt.step()) {
                    result = stmt.getText(0)
                }
            }
        }
        return result
    }

    private suspend fun querySingleLong(db: SpatialMemoryDatabase, sql: String): Long {
        var result = -1L
        db.useReaderConnection { transactor ->
            transactor.usePrepared(sql) { stmt ->
                if (stmt.step()) {
                    result = stmt.getLong(0)
                }
            }
        }
        return result
    }

    @Test
    fun bundledDriverWalPragmasFkCascadeRtreeTriggersAndTwoStageSearch(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "spatial_memory_test_v3541.db"
        context.deleteDatabase(dbName)
        // Verify BundledSQLiteDriver class is bundled and configured as the production default.
        assertEquals("androidx.sqlite.driver.bundled.BundledSQLiteDriver", BundledSQLiteDriver::class.java.name)
        val dbFileSrc = listOf(
            java.io.File("src/main/java/app/omkar/lockedin/data/spatial/SpatialMemoryDatabase.kt"),
            java.io.File("android-twa/app/src/main/java/app/omkar/lockedin/data/spatial/SpatialMemoryDatabase.kt")
        ).first { it.exists() }.readText()
        assertTrue(dbFileSrc.contains("driver: SQLiteDriver = BundledSQLiteDriver()"))
        // Runs real BundledSQLiteDriver (via sqlite-bundled-jvm host natives on unit-test classpath).
        val db = SpatialMemoryDatabase.build(context, name = dbName)
        try {
            val dao = db.spatialMemoryDao()
            // Force open via query so onCreate + onOpen run immediately.
            assertEquals(0, dao.countClusters())

            // G2: Verify WAL mode & PRAGMAs via SQLiteConnection.
            assertEquals("wal", querySingleString(db, "PRAGMA journal_mode").lowercase())
            assertEquals(1L, querySingleLong(db, "PRAGMA synchronous")) // NORMAL
            assertEquals(5000L, querySingleLong(db, "PRAGMA busy_timeout"))
            assertEquals(1000L, querySingleLong(db, "PRAGMA wal_autocheckpoint"))
            assertEquals(1L, querySingleLong(db, "PRAGMA foreign_keys"))

            // G4: Verify cluster_rtree virtual table and all 3 triggers exist.
            val rtreeSql = querySingleString(
                db,
                "SELECT sql FROM sqlite_master WHERE type='table' AND name='cluster_rtree'"
            )
            assertTrue("Expected rtree_i32 virtual table, got: $rtreeSql", rtreeSql.contains("rtree_i32", ignoreCase = true))
            val triggerCount = querySingleLong(
                db,
                "SELECT COUNT(*) FROM sqlite_master WHERE type='trigger' AND name IN ('trg_cluster_ai','trg_cluster_au','trg_cluster_ad')"
            )
            assertEquals(3L, triggerCount)

            // G3: BrushEntity BLOB round-trip.
            val brushBytes = byteArrayOf(1, 2, 3, 4, 5)
            val brush = BrushEntity("pen-gel", brushBytes)
            dao.upsertBrush(brush)
            assertEquals(brush, dao.getBrush("pen-gel"))

            // G3/G4: Insert cluster + payload -> triggers populate cluster_rtree.
            val hitBlob = StrokeInputBatchCodec.encode(
                listOf(SpatialStrokeBatch(1L, listOf(SpatialPoint(0.12f, 0.12f), SpatialPoint(0.14f, 0.14f))))
            )
            val fpBlob = StrokeInputBatchCodec.encode(
                listOf(SpatialStrokeBatch(2L, listOf(SpatialPoint(0.185f, 0.185f), SpatialPoint(0.195f, 0.195f))))
            )
            val cHit = StrokeClusterEntity(1L, pageId = 2L, topicId = 5, minX = 100_000, maxX = 200_000, minY = 100_000, maxY = 200_000, strokeCount = 1, updatedAtEpochMs = 2_000L, colorHintArgb = 0xFF000000.toInt())
            val cFp = StrokeClusterEntity(2L, pageId = 3L, topicId = 5, minX = 100_000, maxX = 200_000, minY = 100_000, maxY = 200_000, strokeCount = 1, updatedAtEpochMs = 1_500L, colorHintArgb = 0xFF000000.toInt())
            val cActive = StrokeClusterEntity(3L, pageId = 1L, topicId = 5, minX = 100_000, maxX = 200_000, minY = 100_000, maxY = 200_000, strokeCount = 1, updatedAtEpochMs = 3_000L, colorHintArgb = 0xFF000000.toInt())

            dao.upsertClusterWithPayload(cHit, ClusterPayloadEntity(1L, "pen-gel", hitBlob))
            dao.upsertClusterWithPayload(cFp, ClusterPayloadEntity(2L, "pen-gel", fpBlob))
            dao.upsertClusterWithPayload(cActive, ClusterPayloadEntity(3L, "pen-gel", hitBlob))
            assertEquals(3L, querySingleLong(db, "SELECT COUNT(*) FROM cluster_rtree"))

            // G5: Fast-path active-page load bypasses R*-Tree.
            val page1 = dao.loadPageClusters(1L)
            assertEquals(1, page1.size)
            assertEquals(3L, page1.single().clusterId)
            assertNotNull(page1.single().strokesBlob)

            // G5: Two-stage search with triangular lasso excludes active page & false positive.
            val searcher = SpatialMemorySearcher(dao, Dispatchers.Default)
            val lasso = listOf(
                SpatialPoint(0.10f, 0.10f),
                SpatialPoint(0.20f, 0.10f),
                SpatialPoint(0.10f, 0.20f)
            )
            val matches = searcher.searchRegion(
                queryMinX = 100_000,
                queryMaxX = 200_000,
                queryMinY = 100_000,
                queryMaxY = 200_000,
                topicId = 5,
                excludePageId = 1L,
                limit = 12,
                lassoPolygon = lasso
            )
            assertEquals(1, matches.size)
            assertEquals(1L, matches.single().clusterId)

            // G4: UPDATE trigger (`trg_cluster_au`) moves cluster 1 out of query region and changes topic.
            val movedHit = cHit.copy(minX = 700_000, maxX = 800_000, topicId = 9)
            dao.upsertCluster(movedHit)
            assertEquals(700_000L, querySingleLong(db, "SELECT min_x FROM cluster_rtree WHERE cluster_id = 1"))
            assertEquals(9L, querySingleLong(db, "SELECT min_topic FROM cluster_rtree WHERE cluster_id = 1"))

            // G3 + G4: DELETE cascades to cluster_payloads and trg_cluster_ad deletes from cluster_rtree.
            dao.deleteClusterById(1L)
            assertNull("FK CASCADE must delete cluster_payloads row", dao.getPayload(1L))
            assertEquals(0L, querySingleLong(db, "SELECT COUNT(*) FROM cluster_rtree WHERE cluster_id = 1"))
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun onOpenDoesNotReExecuteDdlAfterInitialCreation(): Unit = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "spatial_memory_reopen_v3542.db"
        context.deleteDatabase(dbName)

        var ddlCreateCount = 0
        var openCount = 0

        val cb = SpatialMemoryDatabase.createCallback(
            onDdlCreated = { ddlCreateCount++ },
            onOpened = { openCount++ }
        )

        val db1 = androidx.room.Room.databaseBuilder(context, SpatialMemoryDatabase::class.java, dbName)
            .setDriver(BundledSQLiteDriver())
            .addCallback(cb)
            .build()
        try {
            assertEquals(0, db1.spatialMemoryDao().countClusters())
            assertEquals("DDL must run once on initial creation", 1, ddlCreateCount)
            assertEquals(1, openCount)
        } finally {
            db1.close()
        }

        val db2 = androidx.room.Room.databaseBuilder(context, SpatialMemoryDatabase::class.java, dbName)
            .setDriver(BundledSQLiteDriver())
            .addCallback(cb)
            .build()
        try {
            assertEquals(0, db2.spatialMemoryDao().countClusters())
            assertEquals("onOpen must NOT re-execute DDL on reopen", 1, ddlCreateCount)
            assertEquals(2, openCount)
            val triggerCount = querySingleLong(
                db2,
                "SELECT COUNT(*) FROM sqlite_master WHERE type='trigger' AND name IN ('trg_cluster_ai','trg_cluster_au','trg_cluster_ad')"
            )
            assertEquals(3L, triggerCount)
        } finally {
            db2.close()
            context.deleteDatabase(dbName)
        }
    }
}
