package app.omkar.lockedin.nativeui.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.LectureCheckpoint
import app.omkar.lockedin.nativeui.data.LectureCheckpointBookmarkLogic
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

@Composable
fun LectureCheckpointResumeCard(
    latest: LectureCheckpoint?,
    onSaveBookmark: (timestampLabel: String, topic: String, pendingDoubt: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var timestampInput by remember { mutableStateOf("") }
    var topicInput by remember { mutableStateOf("") }
    var doubtInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(Motion.SPACE_16),
        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
    ) {
        Text(
            text = stringResource(R.string.checkpoint_resume_title),
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold
        )
        if (latest != null) {
            val (label, doubt) = LectureCheckpointBookmarkLogic.parsePrompt(latest.prompt)
            Text(
                text = label.ifBlank {
                    LectureCheckpointBookmarkLogic.formatBookmarkLabel(latest.elapsedLabel, latest.subject)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!doubt.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.checkpoint_pending_doubt_prefix, doubt),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = stringResource(R.string.checkpoint_resume_empty),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = timestampInput,
                onValueChange = { timestampInput = it },
                singleLine = true,
                label = { Text(stringResource(R.string.checkpoint_time_hint)) },
                modifier = Modifier.weight(0.38f)
            )
            OutlinedTextField(
                value = topicInput,
                onValueChange = { topicInput = it },
                singleLine = true,
                label = { Text(stringResource(R.string.checkpoint_topic_hint)) },
                modifier = Modifier.weight(0.62f)
            )
        }
        OutlinedTextField(
            value = doubtInput,
            onValueChange = { doubtInput = it },
            singleLine = true,
            label = { Text(stringResource(R.string.checkpoint_doubt_hint)) },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                val ts = timestampInput.trim().ifBlank { "0:00" }
                val topic = topicInput.trim()
                onSaveBookmark(ts, topic, doubtInput.trim().ifBlank { null })
                timestampInput = ""
                topicInput = ""
                doubtInput = ""
            },
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(stringResource(R.string.checkpoint_save_cta))
        }
    }
}
