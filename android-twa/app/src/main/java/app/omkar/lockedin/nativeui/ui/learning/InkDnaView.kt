package app.omkar.lockedin.nativeui.ui.learning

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlin.math.roundToInt

/**
 * v3.6.0 G2: Ink DNA stroke pattern visualization (coherence, curvature, eraser ratio, angle).
 * Strictly zero-recomposition GPU-isolated drawing via [drawWithCache], [graphicsLayer], [offset].
 */
@Composable
fun InkDnaView(
    metrics: InkDnaMetrics,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp)
            .semantics { contentDescription = "Ink DNA Stroke Pattern Visualization" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Ink DNA",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "${metrics.strokeCount} strokes · ${metrics.totalPoints} samples · ${metrics.dominantAngleDeg.roundToInt()}° slant",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        if (metrics.strokeCount == 0) {
            Text(
                text = "Draw in Notebook Studio to profile your stroke rhythm and geometry.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        } else {
            InkDnaBar("Direction Coherence", metrics.directionCoherence, EmeraldFocus, palette.surface2, palette.textPrimary, palette.textSecondary)
            InkDnaBar("Curvature Index", metrics.curvatureScore, palette.primary, palette.surface2, palette.textPrimary, palette.textSecondary)
            InkDnaBar("Eraser Ratio", metrics.eraserRatio, AmberStreak, palette.surface2, palette.textPrimary, palette.textSecondary)
        }
    }
}

@Composable
private fun InkDnaBar(
    label: String,
    value: Float,
    fillColor: Color,
    trackColor: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    val clamped = value.coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = textPrimary)
            Text("${(clamped * 100f).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = textSecondary)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .offset { IntOffset.Zero }
                .graphicsLayer { clip = true }
                .drawWithCache {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    onDrawBehind {
                        drawRoundRect(color = trackColor, cornerRadius = corner)
                        if (clamped > 0f) {
                            drawRoundRect(
                                color = fillColor,
                                size = Size(size.width * clamped, size.height),
                                cornerRadius = corner
                            )
                        }
                    }
                }
        )
    }
}
