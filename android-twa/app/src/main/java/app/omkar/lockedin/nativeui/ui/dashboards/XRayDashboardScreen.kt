package app.omkar.lockedin.nativeui.ui.dashboards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import app.omkar.lockedin.nativeui.mistake.FailureMode
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.0 G1: X-Ray Dashboard — Mistake DNA 72-hour EWMA failure mode visualization.
 * Strictly zero-recomposition GPU-isolated rendering:
 * - Modifier.drawWithCache for all bar/spectrum drawing
 * - Modifier.graphicsLayer for alpha/clip phase isolation
 * - Modifier.offset { ... } for layout-phase placement
 * - Zero platform blur effects, zero procedural noise, zero hoisted pointer state.
 */
@Composable
fun XRayDashboardScreen(
    state: XRayDashboardState,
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
            .semantics { contentDescription = "X-Ray Mistake DNA Dashboard" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "X-Ray · Mistake DNA",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "72-hour EWMA cognitive failure pressure",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Text(
                text = "${state.totalEvents} events",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary
            )
        }

        state.dominantMode?.let { dominant ->
            Text(
                text = "Dominant mode: ${formatFailureLabel(dominant)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = AmberStreak
            )
        }

        if (state.modes.isEmpty()) {
            Text(
                text = "No cognitive failure events logged yet. Complete a CBT or PYQ session to illuminate your DNA profile.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        } else {
            state.modes.forEach { slice ->
                XRayModeBarRow(
                    slice = slice,
                    trackColor = palette.surface2,
                    textPrimary = palette.textPrimary,
                    textSecondary = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun XRayModeBarRow(
    slice: XRayModeSlice,
    trackColor: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    val barColor = when {
        slice.isSilenced -> EmeraldFocus
        slice.ewmaScore >= 0.6f -> CrimsonAlert
        slice.ewmaScore >= 0.25f -> AmberStreak
        else -> Color(0xFF38BDF8)
    }
    val pct = (slice.ewmaScore * 100f).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatFailureLabel(slice.mode),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = textPrimary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (slice.isSilenced) {
                    Text(
                        text = "SILENCED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldFocus
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = "$pct% · ${slice.eventCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = textSecondary
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .offset { IntOffset.Zero }
                .graphicsLayer { clip = true }
                .drawWithCache {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    val clamped = slice.ewmaScore.coerceIn(0f, 1f)
                    onDrawBehind {
                        drawRoundRect(color = trackColor, cornerRadius = corner)
                        if (clamped > 0f) {
                            drawRoundRect(
                                color = barColor,
                                size = Size(size.width * clamped, size.height),
                                cornerRadius = corner
                            )
                        }
                    }
                }
        )
    }
}

internal fun formatFailureLabel(mode: FailureMode): String =
    mode.wireName
        .split('_')
        .joinToString(" ") { part ->
            part.lowercase().replaceFirstChar { it.uppercase() }
        }
