package app.omkar.lockedin.nativeui.ui.rooms

import java.util.UUID
import kotlin.math.hypot

data class NormalizedPoint(val x: Float, val y: Float) {
    init { require(x in 0f..1f && y in 0f..1f) }
}

data class SharedStroke(
    val id: String,
    val colorArgb: Long,
    val thickness: Float,
    val points: List<NormalizedPoint>,
    val isEraser: Boolean = false,
    val authorUid: String = "",
    val epoch: Int = 0,
    val createdAtMs: Long = 0L,
    val shape: String = "freehand",
    val isDashed: Boolean = false,
    val alpha: Float = 1f,
    val text: String = "",
    val imageUri: String = "",
    val pointWidths: List<Float> = emptyList()
) {
    init { require(id.isNotBlank() && thickness > 0f) }
}

data class LaserPointerPulse(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val colorArgb: Long = 0xFFFF2A85,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class WhiteboardMode(val label: String) {
    PERSONAL("Personal Scratchpad"),
    SHARED("Shared Room Board")
}

enum class WhiteboardTool {
    PEN, HIGHLIGHTER, LINE, DASHED_LINE, ARROW, RECTANGLE, CIRCLE, TEXT, PHOTO, CLOZE, LASSO, LASER, ERASER
}

enum class WhiteboardGridMode(val label: String) {
    NONE("Blank"),
    DOTS("Dot Grid"),
    RULED("Ruled"),
    SQUARE("Graph")
}

data class DualWhiteboardState(
    val mode: WhiteboardMode = WhiteboardMode.PERSONAL,
    val tool: WhiteboardTool = WhiteboardTool.PEN,
    val gridMode: WhiteboardGridMode = WhiteboardGridMode.DOTS,
    val selectedColorArgb: Long = 0xFFFFFFFF,
    val strokeThickness: Float = 4f,
    val personalStrokes: List<SharedStroke> = emptyList(),
    val sharedStrokes: List<SharedStroke> = emptyList(),
    val personalRedoStack: List<SharedStroke> = emptyList(),
    val sharedRedoStack: List<SharedStroke> = emptyList(),
    val zoomScale: Float = 1f,
    val panOffsetX: Float = 0f,
    val panOffsetY: Float = 0f,
    val clearEpoch: Int = 0,
    val isFullscreen: Boolean = false,
    val isCollapsed: Boolean = false,
    val panelHeightDp: Int = 240,
    val zoomWindowEnabled: Boolean = false,
    val zoomAutoAdvance: Boolean = true,
    val zoomViewfinder: WhiteboardModel.ZoomViewfinder = WhiteboardModel.ZoomViewfinder(),
    val recallViewEnabled: Boolean = false,
    val palmGuardEnabled: Boolean = false,
    val hasPersonalRedo: Boolean = false
) {
    val activeStrokes: List<SharedStroke>
        get() = if (mode == WhiteboardMode.SHARED) sharedStrokes else personalStrokes

    val canUndo: Boolean
        get() = activeStrokes.isNotEmpty()

    val canRedo: Boolean
        get() = if (mode == WhiteboardMode.SHARED) sharedRedoStack.isNotEmpty() else (personalRedoStack.isNotEmpty() || hasPersonalRedo)
}

sealed interface WhiteboardEvent {
    data class Stroke(val value: SharedStroke) : WhiteboardEvent
    data class Undo(val strokeId: String) : WhiteboardEvent
    data object Clear : WhiteboardEvent
}

/** Small versioned wire format safe for unordered/repeated peer delivery and late-join snapshots. */
object WhiteboardModel {
    fun newStroke(
        colorArgb: Long,
        thickness: Float,
        points: List<NormalizedPoint>,
        isEraser: Boolean = false,
        authorUid: String = "",
        epoch: Int = 0,
        shape: String = "freehand",
        isDashed: Boolean = false,
        alpha: Float = 1f,
        text: String = "",
        imageUri: String = "",
        pointWidths: List<Float> = emptyList()
    ): SharedStroke {
        val finalPoints = when (shape) {
            "line", "dashed_line", "arrow", "rectangle", "circle", "plot", "cloze" -> {
                listOfNotNull(points.firstOrNull(), points.lastOrNull()).distinct().let {
                    if (it.size == 1 && points.size >= 2) listOf(points.first(), points.last()) else it
                }
            }
            "text", "photo", "mindmap_hub", "mindmap_branch" -> listOfNotNull(points.firstOrNull())
            else -> smoothStrokeBezier(decimatePoints(points))
        }
        val finalWidths = if (shape == "freehand" && !isEraser && pointWidths.isNotEmpty()) {
            resamplePointWidths(smoothPointWidths(pointWidths), finalPoints.size)
        } else {
            emptyList()
        }
        return SharedStroke(
            id = UUID.randomUUID().toString(),
            colorArgb = colorArgb,
            thickness = thickness.coerceAtLeast(0.5f),
            points = finalPoints,
            isEraser = isEraser,
            authorUid = authorUid,
            epoch = epoch,
            createdAtMs = System.currentTimeMillis(),
            shape = shape,
            isDashed = isDashed,
            alpha = alpha.coerceIn(0.1f, 1f),
            text = text,
            imageUri = imageUri,
            pointWidths = finalWidths
        )
    }

    /** Quadratic Bezier midpoint smoothing for crisp, jitter-free hand-drawn strokes. */
    fun smoothStrokeBezier(points: List<NormalizedPoint>): List<NormalizedPoint> {
        if (points.size <= 3) return points
        val out = ArrayList<NormalizedPoint>(points.size * 2)
        out.add(points.first())
        for (i in 1 until points.lastIndex) {
            val p0 = points[i - 1]
            val p1 = points[i]
            val p2 = points[i + 1]
            val mid1 = NormalizedPoint(
                ((p0.x + p1.x) * 0.5f).coerceIn(0f, 1f),
                ((p0.y + p1.y) * 0.5f).coerceIn(0f, 1f)
            )
            val mid2 = NormalizedPoint(
                ((p1.x + p2.x) * 0.5f).coerceIn(0f, 1f),
                ((p1.y + p2.y) * 0.5f).coerceIn(0f, 1f)
            )
            // Quadratic Bezier at t = 0.5 between mid1 -> p1 -> mid2
            val bx = (0.25f * mid1.x + 0.5f * p1.x + 0.25f * mid2.x).coerceIn(0f, 1f)
            val by = (0.25f * mid1.y + 0.5f * p1.y + 0.25f * mid2.y).coerceIn(0f, 1f)
            out.add(NormalizedPoint(bx, by))
        }
        out.add(points.last())
        return out
    }

    fun decimatePoints(points: List<NormalizedPoint>, minDist: Float = 0.004f): List<NormalizedPoint> {
        if (points.size <= 2) return points.toList()
        val out = ArrayList<NormalizedPoint>(points.size)
        out.add(points.first())
        for (i in 1 until points.size) {
            val prev = out.last()
            val cur = points[i]
            if (hypot((cur.x - prev.x).toDouble(), (cur.y - prev.y).toDouble()) >= minDist || i == points.lastIndex) {
                out.add(cur)
            }
        }
        return out
    }

    fun encodePoints(points: List<NormalizedPoint>): String =
        decimatePoints(points).joinToString(";") { "${it.x},${it.y}" }

    fun decodePoints(encoded: String): List<NormalizedPoint> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split(';').mapNotNull { pair ->
            val xy = pair.split(',')
            if (xy.size != 2) return@mapNotNull null
            val x = xy[0].toFloatOrNull()?.coerceIn(0f, 1f) ?: return@mapNotNull null
            val y = xy[1].toFloatOrNull()?.coerceIn(0f, 1f) ?: return@mapNotNull null
            NormalizedPoint(x, y)
        }
    }

    fun encode(event: WhiteboardEvent): String = when (event) {
        is WhiteboardEvent.Stroke -> {
            val s = event.value
            val pts = s.points.joinToString(";") { "${it.x},${it.y}" }
            val safeText = s.text.replace("|", " ").replace("\n", " ")
            "wb1|s|${s.id}|${s.colorArgb}|${s.thickness}|$pts|${s.shape}|${if (s.isDashed) 1 else 0}|${s.alpha}|${if (s.isEraser) 1 else 0}|$safeText"
        }
        is WhiteboardEvent.Undo -> "wb1|u|${event.strokeId}"
        WhiteboardEvent.Clear -> "wb1|c"
    }

    fun decode(encoded: String): WhiteboardEvent {
        val fields = encoded.split('|')
        require(fields.firstOrNull() == "wb1")
        return when (fields.getOrNull(1)) {
            "c" -> WhiteboardEvent.Clear
            "u" -> WhiteboardEvent.Undo(fields.getOrNull(2)?.takeIf(String::isNotBlank) ?: error("Missing stroke id"))
            "s" -> {
                require(fields.size >= 6)
                val points = fields[5].takeIf(String::isNotEmpty)?.split(';')?.map { pair ->
                    val xy = pair.split(','); require(xy.size == 2)
                    NormalizedPoint(xy[0].toFloat().coerceIn(0f, 1f), xy[1].toFloat().coerceIn(0f, 1f))
                }.orEmpty()
                val shape = fields.getOrNull(6)?.takeIf { it.isNotBlank() } ?: "freehand"
                val isDashed = fields.getOrNull(7) == "1"
                val alpha = fields.getOrNull(8)?.toFloatOrNull()?.coerceIn(0.1f, 1f) ?: 1f
                val isEraser = fields.getOrNull(9) == "1"
                val text = fields.getOrNull(10) ?: ""
                WhiteboardEvent.Stroke(
                    SharedStroke(
                        id = fields[2],
                        colorArgb = fields[3].toLong(),
                        thickness = fields[4].toFloat(),
                        points = points,
                        isEraser = isEraser,
                        shape = shape,
                        isDashed = isDashed,
                        alpha = alpha,
                        text = text
                    )
                )
            }
            else -> error("Unknown whiteboard event")
        }
    }

    fun apply(current: List<SharedStroke>, event: WhiteboardEvent): List<SharedStroke> = when (event) {
        is WhiteboardEvent.Stroke -> if (current.any { it.id == event.value.id }) current else current + event.value
        is WhiteboardEvent.Undo -> current.filterNot { it.id == event.strokeId }
        WhiteboardEvent.Clear -> emptyList()
    }

    fun merge(current: List<SharedStroke>, incoming: Iterable<WhiteboardEvent>): List<SharedStroke> =
        incoming.fold(current, ::apply)

    /** Strict dual-board state helpers ensuring Personal Scratchpad never leaks to Shared Board. */
    fun addStroke(
        state: DualWhiteboardState,
        stroke: SharedStroke,
        targetMode: WhiteboardMode = state.mode
    ): DualWhiteboardState = when (targetMode) {
        WhiteboardMode.PERSONAL -> state.copy(
            personalStrokes = apply(state.personalStrokes, WhiteboardEvent.Stroke(stroke)).takeLast(300),
            personalRedoStack = emptyList()
        )
        WhiteboardMode.SHARED -> state.copy(
            sharedStrokes = apply(state.sharedStrokes, WhiteboardEvent.Stroke(stroke)).takeLast(300),
            sharedRedoStack = emptyList()
        )
    }

    fun undoLast(
        state: DualWhiteboardState,
        authorUid: String? = null,
        targetMode: WhiteboardMode = state.mode
    ): Pair<DualWhiteboardState, SharedStroke?> {
        val list = if (targetMode == WhiteboardMode.SHARED) state.sharedStrokes else state.personalStrokes
        val idx = if (authorUid.isNullOrBlank()) {
            list.lastIndex
        } else {
            list.indexOfLast { it.authorUid.isBlank() || it.authorUid == authorUid }
        }
        if (idx < 0) return state to null
        val removed = list[idx]
        val nextList = list.filterIndexed { i, _ -> i != idx }
        val nextState = if (targetMode == WhiteboardMode.SHARED) {
            state.copy(
                sharedStrokes = nextList,
                sharedRedoStack = (state.sharedRedoStack + removed).takeLast(40)
            )
        } else {
            state.copy(
                personalStrokes = nextList,
                personalRedoStack = (state.personalRedoStack + removed).takeLast(40)
            )
        }
        return nextState to removed
    }

    fun redoLast(
        state: DualWhiteboardState,
        targetMode: WhiteboardMode = state.mode
    ): Pair<DualWhiteboardState, SharedStroke?> {
        val redoStack = if (targetMode == WhiteboardMode.SHARED) state.sharedRedoStack else state.personalRedoStack
        val restored = redoStack.lastOrNull() ?: return state to null
        val nextRedo = redoStack.dropLast(1)
        val nextState = if (targetMode == WhiteboardMode.SHARED) {
            state.copy(
                sharedStrokes = apply(state.sharedStrokes, WhiteboardEvent.Stroke(restored)).takeLast(300),
                sharedRedoStack = nextRedo
            )
        } else {
            state.copy(
                personalStrokes = apply(state.personalStrokes, WhiteboardEvent.Stroke(restored)).takeLast(300),
                personalRedoStack = nextRedo
            )
        }
        return nextState to restored
    }

    fun clearActive(
        state: DualWhiteboardState,
        targetMode: WhiteboardMode = state.mode
    ): DualWhiteboardState = when (targetMode) {
        WhiteboardMode.PERSONAL -> state.copy(personalStrokes = emptyList(), personalRedoStack = emptyList())
        WhiteboardMode.SHARED -> state.copy(clearEpoch = state.clearEpoch + 1, sharedStrokes = emptyList(), sharedRedoStack = emptyList())
    }

    fun mergeRemoteShared(
        state: DualWhiteboardState,
        remoteStrokes: List<SharedStroke>,
        remoteClearEpoch: Int,
        pendingLocalStrokes: List<SharedStroke> = emptyList()
    ): DualWhiteboardState {
        val effectiveEpoch = maxOf(state.clearEpoch, remoteClearEpoch)
        val byId = linkedMapOf<String, SharedStroke>()
        for (s in remoteStrokes) {
            if (s.epoch >= effectiveEpoch) byId[s.id] = s
        }
        for (s in pendingLocalStrokes) {
            if (s.epoch >= effectiveEpoch) byId.putIfAbsent(s.id, s)
        }
        val sorted = byId.values.sortedBy { it.createdAtMs }.takeLast(300)
        return state.copy(clearEpoch = effectiveEpoch, sharedStrokes = sorted)
    }

    fun serializePersonalStrokes(strokes: List<SharedStroke>): String {
        return strokes.takeLast(300).joinToString(separator = "\n") { s ->
            val safeId = s.id.replace("|", "_").replace("\n", "").replace("\r", "")
            val eraserFlag = if (s.isEraser) "1" else "0"
            val shapeTag = s.shape.ifBlank { "freehand" }
            "$safeId|${s.colorArgb}|${s.thickness}|$eraserFlag|${s.createdAtMs}|$shapeTag|${encodePoints(s.points)}"
        }
    }

    fun deserializePersonalStrokes(raw: String?): List<SharedStroke> {
        if (raw.isNullOrBlank()) return emptyList()
        val knownShapes = setOf(
            "freehand", "line", "dashed_line", "arrow", "rectangle", "circle",
            "text", "photo", "plot", "cloze", "mindmap_hub", "mindmap_branch"
        )
        return buildList {
            for (line in raw.lineSequence()) {
                if (line.isBlank()) continue
                val parts = line.split('|')
                if (parts.size < 6) continue
                val id = parts[0].trim()
                if (id.isBlank()) continue
                val color = parts[1].toLongOrNull() ?: 0xFFFFFFFF
                val thickness = (parts[2].toFloatOrNull() ?: 4f).coerceAtLeast(0.5f)
                val isEraser = parts[3] == "1" || parts[3].equals("true", ignoreCase = true)
                val ts = parts[4].toLongOrNull() ?: 0L
                val hasShapeField = parts.size >= 7 && parts[5] in knownShapes
                val shape = if (hasShapeField) parts[5] else "freehand"
                val ptsRaw = if (hasShapeField) parts.drop(6).joinToString("|") else parts.drop(5).joinToString("|")
                val pts = decodePoints(ptsRaw)
                if (pts.isEmpty()) continue
                add(
                    SharedStroke(
                        id = id,
                        colorArgb = color,
                        thickness = thickness,
                        points = pts,
                        isEraser = isEraser,
                        createdAtMs = ts,
                        shape = shape
                    )
                )
            }
        }
    }

    fun mapScreenToNormalizedCanvas(
        screenX: Float,
        screenY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        zoomScale: Float = 1f,
        panOffsetX: Float = 0f,
        panOffsetY: Float = 0f
    ): NormalizedPoint {
        val safeW = canvasWidth.coerceAtLeast(1f)
        val safeH = canvasHeight.coerceAtLeast(1f)
        val safeZoom = zoomScale.coerceIn(0.5f, 4.0f)
        val cx = (screenX - safeW * 0.5f - panOffsetX) / safeZoom + safeW * 0.5f
        val cy = (screenY - safeH * 0.5f - panOffsetY) / safeZoom + safeH * 0.5f
        return NormalizedPoint(
            x = (cx / safeW).coerceIn(0f, 1f),
            y = (cy / safeH).coerceIn(0f, 1f)
        )
    }

    fun exportFileName(mode: WhiteboardMode, nowMs: Long = System.currentTimeMillis()): String {
        val tag = if (mode == WhiteboardMode.SHARED) "shared" else "personal"
        return "lockedin_whiteboard_${tag}_${nowMs}.png"
    }

    data class NormalizedBounds(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    ) {
        val centerX: Float get() = (left + right) * 0.5f
        val centerY: Float get() = (top + bottom) * 0.5f
    }

    enum class SelectionHandle {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER
    }

    fun isSelectableShapeOrItem(stroke: SharedStroke): Boolean =
        stroke.shape in setOf(
            "rectangle", "circle", "line", "dashed_line", "arrow",
            "text", "photo", "plot", "cloze", "mindmap_hub", "mindmap_branch"
        )

    fun strokeBounds(stroke: SharedStroke): NormalizedBounds? {
        if (stroke.points.isEmpty()) return null
        return when (stroke.shape) {
            "text", "mindmap_hub", "mindmap_branch" -> {
                val p = stroke.points.first()
                val estW = (stroke.text.length * 0.016f).coerceIn(0.12f, 0.45f)
                NormalizedBounds(
                    left = p.x.coerceIn(0f, 0.92f),
                    top = (p.y - 0.045f).coerceIn(0f, 0.92f),
                    right = (p.x + estW).coerceIn(0.05f, 1f),
                    bottom = (p.y + 0.015f).coerceIn(0.05f, 1f)
                )
            }
            "photo", "plot", "cloze" -> {
                if (stroke.points.size >= 2) {
                    val p0 = stroke.points.first()
                    val p1 = stroke.points.last()
                    NormalizedBounds(
                        left = minOf(p0.x, p1.x),
                        top = minOf(p0.y, p1.y),
                        right = maxOf(p0.x, p1.x),
                        bottom = maxOf(p0.y, p1.y)
                    )
                } else {
                    val p = stroke.points.first()
                    NormalizedBounds(
                        left = p.x,
                        top = p.y,
                        right = (p.x + 0.36f).coerceAtMost(1f),
                        bottom = (p.y + 0.24f).coerceAtMost(1f)
                    )
                }
            }
            else -> {
                if (stroke.points.size < 2) return null
                val xs = stroke.points.map { it.x }
                val ys = stroke.points.map { it.y }
                NormalizedBounds(
                    left = xs.min(),
                    top = ys.min(),
                    right = xs.max(),
                    bottom = ys.max()
                )
            }
        }
    }

    fun hitTestSelectionHandle(
        pt: NormalizedPoint,
        bounds: NormalizedBounds,
        hitRadius: Float = 0.045f
    ): SelectionHandle? {
        val candidates = listOf(
            SelectionHandle.TOP_LEFT to NormalizedPoint(bounds.left, bounds.top),
            SelectionHandle.TOP_RIGHT to NormalizedPoint(bounds.right, bounds.top),
            SelectionHandle.BOTTOM_LEFT to NormalizedPoint(bounds.left, bounds.bottom),
            SelectionHandle.BOTTOM_RIGHT to NormalizedPoint(bounds.right, bounds.bottom),
            SelectionHandle.CENTER to NormalizedPoint(bounds.centerX, bounds.centerY)
        )
        return candidates.minByOrNull { (_, handlePt) ->
            hypot((pt.x - handlePt.x).toDouble(), (pt.y - handlePt.y).toDouble())
        }?.takeIf { (_, handlePt) ->
            hypot((pt.x - handlePt.x).toDouble(), (pt.y - handlePt.y).toDouble()) <= hitRadius
        }?.first
    }

    fun transformStrokeByHandle(
        stroke: SharedStroke,
        handle: SelectionHandle,
        deltaX: Float,
        deltaY: Float
    ): SharedStroke {
        val bounds = strokeBounds(stroke) ?: return stroke
        if (handle == SelectionHandle.CENTER) {
            val clampedDx = deltaX.coerceIn(-bounds.left, 1f - bounds.right)
            val clampedDy = deltaY.coerceIn(-bounds.top, 1f - bounds.bottom)
            return stroke.copy(
                points = stroke.points.map { p ->
                    NormalizedPoint(
                        (p.x + clampedDx).coerceIn(0f, 1f),
                        (p.y + clampedDy).coerceIn(0f, 1f)
                    )
                }
            )
        }
        val minSpan = 0.03f
        val newLeft = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.BOTTOM_LEFT ->
                (bounds.left + deltaX).coerceIn(0f, bounds.right - minSpan)
            else -> bounds.left
        }
        val newRight = when (handle) {
            SelectionHandle.TOP_RIGHT, SelectionHandle.BOTTOM_RIGHT ->
                (bounds.right + deltaX).coerceIn(bounds.left + minSpan, 1f)
            else -> bounds.right
        }
        val newTop = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.TOP_RIGHT ->
                (bounds.top + deltaY).coerceIn(0f, bounds.bottom - minSpan)
            else -> bounds.top
        }
        val newBottom = when (handle) {
            SelectionHandle.BOTTOM_LEFT, SelectionHandle.BOTTOM_RIGHT ->
                (bounds.bottom + deltaY).coerceIn(bounds.top + minSpan, 1f)
            else -> bounds.bottom
        }
        return when (stroke.shape) {
            "text", "mindmap_hub", "mindmap_branch" -> stroke.copy(
                points = listOf(NormalizedPoint(newLeft.coerceIn(0f, 0.92f), (newTop + 0.045f).coerceIn(0.05f, 0.95f)))
            )
            "photo", "plot", "cloze" -> stroke.copy(
                points = listOf(
                    NormalizedPoint(newLeft, newTop),
                    NormalizedPoint(newRight, newBottom)
                )
            )
            "line", "dashed_line", "arrow" -> {
                val p0 = stroke.points.first()
                val p1 = stroke.points.last()
                val oldW = (bounds.right - bounds.left).coerceAtLeast(0.001f)
                val oldH = (bounds.bottom - bounds.top).coerceAtLeast(0.001f)
                val mapPt = { p: NormalizedPoint ->
                    NormalizedPoint(
                        (newLeft + ((p.x - bounds.left) / oldW) * (newRight - newLeft)).coerceIn(0f, 1f),
                        (newTop + ((p.y - bounds.top) / oldH) * (newBottom - newTop)).coerceIn(0f, 1f)
                    )
                }
                stroke.copy(points = listOf(mapPt(p0), mapPt(p1)))
            }
            else -> stroke.copy(
                points = listOf(
                    NormalizedPoint(newLeft, newTop),
                    NormalizedPoint(newRight, newBottom)
                )
            )
        }
    }

    fun updateStrokeInState(
        state: DualWhiteboardState,
        updated: SharedStroke,
        targetMode: WhiteboardMode = state.mode
    ): DualWhiteboardState = when (targetMode) {
        WhiteboardMode.PERSONAL -> state.copy(
            personalStrokes = state.personalStrokes.map { if (it.id == updated.id) updated else it }
        )
        WhiteboardMode.SHARED -> state.copy(
            sharedStrokes = state.sharedStrokes.map { if (it.id == updated.id) updated else it }
        )
    }

    // ---- Velocity-Tapered Ink ----

    fun computeVelocityTaperedWidth(
        baseThickness: Float,
        screenDistancePx: Float,
        deltaTimeMs: Long
    ): Float {
        val safeBase = baseThickness.coerceAtLeast(0.5f)
        val dt = deltaTimeMs.coerceAtLeast(1L).toFloat()
        val velocityPxPerMs = (screenDistancePx.coerceAtLeast(0f) / dt).coerceIn(0f, 5f)
        // Slower strokes -> slightly fuller ink (1.28x); fast flicks -> tapered tip (0.48x)
        val t = ((velocityPxPerMs - 0.25f) / 2.25f).coerceIn(0f, 1f)
        val factor = 1.28f - t * (1.28f - 0.48f)
        return (safeBase * factor).coerceIn(safeBase * 0.45f, safeBase * 1.35f)
    }

    fun smoothPointWidths(rawWidths: List<Float>): List<Float> {
        if (rawWidths.size <= 2) return rawWidths
        return rawWidths.indices.map { i ->
            val prev = rawWidths[(i - 1).coerceAtLeast(0)]
            val cur = rawWidths[i]
            val next = rawWidths[(i + 1).coerceAtMost(rawWidths.lastIndex)]
            (prev + cur * 2f + next) * 0.25f
        }
    }

    private fun resamplePointWidths(widths: List<Float>, targetSize: Int): List<Float> {
        if (widths.isEmpty() || targetSize <= 0) return emptyList()
        if (widths.size == targetSize) return widths
        if (targetSize == 1) return listOf(widths.first())
        return List(targetSize) { idx ->
            val pos = idx.toFloat() / (targetSize - 1).toFloat() * (widths.size - 1).toFloat()
            val lo = pos.toInt().coerceIn(0, widths.lastIndex)
            val hi = (lo + 1).coerceIn(0, widths.lastIndex)
            val frac = pos - lo
            widths[lo] * (1f - frac) + widths[hi] * frac
        }
    }

    // ---- GoodNotes-Style Precision Zoom Window ----

    data class ZoomViewfinder(
        val left: Float = 0.08f,
        val top: Float = 0.25f,
        val width: Float = 0.36f,
        val height: Float = 0.16f
    ) {
        val right: Float get() = (left + width).coerceIn(0f, 1f)
        val bottom: Float get() = (top + height).coerceIn(0f, 1f)
        fun toBounds(): NormalizedBounds = NormalizedBounds(left, top, right, bottom)
    }

    fun clampZoomViewfinder(
        vf: ZoomViewfinder,
        minW: Float = 0.14f,
        maxW: Float = 0.72f,
        minH: Float = 0.08f,
        maxH: Float = 0.45f
    ): ZoomViewfinder {
        val w = vf.width.coerceIn(minW, maxW)
        val h = vf.height.coerceIn(minH, maxH)
        val l = vf.left.coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val t = vf.top.coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return ZoomViewfinder(left = l, top = t, width = w, height = h)
    }

    fun mapZoomDockToNormalizedCanvas(
        dockX: Float,
        dockY: Float,
        dockWidth: Float,
        dockHeight: Float,
        viewfinder: ZoomViewfinder
    ): NormalizedPoint {
        val safeW = dockWidth.coerceAtLeast(1f)
        val safeH = dockHeight.coerceAtLeast(1f)
        val u = (dockX / safeW).coerceIn(0f, 1f)
        val v = (dockY / safeH).coerceIn(0f, 1f)
        return NormalizedPoint(
            x = (viewfinder.left + u * viewfinder.width).coerceIn(0f, 1f),
            y = (viewfinder.top + v * viewfinder.height).coerceIn(0f, 1f)
        )
    }

    fun transformZoomViewfinderByHandle(
        vf: ZoomViewfinder,
        handle: SelectionHandle,
        deltaX: Float,
        deltaY: Float
    ): ZoomViewfinder {
        val clamped = clampZoomViewfinder(vf)
        if (handle == SelectionHandle.CENTER) {
            return clampZoomViewfinder(
                clamped.copy(
                    left = (clamped.left + deltaX).coerceIn(0f, (1f - clamped.width).coerceAtLeast(0f)),
                    top = (clamped.top + deltaY).coerceIn(0f, (1f - clamped.height).coerceAtLeast(0f))
                )
            )
        }
        val minW = 0.14f
        val minH = 0.08f
        val newLeft = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.BOTTOM_LEFT ->
                (clamped.left + deltaX).coerceIn(0f, clamped.right - minW)
            else -> clamped.left
        }
        val newRight = when (handle) {
            SelectionHandle.TOP_RIGHT, SelectionHandle.BOTTOM_RIGHT ->
                (clamped.right + deltaX).coerceIn(clamped.left + minW, 1f)
            else -> clamped.right
        }
        val newTop = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.TOP_RIGHT ->
                (clamped.top + deltaY).coerceIn(0f, clamped.bottom - minH)
            else -> clamped.top
        }
        val newBottom = when (handle) {
            SelectionHandle.BOTTOM_LEFT, SelectionHandle.BOTTOM_RIGHT ->
                (clamped.bottom + deltaY).coerceIn(clamped.top + minH, 1f)
            else -> clamped.bottom
        }
        return clampZoomViewfinder(
            ZoomViewfinder(
                left = newLeft,
                top = newTop,
                width = newRight - newLeft,
                height = newBottom - newTop
            )
        )
    }

    fun advanceZoomViewfinderNextLine(
        vf: ZoomViewfinder,
        stepYFraction: Float = 0.85f,
        marginLeft: Float = 0.08f
    ): ZoomViewfinder {
        val clamped = clampZoomViewfinder(vf)
        val nextLeft = marginLeft.coerceIn(0f, (1f - clamped.width).coerceAtLeast(0f))
        val nextTop = (clamped.top + clamped.height * stepYFraction).coerceIn(0f, (1f - clamped.height).coerceAtLeast(0f))
        return clamped.copy(left = nextLeft, top = nextTop)
    }

    /**
     * GoodNotes-style auto-carriage: when a stroke ends in the right 25% of the Zoom Dock,
     * advance the viewfinder horizontally; if it reaches the right page margin, wrap to the
     * left margin one line lower.
     */
    fun carriageReturnAdvance(
        vf: ZoomViewfinder,
        lastStrokeRightX: Float,
        rightZoneFraction: Float = 0.75f,
        stepXFraction: Float = 0.45f,
        stepYFraction: Float = 0.85f,
        marginLeft: Float = 0.08f,
        rightMargin: Float = 0.94f
    ): ZoomViewfinder {
        val clamped = clampZoomViewfinder(vf)
        val triggerX = clamped.left + clamped.width * rightZoneFraction
        if (lastStrokeRightX < triggerX) return clamped
        val candidateLeft = clamped.left + clamped.width * stepXFraction
        return if (candidateLeft + clamped.width <= rightMargin) {
            clamped.copy(left = candidateLeft)
        } else {
            advanceZoomViewfinderNextLine(clamped, stepYFraction = stepYFraction, marginLeft = marginLeft)
        }
    }

    /**
     * Classifies a motionless hold-to-snap freehand stroke into "line", "arrow", "circle", or "rectangle".
     * Returns null when the stroke resembles regular handwriting.
     */
    fun classifyHoldToSnapShape(points: List<NormalizedPoint>): Pair<String, List<NormalizedPoint>>? {
        if (points.size < 8) return null
        var minX = 1f
        var maxX = 0f
        var minY = 1f
        var maxY = 0f
        var pathLen = 0f
        for (i in points.indices) {
            val p = points[i]
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
            if (i > 0) {
                pathLen += hypot((p.x - points[i - 1].x).toDouble(), (p.y - points[i - 1].y).toDouble()).toFloat()
            }
        }
        val w = (maxX - minX).coerceAtLeast(0.01f)
        val h = (maxY - minY).coerceAtLeast(0.01f)
        val diag = hypot(w.toDouble(), h.toDouble()).toFloat()
        if (diag < 0.05f || pathLen <= 0f) return null

        val first = points.first()
        val last = points.last()
        val startEndDist = hypot((last.x - first.x).toDouble(), (last.y - first.y).toDouble()).toFloat()

        // Straight line vs arrow (arrow has a small tip hook or slight backtrack near the end)
        val ratio = startEndDist / pathLen
        if (ratio > 0.90f) {
            return "line" to listOf(first, last)
        }
        if (ratio in 0.72f..0.90f && startEndDist > diag * 0.75f) {
            // Check if the first 70% of the stroke is mostly straight (shaft) + hook at the end (head)
            val shaftIdx = ((points.size - 1) * 0.68f).toInt().coerceIn(2, points.lastIndex)
            val shaftPt = points[shaftIdx]
            val shaftDist = hypot((shaftPt.x - first.x).toDouble(), (shaftPt.y - first.y).toDouble()).toFloat()
            var shaftLen = 0f
            for (i in 1..shaftIdx) {
                shaftLen += hypot((points[i].x - points[i - 1].x).toDouble(), (points[i].y - points[i - 1].y).toDouble()).toFloat()
            }
            if (shaftLen > 0f && shaftDist / shaftLen > 0.90f) {
                return "arrow" to listOf(first, shaftPt)
            }
        }

        // Closed loop -> Circle vs Rectangle
        if (startEndDist < diag * 0.28f) {
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val rx = w * 0.5f
            val ry = h * 0.5f
            val avgRadialErr = points.map { p ->
                val nx = (p.x - cx) / rx
                val ny = (p.y - cy) / ry
                kotlin.math.abs(hypot(nx.toDouble(), ny.toDouble()).toFloat() - 1f)
            }.average()
            val shape = if (avgRadialErr < 0.22) "circle" else "rectangle"
            return shape to listOf(NormalizedPoint(minX, minY), NormalizedPoint(maxX, maxY))
        }
        return null
    }

    // ---- Freehand Lasso Selection & Single-Step Group Transform ----

    fun pointInPolygon(pt: NormalizedPoint, polygon: List<NormalizedPoint>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val pi = polygon[i]
            val pj = polygon[j]
            val intersects = ((pi.y > pt.y) != (pj.y > pt.y)) &&
                (pt.x < (pj.x - pi.x) * (pt.y - pi.y) / ((pj.y - pi.y).let { if (kotlin.math.abs(it) < 1e-7f) 1e-7f else it }) + pi.x)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun segmentsIntersect(
        a: NormalizedPoint,
        b: NormalizedPoint,
        c: NormalizedPoint,
        d: NormalizedPoint
    ): Boolean {
        fun orient(p: NormalizedPoint, q: NormalizedPoint, r: NormalizedPoint): Float =
            (q.x - p.x) * (r.y - p.y) - (q.y - p.y) * (r.x - p.x)

        fun onSegment(p: NormalizedPoint, q: NormalizedPoint, r: NormalizedPoint): Boolean =
            q.x in minOf(p.x, r.x) - 1e-6f..maxOf(p.x, r.x) + 1e-6f &&
                q.y in minOf(p.y, r.y) - 1e-6f..maxOf(p.y, r.y) + 1e-6f

        val o1 = orient(a, b, c)
        val o2 = orient(a, b, d)
        val o3 = orient(c, d, a)
        val o4 = orient(c, d, b)

        if (((o1 > 0f && o2 < 0f) || (o1 < 0f && o2 > 0f)) &&
            ((o3 > 0f && o4 < 0f) || (o3 < 0f && o4 > 0f))) {
            return true
        }
        if (kotlin.math.abs(o1) < 1e-6f && onSegment(a, c, b)) return true
        if (kotlin.math.abs(o2) < 1e-6f && onSegment(a, d, b)) return true
        if (kotlin.math.abs(o3) < 1e-6f && onSegment(c, a, d)) return true
        if (kotlin.math.abs(o4) < 1e-6f && onSegment(c, b, d)) return true
        return false
    }

    private fun boundsOverlap(a: NormalizedBounds, b: NormalizedBounds): Boolean =
        a.left <= b.right && a.right >= b.left && a.top <= b.bottom && a.bottom >= b.top

    fun strokeIntersectsLasso(
        stroke: SharedStroke,
        lassoPolygon: List<NormalizedPoint>,
        lassoBounds: NormalizedBounds
    ): Boolean {
        if (lassoPolygon.size < 3 || stroke.points.isEmpty()) return false
        val sb = strokeBounds(stroke)
        if (sb != null && !boundsOverlap(sb, lassoBounds)) return false

        if (stroke.points.any { pointInPolygon(it, lassoPolygon) }) return true

        // Check bounds corners inside lasso for box-shaped items (text, plot, cloze, photo)
        if (sb != null) {
            val corners = listOf(
                NormalizedPoint(sb.left, sb.top),
                NormalizedPoint(sb.right, sb.top),
                NormalizedPoint(sb.left, sb.bottom),
                NormalizedPoint(sb.right, sb.bottom)
            )
            if (corners.any { pointInPolygon(it, lassoPolygon) }) return true
        }

        // Segment-polygon intersection check
        if (stroke.points.size >= 2) {
            for (i in 0 until stroke.points.lastIndex) {
                val p0 = stroke.points[i]
                val p1 = stroke.points[i + 1]
                var j = lassoPolygon.lastIndex
                for (k in lassoPolygon.indices) {
                    if (segmentsIntersect(p0, p1, lassoPolygon[j], lassoPolygon[k])) return true
                    j = k
                }
            }
        }
        return false
    }

    fun selectStrokesByLasso(
        strokes: List<SharedStroke>,
        lassoPolygon: List<NormalizedPoint>
    ): List<SharedStroke> {
        if (lassoPolygon.size < 3) return emptyList()
        val lassoBounds = NormalizedBounds(
            left = lassoPolygon.minOf { it.x },
            top = lassoPolygon.minOf { it.y },
            right = lassoPolygon.maxOf { it.x },
            bottom = lassoPolygon.maxOf { it.y }
        )
        return strokes.filter { !it.isEraser && strokeIntersectsLasso(it, lassoPolygon, lassoBounds) }
    }

    fun unionBounds(strokes: List<SharedStroke>): NormalizedBounds? {
        val allBounds = strokes.mapNotNull { strokeBounds(it) }
        if (allBounds.isEmpty()) return null
        return NormalizedBounds(
            left = allBounds.minOf { it.left },
            top = allBounds.minOf { it.top },
            right = allBounds.maxOf { it.right },
            bottom = allBounds.maxOf { it.bottom }
        )
    }

    fun transformGroupStrokes(
        strokes: List<SharedStroke>,
        groupBounds: NormalizedBounds,
        handle: SelectionHandle,
        deltaX: Float,
        deltaY: Float
    ): List<SharedStroke> {
        if (strokes.isEmpty()) return strokes
        if (handle == SelectionHandle.CENTER) {
            val clampedDx = deltaX.coerceIn(-groupBounds.left, 1f - groupBounds.right)
            val clampedDy = deltaY.coerceIn(-groupBounds.top, 1f - groupBounds.bottom)
            return strokes.map { s ->
                s.copy(
                    points = s.points.map { p ->
                        NormalizedPoint(
                            (p.x + clampedDx).coerceIn(0f, 1f),
                            (p.y + clampedDy).coerceIn(0f, 1f)
                        )
                    }
                )
            }
        }
        val minSpan = 0.04f
        val newLeft = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.BOTTOM_LEFT ->
                (groupBounds.left + deltaX).coerceIn(0f, groupBounds.right - minSpan)
            else -> groupBounds.left
        }
        val newRight = when (handle) {
            SelectionHandle.TOP_RIGHT, SelectionHandle.BOTTOM_RIGHT ->
                (groupBounds.right + deltaX).coerceIn(groupBounds.left + minSpan, 1f)
            else -> groupBounds.right
        }
        val newTop = when (handle) {
            SelectionHandle.TOP_LEFT, SelectionHandle.TOP_RIGHT ->
                (groupBounds.top + deltaY).coerceIn(0f, groupBounds.bottom - minSpan)
            else -> groupBounds.top
        }
        val newBottom = when (handle) {
            SelectionHandle.BOTTOM_LEFT, SelectionHandle.BOTTOM_RIGHT ->
                (groupBounds.bottom + deltaY).coerceIn(groupBounds.top + minSpan, 1f)
            else -> groupBounds.bottom
        }
        val oldW = (groupBounds.right - groupBounds.left).coerceAtLeast(0.001f)
        val oldH = (groupBounds.bottom - groupBounds.top).coerceAtLeast(0.001f)
        val newW = newRight - newLeft
        val newH = newBottom - newTop
        return strokes.map { s ->
            s.copy(
                points = s.points.map { p ->
                    NormalizedPoint(
                        (newLeft + ((p.x - groupBounds.left) / oldW) * newW).coerceIn(0f, 1f),
                        (newTop + ((p.y - groupBounds.top) / oldH) * newH).coerceIn(0f, 1f)
                    )
                }
            )
        }
    }

    fun recolorGroupStrokes(strokes: List<SharedStroke>, colorArgb: Long): List<SharedStroke> =
        strokes.map { it.copy(colorArgb = colorArgb) }

    fun replaceStrokesById(
        allStrokes: List<SharedStroke>,
        updatedGroup: List<SharedStroke>
    ): List<SharedStroke> {
        val byId = updatedGroup.associateBy { it.id }
        return allStrokes.map { byId[it.id] ?: it }
    }

    data class StrokeBounds(
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float
    )

    /** Computes normalized axis-aligned bounding box for spatial viewport culling on Infinite Canvas Boards. */
    fun computeStrokeBounds(stroke: SharedStroke): StrokeBounds? {
        if (stroke.points.isEmpty()) return null
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in stroke.points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        // Single-point items (text, photo, mindmap nodes) occupy extra normalized area
        if (stroke.shape in setOf("text", "photo", "plot", "cloze", "mindmap_hub", "mindmap_branch")) {
            maxX = (maxX + 0.55f).coerceAtMost(1.5f)
            maxY = (maxY + 0.45f).coerceAtMost(1.5f)
        }
        return StrokeBounds(minX, minY, maxX, maxY)
    }

    /** Returns true if the stroke's bounding box intersects the visible normalized viewport rect (with margin). */
    fun isStrokeVisibleInViewport(
        stroke: SharedStroke,
        viewportLeft: Float,
        viewportTop: Float,
        viewportRight: Float,
        viewportBottom: Float,
        margin: Float = 0.06f
    ): Boolean {
        val bounds = computeStrokeBounds(stroke) ?: return false
        return bounds.maxX >= (viewportLeft - margin) &&
            bounds.minX <= (viewportRight + margin) &&
            bounds.maxY >= (viewportTop - margin) &&
            bounds.minY <= (viewportBottom + margin)
    }
}
