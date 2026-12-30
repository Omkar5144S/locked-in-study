package app.omkar.lockedin.nativeui.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ink.ZoomWritingPadMath
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.2 G3: Optional 2.5× bottom Zoom Writing Pad overlay strip for comfortable handwriting
 * on compact phones (Vivo Y33s perf floor).
 *
 * Strictly preserves Compose phase isolation:
 * - Active strokes live strictly inside this composable's local buffer (zero parent hoisting).
 * - Rendering uses Modifier.offset { IntOffset.Zero }, Modifier.graphicsLayer, Modifier.drawWithCache.
 * - Zero RenderEffect.createBlurEffect.
 * - Maps scaled pointer input directly to normalized main page coordinates via [ZoomWritingPadMath].
 */
@Composable
fun ZoomWritingPadOverlay(
    strokeColor: Color,
    strokeWidthPx: Float,
    windowLeftNorm: Float = 0f,
    windowTopNorm: Float = 0.25f,
    scale: Float = ZoomWritingPadMath.DEFAULT_SCALE,
    onWindowShift: (newLeftNorm: Float, newTopNorm: Float) -> Unit = { _, _ -> },
    onCommitStrokeToPage: (List<NormalizedPoint>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var padSize by remember { mutableStateOf(IntSize.Zero) }
    var leftNorm by remember(windowLeftNorm) { mutableFloatStateOf(windowLeftNorm) }
    var topNorm by remember(windowTopNorm) { mutableFloatStateOf(windowTopNorm) }
    val localPadStroke = remember { mutableStateListOf<Offset>() }
    val committedPageStroke = remember { mutableStateListOf<NormalizedPoint>() }
    var drawTick by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(topStart = Dimens.radiusMd, topEnd = Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(topStart = Dimens.radiusMd, topEnd = Dimens.radiusMd))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics { contentDescription = "Zoom Writing Pad Overlay" },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Zoom Pad · ${scale}×",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        leftNorm = ZoomWritingPadMath.retreatWindowLeft(leftNorm, scale)
                        onWindowShift(leftNorm, topNorm)
                    }
                ) { Text("Prev") }
                TextButton(
                    onClick = {
                        leftNorm = ZoomWritingPadMath.advanceWindowLeft(leftNorm, scale)
                        onWindowShift(leftNorm, topNorm)
                    }
                ) { Text("Next") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }

        val lineGuide = palette.border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface2.copy(alpha = 0.55f))
                .border(1.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                .offset { IntOffset.Zero }
                .graphicsLayer { clip = true }
                .onSizeChanged { padSize = it }
                .pointerInput(scale, leftNorm, topNorm) {
                    detectDragGestures(
                        onDragStart = { start ->
                            localPadStroke.clear()
                            committedPageStroke.clear()
                            localPadStroke.add(start)
                            val pagePt = ZoomWritingPadMath.padToPage(
                                padX = start.x,
                                padY = start.y,
                                padWidth = padSize.width.toFloat(),
                                padHeight = padSize.height.toFloat(),
                                windowLeftNorm = leftNorm,
                                windowTopNorm = topNorm,
                                scale = scale
                            )
                            committedPageStroke.add(pagePt)
                            drawTick++
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pos = change.position
                            localPadStroke.add(pos)
                            val pagePt = ZoomWritingPadMath.padToPage(
                                padX = pos.x,
                                padY = pos.y,
                                padWidth = padSize.width.toFloat(),
                                padHeight = padSize.height.toFloat(),
                                windowLeftNorm = leftNorm,
                                windowTopNorm = topNorm,
                                scale = scale
                            )
                            committedPageStroke.add(pagePt)
                            drawTick++
                        },
                        onDragEnd = {
                            if (committedPageStroke.size >= 2) {
                                onCommitStrokeToPage(committedPageStroke.toList())
                            }
                            localPadStroke.clear()
                            committedPageStroke.clear()
                            drawTick++
                        },
                        onDragCancel = {
                            localPadStroke.clear()
                            committedPageStroke.clear()
                            drawTick++
                        }
                    )
                }
                .drawWithCache {
                    val tickRead = drawTick
                    val path = Path()
                    if (tickRead >= 0 && localPadStroke.size >= 2) {
                        path.moveTo(localPadStroke.first().x, localPadStroke.first().y)
                        for (i in 1 until localPadStroke.size) {
                            val pt = localPadStroke[i]
                            path.lineTo(pt.x, pt.y)
                        }
                    }
                    val style = Stroke(
                        width = (strokeWidthPx * scale * 0.65f).coerceIn(2f, 18f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                    val guideY = size.height * 0.72f
                    onDrawBehind {
                        drawLine(
                            color = lineGuide,
                            start = Offset(12f, guideY),
                            end = Offset(size.width - 12f, guideY),
                            strokeWidth = 1.5f
                        )
                        if (localPadStroke.size >= 2) {
                            drawPath(path = path, color = strokeColor, style = style)
                        }
                    }
                }
        )
    }
}
