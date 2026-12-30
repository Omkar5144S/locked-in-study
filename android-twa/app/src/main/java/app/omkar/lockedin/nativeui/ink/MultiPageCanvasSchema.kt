package app.omkar.lockedin.nativeui.ink

import androidx.annotation.Keep
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * v3.6.5 G6: Canonical multi-page canvas schema:
 * `canvas.pages: [{bg, strokes, textBlocks, imageBlocks}]`.
 * 100% additive and lossless with existing single-page [NotePage].
 */
@Keep
data class CanvasPageSchema(
    val pageId: String = UUID.randomUUID().toString(),
    val bg: String = "BLANK",
    val strokes: List<SharedStroke> = emptyList(),
    val textBlocks: List<ExtraBlock.TextBlock> = emptyList(),
    val imageBlocks: List<ExtraBlock.ImageBlock> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("pageId", pageId)
        put("bg", bg)
        put("strokes", JSONArray(WhiteboardModel.encodeNotebookStrokes(strokes).lines().filter { it.isNotBlank() }))
        put("textBlocks", ExtraBlock.listToJson(textBlocks))
        put("imageBlocks", ExtraBlock.listToJson(imageBlocks))
    }

    fun toNotePage(existing: NotePage = NotePage(pageId = pageId)): NotePage {
        val otherBlocks = existing.extraBlocks.filterNot {
            it is ExtraBlock.TextBlock || it is ExtraBlock.ImageBlock
        }
        return existing.copy(
            pageId = pageId,
            template = bg.ifBlank { "BLANK" },
            strokes = strokes,
            extraBlocks = otherBlocks + textBlocks + imageBlocks
        )
    }

    companion object {
        fun fromNotePage(page: NotePage): CanvasPageSchema = CanvasPageSchema(
            pageId = page.pageId,
            bg = page.template.ifBlank { "BLANK" },
            strokes = page.strokes,
            textBlocks = page.extraBlocks.filterIsInstance<ExtraBlock.TextBlock>(),
            imageBlocks = page.extraBlocks.filterIsInstance<ExtraBlock.ImageBlock>()
        )

        fun fromJson(obj: JSONObject?): CanvasPageSchema? {
            if (obj == null) return null
            val pageId = obj.optString("pageId", "").ifBlank { UUID.randomUUID().toString() }
            val bg = obj.optString("bg", "BLANK").ifBlank { "BLANK" }
            val strokeArr = obj.optJSONArray("strokes")
            val strokes = if (strokeArr != null && strokeArr.length() > 0) {
                val joined = buildString {
                    for (i in 0 until strokeArr.length()) {
                        val line = strokeArr.optString(i, "")
                        if (line.isNotBlank()) {
                            append(line)
                            append('\n')
                        }
                    }
                }
                WhiteboardModel.decodeNotebookStrokes(joined)
            } else emptyList()
            val textBlocks = ExtraBlock.listFromJson(obj.optJSONArray("textBlocks"))
                .filterIsInstance<ExtraBlock.TextBlock>()
            val imageBlocks = ExtraBlock.listFromJson(obj.optJSONArray("imageBlocks"))
                .filterIsInstance<ExtraBlock.ImageBlock>()
            return CanvasPageSchema(
                pageId = pageId,
                bg = bg,
                strokes = strokes,
                textBlocks = textBlocks,
                imageBlocks = imageBlocks
            )
        }
    }
}

/**
 * v3.6.5 G6: Pure-Kotlin lasso selection, move, scale, and duplicate engine across
 * TextBlock and ImageBlock items without hoisting active ink stroke state.
 */
@Keep
object BlockLassoEngine {

    /** Returns IDs of all blocks whose bounding box overlaps the marquee rect. */
    fun selectBlocksInRect(
        blocks: List<ExtraBlock>,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float
    ): Set<String> {
        val left = min(x0, x1)
        val right = max(x0, x1)
        val top = min(y0, y1)
        val bottom = max(y0, y1)
        val selected = LinkedHashSet<String>()
        for (b in blocks) {
            val bRight = b.x + b.width
            val bBottom = b.y + b.height
            if (bRight >= left && b.x <= right && bBottom >= top && b.y <= bottom) {
                selected.add(b.id)
            }
        }
        return selected
    }

    /** Moves selected blocks rigidly clamped inside `[0f, 1f]`. */
    fun moveSelectedBlocks(
        blocks: List<ExtraBlock>,
        selectedIds: Set<String>,
        dx: Float,
        dy: Float
    ): List<ExtraBlock> {
        if (selectedIds.isEmpty()) return blocks
        return blocks.map { b ->
            if (b.id !in selectedIds) b
            else {
                val nx = (b.x + dx).coerceIn(0f, (1f - b.width).coerceAtLeast(0f))
                val ny = (b.y + dy).coerceIn(0f, (1f - b.height).coerceAtLeast(0f))
                copyGeometry(b, nx, ny, b.width, b.height)
            }
        }
    }

    /** Scales selected blocks around `(pivotX, pivotY)` preserving minimum readable bounds. */
    fun scaleSelectedBlocks(
        blocks: List<ExtraBlock>,
        selectedIds: Set<String>,
        scaleFactor: Float,
        pivotX: Float,
        pivotY: Float
    ): List<ExtraBlock> {
        if (selectedIds.isEmpty()) return blocks
        val s = scaleFactor.coerceIn(0.4f, 3.0f)
        return blocks.map { b ->
            if (b.id !in selectedIds) b
            else {
                val newW = (b.width * s).coerceIn(0.08f, 0.96f)
                val newH = (b.height * s).coerceIn(0.05f, 0.92f)
                val newX = (pivotX + (b.x - pivotX) * s).coerceIn(0f, (1f - newW).coerceAtLeast(0f))
                val newY = (pivotY + (b.y - pivotY) * s).coerceIn(0f, (1f - newH).coerceAtLeast(0f))
                copyGeometry(b, newX, newY, newW, newH)
            }
        }
    }

    /** Duplicates selected blocks with fresh UUIDs and slight offset, preserving original blocks. */
    fun duplicateSelectedBlocks(
        blocks: List<ExtraBlock>,
        selectedIds: Set<String>,
        offsetX: Float = 0.03f,
        offsetY: Float = 0.03f
    ): Pair<List<ExtraBlock>, Set<String>> {
        if (selectedIds.isEmpty()) return blocks to emptySet()
        val copies = ArrayList<ExtraBlock>()
        val newIds = LinkedHashSet<String>()
        for (b in blocks) {
            if (b.id !in selectedIds) continue
            val newId = UUID.randomUUID().toString()
            val nx = (b.x + offsetX).coerceIn(0f, (1f - b.width).coerceAtLeast(0f))
            val ny = (b.y + offsetY).coerceIn(0f, (1f - b.height).coerceAtLeast(0f))
            val clone = when (b) {
                is ExtraBlock.TextBlock -> b.copy(id = newId, x = nx, y = ny)
                is ExtraBlock.ImageBlock -> b.copy(id = newId, x = nx, y = ny)
                is ExtraBlock.FormulaBlock -> b.copy(id = newId, x = nx, y = ny)
                is ExtraBlock.CheckpointBlock -> b.copy(id = newId, x = nx, y = ny)
                is ExtraBlock.PyqBlock -> b.copy(id = newId, x = nx, y = ny)
                is ExtraBlock.ErrorTagBlock -> b.copy(id = newId, x = nx, y = ny)
                is ExtraBlock.RetroBlock -> b.copy(id = newId, x = nx, y = ny)
            }
            copies.add(clone)
            newIds.add(newId)
        }
        return (blocks + copies) to newIds
    }

    private fun copyGeometry(b: ExtraBlock, x: Float, y: Float, w: Float, h: Float): ExtraBlock = when (b) {
        is ExtraBlock.TextBlock -> b.copy(x = x, y = y, width = w, height = h)
        is ExtraBlock.ImageBlock -> b.copy(x = x, y = y, width = w, height = h)
        is ExtraBlock.FormulaBlock -> b.copy(x = x, y = y, width = w, height = h)
        is ExtraBlock.CheckpointBlock -> b.copy(x = x, y = y, width = w, height = h)
        is ExtraBlock.PyqBlock -> b.copy(x = x, y = y, width = w, height = h)
        is ExtraBlock.ErrorTagBlock -> b.copy(x = x, y = y, width = w, height = h)
        is ExtraBlock.RetroBlock -> b.copy(x = x, y = y, width = w, height = h)
    }
}
