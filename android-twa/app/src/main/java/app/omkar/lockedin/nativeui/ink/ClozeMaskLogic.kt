package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import java.util.UUID

/**
 * v3.4.1.3 G5 + v3.5.0 G1: Pure helpers for inline cloze masks inside [ExtraBlock.TextBlock].
 * Pairs with [app.omkar.lockedin.nativeui.data.RevisionDeckStore.createFlashcardsFromNotebookElements]
 * using the existing `shape = "cloze"` (`"prompt || hidden"`) contract without altering the card scheduler.
 */
object ClozeMaskLogic {

    fun addMaskRange(
        existing: List<ExtraBlock.MaskRange>,
        start: Int,
        end: Int,
        contentLength: Int
    ): List<ExtraBlock.MaskRange> {
        val s = minOf(start, end).coerceIn(0, contentLength)
        val e = maxOf(start, end).coerceIn(0, contentLength)
        if (e <= s) return existing
        val sorted = (existing + ExtraBlock.MaskRange(s, e))
            .filter { it.start in 0 until it.end && it.end <= contentLength }
            .sortedWith(compareBy({ it.start }, { it.end }))
        val merged = mutableListOf<ExtraBlock.MaskRange>()
        for (range in sorted) {
            val last = merged.lastOrNull()
            if (last == null || range.start > last.end) {
                merged.add(range)
            } else {
                merged[merged.lastIndex] = ExtraBlock.MaskRange(last.start, maxOf(last.end, range.end))
            }
        }
        return merged
    }

    /** Formats text for normal view with each masked span replaced by a redacted bar. */
    fun formatMaskedDisplay(content: String, masks: List<ExtraBlock.MaskRange>): String {
        if (masks.isEmpty() || content.isEmpty()) return content
        val sorted = masks
            .filter { it.start in 0 until it.end && it.end <= content.length }
            .sortedBy { it.start }
        if (sorted.isEmpty()) return content
        val sb = StringBuilder()
        var cursor = 0
        for (m in sorted) {
            if (m.start > cursor) sb.append(content, cursor, m.start)
            val len = (m.end - m.start).coerceIn(3, 8)
            sb.append("█".repeat(len))
            cursor = m.end
        }
        if (cursor < content.length) sb.append(content, cursor, content.length)
        return sb.toString()
    }

    /** Standard cloze string (`"Capital of France is [___]"`). */
    fun toClozePrompt(content: String, mask: ExtraBlock.MaskRange): String {
        if (mask.start !in 0 until mask.end || mask.end > content.length) return content
        val before = content.substring(0, mask.start)
        val after = content.substring(mask.end)
        return "$before[___]$after".trim()
    }

    /** Wire format expected by `RevisionDeckStore.splitNotebookElementToCard(raw, shape = "cloze")`. */
    fun toRevisionDeckClozeWire(content: String, mask: ExtraBlock.MaskRange): String? {
        if (mask.start !in 0 until mask.end || mask.end > content.length) return null
        val hidden = content.substring(mask.start, mask.end).trim()
        if (hidden.isEmpty()) return null
        val prompt = toClozePrompt(content, mask).replace("[___]", "").trim()
        return "$prompt || $hidden"
    }

    /** v3.5.0 G1: Attaches bound OIIX stroke IDs to a cloze-enabled [ExtraBlock.TextBlock]. */
    fun bindStrokeIds(block: ExtraBlock.TextBlock, strokeIds: List<UUID>): ExtraBlock.TextBlock =
        block.copy(strokeIds = (block.strokeIds + strokeIds).distinct())

    /** v3.5.0 G1: Resolves any strokes bound to a cloze-masked [ExtraBlock.TextBlock]. */
    fun resolveBoundStrokes(block: ExtraBlock.TextBlock, strokes: List<SharedStroke>): List<SharedStroke> =
        OiiXBinding.resolveStrokes(block.strokeIds, strokes)
}
