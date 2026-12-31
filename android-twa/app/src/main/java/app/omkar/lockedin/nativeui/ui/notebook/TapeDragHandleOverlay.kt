package app.omkar.lockedin.nativeui.ui.notebook

import androidx.annotation.Keep
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ink.TapeEngine
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlin.math.roundToInt

/**
 * Pure normalized-coordinate math for [TapeDragHandleOverlay] so rigid reposition
 * preserves Tape width/height and raw stroke geometry identically.
 */
@Keep
object TapeDragHandleMath {
    data class HandleAnchor(
        val strokeId: String,
        val screenX: Float,
        val screenY: Float
    )

    fun computeAnchor(
        stroke: SharedStroke,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        zoomScale: Float = 1f,
        panOffsetX: Float = 0f,
        panOffsetY: Float = 0f,
        handleOffsetPx: Float = 18f
    ): HandleAnchor? {
        if ((!stroke.isTape && stroke.shape != "tape") || stroke.points.size < 2) return null
        val bounds = WhiteboardModel.tapeBounds(stroke.copy(isTape = true)) ?: return null
        val w = canvasWidthPx.coerceAtLeast(1f)
        val h = canvasHeightPx.coerceAtLeast(1f)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val worldMidX = (bounds.left + bounds.right) * 0.5f * w
        val worldTopY = bounds.top * h
        val screenX = (worldMidX - cx) * zoomScale + cx + panOffsetX
        val screenY = ((worldTopY - cy) * zoomScale + cy + panOffsetY - handleOffsetPx).coerceAtLeast(8f)
        return HandleAnchor(strokeId = stroke.id, screenX = screenX, screenY = screenY)
    }

    /** Translates a single tape rigidly using [TapeEngine.moveTapeStroke] without mutating geometry. */
    fun applyRigidDrag(
        stroke: SharedStroke,
        dragDeltaXPx: Float,
        dragDeltaYPx: Float,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        zoomScale: Float = 1f
    ): SharedStroke {
        val safeZoom = zoomScale.coerceAtLeast(0.25f)
        val dxNorm = dragDeltaXPx / (canvasWidthPx.coerceAtLeast(1f) * safeZoom)
        val dyNorm = dragDeltaYPx / (canvasHeightPx.coerceAtLeast(1f) * safeZoom)
        return TapeEngine.moveTapeStroke(stroke, dxNorm, dyNorm)
    }
}

/**
 * v3.6.9 G4: Dedicated interactive drag handle pill for Tape strokes enabling effortless
 * single-object rigid repositioning without altering raw tape dimensions or geometry.
 */
@Composable
fun TapeDragHandleOverlay(
    tapeStroke: SharedStroke,
    canvasSize: IntSize,
    zoomScale: Float,
    panOffsetX: Float,
    panOffsetY: Float,
    isRevealed: Boolean,
    onMoveTape: (strokeId: String, dxNorm: Float, dyNorm: Float) -> Unit,
    onToggleReveal: (strokeId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    if ((!tapeStroke.isTape && tapeStroke.shape != "tape") || tapeStroke.points.size < 2) return
    val palette = LocalLockedInPalette.current
    val density = LocalDensity.current
    val handleOffsetPx = with(density) { 26.dp.toPx() }
    val halfPillWidthPx = with(density) { 54.dp.toPx() }

    val w = canvasSize.width.toFloat().coerceAtLeast(1f)
    val h = canvasSize.height.toFloat().coerceAtLeast(1f)
    val anchor = TapeDragHandleMath.computeAnchor(
        stroke = tapeStroke,
        canvasWidthPx = w,
        canvasHeightPx = h,
        zoomScale = zoomScale,
        panOffsetX = panOffsetX,
        panOffsetY = panOffsetY,
        handleOffsetPx = handleOffsetPx
    ) ?: return

    var dragX by remember(tapeStroke.id) { mutableFloatStateOf(0f) }
    var dragY by remember(tapeStroke.id) { mutableFloatStateOf(0f) }
    val latestOnMove by rememberUpdatedState(onMoveTape)
    val latestOnToggle by rememberUpdatedState(onToggleReveal)
    val latestZoom by rememberUpdatedState(zoomScale)

    Box(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (anchor.screenX - halfPillWidthPx + dragX).roundToInt(),
                        y = (anchor.screenY + dragY).roundToInt()
                    )
                }
                .graphicsLayer {
                    shadowElevation = 6f
                }
                .clip(RoundedCornerShape(50))
                .background(palette.surface.copy(alpha = 0.96f))
                .border(1.dp, palette.primaryBright.copy(alpha = 0.7f), RoundedCornerShape(50))
                .semantics { contentDescription = "Drag tape handle" }
                .pointerInput(tapeStroke.id, w, h) {
                    detectDragGestures(
                        onDragCancel = {
                            dragX = 0f
                            dragY = 0f
                        },
                        onDragEnd = {
                            val z = latestZoom.coerceAtLeast(0.25f)
                            val dxNorm = dragX / (w * z)
                            val dyNorm = dragY / (h * z)
                            dragX = 0f
                            dragY = 0f
                            if (dxNorm != 0f || dyNorm != 0f) {
                                latestOnMove(tapeStroke.id, dxNorm, dyNorm)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragX += dragAmount.x
                            dragY += dragAmount.y
                        }
                    )
                }
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(modifier = Modifier.size(width = 10.dp, height = 14.dp)) {
                val r = 1.5.dp.toPx()
                val xs = floatArrayOf(size.width * 0.25f, size.width * 0.75f)
                val ys = floatArrayOf(size.height * 0.2f, size.height * 0.5f, size.height * 0.8f)
                for (x in xs) {
                    for (y in ys) {
                        drawCircle(color = palette.primaryBright, radius = r, center = Offset(x, y))
                    }
                }
            }
            Text(
                text = "Move",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.primaryDim)
                    .clickable { latestOnToggle(tapeStroke.id) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isRevealed) "Hide" else "Reveal",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.primaryBright,
                    maxLines = 1
                )
            }
        }
    }
}
