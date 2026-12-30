package app.omkar.lockedin.nativeui.ui.dashboards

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * v3.6.0 G1: Focus Cadence Dashboard — flow state score ring and 24-hour cadence sparkbars.
 * Strictly zero-recomposition GPU-isolated drawing via [drawWithCache], [graphicsLayer], [offset].
 */
@Composable
fun FocusCadenceDashboardScreen(
    state: FocusCadenceState,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val flowInt = state.flowScore.roundToInt()
    val ringColor = when {
        flowInt >= 70 -> EmeraldFocus
        flowInt >= 40 -> AmberStreak
        else -> palette.primary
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
            .semantics { contentDescription = "Focus Cadence Flow Metrics" },
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .offset { IntOffset.Zero }
                    .graphicsLayer { alpha = 1f }
                    .drawWithCache {
                        val strokeWidth = 7.dp.toPx()
                        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        val inset = strokeWidth / 2f
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val topLeft = Offset(inset, inset)
                        val sweep = (state.flowScore.coerceIn(0f, 100f) / 100f) * 360f
                        onDrawBehind {
                            drawArc(
                                color = palette.surface2,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke
                            )
                            if (sweep > 0f) {
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = stroke
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$flowInt",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Focus Cadence",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "${state.deepBlockCount} deep blocks · ${state.totalMinutes}m total · ${state.streakDays}d streak",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                val peakLabel = state.peakHour?.let { String.format("%02d:00", it) } ?: "—"
                Text(
                    text = "Avg ${state.avgSessionMinutes.roundToInt()}m/session · Peak hour $peakLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary
                )
            }
        }

        FocusCadenceSparkBars(
            buckets = state.buckets,
            trackColor = palette.surface2,
            accentColor = palette.primary,
            flowColor = EmeraldFocus,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        )
    }
}

@Composable
private fun FocusCadenceSparkBars(
    buckets: List<FocusCadenceBucket>,
    trackColor: Color,
    accentColor: Color,
    flowColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .offset { IntOffset.Zero }
            .graphicsLayer { clip = true }
            .drawWithCache {
                val count = buckets.size.coerceAtLeast(1)
                val gap = 2.dp.toPx()
                val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                val maxMinutes = (buckets.maxOfOrNull { it.minutes } ?: 1).coerceAtLeast(1)
                val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                onDrawBehind {
                    for (i in buckets.indices) {
                        val b = buckets[i]
                        val x = i * (barWidth + gap)
                        drawRoundRect(
                            color = trackColor.copy(alpha = 0.55f),
                            topLeft = Offset(x, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = corner
                        )
                        if (b.minutes > 0) {
                            val h = (size.height * (b.minutes.toFloat() / maxMinutes.toFloat()))
                                .coerceAtLeast(4.dp.toPx())
                            drawRoundRect(
                                color = if (b.flowRatio >= 0.5f) flowColor else accentColor,
                                topLeft = Offset(x, size.height - h),
                                size = Size(barWidth, h),
                                cornerRadius = corner
                            )
                        }
                    }
                }
            }
    )
}
