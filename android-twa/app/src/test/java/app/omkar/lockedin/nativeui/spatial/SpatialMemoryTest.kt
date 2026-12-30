package app.omkar.lockedin.nativeui.spatial

import app.omkar.lockedin.data.spatial.BrushEntity
import app.omkar.lockedin.data.spatial.ClusterPayloadEntity
import app.omkar.lockedin.data.spatial.PageClusterWithPayload
import app.omkar.lockedin.data.spatial.SpatialMemoryDao
import app.omkar.lockedin.data.spatial.SpatialMemoryDatabase
import app.omkar.lockedin.data.spatial.StrokeClusterEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.system.measureTimeMillis

/**
 * v3.5.41 G5 pure-JVM tests:
 * - Normalized `[0..1,000,000]` coordinates + binary `StrokeInputBatchCodec` round-trip.
 * - Stage 1 R*-Tree-equivalent pruning (>=99% pruned on 500,000-stroke corpus).
 * - Stage 3 exact geometry filter discards bounding-box false positives (rect + lasso ray-cast).
 * - Search latency `< 100ms` across a 500,000-stroke corpus.
 */
class SpatialMemoryTest {

    private class InMemoryRtreeDao(
        private val clusters: List<StrokeClusterEntity>,
        private val payloads: Map<Long, ClusterPayloadEntity>
    ) : SpatialMemoryDao {
        var lastCandidateCount: Int = 0
        var lastPayloadFetchCount: Int = 0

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
        override suspend fun countClusters(): Int = clusters.size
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
            val hits = clusters.asSequence()
                .filter { c ->
                    c.maxX >= queryMinX && c.minX <= queryMaxX &&
                        c.maxY >= queryMinY && c.minY <= queryMaxY &&
                        (topicId < 0 || c.topicId == topicId) &&
                        c.pageId != excludePageId
                }
                .sortedByDescending { it.updatedAtEpochMs }
                .take(limit)
                .toList()
            lastCandidateCount = hits.size
            return hits
        }

        override suspend fun loadPayloads(clusterIds: List<Long>): List<ClusterPayloadEntity> {
            lastPayloadFetchCount = clusterIds.size
            return clusterIds.mapNotNull { payloads[it] }
        }
    }

    @Test
    fun codecRoundTripsNormalizedCoordinatesWithSubMillipixelAccuracy() {
        val original = listOf(
            SpatialStrokeBatch(
                strokeId = 101L,
                points = listOf(
                    SpatialPoint(0.123456f, 0.654321f),
                    SpatialPoint(0.500001f, 0.999999f)
                )
            )
        )
        val blob = StrokeInputBatchCodec.encode(original)
        val decoded = StrokeInputBatchCodec.decode(blob)
        assertEquals(1, decoded.size)
        assertEquals(101L, decoded[0].strokeId)
        assertEquals(0.123456f, decoded[0].points[0].x, 1e-5f)
        assertEquals(0.654321f, decoded[0].points[0].y, 1e-5f)
        assertEquals(0.999999f, decoded[0].points[1].y, 1e-5f)
    }

    @Test
    fun stage3ExactGeometryRejectsBoundingBoxFalsePositivesForLassoAndRect() {
        // Triangular lasso in top-left quadrant of box [0.1..0.3, 0.1..0.3]
        val triangleLasso = listOf(
            SpatialPoint(0.10f, 0.10f),
            SpatialPoint(0.30f, 0.10f),
            SpatialPoint(0.10f, 0.30f)
        )
        // Stroke sits in bottom-right corner of bbox (0.27, 0.27) — outside the triangle!
        val falsePositiveStrokes = listOf(
            SpatialStrokeBatch(1L, listOf(SpatialPoint(0.26f, 0.26f), SpatialPoint(0.29f, 0.29f)))
        )
        // Stroke sits inside triangle at (0.14, 0.14)
        val truePositiveStrokes = listOf(
            SpatialStrokeBatch(2L, listOf(SpatialPoint(0.13f, 0.13f), SpatialPoint(0.16f, 0.15f)))
        )

        assertFalse(SpatialGeometryFilter.strokeBatchIntersectsPolygon(falsePositiveStrokes, triangleLasso))
        assertTrue(SpatialGeometryFilter.strokeBatchIntersectsPolygon(truePositiveStrokes, triangleLasso))

        val rect = SpatialBounds(
            SpatialMemoryDatabase.normalizeCoord(0.10f),
            SpatialMemoryDatabase.normalizeCoord(0.20f),
            SpatialMemoryDatabase.normalizeCoord(0.10f),
            SpatialMemoryDatabase.normalizeCoord(0.20f)
        )
        assertFalse(SpatialGeometryFilter.strokeBatchOverlapsRect(falsePositiveStrokes, rect))
        assertTrue(SpatialGeometryFilter.strokeBatchOverlapsRect(truePositiveStrokes, rect))
    }

    @Test
    fun twoStageSearchPrunes99PercentAndCompletesUnder100MsOn500kStrokeCorpus(): Unit = runBlocking {
        // 5,000 clusters x 100 strokes each = 500,000 strokes across a 100x50 grid of pages/regions.
        val clusterCount = 5_000
        val strokesPerCluster = 100
        val clusters = ArrayList<StrokeClusterEntity>(clusterCount)
        val payloads = HashMap<Long, ClusterPayloadEntity>(32)

        // Reusable encoded blob for true-positive and false-positive target clusters.
        val hitStrokes = List(strokesPerCluster) { i ->
            SpatialStrokeBatch(i.toLong(), listOf(SpatialPoint(0.12f, 0.12f), SpatialPoint(0.14f, 0.14f)))
        }
        val falsePositiveStrokes = List(strokesPerCluster) { i ->
            // Placed inside bbox corner [0.18..0.19, 0.18..0.19], outside the triangular lasso!
            SpatialStrokeBatch(i.toLong(), listOf(SpatialPoint(0.185f, 0.185f), SpatialPoint(0.195f, 0.195f)))
        }
        val hitBlob = StrokeInputBatchCodec.encode(hitStrokes)
        val fpBlob = StrokeInputBatchCodec.encode(falsePositiveStrokes)

        for (i in 0 until clusterCount) {
            val id = i.toLong() + 1L
            val pageId = (i / 10).toLong() + 1L
            when (i) {
                42 -> {
                    // True hit on page 5, topic 7
                    clusters.add(StrokeClusterEntity(id, pageId, 7, 100_000, 200_000, 100_000, 200_000, strokesPerCluster, 10_000L, 0xFF000000.toInt()))
                    payloads[id] = ClusterPayloadEntity(id, "pen-default", hitBlob)
                }
                99 -> {
                    // Coarse bbox false positive on page 10, topic 7
                    clusters.add(StrokeClusterEntity(id, pageId, 7, 100_000, 200_000, 100_000, 200_000, strokesPerCluster, 9_999L, 0xFF000000.toInt()))
                    payloads[id] = ClusterPayloadEntity(id, "pen-default", fpBlob)
                }
                105 -> {
                    // Excluded active page hit (page 11, topic 7)
                    clusters.add(StrokeClusterEntity(id, 11L, 7, 100_000, 200_000, 100_000, 200_000, strokesPerCluster, 11_000L, 0xFF000000.toInt()))
                    payloads[id] = ClusterPayloadEntity(id, "pen-default", hitBlob)
                }
                else -> {
                    // Scattered far from query region [0.1..0.2, 0.1..0.2]
                    val minX = 300_000 + (i % 60) * 10_000
                    val minY = 300_000 + (i / 60) % 60 * 10_000
                    clusters.add(StrokeClusterEntity(id, pageId, i % 10, minX, minX + 8_000, minY, minY + 8_000, strokesPerCluster, i.toLong(), 0xFF111111.toInt()))
                }
            }
        }
        assertEquals(500_000L, clusters.sumOf { it.strokeCount.toLong() })

        val dao = InMemoryRtreeDao(clusters, payloads)
        val searcher = SpatialMemorySearcher(dao, Dispatchers.Default)
        val lasso = listOf(
            SpatialPoint(0.10f, 0.10f),
            SpatialPoint(0.20f, 0.10f),
            SpatialPoint(0.10f, 0.20f)
        )

        var matches: List<SpatialMatch> = emptyList()
        val elapsedMs = measureTimeMillis {
            matches = searcher.searchRegion(
                queryMinX = 100_000,
                queryMaxX = 200_000,
                queryMinY = 100_000,
                queryMaxY = 200_000,
                topicId = 7,
                excludePageId = 11L,
                limit = 12,
                lassoPolygon = lasso
            )
        }

        val prunedRatio = 1.0 - (dao.lastCandidateCount.toDouble() / clusterCount.toDouble())
        assertTrue("Expected >=99% pruning, got $prunedRatio (${dao.lastCandidateCount}/$clusterCount)", prunedRatio >= 0.99)
        assertEquals("Stage 2 must fetch BLOBs only for winning Stage 1 candidates", dao.lastCandidateCount, dao.lastPayloadFetchCount)
        assertEquals("Expected exact hit only (false positive & active page excluded)", 1, matches.size)
        assertEquals(43L, matches.single().clusterId)
        assertTrue("Expected search < 100ms on 500k-stroke corpus, got ${elapsedMs}ms", elapsedMs < 100L)
    }
}
