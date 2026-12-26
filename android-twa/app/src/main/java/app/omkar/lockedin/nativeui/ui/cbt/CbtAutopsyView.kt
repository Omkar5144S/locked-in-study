package app.omkar.lockedin.nativeui.ui.cbt
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.CbtAutopsyLogic
import app.omkar.lockedin.nativeui.data.CbtBlueprintId
import app.omkar.lockedin.nativeui.data.CbtHistoryEntry
import app.omkar.lockedin.nativeui.data.CbtQuestionState
import app.omkar.lockedin.nativeui.data.CbtRepairActionType
import app.omkar.lockedin.nativeui.data.CbtSessionState
import app.omkar.lockedin.nativeui.ui.ai.InlineMarkdownLatexText
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary

@Composable
fun CbtAutopsyView(
    session: CbtSessionState,
    history: List<CbtHistoryEntry>,
    onSelfGrade: (questionNumber: Int, isCorrect: Boolean?) -> Unit,
    onToggleSillyMistake: (questionNumber: Int) -> Unit,
    onToggleConfident: (questionNumber: Int) -> Unit,
    onLaunchRepairDrill: (CbtBlueprintId, String?) -> Unit,
    onOpenMistakeRevision: () -> Unit,
    onStartNewTest: () -> Unit,
    onDone: () -> Unit
) {
    val report = remember(session) { CbtAutopsyLogic.analyze(session) }
    val reviewQuestions = remember(session) {
        session.questions.filter { it.selectedOption != null || it.isCorrect == false }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Dimens.space4),
        verticalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        item(key = "autopsy_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(LocalLockedInPalette.current.surface)
                    .border(1.dp, EmeraldFocus.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusLg))
                    .padding(Dimens.space4),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldFocus) // decorative
                    Text(
                        text = "Post-Test Autopsy",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
                Text(
                    text = "Attempted ${report.attempted}/${report.totalQuestions} • Correct ${report.correct} • Wrong ${report.wrong} • Skipped ${report.skipped}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Text(
                    text = "Avg Pace: ${report.avgSecondsPerQuestion}s/Q • Total Active: ${report.totalActiveSeconds / 60}m ${report.totalActiveSeconds % 60}s",
                    style = MaterialTheme.typography.bodySmall,
                    color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                )
                if (report.score != null && report.accuracyPercent != null) {
                    Text(
                        text = "Score: ${report.score} / ${report.maxGradedScore ?: 0} (+4/-1) • Accuracy: ${report.accuracyPercent}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldFocus
                    )
                } else {
                    Text(
                        text = "No confirmed answer keys graded yet — use self-grade below (no score or percentile invented).",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberStreak
                    )
                }
                if (report.ungraded > 0 && report.score != null) {
                    Text(
                        text = "${report.ungraded} attempted question(s) lack an answer key and need manual self-grade.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak
                    )
                }
                if (session.mistakesLogged && report.wrong > 0) {
                    Text(
                        text = "Wrong answers auto-logged to Mistake Log & synced to Revision Deck.",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus
                    )
                }
            }
        }

        if (report.subjectBreakdowns.isNotEmpty()) {
            item(key = "subject_breakdown") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusLg))
                        .background(LocalLockedInPalette.current.surface)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Subject & Section Breakdown",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    report.subjectBreakdowns.forEach { b ->
                        val accLabel = b.accuracyPercent?.let { "$it%" } ?: "Ungraded"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = b.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Text(
                                text = "${b.correct}✓ ${b.wrong}✗ ${b.skipped}– • $accLabel • ${b.avgSeconds}s/Q",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (report.chapterBreakdowns.isNotEmpty()) {
            item(key = "chapter_breakdown") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusLg))
                        .background(LocalLockedInPalette.current.surface)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Chapter Breakdown (Weakest First)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    report.chapterBreakdowns.take(8).forEach { b ->
                        val accLabel = b.accuracyPercent?.let { "$it%" } ?: "—"
                        val color = when {
                            b.accuracyPercent == null -> TextSecondary
                            b.accuracyPercent < 50 -> CrimsonAlert
                            b.accuracyPercent < 75 -> AmberStreak
                            else -> EmeraldFocus
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = b.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$accLabel (${b.correct}/${b.attempted}) • ${b.avgSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = color
                            )
                        }
                    }
                }
            }
        }

        if (report.timeSinks.isNotEmpty()) {
            item(key = "time_sinks") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusLg))
                        .background(LocalLockedInPalette.current.surface)
                        .border(1.dp, AmberStreak.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusLg))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = AmberStreak, modifier = Modifier.size(16.dp)) // decorative
                        Text(
                            text = "Time Sinks",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                    report.timeSinks.forEach { sink ->
                        Text(
                            text = "Q${sink.questionNumber} (${sink.chapter}) • ${sink.activeSeconds}s • ${sink.outcomeLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        item(key = "repair_plan") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(LocalLockedInPalette.current.surface)
                    .border(1.dp, LocalLockedInPalette.current.primary.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusLg))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright, modifier = Modifier.size(16.dp)) // decorative
                    Text(
                        text = "3-Session Repair Plan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
                report.repairPlan.forEach { step ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(SlateElevated)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${step.sessionNumber}. ${step.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = step.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        OutlinedButton(
                            onClick = {
                                when (step.actionType) {
                                    CbtRepairActionType.CONCEPT_DRILL ->
                                        onLaunchRepairDrill(CbtBlueprintId.DRILL_15, step.targetChapter)
                                    CbtRepairActionType.SPEED_DRILL ->
                                        onLaunchRepairDrill(CbtBlueprintId.DRILL_15, step.targetChapter)
                                    CbtRepairActionType.MISTAKE_REVIEW ->
                                        onOpenMistakeRevision()
                                }
                            },
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(
                                text = when (step.actionType) {
                                    CbtRepairActionType.MISTAKE_REVIEW -> "Open Mistake Deck"
                                    else -> "Start 15m Repair Drill"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        if (history.size >= 2) {
            item(key = "history_trend") {
                CbtTrendChartCard(history = history)
            }
        }

        if (reviewQuestions.isNotEmpty()) {
            item(key = "review_header") {
                Text(
                    text = "Question Review & Silly-Mistake Tagging (${reviewQuestions.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(reviewQuestions, key = { "rev_${it.number}" }) { q ->
                CbtReviewQuestionRow(
                    q = q,
                    onSelfGrade = onSelfGrade,
                    onToggleSillyMistake = onToggleSillyMistake,
                    onToggleConfident = onToggleConfident
                )
            }
        }

        item(key = "autopsy_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                OutlinedButton(
                    onClick = onStartNewTest,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(Dimens.radiusMd)
                ) {
                    Text("New Mock", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onDone,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary),
                    shape = RoundedCornerShape(Dimens.radiusMd)
                ) {
                    Text(stringResource(R.string.nb_done), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CbtReviewQuestionRow(
    q: CbtQuestionState,
    onSelfGrade: (Int, Boolean?) -> Unit,
    onToggleSillyMistake: (Int) -> Unit,
    onToggleConfident: (Int) -> Unit
) {
    val borderColor = when (q.isCorrect) {
        true -> EmeraldFocus.copy(alpha = 0.5f)
        false -> CrimsonAlert.copy(alpha = 0.5f)
        null -> SlateBorder
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(LocalLockedInPalette.current.surface)
            .border(1.dp, borderColor, RoundedCornerShape(Dimens.radiusMd))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Q${q.number} • ${q.subjectName} • ${q.chapter}",
                style = MaterialTheme.typography.labelSmall,
                color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${q.activeSeconds}s",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        if (q.prompt.isNotBlank()) {
            InlineMarkdownLatexText(text = q.prompt)
        }
        Text(
            text = buildString {
                append("Your Ans: ${q.selectedOption ?: "Skipped"}")
                if (q.correctOption != null) append("  |  Key: ${q.correctOption}")
                else append("  |  No answer key")
            },
            style = MaterialTheme.typography.labelSmall,
            color = when (q.isCorrect) {
                true -> EmeraldFocus
                false -> CrimsonAlert
                null -> AmberStreak
            }
        )
        if (q.trap.isNotBlank() && q.isCorrect == false) {
            Text(
                text = "Trap: ${q.trap}",
                style = MaterialTheme.typography.labelSmall,
                color = AmberStreak
            )
        }
        if (q.solution.isNotBlank() && q.isCorrect == false) {
            InlineMarkdownLatexText(text = q.solution, textColor = TextSecondary, fontSizeSp = 13f)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!q.hasAnswerKey && q.selectedOption != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(Dimens.radiusXs))
                        .background(if (q.isCorrect == true) EmeraldFocus.copy(alpha = 0.25f) else SlateElevated)
                        .clickable { onSelfGrade(q.number, if (q.isCorrect == true) null else true) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Self-grade correct", tint = EmeraldFocus, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(Dimens.radiusXs))
                        .background(if (q.isCorrect == false) CrimsonAlert.copy(alpha = 0.25f) else SlateElevated)
                        .clickable { onSelfGrade(q.number, if (q.isCorrect == false) null else false) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Self-grade incorrect", tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                }
            }
            FilterChip(
                selected = q.sillyMistake,
                onClick = { onToggleSillyMistake(q.number) },
                label = { Text("Silly Mistake", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = q.confident,
                onClick = { onToggleConfident(q.number) },
                leadingIcon = {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(14.dp)) // decorative
                },
                label = { Text("Confident", style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
}

@Composable
fun CbtTrendChartCard(history: List<CbtHistoryEntry>) {
    val points = remember(history) {
        history
            .filter { it.accuracyPercent != null }
            .take(10)
            .reversed()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .background(LocalLockedInPalette.current.surface)
            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.QueryStats, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(18.dp)) // decorative
            Text(
                text = "Mock Accuracy Trend (${points.size} graded tests)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }
        if (points.size < 2) {
            Text(
                text = "Complete at least 2 graded mocks to plot your accuracy trend.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        } else {
            val lineColor = EmeraldFocus
            val gridColor = SlateBorder
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .padding(vertical = 6.dp)
            ) {
                val w = size.width
                val h = size.height
                drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1f)
                val stepX = w / (points.size - 1).coerceAtLeast(1)
                val path = Path()
                points.forEachIndexed { idx, entry ->
                    val acc = (entry.accuracyPercent ?: 0).coerceIn(0, 100) / 100f
                    val px = idx * stepX
                    val py = h - (acc * (h - 12f)) - 6f
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    drawCircle(lineColor, radius = 5f, center = Offset(px, py))
                }
                drawPath(path, lineColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
            }
        }
    }
}
