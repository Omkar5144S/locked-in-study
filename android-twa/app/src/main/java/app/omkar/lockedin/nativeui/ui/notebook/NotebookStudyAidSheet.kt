package app.omkar.lockedin.nativeui.ui.notebook

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary

/**
 * Non-destructive floating "Ask AI" FAB faded via `graphicsLayer { alpha }` (never conditional
 * composition for alpha fade) when notebook text or ink strokes are selected.
 */
@Composable
fun StudyAidFloatingActionButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val reducedMotion = LocalReducedMotion.current
    val alphaState = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else Motion.fast,
        label = "study_aid_fab_alpha"
    )
    FloatingActionButton(
        onClick = { if (visible) onClick() },
        containerColor = palette.primary,
        contentColor = TextPrimary,
        modifier = modifier.graphicsLayer {
            alpha = alphaState.value
            val s = 0.9f + 0.1f * alphaState.value
            scaleX = s
            scaleY = s
        }
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = stringResource(R.string.notebook_ask_ai)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookStudyAidBottomSheet(
    uiState: StudyAidUiState,
    initialSourceText: String,
    onAskAi: (selectedText: String, question: String) -> Unit,
    onGenerateMcqs: (selectedText: String) -> Unit,
    onSaveMcq: (StudyAidMcqItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    var questionDraft by remember { mutableStateOf("") }
    var savedIds by remember { mutableStateOf(emptySet<String>()) }

    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.primaryBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.notebook_study_aid_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = stringResource(R.string.notebook_local_offline_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldFocus,
                    maxLines = 1
                )
            }

            if (initialSourceText.isNotBlank()) {
                Text(
                    text = initialSourceText.replace(Regex("""\s+"""), " ").trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(palette.surface2)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            OutlinedTextField(
                value = questionDraft,
                onValueChange = { questionDraft = it.take(240) },
                label = { Text(stringResource(R.string.notebook_ask_doubt_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onAskAi(initialSourceText, questionDraft) },
                    enabled = initialSourceText.isNotBlank() && !uiState.isGenerating,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.notebook_ask_ai), color = TextPrimary, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onGenerateMcqs(initialSourceText) },
                    enabled = initialSourceText.isNotBlank() && !uiState.isGenerating,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.notebook_generate_mcqs), color = palette.primaryBright, maxLines = 1)
                }
            }

            if (uiState.isGenerating || uiState.isStreaming) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (uiState.statusMessage.isNotBlank()) {
                Text(
                    text = uiState.statusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            uiState.error?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = uiState.streamChunks,
                    key = { it.id },
                    contentType = { "stream_chunk" }
                ) { chunk ->
                    Text(
                        text = chunk.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                items(
                    items = uiState.mcqs,
                    key = { it.id },
                    contentType = { "mcq_card" }
                ) { mcq ->
                    StudyAidMcqCard(
                        item = mcq,
                        saved = mcq.id in savedIds,
                        onSave = {
                            savedIds = savedIds + mcq.id
                            onSaveMcq(mcq)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun StudyAidMcqCard(
    item: StudyAidMcqItem,
    saved: Boolean,
    onSave: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    var pickedIndex by remember(item.id) { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface1)
            .border(1.dp, palette.border.copy(alpha = 0.6f), RoundedCornerShape(Dimens.radiusSm))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = item.question,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        item.options.forEachIndexed { idx, option ->
            val isPicked = pickedIndex == idx
            val isCorrect = idx == item.answerIndex
            val bg = when {
                pickedIndex != null && isCorrect -> EmeraldFocus.copy(alpha = 0.22f)
                isPicked && !isCorrect -> MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                else -> palette.surface2
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(bg)
                    .clickable { pickedIndex = idx }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${'A' + idx}. $option",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
        }
        if (pickedIndex != null && item.explanation.isNotBlank()) {
            Text(
                text = item.explanation,
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldFocus
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(
                onClick = onSave,
                enabled = !saved
            ) {
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = stringResource(if (saved) R.string.notebook_saved_card else R.string.notebook_save_card),
                    maxLines = 1
                )
            }
        }
    }
}
