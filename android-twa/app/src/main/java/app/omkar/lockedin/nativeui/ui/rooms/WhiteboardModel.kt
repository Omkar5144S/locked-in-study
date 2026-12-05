package app.omkar.lockedin.nativeui.ui.rooms

import java.util.UUID

data class NormalizedPoint(val x: Float, val y: Float) {
    init { require(x in 0f..1f && y in 0f..1f) }
}

data class SharedStroke(val id: String, val colorArgb: Long, val thickness: Float, val points: List<NormalizedPoint>) {
    init { require(id.isNotBlank() && thickness > 0f) }
}

sealed interface WhiteboardEvent {
    data class Stroke(val value: SharedStroke) : WhiteboardEvent
    data class Undo(val strokeId: String) : WhiteboardEvent
    data object Clear : WhiteboardEvent
}

/** Small versioned wire format safe for unordered/repeated peer delivery and late-join snapshots. */
object WhiteboardModel {
    fun newStroke(colorArgb: Long, thickness: Float, points: List<NormalizedPoint>) =
        SharedStroke(UUID.randomUUID().toString(), colorArgb, thickness.coerceAtLeast(0.5f), points.toList())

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
}
