package app.omkar.lockedin.nativeui.spatial

import app.omkar.lockedin.data.spatial.SpatialMemoryDao
import app.omkar.lockedin.data.spatial.SpatialMemoryDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.zip.Deflater
import java.util.zip.InflaterInputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Compact normalized stroke point batch stored inside `cluster_payloads.strokes_blob`.
 */
data class SpatialPoint(val x: Float, val y: Float)

data class SpatialStrokeBatch(
    val strokeId: Long,
    val points: List<SpatialPoint>
)

data class SpatialBounds(
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int
) {
    fun overlaps(other: SpatialBounds): Boolean =
        maxX >= other.minX && minX <= other.maxX &&
            maxY >= other.minY && minY <= other.maxY
}

data class SpatialMatch(
    val clusterId: Long,
    val pageId: Long,
    val topicId: Int,
    val bounds: SpatialBounds,
    val strokes: List<SpatialStrokeBatch>
)

/**
 * Compact deflate-compressed binary codec for [SpatialStrokeBatch] lists.
 *
 * Format (uncompressed payload):
 * - byte version (`1`)
 * - int strokeCount
 * - per stroke: long strokeId, int pointCount, pointCount * (int normX, int normY)
 */
object StrokeInputBatchCodec {
    private const val FORMAT_VERSION: Byte = 1

    fun encode(strokes: List<SpatialStrokeBatch>): ByteArray {
        val raw = ByteArrayOutputStream(max(64, strokes.size * 32))
        DataOutputStream(raw).use { out ->
            out.writeByte(FORMAT_VERSION.toInt())
            out.writeInt(strokes.size)
            for (stroke in strokes) {
                out.writeLong(stroke.strokeId)
                out.writeInt(stroke.points.size)
                for (pt in stroke.points) {
                    out.writeInt(SpatialMemoryDatabase.normalizeCoord(pt.x))
                    out.writeInt(SpatialMemoryDatabase.normalizeCoord(pt.y))
                }
            }
        }
        val input = raw.toByteArray()
        val deflater = Deflater(Deflater.BEST_SPEED)
        deflater.setInput(input)
        deflater.finish()
        val compressed = ByteArrayOutputStream(input.size)
        val buffer = ByteArray(1024)
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            if (count > 0) compressed.write(buffer, 0, count)
        }
        deflater.end()
        return compressed.toByteArray()
    }

    fun decode(blob: ByteArray): List<SpatialStrokeBatch> {
        if (blob.isEmpty()) return emptyList()
        return InflaterInputStream(ByteArrayInputStream(blob)).use { inflater ->
            DataInputStream(inflater).use { input ->
                val version = input.readByte()
                if (version != FORMAT_VERSION) return emptyList()
                val strokeCount = input.readInt()
                if (strokeCount <= 0) return emptyList()
                val out = ArrayList<SpatialStrokeBatch>(strokeCount)
                repeat(strokeCount) {
                    val id = input.readLong()
                    val pointCount = input.readInt()
                    val pts = ArrayList<SpatialPoint>(pointCount.coerceAtLeast(0))
                    repeat(pointCount) {
                        val x = SpatialMemoryDatabase.denormalizeCoord(input.readInt())
                        val y = SpatialMemoryDatabase.denormalizeCoord(input.readInt())
                        pts.add(SpatialPoint(x, y))
                    }
                    out.add(SpatialStrokeBatch(id, pts))
                }
                out
            }
        }
    }
}

/**
 * Exact in-memory geometry predicates for Stage 3 filtering.
 */
object SpatialGeometryFilter {

    /**
     * Standard even-odd ray-casting point-in-polygon check in normalized `[0..1]` space.
     */
    fun isPointInPolygon(px: Float, py: Float, polygon: List<SpatialPoint>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val pi = polygon[i]
            val pj = polygon[j]
            val intersects = ((pi.y > py) != (pj.y > py)) &&
                (px < (pj.x - pi.x) * (py - pi.y) / (pj.y - pi.y + 1e-12f) + pi.x)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun computeNormalizedPolygonBounds(polygon: List<SpatialPoint>): SpatialBounds {
        var minX = 1f
        var maxX = 0f
        var minY = 1f
        var maxY = 0f
        for (p in polygon) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        return SpatialBounds(
            minX = SpatialMemoryDatabase.normalizeCoord(minX),
            maxX = SpatialMemoryDatabase.normalizeCoord(maxX),
            minY = SpatialMemoryDatabase.normalizeCoord(minY),
            maxY = SpatialMemoryDatabase.normalizeCoord(maxY)
        )
    }

    fun strokeBatchOverlapsRect(
        strokes: List<SpatialStrokeBatch>,
        queryRect: SpatialBounds
    ): Boolean {
        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            var minX = Int.MAX_VALUE
            var maxX = Int.MIN_VALUE
            var minY = Int.MAX_VALUE
            var maxY = Int.MIN_VALUE
            for (pt in stroke.points) {
                val nx = SpatialMemoryDatabase.normalizeCoord(pt.x)
                val ny = SpatialMemoryDatabase.normalizeCoord(pt.y)
                if (nx < minX) minX = nx
                if (nx > maxX) maxX = nx
                if (ny < minY) minY = ny
                if (ny > maxY) maxY = ny
            }
            if (maxX >= queryRect.minX && minX <= queryRect.maxX &&
                maxY >= queryRect.minY && minY <= queryRect.maxY
            ) {
                return true
            }
        }
        return false
    }

    fun strokeBatchIntersectsPolygon(
        strokes: List<SpatialStrokeBatch>,
        polygon: List<SpatialPoint>
    ): Boolean {
        if (polygon.size < 3) return false
        for (stroke in strokes) {
            val pts = stroke.points
            if (pts.isEmpty()) continue
            for (pt in pts) {
                if (isPointInPolygon(pt.x, pt.y, polygon)) return true
            }
            for (i in 0 until pts.lastIndex) {
                val a = pts[i]
                val b = pts[i + 1]
                if (segmentIntersectsPolygonBoundary(a, b, polygon)) return true
            }
        }
        return false
    }

    private fun segmentIntersectsPolygonBoundary(
        a: SpatialPoint,
        b: SpatialPoint,
        polygon: List<SpatialPoint>
    ): Boolean {
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            if (segmentsIntersect(a, b, polygon[j], polygon[i])) return true
            j = i
        }
        return false
    }

    private fun segmentsIntersect(
        a: SpatialPoint,
        b: SpatialPoint,
        c: SpatialPoint,
        d: SpatialPoint
    ): Boolean {
        val o1 = orientation(a, b, c)
        val o2 = orientation(a, b, d)
        val o3 = orientation(c, d, a)
        val o4 = orientation(c, d, b)
        if (o1 != o2 && o3 != o4) return true
        return (o1 == 0 && onSegment(a, c, b)) ||
            (o2 == 0 && onSegment(a, d, b)) ||
            (o3 == 0 && onSegment(c, a, d)) ||
            (o4 == 0 && onSegment(c, b, d))
    }

    private fun orientation(p: SpatialPoint, q: SpatialPoint, r: SpatialPoint): Int {
        val value = (q.y - p.y) * (r.x - q.x) - (q.x - p.x) * (r.y - q.y)
        return when {
            value > 1e-7f -> 1
            value < -1e-7f -> -1
            else -> 0
        }
    }

    private fun onSegment(p: SpatialPoint, q: SpatialPoint, r: SpatialPoint): Boolean =
        q.x <= max(p.x, r.x) + 1e-6f && q.x >= min(p.x, r.x) - 1e-6f &&
            q.y <= max(p.y, r.y) + 1e-6f && q.y >= min(p.y, r.y) - 1e-6f
}

/**
 * v3.5.41 G5: Two-stage offline Spatial Memory search pipeline.
 *
 * - Stage 1: Coarse 3D R*-Tree overlap lookup (`queryRegionClusters`, metadata only).
 * - Stage 2: Fetch compressed BLOB payloads strictly for winning cluster IDs (`loadPayloads`).
 * - Stage 3: Decode `StrokeInputBatch` payloads on [computeDispatcher] (`Dispatchers.Default`)
 *   and apply exact AABB overlap (rectangular) or ray-casting point-in-polygon (freehand lasso).
 */
class SpatialMemorySearcher(
    private val dao: SpatialMemoryDao,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    /**
     * Searches cross-page stroke clusters matching either a rectangular bounding box or an
     * optional freehand [lassoPolygon] (in normalized `[0..1]` space).
     */
    suspend fun searchRegion(
        queryMinX: Int,
        queryMaxX: Int,
        queryMinY: Int,
        queryMaxY: Int,
        topicId: Int = -1,
        excludePageId: Long = -1L,
        limit: Int = DEFAULT_LIMIT,
        lassoPolygon: List<SpatialPoint>? = null
    ): List<SpatialMatch> {
        val useLasso = lassoPolygon != null && lassoPolygon.size >= 3
        val coarseBounds = if (useLasso) {
            SpatialGeometryFilter.computeNormalizedPolygonBounds(lassoPolygon!!)
        } else {
            SpatialBounds(queryMinX, queryMaxX, queryMinY, queryMaxY)
        }

        // Stage 1: Coarse R*-Tree lookup (metadata only, zero BLOB overflow I/O).
        val candidates = dao.queryRegionClusters(
            queryMinX = coarseBounds.minX,
            queryMaxX = coarseBounds.maxX,
            queryMinY = coarseBounds.minY,
            queryMaxY = coarseBounds.maxY,
            topicId = topicId,
            excludePageId = excludePageId,
            limit = limit.coerceIn(1, MAX_LIMIT)
        )
        if (candidates.isEmpty()) return emptyList()

        // Stage 2: Fetch BLOB payloads strictly for winning candidate IDs.
        val payloads = dao.loadPayloads(candidates.map { it.clusterId })
            .associateBy { it.clusterId }

        // Stage 3: Decode payloads & run exact geometry filtering on Dispatchers.Default.
        return withContext(computeDispatcher) {
            val matches = ArrayList<SpatialMatch>(candidates.size)
            for (cluster in candidates) {
                val payload = payloads[cluster.clusterId] ?: continue
                val strokes = runCatching { StrokeInputBatchCodec.decode(payload.strokesBlob) }
                    .getOrNull() ?: continue
                val exactHit = if (useLasso) {
                    SpatialGeometryFilter.strokeBatchIntersectsPolygon(strokes, lassoPolygon!!)
                } else {
                    SpatialGeometryFilter.strokeBatchOverlapsRect(strokes, coarseBounds)
                }
                if (exactHit) {
                    matches.add(
                        SpatialMatch(
                            clusterId = cluster.clusterId,
                            pageId = cluster.pageId,
                            topicId = cluster.topicId,
                            bounds = SpatialBounds(
                                minX = cluster.minX,
                                maxX = cluster.maxX,
                                minY = cluster.minY,
                                maxY = cluster.maxY
                            ),
                            strokes = strokes
                        )
                    )
                }
            }
            matches
        }
    }

    companion object {
        const val DEFAULT_LIMIT = 12
        const val MAX_LIMIT = 64
    }
}
