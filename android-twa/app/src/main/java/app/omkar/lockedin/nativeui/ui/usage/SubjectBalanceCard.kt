package app.omkar.lockedin.nativeui.ui.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInRaised
import app.omkar.lockedin.nativeui.ui.theme.tabular
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectBalanceCard(
    report: SubjectBalanceReport,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var selectedSegment by remember(report) {
        val defaultWeek = report.weeks.lastOrNull { it.segments.isNotEmpty() }
        val defaultSeg = defaultWeek?.segments?.firstOrNull()
        mutableStateOf(if (defaultWeek != null && defaultSeg != null) defaultWeek.weekLabel to defaultSeg else null)
    }

    LockedInRaised(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Text(
                text = "Subject Balance",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )

            if (report.neglectedSubjects.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    report.neglectedSubjects.forEach { subject ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusPill))
                                .background(AmberStreak.copy(alpha = 0.14f))
                                .border(1.dp, AmberStreak.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusPill))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "$subject under 10% for 2 weeks — add a short review",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberStreak,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (report.weeks.all { it.totalMinutes == 0 }) {
                Text(
                    text = "Complete focus sessions across subjects to see your weekly balance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    report.weeks.forEach { week ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = week.weekLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = formatHoursShort(week.totalMinutes),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = palette.textMuted
                                )
                            }

                            if (week.segments.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(palette.surface2)
                                )
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(18.dp)
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(palette.surface2),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    week.segments.forEach { seg ->
                                        val isSelected = selectedSegment?.first == week.weekLabel &&
                                            selectedSegment?.second?.subject == seg.subject
                                        Box(
                                            modifier = Modifier
                                                .weight(seg.fraction.coerceAtLeast(0.03f))
                                                .fillMaxHeight()
                                                .background(Color(seg.colorHex))
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.border(1.5.dp, palette.textPrimary)
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable {
                                                    selectedSegment = week.weekLabel to seg
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Legend
                val allSubjects = remember(report) {
                    report.weeks.flatMap { it.segments }
                        .distinctBy { it.subject }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allSubjects.forEach { seg ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(seg.colorHex))
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = seg.subject,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                // Selected segment detail
                selectedSegment?.let { (weekLabel, seg) ->
                    val hoursText = formatHoursShort(seg.minutes)
                    val chaptersText = if (seg.chaptersCount > 0) {
                        "${seg.chaptersCount} chapters covered"
                    } else {
                        "${seg.sessionCount} sessions"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.surface2)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$weekLabel · ${seg.subject}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$hoursText · $chaptersText",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = Color(seg.colorHex),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun formatHoursShort(minutes: Int): String {
    if (minutes < 60) return "${minutes}m"
    val hours = minutes / 60f
    return String.format(Locale.US, "%.1fh", hours)
}
