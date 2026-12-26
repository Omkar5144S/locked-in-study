package app.omkar.lockedin.nativeui.ui.usage

import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.DisplayTimerStyle
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInRaised
import app.omkar.lockedin.nativeui.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DistractionScoreCard(
    report: DistractionScoreReport,
    hasUsagePermission: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var showBreakdown by remember { mutableStateOf(false) }

    val scoreColor = when {
        !report.hasSufficientData -> palette.textMuted
        report.score >= 80 -> EmeraldFocus
        report.score >= 50 -> app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
        else -> AmberStreak
    }

    LockedInRaised(
        modifier = modifier
            .fillMaxWidth()
            .clickable { showBreakdown = true }
    ) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Distraction Score",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tap for breakdown",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (report.hasSufficientData) report.score.toString() else "—",
                        style = DisplayTimerStyle,
                        color = scoreColor
                    )
                    Text(
                        text = report.verdict,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // 7-day sparkline
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SevenDaySparkline(
                        scores = report.sevenDayScores,
                        lineColor = scoreColor,
                        modifier = Modifier
                            .width(128.dp)
                            .height(44.dp)
                    )
                    Text(
                        text = "Last 7 days",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface2)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = report.nextAction,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }

    if (showBreakdown) {
        GlassModalBottomSheet(
            onDismissRequest = { showBreakdown = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.space4, vertical = Dimens.space2),
                verticalArrangement = Arrangement.spacedBy(Dimens.space3)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Focus Breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Score ${report.score}/100 · ${report.verdict}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = scoreColor
                        )
                    }
                    TextButton(onClick = { showBreakdown = false }) {
                        Text(stringResource(R.string.rooms_close), color = palette.textSecondary)
                    }
                }

                // Session summary metrics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    MetricChip(
                        label = "Clean sessions",
                        value = "+${report.cleanSessionsCount}",
                        accent = EmeraldFocus,
                        modifier = Modifier.weight(1f)
                    )
                    MetricChip(
                        label = "Under 50%",
                        value = "${report.earlyStoppedCount}",
                        accent = AmberStreak,
                        modifier = Modifier.weight(1f)
                    )
                    MetricChip(
                        label = "App opens",
                        value = "${report.distractingOpensCount}",
                        accent = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!hasUsagePermission) {
                    Text(
                        text = "Grant Usage Access to detect which apps were opened during focus sessions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                } else if (report.appBreakdown.isEmpty()) {
                    Text(
                        text = "No distracting apps were opened during your focus sessions in the last 7 days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                } else {
                    Text(
                        text = "Apps opened during focus sessions",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    report.appBreakdown.forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(palette.surface2)
                                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Times: ${app.timesFormatted.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = palette.textSecondary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${app.openCount}x",
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                color = AmberStreak,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = report.nextAction,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(Dimens.space3))
            }
        }
    }
}

@Composable
private fun MetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface2)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = accent,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SevenDaySparkline(
    scores: List<Int>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Canvas(modifier = modifier) {
        if (scores.isEmpty()) return@Canvas
        val pad = 4.dp.toPx()
        val w = (size.width - pad * 2).coerceAtLeast(1f)
        val h = (size.height - pad * 2).coerceAtLeast(1f)
        val stepX = if (scores.size > 1) w / (scores.size - 1) else 0f

        val path = Path()
        val points = scores.mapIndexed { idx, score ->
            val x = pad + idx * stepX
            val y = pad + h * (1f - (score.coerceIn(0, 100) / 100f))
            Offset(x, y)
        }
        points.forEachIndexed { idx, pt ->
            if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
        points.lastOrNull()?.let { last ->
            drawCircle(color = palette.textPrimary, radius = 3.5.dp.toPx(), center = last)
            drawCircle(color = lineColor, radius = 2.dp.toPx(), center = last)
        }
    }
}
