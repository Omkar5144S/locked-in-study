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
    val shape: String = "freehand"
) {
    init { require(id.isNotBlank() && thickness > 0f) }
}

enum class WhiteboardMode(val label: String) {
    PERSONAL("Personal Scratchpad"),
    SHARED("Shared Room Board")
}

enum class WhiteboardTool { PEN, LINE, ARROW, ERASER }

enum class WhiteboardGridMode(val label: String) {
    NONE("Grid Off"),
    DOTS("Dot Grid"),
    SQUARE("Graph Grid")
}

data class DualWhiteboardState(
    val mode: WhiteboardMode = WhiteboardMode.PERSONAL,
    val tool: WhiteboardTool = WhiteboardTool.PEN,
    val gridMode: WhiteboardGridMode = WhiteboardGridMode.NONE,
    val selectedColorArgb: Long = 0xFFFFFFFF,
    val strokeThickness: Float = 4f,
    val personalStrokes: List<SharedStroke> = emptyList(),
    val sharedStrokes: List<SharedStroke> = emptyList(),
    val clearEpoch: Int = 0,
    val isFullscreen: Boolean = false,
    val isCollapsed: Boolean = false,
    val panelHeightDp: Int = 240
) {
    val activeStrokes: List<SharedStroke>
        get() = if (mode == WhiteboardMode.SHARED) sharedStrokes else personalStrokes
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
        shape: String = "freehand"
    ) = SharedStroke(
        id = UUID.randomUUID().toString(),
        colorArgb = colorArgb,
        thickness = thickness.coerceAtLeast(0.5f),
        points = if (shape == "line" || shape == "arrow") {
            listOfNotNull(points.firstOrNull(), points.lastOrNull()).distinct().let {
                if (it.size == 1 && points.size >= 2) listOf(points.first(), points.last()) else it
            }
        } else {
            decimatePoints(points)
        },
        isEraser = isEraser,
        authorUid = authorUid,
        epoch = epoch,
        createdAtMs = System.currentTimeMillis(),
        shape = shape
    )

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
        is WhiteboardEvent.Stroke -> "wb1|s|${event.value.id}|${event.value.colorArgb}|${event.value.thickness}|" +
            event.value.points.joinToString(";") { "${it.x},${it.y}" }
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
                require(fields.size == 6)
                val points = fields[5].takeIf(String::isNotEmpty)?.split(';')?.map { pair ->
                    val xy = pair.split(','); require(xy.size == 2)
                    NormalizedPoint(xy[0].toFloat(), xy[1].toFloat())
                }.orEmpty()
                WhiteboardEvent.Stroke(SharedStroke(fields[2], fields[3].toLong(), fields[4].toFloat(), points))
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
            personalStrokes = apply(state.personalStrokes, WhiteboardEvent.Stroke(stroke)).takeLast(300)
        )
        WhiteboardMode.SHARED -> state.copy(
            sharedStrokes = apply(state.sharedStrokes, WhiteboardEvent.Stroke(stroke)).takeLast(300)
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
            state.copy(sharedStrokes = nextList)
        } else {
            state.copy(personalStrokes = nextList)
        }
        return nextState to removed
    }

    fun clearActive(
        state: DualWhiteboardState,
        targetMode: WhiteboardMode = state.mode
    ): DualWhiteboardState = when (targetMode) {
        WhiteboardMode.PERSONAL -> state.copy(personalStrokes = emptyList())
        WhiteboardMode.SHARED -> state.copy(clearEpoch = state.clearEpoch + 1, sharedStrokes = emptyList())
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
            val shapeTag = when (s.shape) {
                "line", "arrow" -> s.shape
                else -> "freehand"
            }
            "$safeId|${s.colorArgb}|${s.thickness}|$eraserFlag|${s.createdAtMs}|$shapeTag|${encodePoints(s.points)}"
        }
    }

    fun deserializePersonalStrokes(raw: String?): List<SharedStroke> {
        if (raw.isNullOrBlank()) return emptyList()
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
                val hasShapeField = parts.size >= 7 && parts[5] in setOf("freehand", "line", "arrow")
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

    fun exportFileName(mode: WhiteboardMode, nowMs: Long = System.currentTimeMillis()): String {
        val tag = if (mode == WhiteboardMode.SHARED) "shared" else "personal"
        return "lockedin_whiteboard_${tag}_${nowMs}.png"
    }
}
