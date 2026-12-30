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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v3.6.0 G1: Trap Radar Dashboard — distractor trap density polygon visualization.
 * Strictly zero-recomposition GPU-isolated rendering with cached radar [Path] inside [drawWithCache].
 */
@Composable
fun TrapRadarDashboardScreen(
    state: TrapRadarDashboardState,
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
            .semantics { contentDescription = "Trap Radar Distractor Analysis" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Trap Radar",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "Distractor patterns across 16-bit failure masks",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Text(
                text = "${state.totalTrapsEncountered} hits",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = CrimsonAlert
            )
        }

        // Cached polygonal radar chart
        TrapRadarCanvas(
            entries = state.entries,
            ringColor = palette.border,
            accentColor = palette.primary,
            riskColor = CrimsonAlert,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        )

        state.highRiskMode?.let { mode ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(AmberStreak.copy(alpha = 0.12f))
                    .border(1.dp, AmberStreak.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Highest distractor risk: ${formatFailureLabel(mode)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = AmberStreak
                )
                Text(
                    text = mode.tripwireCue,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
        }

        if (state.entries.isEmpty()) {
            Text(
                text = "No distractor traps recorded yet.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        } else {
            state.entries.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatFailureLabel(entry.mode),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${entry.trapCount} traps · ${(entry.missRate * 100f).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun TrapRadarCanvas(
    entries: List<TrapRadarEntry>,
    ringColor: Color,
    accentColor: Color,
    riskColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .offset { IntOffset.Zero }
            .graphicsLayer { clip = true }
            .drawWithCache {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = (min(size.width, size.height) * 0.40f).coerceAtLeast(12f)
                val ringStroke = Stroke(width = 1.dp.toPx())
                val polyStroke = Stroke(width = 2.dp.toPx())
                val fillColor = riskColor.copy(alpha = 0.22f)
                val spokes = entries.size.coerceAtLeast(6)
                val polygonPath = Path()
                val points = ArrayList<Offset>(entries.size)

                for (i in entries.indices) {
                    val angle = -PI / 2.0 + (2.0 * PI * entries[i].angleFraction)
                    val radius = maxRadius * entries[i].missRate.coerceIn(0.08f, 1f)
                    val px = center.x + (cos(angle) * radius).toFloat()
                    val py = center.y + (sin(angle) * radius).toFloat()
                    val pt = Offset(px, py)
                    points.add(pt)
                    if (i == 0) polygonPath.moveTo(px, py) else polygonPath.lineTo(px, py)
                }
                if (points.size >= 3) {
                    polygonPath.close()
                }

                val spokeEnds = (0 until spokes).map { i ->
                    val angle = -PI / 2.0 + (2.0 * PI * i / spokes)
                    Offset(
                        x = center.x + (cos(angle) * maxRadius).toFloat(),
                        y = center.y + (sin(angle) * maxRadius).toFloat()
                    )
                }
                val dotRadius = 3.5.dp.toPx()

                onDrawBehind {
                    drawCircle(color = ringColor.copy(alpha = 0.45f), radius = maxRadius, center = center, style = ringStroke)
                    drawCircle(color = ringColor.copy(alpha = 0.35f), radius = maxRadius * 0.66f, center = center, style = ringStroke)
                    drawCircle(color = ringColor.copy(alpha = 0.25f), radius = maxRadius * 0.33f, center = center, style = ringStroke)
                    spokeEnds.forEach { end ->
                        drawLine(color = ringColor.copy(alpha = 0.3f), start = center, end = end, strokeWidth = 1f)
                    }
                    if (points.size >= 3) {
                        drawPath(path = polygonPath, color = fillColor)
                        drawPath(path = polygonPath, color = riskColor, style = polyStroke)
                    }
                    points.forEach { pt ->
                        drawCircle(color = accentColor, radius = dotRadius, center = pt)
                    }
                }
            }
    )
}
