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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.0 G1: Syllabus Pulse Dashboard — Living Syllabus heat-map roll-ups computed from
 * Room closure-table joins (`SyllabusNodeDao.getRollupsForAncestors`).
 * Strictly zero-recomposition GPU-isolated drawing via [drawWithCache], [graphicsLayer], [offset].
 */
@Composable
fun SyllabusPulseDashboardScreen(
    state: SyllabusPulseState,
    modifier: Modifier = Modifier,
    initialExpandedAll: Boolean = false
) {
    val palette = LocalLockedInPalette.current
    var showAllNodes by remember(initialExpandedAll) { mutableStateOf(initialExpandedAll) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp)
            .semantics { contentDescription = "Syllabus Pulse Heat Map" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Syllabus Pulse",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "${state.examCode} closure-table heat map",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Text(
                text = "${state.totalMappedGroups} linked",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = EmeraldFocus
            )
        }

        if (state.nodes.isEmpty()) {
            Text(
                text = "No Living Syllabus nodes indexed yet. Write notes and run indexing to build your closure-table heat map.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        } else {
            // Compact GPU heat-map tile strip for all nodes
            SyllabusHeatMapStrip(
                nodes = state.nodes,
                emptyColor = palette.surface2,
                lowColor = AmberStreak,
                highColor = EmeraldFocus,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )
            // Top weighted syllabus roll-up rows (expandable to show ALL chapters, e.g. 99/99)
            val displayedNodes = if (showAllNodes) state.nodes else state.nodes.take(10)
            displayedNodes.forEach { node ->
                val pulsePct = (node.pulseScore * 100f).toInt()
                val tone = when {
                    node.pulseScore >= 0.65f -> EmeraldFocus
                    node.pulseScore >= 0.25f -> AmberStreak
                    else -> palette.textMuted
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = node.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${node.nodeType} · ${node.examWeightagePct.toInt()}% weight · ${node.mappedGroupCount} groups",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Text(
                        text = "$pulsePct%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tone
                    )
                }
            }
            if (state.nodes.size > 10) {
                TextButton(
                    onClick = { showAllNodes = !showAllNodes },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = if (showAllNodes) "Show top 10" else "Show all ${state.nodes.size} chapters",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SyllabusHeatMapStrip(
    nodes: List<SyllabusPulseNode>,
    emptyColor: Color,
    lowColor: Color,
    highColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .offset { IntOffset.Zero }
            .graphicsLayer { clip = true }
            .drawWithCache {
                val count = nodes.size.coerceAtLeast(1)
                val gap = 3.dp.toPx()
                val tileWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
                val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                val colors = nodes.map { n ->
                    when {
                        n.pulseScore <= 0f -> emptyColor
                        n.pulseScore >= 0.65f -> highColor.copy(alpha = 0.45f + n.pulseScore * 0.55f)
                        else -> lowColor.copy(alpha = 0.35f + n.pulseScore * 0.55f)
                    }
                }
                onDrawBehind {
                    for (i in colors.indices) {
                        val x = i * (tileWidth + gap)
                        if (x >= size.width) break
                        drawRoundRect(
                            color = colors[i],
                            topLeft = Offset(x, 0f),
                            size = Size(tileWidth, size.height),
                            cornerRadius = corner
                        )
                    }
                }
            }
    )
}
