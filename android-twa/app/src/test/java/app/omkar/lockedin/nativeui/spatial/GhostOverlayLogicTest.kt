package app.omkar.lockedin.nativeui.spatial

import app.omkar.lockedin.data.spatial.BrushEntity
import app.omkar.lockedin.data.spatial.ClusterPayloadEntity
import app.omkar.lockedin.data.spatial.PageClusterWithPayload
import app.omkar.lockedin.data.spatial.SpatialMemoryDao
import app.omkar.lockedin.data.spatial.SpatialMemoryDatabase
import app.omkar.lockedin.data.spatial.StrokeClusterEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * v3.5.46 G1–G4 pure-JVM unit tests:
 * - G1: R*-Tree bounds normalization/clamping, Stage 2 metadata overlap edge cases, IO dispatcher isolation.
 * - G2: 100ms debounce coalescing rapid viewport updates to a single R*-Tree query + immutable state.
 * - G3: Vertical partitioning enforcement (zero `SELECT *` in `SpatialMemoryDao`, Stage 2 prunes before BLOB fetch).
 */
class GhostOverlayLogicTest {

    private class TrackingSpatialDao(
        private val coarseResults: List<StrokeClusterEntity>,
        private val payloads: Map<Long, ClusterPayloadEntity>
    ) : SpatialMemoryDao {
        val stage1Calls = AtomicInteger(0)
        val stage3Calls = AtomicInteger(0)
        val lastFetchedIds = mutableListOf<Long>()
        @Volatile var stage1ThreadName: String = ""
        @Volatile var stage3ThreadName: String = ""

        override suspend fun upsertCluster(cluster: StrokeClusterEntity) {}
        override suspend fun upsertClusters(clusters: List<StrokeClusterEntity>) {}
        override suspend fun upsertPayload(payload: ClusterPayloadEntity) {}
        override suspend fun upsertPayloads(payloads: List<ClusterPayloadEntity>) {}
        override suspend fun upsertBrush(brush: BrushEntity) {}
        override suspend fun getBrush(brushFamilyId: String): BrushEntity? = null
        override suspend fun getCluster(clusterId: Long): StrokeClusterEntity? = null
        override suspend fun getPayload(clusterId: Long): ClusterPayloadEntity? = null
        override suspend fun deleteClusterById(clusterId: Long) {}
        override suspend fun deleteClustersForPage(pageId: Long) {}
        override suspend fun countClusters(): Int = coarseResults.size
        override suspend fun loadPageClusters(pageId: Long): List<PageClusterWithPayload> = emptyList()

        override suspend fun queryRegionClusters(
            queryMinX: Int,
            queryMaxX: Int,
            queryMinY: Int,
            queryMaxY: Int,
            topicId: Int,
            excludePageId: Long,
            limit: Int
        ): List<StrokeClusterEntity> {
            stage1Calls.incrementAndGet()
            stage1ThreadName = Thread.currentThread().name
            return coarseResults
        }

        override suspend fun loadPayloads(clusterIds: List<Long>): List<ClusterPayloadEntity> {
            stage3Calls.incrementAndGet()
            stage3ThreadName = Thread.currentThread().name
            synchronized(lastFetchedIds) {
                lastFetchedIds.clear()
                lastFetchedIds.addAll(clusterIds)
            }
            return clusterIds.mapNotNull { payloads[it] }
        }
    }

    @Test
    fun normalizeQueryBoundsClampsAndFixesInvertedRects() {
        val inverted = SpatialGeometryFilter.normalizeQueryBounds(
            rawMinX = 1_500_000,
            rawMaxX = -50,
            rawMinY = 400_000,
            rawMaxY = 200_000
        )
        assertEquals(0, inverted.minX)
        assertEquals(SpatialMemoryDatabase.COORD_SCALE, inverted.maxX)
        assertEquals(200_000, inverted.minY)
        assertEquals(400_000, inverted.maxY)
    }

    @Test
    fun metadataOverlapHandlesOverlappingTouchingDisjointAndFilters() {
        val query = SpatialBounds(100_000, 200_000, 100_000, 200_000)

        val overlapping = StrokeClusterEntity(1L, 2L, 5, 150_000, 250_000, 150_000, 250_000, 3, 100L, 0)
        val touchingEdge = StrokeClusterEntity(2L, 2L, 5, 200_000, 300_000, 100_000, 150_000, 3, 100L, 0)
        val disjoint = StrokeClusterEntity(3L, 2L, 5, 200_001, 300_000, 100_000, 200_000, 3, 100L, 0)
        val wrongTopic = StrokeClusterEntity(4L, 2L, 9, 120_000, 180_000, 120_000, 180_000, 3, 100L, 0)
        val activePage = StrokeClusterEntity(5L, 1L, 5, 120_000, 180_000, 120_000, 180_000, 3, 100L, 0)

        assertTrue(SpatialGeometryFilter.overlapsMetadataBounds(overlapping, query, topicId = 5, excludePageId = 1L))
        assertTrue(SpatialGeometryFilter.overlapsMetadataBounds(touchingEdge, query, topicId = 5, excludePageId = 1L))
        assertFalse(SpatialGeometryFilter.overlapsMetadataBounds(disjoint, query, topicId = 5, excludePageId = 1L))
        assertFalse(SpatialGeometryFilter.overlapsMetadataBounds(wrongTopic, query, topicId = 5, excludePageId = 1L))
        assertFalse(SpatialGeometryFilter.overlapsMetadataBounds(activePage, query, topicId = 5, excludePageId = 1L))
    }

    @Test
    fun stage2MetadataFilterPrunesBeforeFetchingBlobsOnIoDispatcher() = runBlocking {
        val hitBlob = StrokeInputBatchCodec.encode(
            listOf(SpatialStrokeBatch(1L, listOf(SpatialPoint(0.15f, 0.15f), SpatialPoint(0.18f, 0.18f))))
        )
        val cHit = StrokeClusterEntity(10L, 2L, 3, 100_000, 200_000, 100_000, 200_000, 1, 1000L, 0xFF112233.toInt())
        val cDisjoint = StrokeClusterEntity(11L, 3L, 3, 600_000, 700_000, 600_000, 700_000, 1, 1000L, 0)
        val cSamePage = StrokeClusterEntity(12L, 1L, 3, 100_000, 200_000, 100_000, 200_000, 1, 1000L, 0)

        // Return all 3 as simulated coarse hits; Stage 2 MUST drop cDisjoint & cSamePage before loadPayloads!
        val dao = TrackingSpatialDao(
            coarseResults = listOf(cHit, cDisjoint, cSamePage),
            payloads = mapOf(10L to ClusterPayloadEntity(10L, "pen", hitBlob))
        )
        val searcher = SpatialMemorySearcher(dao, Dispatchers.Default, Dispatchers.IO)
        val matches = searcher.searchRegion(100_000, 200_000, 100_000, 200_000, topicId = 3, excludePageId = 1L)

        assertEquals(1, dao.stage1Calls.get())
        assertEquals(1, dao.stage3Calls.get())
        assertEquals(listOf(10L), dao.lastFetchedIds)
        assertEquals(1, matches.size)
        assertEquals(10L, matches.single().clusterId)
        assertEquals(0xFF112233.toInt(), matches.single().colorHintArgb)
        assertFalse("Stage 1 must not execute on main thread", dao.stage1ThreadName.equals("main", ignoreCase = true))
        assertFalse("Stage 3 must not execute on main thread", dao.stage3ThreadName.equals("main", ignoreCase = true))
    }

    @Test
    fun ghostOverlayControllerDebouncesRapidViewportChangesToSingleQuery() = runBlocking {
        val hitBlob = StrokeInputBatchCodec.encode(
            listOf(SpatialStrokeBatch(7L, listOf(SpatialPoint(0.15f, 0.15f), SpatialPoint(0.17f, 0.17f))))
        )
        val cHit = StrokeClusterEntity(7L, 2L, 1, 100_000, 200_000, 100_000, 200_000, 1, 500L, 0xFF00AAFF.toInt())
        val dao = TrackingSpatialDao(
            coarseResults = listOf(cHit),
            payloads = mapOf(7L to ClusterPayloadEntity(7L, "pen", hitBlob))
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val controller = GhostOverlayController(
                searcher = SpatialMemorySearcher(dao, Dispatchers.Default, Dispatchers.IO),
                scope = scope,
                debounceMs = 100L
            )
            // Rapidly spam 10 viewport pans inside the 100ms debounce window.
            repeat(10) { step ->
                controller.onViewportChanged(
                    GhostViewportQuery(
                        minX = 100_000 + step * 100,
                        maxX = 200_000 + step * 100,
                        minY = 100_000,
                        maxY = 200_000,
                        topicId = 1,
                        excludePageId = 99L
                    )
                )
                delay(10L)
            }
            // Wait for final debounce window + query execution.
            var waited = 0
            while (controller.state.value.queryCount < 1L && waited < 2_000) {
                delay(20L)
                waited += 20
            }
            assertEquals("Debounce must coalesce 10 rapid pans into 1 query", 1, dao.stage1Calls.get())
            assertEquals(1L, controller.state.value.queryCount)
            assertEquals(1, controller.state.value.clusters.size)
            assertEquals(7L, controller.state.value.clusters.single().clusterId)

            controller.clear()
            assertTrue(controller.state.value.clusters.isEmpty())
            assertFalse(controller.state.value.isLoading)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun spatialMemoryDaoNeverUsesSelectStar() {
        val src = listOf(
            File("src/main/java/app/omkar/lockedin/data/spatial/SpatialMemoryDao.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/data/spatial/SpatialMemoryDao.kt")
        ).first { it.exists() }.readText()
        assertFalse(
            "SpatialMemoryDao must strictly avoid SELECT * to preserve vertical partitioning",
            Regex("""SELECT\s+\*""", RegexOption.IGNORE_CASE).containsMatchIn(src)
        )
    }
}
