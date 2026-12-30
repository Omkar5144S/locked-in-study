package app.omkar.lockedin.nativeui.ink

import androidx.annotation.Keep
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlin.math.abs

/**
 * v3.6.2 G3: Pure-Kotlin "Drag-to-Insert-Room" vertical shifting engine.
 * Shifts all strokes and [ExtraBlock]s located at or below [anchorYNorm] downward by [deltaYNorm]
 * when drag exceeds [threshold], strictly preserving stroke and block order.
 */
@Keep
object InsertRoomEngine {
    const val DEFAULT_INSERT_ROOM_THRESHOLD: Float = 0.03f

    data class InsertRoomResult(
        val strokes: List<SharedStroke>,
        val blocks: List<ExtraBlock>,
        val shiftedStrokeCount: Int,
        val shiftedBlockCount: Int
    ) {
        val changed: Boolean get() = shiftedStrokeCount > 0 || shiftedBlockCount > 0
    }

    fun shiftContentBelow(
        strokes: List<SharedStroke>,
        blocks: List<ExtraBlock>,
        anchorYNorm: Float,
        deltaYNorm: Float,
        threshold: Float = DEFAULT_INSERT_ROOM_THRESHOLD,
        clampToUnitSquare: Boolean = true
    ): InsertRoomResult {
        if (deltaYNorm <= 0f || abs(deltaYNorm) < threshold.coerceAtLeast(0f)) {
            return InsertRoomResult(strokes, blocks, 0, 0)
        }

        var shiftedStrokes = 0
        val nextStrokes = strokes.map { stroke ->
            val minY = stroke.points.minOfOrNull { it.y } ?: Float.NEGATIVE_INFINITY
            if (minY >= anchorYNorm) {
                shiftedStrokes++
                val shiftedPts = stroke.points.map { p ->
                    val ny = if (clampToUnitSquare) (p.y + deltaYNorm).coerceIn(0f, 1f) else p.y + deltaYNorm
                    NormalizedPoint(p.x, ny)
                }
                val shiftedRaw = stroke.rawPoints.map { rp ->
                    val ny = if (clampToUnitSquare) (rp.y + deltaYNorm).coerceIn(0f, 1f) else rp.y + deltaYNorm
                    rp.copy(y = ny)
                }
                stroke.copy(points = shiftedPts, rawPoints = shiftedRaw)
            } else {
                stroke
            }
        }

        var shiftedBlocks = 0
        val nextBlocks = blocks.map { block ->
            if (block.y >= anchorYNorm) {
                shiftedBlocks++
                val ny = if (clampToUnitSquare) (block.y + deltaYNorm).coerceIn(0f, 1f) else block.y + deltaYNorm
                shiftBlockY(block, ny)
            } else {
                block
            }
        }

        return InsertRoomResult(
            strokes = if (shiftedStrokes > 0) nextStrokes else strokes,
            blocks = if (shiftedBlocks > 0) nextBlocks else blocks,
            shiftedStrokeCount = shiftedStrokes,
            shiftedBlockCount = shiftedBlocks
        )
    }

    private fun shiftBlockY(block: ExtraBlock, newYNorm: Float): ExtraBlock = when (block) {
        is ExtraBlock.TextBlock -> block.copy(y = newYNorm)
        is ExtraBlock.ImageBlock -> block.copy(y = newYNorm)
        is ExtraBlock.FormulaBlock -> block.copy(y = newYNorm)
        is ExtraBlock.CheckpointBlock -> block.copy(y = newYNorm)
        is ExtraBlock.PyqBlock -> block.copy(y = newYNorm)
        is ExtraBlock.ErrorTagBlock -> block.copy(y = newYNorm)
        is ExtraBlock.RetroBlock -> block.copy(y = newYNorm)
    }
}

/**
 * v3.6.2 G3: Pure-Kotlin coordinate mapping for the 2.5× bottom Zoom Writing Pad overlay.
 * Maps pointer input inside the zoomed strip directly into normalized `[0..1]` main page coords.
 */
@Keep
object ZoomWritingPadMath {
    const val DEFAULT_SCALE: Float = 2.5f
    const val DEFAULT_WINDOW_WIDTH_NORM: Float = 1f / DEFAULT_SCALE
    const val DEFAULT_WINDOW_HEIGHT_NORM: Float = 0.14f

    fun padToPage(
        padX: Float,
        padY: Float,
        padWidth: Float,
        padHeight: Float,
        windowLeftNorm: Float,
        windowTopNorm: Float,
        scale: Float = DEFAULT_SCALE,
        windowHeightNorm: Float = DEFAULT_WINDOW_HEIGHT_NORM
    ): NormalizedPoint {
        val safeW = padWidth.coerceAtLeast(1f)
        val safeH = padHeight.coerceAtLeast(1f)
        val safeScale = scale.coerceIn(1.25f, 5f)
        val windowW = (1f / safeScale).coerceIn(0.15f, 1f)
        val u = (padX / safeW).coerceIn(0f, 1f)
        val v = (padY / safeH).coerceIn(0f, 1f)
        val pageX = (windowLeftNorm + u * windowW).coerceIn(0f, 1f)
        val pageY = (windowTopNorm + v * windowHeightNorm.coerceIn(0.05f, 0.5f)).coerceIn(0f, 1f)
        return NormalizedPoint(pageX, pageY)
    }

    fun advanceWindowLeft(
        currentLeft: Float,
        scale: Float = DEFAULT_SCALE,
        advanceRatio: Float = 0.72f
    ): Float {
        val windowW = (1f / scale.coerceIn(1.25f, 5f)).coerceIn(0.15f, 1f)
        val maxLeft = (1f - windowW).coerceAtLeast(0f)
        return (currentLeft + windowW * advanceRatio.coerceIn(0.25f, 1f)).coerceIn(0f, maxLeft)
    }

    fun retreatWindowLeft(
        currentLeft: Float,
        scale: Float = DEFAULT_SCALE,
        advanceRatio: Float = 0.72f
    ): Float {
        val windowW = (1f / scale.coerceIn(1.25f, 5f)).coerceIn(0.15f, 1f)
        return (currentLeft - windowW * advanceRatio.coerceIn(0.25f, 1f)).coerceAtLeast(0f)
    }
}
