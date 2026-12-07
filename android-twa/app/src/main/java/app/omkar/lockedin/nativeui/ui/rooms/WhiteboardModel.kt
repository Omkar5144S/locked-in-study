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
    val imageUri: String = ""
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
    PEN, HIGHLIGHTER, LINE, DASHED_LINE, ARROW, RECTANGLE, CIRCLE, TEXT, PHOTO, CLOZE, LASER, ERASER
}

enum class WhiteboardGridMode(val label: String) {
    NONE("Grid Off"),
    DOTS("Dot Grid"),
    SQUARE("Graph Grid")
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
    val panelHeightDp: Int = 240
) {
    val activeStrokes: List<SharedStroke>
        get() = if (mode == WhiteboardMode.SHARED) sharedStrokes else personalStrokes

    val canUndo: Boolean
        get() = activeStrokes.isNotEmpty()

    val canRedo: Boolean
        get() = if (mode == WhiteboardMode.SHARED) sharedRedoStack.isNotEmpty() else personalRedoStack.isNotEmpty()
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
        imageUri: String = ""
    ) = SharedStroke(
        id = UUID.randomUUID().toString(),
        colorArgb = colorArgb,
        thickness = thickness.coerceAtLeast(0.5f),
        points = when (shape) {
            "line", "dashed_line", "arrow", "rectangle", "circle", "plot", "cloze" -> {
                listOfNotNull(points.firstOrNull(), points.lastOrNull()).distinct().let {
                    if (it.size == 1 && points.size >= 2) listOf(points.first(), points.last()) else it
                }
            }
            "text", "photo", "mindmap_hub", "mindmap_branch" -> listOfNotNull(points.firstOrNull())
            else -> smoothStrokeBezier(decimatePoints(points))
        },
        isEraser = isEraser,
        authorUid = authorUid,
        epoch = epoch,
        createdAtMs = System.currentTimeMillis(),
        shape = shape,
        isDashed = isDashed,
        alpha = alpha.coerceIn(0.1f, 1f),
        text = text,
        imageUri = imageUri
    )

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
}
