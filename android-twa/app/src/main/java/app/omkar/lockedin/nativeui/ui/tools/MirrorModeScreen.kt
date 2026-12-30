package app.omkar.lockedin.nativeui.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.1 G1: Mirror Mode screen (P3 Advanced Tool).
 * Reflects dry ink strokes symmetrically on Dispatchers.Default and renders strictly with
 * Modifier.drawWithCache, Modifier.graphicsLayer, and Modifier.offset.
 */
@Composable
fun MirrorModeScreen(
    strokes: List<SharedStroke>,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var axis by remember { mutableStateOf(MirrorAxis.HORIZONTAL) }
    var preview by remember(strokes) { mutableStateOf(MirrorPreviewData(axis = axis)) }

    LaunchedEffect(strokes, axis) {
        preview = MirrorModeEngine.reflectStrokesAsync(strokes = strokes, axis = axis)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp)
            .semantics { contentDescription = "Mirror Mode Screen" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(
                text = "Mirror Mode",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = "Symmetry preview · ${preview.original.size} source · ${preview.reflected.size} mirrored",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MirrorAxis.entries.forEach { option ->
                FilterChip(
                    selected = axis == option,
                    onClick = { axis = option },
                    label = { Text(option.label) }
                )
            }
        }

        val guideColor = palette.border
        val mirrorTint = palette.primary
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface2.copy(alpha = 0.45f))
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                .offset { IntOffset.Zero }
                .graphicsLayer { clip = true }
                .drawWithCache {
                    fun buildPathData(list: List<SharedStroke>, overrideColor: Color?): List<Triple<Path, Color, Stroke>> =
                        list.mapNotNull { stroke ->
                            if (stroke.isEraser || stroke.points.size < 2) return@mapNotNull null
                            val p = Path()
                            val first = stroke.points.first()
                            p.moveTo(first.x * size.width, first.y * size.height)
                            for (i in 1 until stroke.points.size) {
                                val pt = stroke.points[i]
                                p.lineTo(pt.x * size.width, pt.y * size.height)
                            }
                            val color = (overrideColor ?: Color(stroke.colorArgb.toInt()))
                                .copy(alpha = stroke.alpha.coerceIn(0.2f, 1f))
                            val style = Stroke(
                                width = stroke.thickness.coerceIn(1.5f, 8f),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                            Triple(p, color, style)
                        }

                    val origPaths = buildPathData(preview.original, null)
                    val mirrorPaths = buildPathData(preview.reflected, mirrorTint)
                    val midX = size.width / 2f
                    val midY = size.height / 2f

                    onDrawBehind {
                        if (axis == MirrorAxis.HORIZONTAL || axis == MirrorAxis.QUAD) {
                            drawLine(
                                color = guideColor,
                                start = Offset(midX, 0f),
                                end = Offset(midX, size.height),
                                strokeWidth = 1.5f
                            )
                        }
                        if (axis == MirrorAxis.VERTICAL || axis == MirrorAxis.QUAD) {
                            drawLine(
                                color = guideColor,
                                start = Offset(0f, midY),
                                end = Offset(size.width, midY),
                                strokeWidth = 1.5f
                            )
                        }
                        for ((p, c, s) in mirrorPaths) {
                            drawPath(path = p, color = c, style = s)
                        }
                        for ((p, c, s) in origPaths) {
                            drawPath(path = p, color = c, style = s)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (preview.original.isEmpty()) {
                Text(
                    text = "Add strokes in Notebook Studio to preview symmetry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}
