package app.omkar.lockedin.nativeui.ink

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.focus.MicroRetroRingBufferStore
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

enum class CrossLinkPickerType {
    CHECKPOINT,
    PYQ,
    ERROR_TAG,
    RETRO
}

data class CrossLinkPickerOption(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val timestampSec: Int = 0
)

suspend fun loadCrossLinkOptions(
    context: Context,
    type: CrossLinkPickerType,
    chapterHint: String? = null
): List<CrossLinkPickerOption> = withContext(Dispatchers.IO) {
    runCatching {
        when (type) {
            CrossLinkPickerType.CHECKPOINT -> {
                val app = context.applicationContext as? Application
                val dao = app?.getContainer()?.database?.lectureCheckpointDao()
                val rows = dao?.getRecent(30).orEmpty()
                rows.map { cp ->
                    CrossLinkPickerOption(
                        id = cp.id,
                        title = cp.note.ifBlank { cp.subject },
                        subtitle = cp.subject,
                        timestampSec = ((cp.timestampMs / 1000L) % 86400L).toInt().coerceAtLeast(0)
                    )
                }
            }
            CrossLinkPickerType.PYQ -> {
                val all = PyqBankStore.loadBundled(context)
                val chapter = chapterHint?.trim().orEmpty()
                val filtered = if (chapter.isNotEmpty()) {
                    val matches = all.filter {
                        it.chapter.contains(chapter, ignoreCase = true) ||
                            chapter.contains(it.chapter, ignoreCase = true)
                    }
                    if (matches.isNotEmpty()) matches else all
                } else {
                    all
                }
                filtered.take(30).map { q ->
                    CrossLinkPickerOption(
                        id = q.id,
                        title = "PYQ #${q.id.takeLast(6)} — ${q.chapter}",
                        subtitle = q.q.take(80)
                    )
                }
            }
            CrossLinkPickerType.ERROR_TAG -> {
                val decks = RevisionDeckStore.loadAllDecks(context)
                decks.flatMap { it.cards }
                    .filter { !it.errorTag.isNullOrBlank() }
                    .sortedByDescending { it.lastReviewedAtMs }
                    .take(30)
                    .map { card ->
                        val reason = card.errorTag.orEmpty().replace('_', ' ')
                        CrossLinkPickerOption(
                            id = card.id,
                            title = "$reason — ${card.subject}",
                            subtitle = card.front.take(80)
                        )
                    }
            }
            CrossLinkPickerType.RETRO -> {
                MicroRetroRingBufferStore.load(context).map { rec ->
                    CrossLinkPickerOption(
                        id = rec.sessionId,
                        title = "${rec.rating.label} — ${rec.note.ifBlank { "Session" }}",
                        subtitle = rec.rating.wireValue
                    )
                }
            }
        }
    }.getOrDefault(emptyList())
}

fun buildCrossLinkBlock(
    type: CrossLinkPickerType,
    option: CrossLinkPickerOption,
    x: Float = 0.2f,
    y: Float = 0.35f,
    strokeIds: List<UUID> = emptyList()
): ExtraBlock = when (type) {
    CrossLinkPickerType.CHECKPOINT -> ExtraBlock.CheckpointBlock(
        x = x,
        y = y,
        checkpointId = option.id,
        label = "${ExtraBlock.formatCheckpointTimestamp(option.timestampSec)} — ${option.title}",
        timestampSec = option.timestampSec,
        strokeIds = strokeIds
    )
    CrossLinkPickerType.PYQ -> ExtraBlock.PyqBlock(
        x = x,
        y = y,
        pyqId = option.id,
        label = option.title,
        questionExcerpt = option.subtitle,
        strokeIds = strokeIds
    )
    CrossLinkPickerType.ERROR_TAG -> ExtraBlock.ErrorTagBlock(
        x = x,
        y = y,
        errorTagId = option.id,
        label = option.title,
        reason = option.subtitle,
        strokeIds = strokeIds
    )
    CrossLinkPickerType.RETRO -> ExtraBlock.RetroBlock(
        x = x,
        y = y,
        retroId = option.id,
        label = option.title,
        rating = option.subtitle,
        strokeIds = strokeIds
    )
}

@Composable
fun CrossLinkPickerDialog(
    type: CrossLinkPickerType,
    options: List<CrossLinkPickerOption>,
    onPick: (CrossLinkPickerOption) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val titleRes = when (type) {
        CrossLinkPickerType.CHECKPOINT -> R.string.block_link_checkpoint
        CrossLinkPickerType.PYQ -> R.string.block_link_pyq
        CrossLinkPickerType.ERROR_TAG -> R.string.block_link_error_tag
        CrossLinkPickerType.RETRO -> R.string.block_link_retro
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium) },
        text = {
            if (options.isEmpty()) {
                Text(
                    text = stringResource(R.string.block_cross_link_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(options, key = { it.id }) { opt ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.surface1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(opt) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = opt.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (opt.subtitle.isNotBlank()) {
                                    Text(
                                        text = opt.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = palette.border.copy(alpha = 0.25f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
