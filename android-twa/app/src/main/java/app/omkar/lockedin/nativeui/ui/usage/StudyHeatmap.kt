package app.omkar.lockedin.nativeui.ui.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInRaised
import app.omkar.lockedin.nativeui.ui.theme.tabular

@Composable
fun StudyHeatmap(
    heatmap: HeatmapData,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val scrollState = rememberScrollState()
    var selectedCell by remember(heatmap) {
        val lastActive = heatmap.columns.flatten().lastOrNull { it.isInRange && it.minutes > 0 }
        val today = heatmap.columns.flatten().lastOrNull { it.isInRange }
        mutableStateOf(lastActive ?: today)
    }

    LaunchedEffect(heatmap) {
        if (scrollState.maxValue > 0) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    val cellSize = 13.dp
    val cellGap = 3.dp
    val dayLabels = remember { listOf("S", "M", "T", "W", "T", "F", "S") }

    LockedInRaised(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Study Consistency",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${heatmap.totalDaysActive} active days in the last year",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = palette.textSecondary
                    )
                }
                if (heatmap.currentStreak > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusPill))
                            .background(palette.accent.copy(alpha = 0.14f))
                            .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusPill))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${heatmap.currentStreak}d streak",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = palette.accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.padding(top = 24.dp, end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(cellGap)
                ) {
                    dayLabels.forEachIndexed { idx, label ->
                        Box(
                            modifier = Modifier.height(cellSize),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (idx == 1 || idx == 3 || idx == 5) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(scrollState)
                ) {
                    // Month header row with generous top padding & unclipped label offsets
                    val monthByCol = remember(heatmap.monthLabels) { heatmap.monthLabels.toMap() }
                    val colCount = heatmap.columns.size.coerceAtLeast(1)
                    val totalGridWidth = cellSize * colCount + cellGap * (colCount - 1)
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val scrollPx = scrollState.value
                    Box(
                        modifier = Modifier
                            .width(totalGridWidth + 12.dp)
                            .height(20.dp)
                            .padding(top = 2.dp)
                    ) {
                        for (col in heatmap.columns.indices) {
                            val label = monthByCol[col] ?: continue
                            val xOffset = (cellSize + cellGap) * col
                            val xOffsetPx = with(density) { xOffset.toPx() }
                            if (xOffsetPx >= scrollPx - 2f) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.offset(x = xOffset)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))

                    // 53 columns x 7 rows
                    Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                        heatmap.columns.forEach { column ->
                            Column(verticalArrangement = Arrangement.spacedBy(cellGap)) {
                                column.forEach { cell ->
                                    val cellColor = heatmapCellColor(
                                        intensity = cell.intensity,
                                        isInRange = cell.isInRange,
                                        emptyColor = palette.surface2,
                                        accent = palette.primary
                                    )
                                    val isSelected = selectedCell?.dateKey == cell.dateKey
                                    val borderColor = when {
                                        isSelected -> palette.textPrimary
                                        cell.inCurrentStreak -> palette.accent
                                        else -> Color.Transparent
                                    }
                                    val borderWidth = when {
                                        isSelected -> 1.5.dp
                                        cell.inCurrentStreak -> 1.dp
                                        else -> 0.dp
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(cellSize)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(cellColor)
                                            .then(
                                                if (borderWidth > 0.dp) {
                                                    Modifier.border(borderWidth, borderColor, RoundedCornerShape(4.dp))
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .then(
                                                if (cell.isInRange) {
                                                    Modifier
                                                        .clickable { selectedCell = cell }
                                                        .semantics {
                                                            contentDescription = "${cell.dateKey}: ${cell.minutes} minutes"
                                                        }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Less",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                Spacer(Modifier.width(6.dp))
                (0..4).forEach { level ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .size(10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(heatmapCellColor(level, true, palette.surface2, palette.primary))
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "More",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }

            // Selected day detail strip
            selectedCell?.let { cell ->
                val subjectsText = if (cell.subjects.isEmpty()) {
                    "No subject breakdown recorded"
                } else {
                    cell.subjects.entries
                        .sortedByDescending { it.value }
                        .joinToString(" · ") { "${it.key} ${it.value}m" }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(palette.surface2)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = cell.dateKey,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${cell.minutes}m studied",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = if (cell.minutes > 0) palette.primary else palette.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = subjectsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

private fun heatmapCellColor(
    intensity: Int,
    isInRange: Boolean,
    emptyColor: Color,
    accent: Color
): Color {
    if (!isInRange) return Color.Transparent
    return when (intensity) {
        0 -> emptyColor
        1 -> accent.copy(alpha = 0.28f)
        2 -> accent.copy(alpha = 0.50f)
        3 -> accent.copy(alpha = 0.74f)
        else -> accent
    }
}
