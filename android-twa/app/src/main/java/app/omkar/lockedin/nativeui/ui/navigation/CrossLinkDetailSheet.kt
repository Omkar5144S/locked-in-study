package app.omkar.lockedin.nativeui.ui.navigation

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.focus.MicroRetroRingBufferStore
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CrossLinkEntityKind {
    CHECKPOINT,
    ERROR_TAG,
    RETRO
}

sealed interface CrossLinkDetail {
    val entityId: String

    data class Checkpoint(
        override val entityId: String,
        val label: String,
        val subject: String,
        val timestampMs: Long
    ) : CrossLinkDetail

    data class ErrorTag(
        override val entityId: String,
        val reason: String,
        val chapter: String,
        val count: Int,
        val prompt: String
    ) : CrossLinkDetail

    data class Retro(
        override val entityId: String,
        val rating: String,
        val note: String,
        val timestampMs: Long
    ) : CrossLinkDetail
}

object CrossLinkDetailResolver {
    /**
     * Classifies a cross-link navigation target into one of the 3 detail-sheet kinds,
     * or null when handled by an existing target (e.g., PYQ deep link or plain tab jump).
     */
    fun classify(
        route: String,
        label: String?,
        entityId: String?
    ): CrossLinkEntityKind? {
        if (entityId.isNullOrBlank()) return null
        return when {
            route == LockedInDestination.Insights.route -> CrossLinkEntityKind.CHECKPOINT
            route == LockedInDestination.Study.route &&
                label?.startsWith("error tag", ignoreCase = true) == true -> CrossLinkEntityKind.ERROR_TAG
            route == LockedInDestination.Focus.route &&
                label?.startsWith("retro", ignoreCase = true) == true -> CrossLinkEntityKind.RETRO
            else -> null
        }
    }

    fun formatTimestamp(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(timestampMs))
    }

    /** Loads entity details from local stores (IO thread). Returns null when missing. */
    suspend fun loadDetail(
        context: Context,
        kind: CrossLinkEntityKind,
        entityId: String
    ): CrossLinkDetail? = runCatching {
        when (kind) {
            CrossLinkEntityKind.CHECKPOINT -> {
                val app = context.applicationContext as? Application
                val dao = app?.getContainer()?.database?.lectureCheckpointDao()
                val dbMatch = dao?.getRecent(50)
                    ?.firstOrNull { cp -> cp.id == entityId }
                if (dbMatch != null) {
                    return@runCatching CrossLinkDetail.Checkpoint(
                        entityId = dbMatch.id,
                        label = dbMatch.note.ifBlank { dbMatch.subject },
                        subject = dbMatch.subject,
                        timestampMs = dbMatch.timestampMs
                    )
                }
                val prefMatch = StudyHistoryStore.getAllLectureCheckpointsByDate(context)
                    .values
                    .flatten()
                    .firstOrNull { it.id == entityId }
                prefMatch?.let {
                    CrossLinkDetail.Checkpoint(
                        entityId = it.id,
                        label = it.prompt.ifBlank { it.subject },
                        subject = it.subject,
                        timestampMs = it.timestampMs
                    )
                }
            }
            CrossLinkEntityKind.ERROR_TAG -> {
                val cards = RevisionDeckStore.loadAllDecks(context).flatMap { it.cards }
                val target = cards.firstOrNull { it.id == entityId } ?: return@runCatching null
                val rawTag = target.errorTag.orEmpty()
                val count = cards.count {
                    it.errorTag == rawTag && it.subject.equals(target.subject, ignoreCase = true)
                }.coerceAtLeast(1)
                CrossLinkDetail.ErrorTag(
                    entityId = target.id,
                    reason = rawTag.replace('_', ' ').ifBlank { "Error tag" },
                    chapter = target.subject.ifBlank { "General" },
                    count = count,
                    prompt = target.front.take(180)
                )
            }
            CrossLinkEntityKind.RETRO -> {
                val match = MicroRetroRingBufferStore.load(context)
                    .firstOrNull { it.sessionId == entityId } ?: return@runCatching null
                CrossLinkDetail.Retro(
                    entityId = match.sessionId,
                    rating = match.rating.label,
                    note = match.note,
                    timestampMs = match.timestampMs
                )
            }
        }
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrossLinkDetailSheet(
    detail: CrossLinkDetail,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (detail) {
                is CrossLinkDetail.Checkpoint -> {
                    Text(
                        text = stringResource(R.string.crosslink_detail_checkpoint_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = detail.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary
                    )
                    if (detail.subject.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.crosslink_detail_chapter, detail.subject),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    val ts = CrossLinkDetailResolver.formatTimestamp(detail.timestampMs)
                    if (ts.isNotBlank()) {
                        Text(
                            text = ts,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                is CrossLinkDetail.ErrorTag -> {
                    Text(
                        text = stringResource(R.string.crosslink_detail_error_tag_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = detail.reason,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.primary,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = stringResource(R.string.crosslink_detail_chapter, detail.chapter),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = stringResource(R.string.crosslink_detail_count, detail.count),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    if (detail.prompt.isNotBlank()) {
                        Text(
                            text = detail.prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                    }
                }
                is CrossLinkDetail.Retro -> {
                    Text(
                        text = stringResource(R.string.crosslink_detail_retro_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = detail.rating,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.primary,
                        fontWeight = FontWeight.Medium
                    )
                    if (detail.note.isNotBlank()) {
                        Text(
                            text = detail.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                    }
                    val ts = CrossLinkDetailResolver.formatTimestamp(detail.timestampMs)
                    if (ts.isNotBlank()) {
                        Text(
                            text = ts,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.crosslink_detail_done))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
