package app.omkar.lockedin.nativeui.syllabus

import app.omkar.lockedin.data.db.StrokeGroupEntity
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * v3.5.38 G1: Tier 0 spatial classification for clustered handwritten strokes.
 */
enum class StrokeGroupKind {
    TEXT_LINE,
    DIAGRAM,
    MARGIN_DOODLE
}

/**
 * Index lifecycle state stored in `stroke_groups.index_state`.
 */
object StrokeGroupIndexState {
    const val DIRTY = 0
    const val INDEXED = 1
    const val SKIPPED = 2
}

/**
 * Normalized axis-aligned bounding box `[0f, 1f]` for a stroke or cluster.
 */
data class StrokeBoundsRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val area: Float get() = width * height
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun union(other: StrokeBoundsRect): StrokeBoundsRect = StrokeBoundsRect(
        left = min(left, other.left),
        top = min(top, other.top),
        right = max(right, other.right),
        bottom = max(bottom, other.bottom)
    )

    fun overlaps(other: StrokeBoundsRect, padX: Float = 0f, padY: Float = 0f): Boolean =
        right + padX >= other.left &&
            left - padX <= other.right &&
            bottom + padY >= other.top &&
            top - padY <= other.bottom
}

/**
 * In-memory Tier 0 stroke cluster produced on `Dispatchers.Default`.
 */
data class StrokeGroup(
    val id: String,
    val pageId: String,
    val notebookId: String,
    val kind: StrokeGroupKind,
    val bounds: StrokeBoundsRect,
    val strokeIds: List<String>,
    val indexState: Int = StrokeGroupIndexState.DIRTY,
    val detectedShapeTag: String? = null,
    val updatedAtMs: Long = 0L,
    val recognizedText: String? = null
) {
    fun toEntity(): StrokeGroupEntity = StrokeGroupEntity(
        id = id,
        pageId = pageId,
        notebookId = notebookId,
        kind = kind.name,
        left = bounds.left,
        top = bounds.top,
        right = bounds.right,
        bottom = bounds.bottom,
        strokeIdsCsv = strokeIds.joinToString(","),
        indexState = indexState,
        detectedShapeTag = detectedShapeTag,
        updatedAtMs = updatedAtMs,
        recognizedText = recognizedText
    )
}

/**
 * Pure-Kotlin lightweight spatial clustering for Living Syllabus Tier 0.
 * Groups strokes via Union-Find using bounding-box overlap and vertical centroid alignment.
 */
object StrokeSpatialGrouper {
    const val TEXT_MAX_HEIGHT = 0.085f
    const val TEXT_MAX_H_GAP = 0.085f
    const val DIAGRAM_OVERLAP_PAD_X = 0.015f
    const val DIAGRAM_OVERLAP_PAD_Y = 0.012f
    const val DIAGRAM_MIN_HEIGHT = 0.095f
    const val DIAGRAM_MIN_AREA = 0.0055f

    private data class BoundedStroke(
        val stroke: SharedStroke,
        val bounds: StrokeBoundsRect
    )

    fun computeStrokeBounds(stroke: SharedStroke): StrokeBoundsRect? {
        val pts = stroke.points
        if (pts.isEmpty()) return null
        var minX = pts[0].x
        var minY = pts[0].y
        var maxX = pts[0].x
        var maxY = pts[0].y
        for (i in 1 until pts.size) {
            val p = pts[i]
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        return StrokeBoundsRect(minX, minY, maxX, maxY)
    }

    /**
     * Groups finalized non-eraser strokes into [StrokeGroupKind.TEXT_LINE],
     * [StrokeGroupKind.DIAGRAM], or [StrokeGroupKind.MARGIN_DOODLE].
     */
    fun groupStrokes(
        strokes: List<SharedStroke>,
        pageId: String,
        notebookId: String,
        nowMs: Long = 0L
    ): List<StrokeGroup> {
        val items = ArrayList<BoundedStroke>(strokes.size)
        for (s in strokes) {
            if (s.isEraser || s.isTape) continue
            val b = computeStrokeBounds(s) ?: continue
            items.add(BoundedStroke(s, b))
        }
        if (items.isEmpty()) return emptyList()

        val n = items.size
        val parent = IntArray(n) { it }
        fun find(x: Int): Int {
            var r = x
            while (parent[r] != r) r = parent[r]
            var cur = x
            while (parent[cur] != r) {
                val next = parent[cur]
                parent[cur] = r
                cur = next
            }
            return r
        }
        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        for (i in 0 until n) {
            val a = items[i]
            for (j in i + 1 until n) {
                val b = items[j]
                if (shouldMerge(a, b)) {
                    union(i, j)
                }
            }
        }

        val clusters = LinkedHashMap<Int, MutableList<BoundedStroke>>()
        for (i in 0 until n) {
            clusters.getOrPut(find(i)) { ArrayList() }.add(items[i])
        }

        val out = ArrayList<StrokeGroup>(clusters.size)
        for (members in clusters.values) {
            var unionBounds = members[0].bounds
            var hasExplicitShape = members[0].stroke.shape != "freehand"
            val ids = ArrayList<String>(members.size)
            for (m in members) {
                unionBounds = unionBounds.union(m.bounds)
                if (m.stroke.shape != "freehand") hasExplicitShape = true
                ids.add(m.stroke.id)
            }
            ids.sort()
            val kind = classifyCluster(unionBounds, members, hasExplicitShape)
            val indexState = if (kind == StrokeGroupKind.MARGIN_DOODLE) {
                StrokeGroupIndexState.SKIPPED
            } else {
                StrokeGroupIndexState.DIRTY
            }
            out.add(
                StrokeGroup(
                    id = deterministicGroupId(pageId, ids),
                    pageId = pageId,
                    notebookId = notebookId,
                    kind = kind,
                    bounds = unionBounds,
                    strokeIds = ids,
                    indexState = indexState,
                    detectedShapeTag = null,
                    updatedAtMs = nowMs
                )
            )
        }
        return out
    }

    private fun shouldMerge(a: BoundedStroke, b: BoundedStroke): Boolean {
        val ba = a.bounds
        val bb = b.bounds
        // Direct or tightly padded bounding-box overlap merges diagram components and intersecting letters.
        if (ba.overlaps(bb, padX = DIAGRAM_OVERLAP_PAD_X, padY = DIAGRAM_OVERLAP_PAD_Y)) {
            return true
        }
        // Horizontal line-of-text merge via vertical centroid overlap when both strokes are text-height.
        val bothTextHeight = ba.height <= TEXT_MAX_HEIGHT && bb.height <= TEXT_MAX_HEIGHT
        if (bothTextHeight) {
            val minH = max(min(ba.height, bb.height), 0.015f)
            val verticalClose = abs(ba.centerY - bb.centerY) <= minH * 0.85f
            val hGap = max(0f, max(ba.left, bb.left) - min(ba.right, bb.right))
            if (verticalClose && hGap <= TEXT_MAX_H_GAP) {
                return true
            }
        }
        return false
    }

    private fun classifyCluster(
        bounds: StrokeBoundsRect,
        members: List<BoundedStroke>,
        hasExplicitShape: Boolean
    ): StrokeGroupKind {
        val inMargin = bounds.right <= 0.14f ||
            bounds.left >= 0.86f ||
            bounds.bottom <= 0.08f ||
            bounds.top >= 0.92f
        if (inMargin && bounds.area < 0.012f && members.size <= 3 && !hasExplicitShape) {
            return StrokeGroupKind.MARGIN_DOODLE
        }
        val avgStrokeH = members.sumOf { it.bounds.height.toDouble() }.toFloat() / members.size.toFloat()
        val isLargeOrTall = bounds.height >= DIAGRAM_MIN_HEIGHT ||
            (bounds.width >= 0.12f && bounds.height >= 0.075f)
        val hasTallComponent = members.any { it.bounds.height >= DIAGRAM_MIN_HEIGHT * 0.85f }
        if (hasExplicitShape || (isLargeOrTall && bounds.area >= DIAGRAM_MIN_AREA) || (hasTallComponent && avgStrokeH >= 0.055f)) {
            return StrokeGroupKind.DIAGRAM
        }
        return StrokeGroupKind.TEXT_LINE
    }

    private fun deterministicGroupId(pageId: String, sortedStrokeIds: List<String>): String {
        var h = 1125899906842597L
        for (ch in pageId) h = 31L * h + ch.code
        h = 31L * h + '|'.code
        for (id in sortedStrokeIds) {
            for (ch in id) h = 31L * h + ch.code
            h = 31L * h + ','.code
        }
        return "sg_${java.lang.Long.toUnsignedString(h, 16)}"
    }
}
