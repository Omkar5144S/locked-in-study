package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * v3.4.1.2 G2: Typed mixed-mode page overlay blocks rendered above the ink canvas.
 * Coordinates and dimensions are normalized in [0f..1f] relative to the canvas bounds.
 */
sealed class ExtraBlock {
    abstract val id: String
    abstract val x: Float
    abstract val y: Float
    abstract val width: Float
    abstract val height: Float
    /** v3.5.0 G1: Bidirectional OIIX binding to strokes that produced or anchor this block. */
    abstract val strokeIds: List<UUID>

    /** v3.4.1.3 G5: Character range inside [TextBlock.content] that is cloze-masked. */
    data class MaskRange(
        val start: Int,
        val end: Int
    )

    data class TextBlock(
        override val id: String = UUID.randomUUID().toString(),
        override val x: Float = 0.2f,
        override val y: Float = 0.2f,
        override val width: Float = 0.55f,
        override val height: Float = 0.14f,
        val content: String = "",
        val fontSizeSp: Float = 16f,
        val colorHex: Long = 0xFFE5E7EBL,
        val masks: List<MaskRange> = emptyList(),
        val isOnRevisionSheet: Boolean = false,
        override val strokeIds: List<UUID> = emptyList(),
        val isUnderlined: Boolean = false,
        val isStruckThrough: Boolean = false
    ) : ExtraBlock()

    data class ImageBlock(
        override val id: String = UUID.randomUUID().toString(),
        override val x: Float = 0.2f,
        override val y: Float = 0.2f,
        override val width: Float = 0.48f,
        override val height: Float = 0.32f,
        val uri: String,
        val aspectRatio: Float = 1.5f,
        val isOnRevisionSheet: Boolean = false,
        override val strokeIds: List<UUID> = emptyList()
    ) : ExtraBlock()

    data class FormulaBlock(
        override val id: String = UUID.randomUUID().toString(),
        override val x: Float = 0.2f,
        override val y: Float = 0.2f,
        override val width: Float = 0.55f,
        override val height: Float = 0.12f,
        val latex: String,
        val displayLatex: String = formatDisplayLatex(latex),
        val createdAtMs: Long = System.currentTimeMillis(),
        val subject: String? = null,
        val chapter: String? = null,
        val isOnRevisionSheet: Boolean = false,
        override val strokeIds: List<UUID> = emptyList()
    ) : ExtraBlock()

    /** v3.4.1.3 G3: Cross-link chip pointing to a lecture checkpoint. */
    data class CheckpointBlock(
        override val id: String = UUID.randomUUID().toString(),
        override val x: Float = 0.2f,
        override val y: Float = 0.2f,
        override val width: Float = 0.58f,
        override val height: Float = 0.09f,
        val checkpointId: String,
        val label: String,
        val timestampSec: Int = 0,
        override val strokeIds: List<UUID> = emptyList()
    ) : ExtraBlock()

    /** v3.4.1.3 G3: Cross-link chip pointing to a PYQ question. */
    data class PyqBlock(
        override val id: String = UUID.randomUUID().toString(),
        override val x: Float = 0.2f,
        override val y: Float = 0.2f,
        override val width: Float = 0.58f,
        override val height: Float = 0.09f,
        val pyqId: String,
        val label: String,
        val questionExcerpt: String = "",
        override val strokeIds: List<UUID> = emptyList()
    ) : ExtraBlock()

    /** v3.4.1.3 G3: Cross-link chip pointing to an error-tag review item. */
    data class ErrorTagBlock(
        override val id: String = UUID.randomUUID().toString(),
        override val x: Float = 0.2f,
        override val y: Float = 0.2f,
        override val width: Float = 0.58f,
        override val height: Float = 0.09f,
        val errorTagId: String,
        val label: String,
        val reason: String = "",
        override val strokeIds: List<UUID> = emptyList()
    ) : ExtraBlock()

    /** v3.4.1.3 G3: Cross-link chip pointing to a post-session micro-retro. */
    data class RetroBlock(
        override val id: String = UUID.randomUUID().toString(),
        override val x: Float = 0.2f,
        override val y: Float = 0.2f,
        override val width: Float = 0.58f,
        override val height: Float = 0.09f,
        val retroId: String,
        val label: String,
        val rating: String = "",
        override val strokeIds: List<UUID> = emptyList()
    ) : ExtraBlock()

    companion object {
        const val TYPE_TEXT = "text"
        const val TYPE_IMAGE = "image"
        const val TYPE_FORMULA = "formula"
        const val TYPE_CHECKPOINT = "checkpoint"
        const val TYPE_PYQ = "pyq"
        const val TYPE_ERROR_TAG = "error_tag"
        const val TYPE_RETRO = "retro"

        fun formatCheckpointTimestamp(seconds: Int): String {
            val safe = seconds.coerceAtLeast(0)
            val h = safe / 3600
            val m = (safe % 3600) / 60
            val s = safe % 60
            return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
        }

        /** Maps cross-link blocks to existing top-level [LockedInDestination] route strings. */
        fun resolveCrossLinkRoute(block: ExtraBlock): String? = when (block) {
            is CheckpointBlock -> "insights"
            is PyqBlock -> "study"
            is ErrorTagBlock -> "study"
            is RetroBlock -> "focus"
            is TextBlock, is ImageBlock, is FormulaBlock -> null
        }

        /** Human-readable entity label for snackbar confirmation after cross-link navigation. */
        fun resolveCrossLinkLabel(block: ExtraBlock): String? = when (block) {
            is CheckpointBlock -> "checkpoint ${formatCheckpointTimestamp(block.timestampSec)} — ${block.label}".trim()
            is PyqBlock -> "PYQ — ${block.label}".trim()
            is ErrorTagBlock -> "error tag — ${block.label}".trim()
            is RetroBlock -> "retro — ${block.label}".trim()
            is TextBlock, is ImageBlock, is FormulaBlock -> null
        }

        /** Target entity identifier for cross-link deep-linking (v3.4.1.5 G1). */
        fun resolveCrossLinkEntityId(block: ExtraBlock): String? = when (block) {
            is CheckpointBlock -> block.checkpointId.takeIf { it.isNotBlank() }
            is PyqBlock -> block.pyqId.takeIf { it.isNotBlank() }
            is ErrorTagBlock -> block.errorTagId.takeIf { it.isNotBlank() }
            is RetroBlock -> block.retroId.takeIf { it.isNotBlank() }
            is TextBlock, is ImageBlock, is FormulaBlock -> null
        }

        /** Produces a lightweight readable representation for v1 FormulaBlock cards and Sprint. */
        fun formatDisplayLatex(raw: String): String {
            var s = raw.trim()
            if (s.isEmpty()) return ""
            val fracRegex = Regex("\\\\frac\\{([^{}]+)}\\{([^{}]+)}")
            repeat(4) {
                val next = fracRegex.replace(s) { m -> "${m.groupValues[1]}/${m.groupValues[2]}" }
                if (next == s) return@repeat
                s = next
            }
            return s
                .replace("\\times", "×")
                .replace("\\cdot", "·")
                .replace("\\div", "÷")
                .replace("\\sqrt", "√")
                .replace("\\pi", "π")
                .replace("\\alpha", "α")
                .replace("\\beta", "β")
                .replace("\\theta", "θ")
                .replace("\\Delta", "Δ")
                .replace("\\Sigma", "Σ")
        }

        fun toJson(block: ExtraBlock): JSONObject = JSONObject().apply {
            put("id", block.id)
            put("x", block.x.toDouble())
            put("y", block.y.toDouble())
            put("width", block.width.toDouble())
            put("height", block.height.toDouble())
            if (block.strokeIds.isNotEmpty()) {
                val idsArr = JSONArray()
                for (sid in block.strokeIds) idsArr.put(sid.toString())
                put("strokeIds", idsArr)
            }
            when (block) {
                is TextBlock -> {
                    put("type", TYPE_TEXT)
                    put("content", block.content)
                    put("fontSizeSp", block.fontSizeSp.toDouble())
                    put("colorHex", block.colorHex)
                    if (block.isOnRevisionSheet) put("isOnRevisionSheet", true)
                    if (block.isUnderlined) put("isUnderlined", true)
                    if (block.isStruckThrough) put("isStruckThrough", true)
                    if (block.masks.isNotEmpty()) {
                        val masksArr = JSONArray()
                        block.masks.forEach { m ->
                            masksArr.put(JSONObject().put("start", m.start).put("end", m.end))
                        }
                        put("masks", masksArr)
                    }
                }
                is ImageBlock -> {
                    put("type", TYPE_IMAGE)
                    put("uri", block.uri)
                    put("aspectRatio", block.aspectRatio.toDouble())
                    if (block.isOnRevisionSheet) put("isOnRevisionSheet", true)
                }
                is FormulaBlock -> {
                    put("type", TYPE_FORMULA)
                    put("latex", block.latex)
                    put("displayLatex", block.displayLatex)
                    put("createdAtMs", block.createdAtMs)
                    if (!block.subject.isNullOrBlank()) put("subject", block.subject)
                    if (!block.chapter.isNullOrBlank()) put("chapter", block.chapter)
                    if (block.isOnRevisionSheet) put("isOnRevisionSheet", true)
                }
                is CheckpointBlock -> {
                    put("type", TYPE_CHECKPOINT)
                    put("checkpointId", block.checkpointId)
                    put("label", block.label)
                    put("timestampSec", block.timestampSec)
                }
                is PyqBlock -> {
                    put("type", TYPE_PYQ)
                    put("pyqId", block.pyqId)
                    put("label", block.label)
                    put("questionExcerpt", block.questionExcerpt)
                }
                is ErrorTagBlock -> {
                    put("type", TYPE_ERROR_TAG)
                    put("errorTagId", block.errorTagId)
                    put("label", block.label)
                    put("reason", block.reason)
                }
                is RetroBlock -> {
                    put("type", TYPE_RETRO)
                    put("retroId", block.retroId)
                    put("label", block.label)
                    put("rating", block.rating)
                }
            }
        }

        private fun parseStrokeIds(obj: JSONObject, legacyStrokes: List<SharedStroke>): List<UUID> {
            val arr = obj.optJSONArray("strokeIds")
            if (arr != null && arr.length() > 0) {
                val out = ArrayList<UUID>(arr.length())
                for (i in 0 until arr.length()) {
                    OiiXBinding.parseUuidOrNull(arr.optString(i, null))?.let(out::add)
                }
                if (out.isNotEmpty()) return out
            }
            val legacyIdxArr = obj.optJSONArray("strokeIndices")
            if (legacyIdxArr != null && legacyIdxArr.length() > 0 && legacyStrokes.isNotEmpty()) {
                val indices = ArrayList<Int>(legacyIdxArr.length())
                for (i in 0 until legacyIdxArr.length()) {
                    val idx = legacyIdxArr.optInt(i, -1)
                    if (idx >= 0) indices.add(idx)
                }
                return OiiXBinding.resolveStrokeIdsFromIndices(indices, legacyStrokes)
            }
            return emptyList()
        }

        fun fromJson(obj: JSONObject, legacyStrokes: List<SharedStroke> = emptyList()): ExtraBlock? {
            val type = obj.optString("type").trim()
            val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
            val x = obj.optDouble("x", 0.2).toFloat().coerceIn(0f, 1f)
            val y = obj.optDouble("y", 0.2).toFloat().coerceIn(0f, 1f)
            val width = obj.optDouble("width", 0.4f.toDouble()).toFloat().coerceIn(0.05f, 1f)
            val height = obj.optDouble("height", 0.14f.toDouble()).toFloat().coerceIn(0.04f, 1f)
            val strokeIds = parseStrokeIds(obj, legacyStrokes)
            return when (type) {
                TYPE_TEXT -> {
                    val content = obj.optString("content", "")
                    val masksArr = obj.optJSONArray("masks")
                    val masks = if (masksArr != null && masksArr.length() > 0) {
                        buildList {
                            for (i in 0 until masksArr.length()) {
                                val mo = masksArr.optJSONObject(i) ?: continue
                                val s = mo.optInt("start", -1)
                                val e = mo.optInt("end", -1)
                                if (s >= 0 && e > s && e <= content.length) {
                                    add(MaskRange(s, e))
                                }
                            }
                        }
                    } else {
                        emptyList()
                    }
                    TextBlock(
                        id = id,
                        x = x,
                        y = y,
                        width = width,
                        height = height,
                        content = content,
                        fontSizeSp = obj.optDouble("fontSizeSp", 16.0).toFloat().coerceIn(12f, 32f),
                        colorHex = obj.optLong("colorHex", 0xFFE5E7EBL),
                        masks = masks,
                        isOnRevisionSheet = obj.optBoolean("isOnRevisionSheet", false),
                        strokeIds = strokeIds,
                        isUnderlined = obj.optBoolean("isUnderlined", false),
                        isStruckThrough = obj.optBoolean("isStruckThrough", false)
                    )
                }
                TYPE_IMAGE -> {
                    val uri = obj.optString("uri", "")
                    if (uri.isBlank()) return null
                    ImageBlock(
                        id = id,
                        x = x,
                        y = y,
                        width = width,
                        height = height,
                        uri = uri,
                        aspectRatio = obj.optDouble("aspectRatio", 1.5).toFloat().coerceAtLeast(0.1f),
                        isOnRevisionSheet = obj.optBoolean("isOnRevisionSheet", false),
                        strokeIds = strokeIds
                    )
                }
                TYPE_FORMULA -> {
                    val latex = obj.optString("latex", "")
                    if (latex.isBlank()) return null
                    val display = obj.optString("displayLatex", "").ifBlank { formatDisplayLatex(latex) }
                    FormulaBlock(
                        id = id,
                        x = x,
                        y = y,
                        width = width,
                        height = height,
                        latex = latex,
                        displayLatex = display,
                        createdAtMs = obj.optLong("createdAtMs", 0L),
                        subject = obj.optString("subject", "").ifBlank { null },
                        chapter = obj.optString("chapter", "").ifBlank { null },
                        isOnRevisionSheet = obj.optBoolean("isOnRevisionSheet", false),
                        strokeIds = strokeIds
                    )
                }
                TYPE_CHECKPOINT -> {
                    val checkpointId = obj.optString("checkpointId", "")
                    if (checkpointId.isBlank()) return null
                    CheckpointBlock(
                        id = id,
                        x = x,
                        y = y,
                        width = width,
                        height = height,
                        checkpointId = checkpointId,
                        label = obj.optString("label", ""),
                        timestampSec = obj.optInt("timestampSec", 0),
                        strokeIds = strokeIds
                    )
                }
                TYPE_PYQ -> {
                    val pyqId = obj.optString("pyqId", "")
                    if (pyqId.isBlank()) return null
                    PyqBlock(
                        id = id,
                        x = x,
                        y = y,
                        width = width,
                        height = height,
                        pyqId = pyqId,
                        label = obj.optString("label", ""),
                        questionExcerpt = obj.optString("questionExcerpt", ""),
                        strokeIds = strokeIds
                    )
                }
                TYPE_ERROR_TAG -> {
                    val errorTagId = obj.optString("errorTagId", "")
                    if (errorTagId.isBlank()) return null
                    ErrorTagBlock(
                        id = id,
                        x = x,
                        y = y,
                        width = width,
                        height = height,
                        errorTagId = errorTagId,
                        label = obj.optString("label", ""),
                        reason = obj.optString("reason", ""),
                        strokeIds = strokeIds
                    )
                }
                TYPE_RETRO -> {
                    val retroId = obj.optString("retroId", "")
                    if (retroId.isBlank()) return null
                    RetroBlock(
                        id = id,
                        x = x,
                        y = y,
                        width = width,
                        height = height,
                        retroId = retroId,
                        label = obj.optString("label", ""),
                        rating = obj.optString("rating", ""),
                        strokeIds = strokeIds
                    )
                }
                else -> null
            }
        }

        fun listToJson(blocks: List<ExtraBlock>): JSONArray = JSONArray().apply {
            for (b in blocks) put(toJson(b))
        }

        fun listFromJson(arr: JSONArray?, legacyStrokes: List<SharedStroke> = emptyList()): List<ExtraBlock> {
            if (arr == null || arr.length() == 0) return emptyList()
            val out = ArrayList<ExtraBlock>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                fromJson(obj, legacyStrokes)?.let(out::add)
            }
            return out
        }
    }
}
