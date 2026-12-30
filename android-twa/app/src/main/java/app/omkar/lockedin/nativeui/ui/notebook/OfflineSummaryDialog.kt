package app.omkar.lockedin.nativeui.ui.notebook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.5.6 G2: Renders an offline extractive summary with markdown formatting,
 * Copy / Insert as TextBlock / Regenerate / Close actions, and an optional
 * link to AI Settings for BYOK-enhanced summaries.
 */
@Composable
internal fun OfflineSummaryDialog(
    summaryMarkdown: String,
    hasByok: Boolean,
    onCopy: () -> Unit,
    onInsertAsTextBlock: () -> Unit,
    onRegenerate: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onUseSensei: (() -> Unit)? = null,
    activePresetKey: String = "summary",
    isPresetOutdated: Boolean = false,
    canRevertPreset: Boolean = false,
    onRevertPreset: (() -> Unit)? = null,
    onSelectPreset: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (isPresetOutdated) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = when (activePresetKey) {
                                "studio.structured" -> "Auto-format Notes"
                                "studio.meeting" -> "Meeting Brief"
                                "studio.cards" -> "Flashcards"
                                "studio.quiz" -> "Quiz"
                                "studio.podcast" -> "Podcast Script"
                                else -> "Offline Summary"
                            },
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = app.omkar.lockedin.nativeui.ui.theme.AmberStreak.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, app.omkar.lockedin.nativeui.ui.theme.AmberStreak.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "Outdated — Regenerate?",
                                style = MaterialTheme.typography.labelSmall,
                                color = app.omkar.lockedin.nativeui.ui.theme.AmberStreak,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = when (activePresetKey) {
                            "studio.structured" -> "Auto-format Notes"
                            "studio.meeting" -> "Meeting Brief"
                            "studio.cards" -> "Flashcards"
                            "studio.quiz" -> "Quiz"
                            "studio.podcast" -> "Podcast Script"
                            else -> "Offline Summary"
                        },
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = if (onSelectPreset != null) {
                        "Extractive • Original note untouched • No API key required"
                    } else {
                        "Extractive • No network • No API key"
                    },
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = if (onSelectPreset != null) 380.dp else 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onSelectPreset != null) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "summary" to "Summary",
                            "studio.structured" to "Auto-format",
                            "studio.meeting" to "Meeting brief",
                            "studio.cards" to "Cards",
                            "studio.quiz" to "Quiz",
                            "studio.podcast" to "Podcast"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = activePresetKey == key,
                                onClick = { onSelectPreset(key) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    color = palette.bg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OfflineMarkdownBody(summaryMarkdown)
                    }
                }

                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(onClick = onCopy) {
                        Text("Copy", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onInsertAsTextBlock) {
                        Text("Insert as TextBlock", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onRegenerate) {
                        Text("Regenerate", style = MaterialTheme.typography.labelSmall)
                    }
                    if (canRevertPreset && onRevertPreset != null) {
                        OutlinedButton(onClick = onRevertPreset) {
                            Text("Revert", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (hasByok && onUseSensei != null) {
                        Button(onClick = onUseSensei) {
                            Text("Ask Sensei (BYOK)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                HorizontalDivider(color = palette.border.copy(alpha = 0.55f))
                Text(
                    text = "Add a free AI key for better summaries → Settings → AI",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryBright,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAiSettings() }
                        .padding(vertical = 2.dp)
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
internal fun OfflineMarkdownBody(markdown: String) {
    val palette = LocalLockedInPalette.current
    val lines = markdown.lines()
    for (raw in lines) {
        val line = raw.trim()
        when {
            line.isEmpty() -> Unit
            line.startsWith("## ") -> Text(
                text = line.removePrefix("## ").trim(),
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryBright,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
            line.startsWith("- ") -> {
                val body = line.removePrefix("- ").trim()
                val annotated = buildBoldAnnotated(body, palette.textPrimary, palette.textSecondary)
                Text(
                    text = buildAnnotatedString {
                        append("• ")
                        append(annotated)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
            line.startsWith("> ") -> Text(
                text = line.removePrefix("> ").trim(),
                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                color = palette.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface1, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            else -> Text(
                text = buildBoldAnnotated(line, palette.textPrimary, palette.textSecondary),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary
            )
        }
    }
}

private fun buildBoldAnnotated(
    text: String,
    strongColor: androidx.compose.ui.graphics.Color,
    baseColor: androidx.compose.ui.graphics.Color
) = buildAnnotatedString {
    var cursor = 0
    val regex = Regex("""\*\*(.+?)\*\*""")
    for (match in regex.findAll(text)) {
        if (match.range.first > cursor) {
            withStyle(SpanStyle(color = baseColor)) {
                append(text.substring(cursor, match.range.first))
            }
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = strongColor)) {
            append(match.groupValues[1])
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        withStyle(SpanStyle(color = baseColor)) {
            append(text.substring(cursor))
        }
    }
}
