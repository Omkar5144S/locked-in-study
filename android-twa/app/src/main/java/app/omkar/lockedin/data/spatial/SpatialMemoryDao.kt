package app.omkar.lockedin.data.spatial

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.SkipQueryVerification
import androidx.room.Transaction

/**
 * v3.5.41 G5: Two-stage Spatial Memory DAO.
 *
 * - [loadPageClusters]: Active-page B-tree fast path bypassing R*-Tree.
 * - [queryRegionClusters]: Stage 1 coarse 3D R*-Tree overlap scan (metadata only, zero BLOB I/O).
 * - [loadPayloads]: Stage 2 compressed BLOB fetch strictly for winning cluster IDs.
 */
@Dao
interface SpatialMemoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCluster(cluster: StrokeClusterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClusters(clusters: List<StrokeClusterEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayload(payload: ClusterPayloadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayloads(payloads: List<ClusterPayloadEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBrush(brush: BrushEntity)

    @Query("SELECT brush_family_id, family_proto_blob FROM brushes WHERE brush_family_id = :brushFamilyId LIMIT 1")
    suspend fun getBrush(brushFamilyId: String): BrushEntity?

    @Query(
        """
        SELECT cluster_id, page_id, topic_id, min_x, max_x, min_y, max_y,
               stroke_count, updated_at_epoch_ms, color_hint_argb
        FROM stroke_clusters
        WHERE cluster_id = :clusterId
        LIMIT 1
        """
    )
    suspend fun getCluster(clusterId: Long): StrokeClusterEntity?

    @Query("SELECT cluster_id, brush_family_id, strokes_blob FROM cluster_payloads WHERE cluster_id = :clusterId LIMIT 1")
    suspend fun getPayload(clusterId: Long): ClusterPayloadEntity?

    @Query("DELETE FROM stroke_clusters WHERE cluster_id = :clusterId")
    suspend fun deleteClusterById(clusterId: Long)

    @Query("DELETE FROM stroke_clusters WHERE page_id = :pageId")
    suspend fun deleteClustersForPage(pageId: Long)

    @Query("SELECT COUNT(*) FROM stroke_clusters")
    suspend fun countClusters(): Int

    @Transaction
    suspend fun upsertClusterWithPayload(
        cluster: StrokeClusterEntity,
        payload: ClusterPayloadEntity
    ) {
        upsertCluster(cluster)
        upsertPayload(payload)
    }

    /**
     * Fast path for active page rendering: uses B-tree index on `page_id` and bypasses R*-Tree.
     */
    @Query(
        """
        SELECT c.cluster_id, c.page_id, c.topic_id, c.min_x, c.max_x, c.min_y, c.max_y,
               c.stroke_count, c.updated_at_epoch_ms, c.color_hint_argb,
               p.brush_family_id, p.strokes_blob
        FROM stroke_clusters c
        LEFT JOIN cluster_payloads p ON p.cluster_id = c.cluster_id
        WHERE c.page_id = :pageId
        ORDER BY c.updated_at_epoch_ms ASC
        """
    )
    suspend fun loadPageClusters(pageId: Long): List<PageClusterWithPayload>

    /**
     * Stage 1 coarse 3D R*-Tree overlap lookup (metadata only, zero BLOB overflow I/O).
     * Excludes [excludePageId], orders by recency, and caps at [limit] (default 12).
     * Pass `topicId = -1` to search across all topics.
     */
    @SkipQueryVerification
    @Query(
        """
        SELECT c.cluster_id, c.page_id, c.topic_id, c.min_x, c.max_x, c.min_y, c.max_y,
               c.stroke_count, c.updated_at_epoch_ms, c.color_hint_argb
        FROM cluster_rtree r
        INNER JOIN stroke_clusters c ON c.cluster_id = r.cluster_id
        WHERE r.max_x >= :queryMinX AND r.min_x <= :queryMaxX
          AND r.max_y >= :queryMinY AND r.min_y <= :queryMaxY
          AND (:topicId < 0 OR (r.max_topic >= :topicId AND r.min_topic <= :topicId))
          AND c.page_id != :excludePageId
        ORDER BY c.updated_at_epoch_ms DESC
        LIMIT :limit
        """
    )
    suspend fun queryRegionClusters(
        queryMinX: Int,
        queryMaxX: Int,
        queryMinY: Int,
        queryMaxY: Int,
        topicId: Int = -1,
        excludePageId: Long = -1L,
        limit: Int = 12
    ): List<StrokeClusterEntity>

    /**
     * Stage 2: Fetches compressed BLOB payloads strictly for winning cluster IDs.
     */
    @Query("SELECT cluster_id, brush_family_id, strokes_blob FROM cluster_payloads WHERE cluster_id IN (:clusterIds)")
    suspend fun loadPayloads(clusterIds: List<Long>): List<ClusterPayloadEntity>
}
