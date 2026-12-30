package app.omkar.lockedin.data.spatial

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * v3.5.41 G3: Vertically partitioned spatial cluster metadata table.
 *
 * Coordinates are normalized to `[0..1_000_000]` integers to match the `rtree_i32` virtual table
 * with sub-millipixel precision while avoiding BLOB overflow I/O on metadata scans.
 */
@Entity(
    tableName = "stroke_clusters",
    indices = [
        Index(value = ["page_id"]),
        Index(value = ["topic_id", "updated_at_epoch_ms"])
    ]
)
data class StrokeClusterEntity(
    @PrimaryKey
    @ColumnInfo(name = "cluster_id")
    val clusterId: Long,
    @ColumnInfo(name = "page_id")
    val pageId: Long,
    @ColumnInfo(name = "topic_id")
    val topicId: Int,
    @ColumnInfo(name = "min_x")
    val minX: Int,
    @ColumnInfo(name = "max_x")
    val maxX: Int,
    @ColumnInfo(name = "min_y")
    val minY: Int,
    @ColumnInfo(name = "max_y")
    val maxY: Int,
    @ColumnInfo(name = "stroke_count")
    val strokeCount: Int,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @ColumnInfo(name = "color_hint_argb")
    val colorHintArgb: Int
)

/**
 * v3.5.41 G3: Cold compressed stroke payload table separated from hot cluster metadata.
 * Cascades deletion when its parent [StrokeClusterEntity] row is deleted.
 */
@Entity(
    tableName = "cluster_payloads",
    foreignKeys = [
        ForeignKey(
            entity = StrokeClusterEntity::class,
            parentColumns = ["cluster_id"],
            childColumns = ["cluster_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ClusterPayloadEntity(
    @PrimaryKey
    @ColumnInfo(name = "cluster_id")
    val clusterId: Long,
    @ColumnInfo(name = "brush_family_id")
    val brushFamilyId: String,
    @ColumnInfo(name = "strokes_blob", typeAffinity = ColumnInfo.BLOB)
    val strokesBlob: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ClusterPayloadEntity) return false
        return clusterId == other.clusterId &&
            brushFamilyId == other.brushFamilyId &&
            strokesBlob.contentEquals(other.strokesBlob)
    }

    override fun hashCode(): Int {
        var result = clusterId.hashCode()
        result = 31 * result + brushFamilyId.hashCode()
        result = 31 * result + strokesBlob.contentHashCode()
        return result
    }
}

/**
 * v3.5.41 G3: Shared brush family protobuf/binary blob catalog referenced by cluster payloads.
 */
@Entity(tableName = "brushes")
data class BrushEntity(
    @PrimaryKey
    @ColumnInfo(name = "brush_family_id")
    val brushFamilyId: String,
    @ColumnInfo(name = "family_proto_blob", typeAffinity = ColumnInfo.BLOB)
    val familyProtoBlob: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BrushEntity) return false
        return brushFamilyId == other.brushFamilyId &&
            familyProtoBlob.contentEquals(other.familyProtoBlob)
    }

    override fun hashCode(): Int {
        var result = brushFamilyId.hashCode()
        result = 31 * result + familyProtoBlob.contentHashCode()
        return result
    }
}

/**
 * Joined fast-path projection for active-page rendering (`loadPageClusters`).
 */
data class PageClusterWithPayload(
    @ColumnInfo(name = "cluster_id") val clusterId: Long,
    @ColumnInfo(name = "page_id") val pageId: Long,
    @ColumnInfo(name = "topic_id") val topicId: Int,
    @ColumnInfo(name = "min_x") val minX: Int,
    @ColumnInfo(name = "max_x") val maxX: Int,
    @ColumnInfo(name = "min_y") val minY: Int,
    @ColumnInfo(name = "max_y") val maxY: Int,
    @ColumnInfo(name = "stroke_count") val strokeCount: Int,
    @ColumnInfo(name = "updated_at_epoch_ms") val updatedAtEpochMs: Long,
    @ColumnInfo(name = "color_hint_argb") val colorHintArgb: Int,
    @ColumnInfo(name = "brush_family_id") val brushFamilyId: String?,
    @ColumnInfo(name = "strokes_blob") val strokesBlob: ByteArray?
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PageClusterWithPayload) return false
        return clusterId == other.clusterId &&
            pageId == other.pageId &&
            topicId == other.topicId &&
            minX == other.minX &&
            maxX == other.maxX &&
            minY == other.minY &&
            maxY == other.maxY &&
            strokeCount == other.strokeCount &&
            updatedAtEpochMs == other.updatedAtEpochMs &&
            colorHintArgb == other.colorHintArgb &&
            brushFamilyId == other.brushFamilyId &&
            (strokesBlob contentEquals other.strokesBlob)
    }

    override fun hashCode(): Int {
        var result = clusterId.hashCode()
        result = 31 * result + pageId.hashCode()
        result = 31 * result + topicId
        result = 31 * result + minX
        result = 31 * result + maxX
        result = 31 * result + minY
        result = 31 * result + maxY
        result = 31 * result + strokeCount
        result = 31 * result + updatedAtEpochMs.hashCode()
        result = 31 * result + colorHintArgb
        result = 31 * result + (brushFamilyId?.hashCode() ?: 0)
        result = 31 * result + (strokesBlob?.contentHashCode() ?: 0)
        return result
    }
}
