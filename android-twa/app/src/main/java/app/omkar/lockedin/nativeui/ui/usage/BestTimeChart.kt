package app.omkar.lockedin.nativeui.ui.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInRaised
import app.omkar.lockedin.nativeui.ui.theme.tabular

@Composable
fun BestTimeChart(
    stats: BestTimeStats,
    selectedRange: BestTimeRange,
    onSelectRange: (BestTimeRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val maxAvg = (stats.hourlyAverageMinutes.maxOrNull() ?: 0f).coerceAtLeast(1f)
    val peakHours = setOf(stats.peakStartHour, (stats.peakStartHour + 1) % 24)

    LockedInRaised(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Best Time of Day",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            // Peak hour banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(LocalLockedInPalette.current.primary.copy(alpha = 0.14f))
                    .border(1.dp, app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val enoughSessions = stats.hasData && stats.sessionCount >= 5
                Text(
                    text = if (enoughSessions) {
                        stats.peakLabel
                    } else {
                        "Not enough data — ${stats.sessionCount} sessions so far (need 5)"
                    },
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = if (enoughSessions) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright else palette.textSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Range toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                BestTimeRange.entries.forEach { range ->
                    val selected = range == selectedRange
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Dimens.radiusPill))
                            .background(if (selected) LocalLockedInPalette.current.primary.copy(alpha = 0.22f) else palette.surface2)
                            .border(
                                1.dp,
                                if (selected) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright else palette.border,
                                RoundedCornerShape(Dimens.radiusPill)
                            )
                            .clickable { onSelectRange(range) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = range.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.textPrimary else palette.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }

            // 24 bars (00..23)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                stats.hourlyAverageMinutes.forEachIndexed { hour, avg ->
                    val ratio = if (stats.hasData) (avg / maxAvg).coerceIn(0f, 1f) else 0f
                    val barHeight = (6f + ratio * 74f).dp
                    val isPeak = stats.hasData && hour in peakHours
                    val barColor = when {
                        isPeak -> app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                        avg > 0f -> LocalLockedInPalette.current.primary.copy(alpha = 0.55f)
                        else -> palette.surface2
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(barHeight)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(barColor)
                    )
                }
            }

            // Hour axis labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("00", "06", "12", "18", "23").forEach { tick ->
                    Text(
                        text = tick,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = palette.textMuted
                    )
                }
            }
        }
    }
}
