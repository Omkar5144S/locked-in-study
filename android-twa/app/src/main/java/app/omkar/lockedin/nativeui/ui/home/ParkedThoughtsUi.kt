package app.omkar.lockedin.nativeui.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.data.db.FocusParkedThoughtEntity
import app.omkar.lockedin.nativeui.data.FocusParkedThoughtsManager
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.6 G2: Small inline input shown during an active focus session so the user can jot
 * distracting thoughts without leaving the timer or opening a blocking modal.
 */
@Composable
fun InlineThoughtParkingInput(
    draft: String,
    parkedCount: Int,
    onDraftChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface.copy(alpha = 0.85f))
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { onDraftChange(it.take(FocusParkedThoughtsManager.MAX_THOUGHT_LENGTH)) },
            singleLine = true,
            placeholder = {
                Text(
                    text = if (parkedCount > 0) "Park a thought… ($parkedCount saved)" else "Park a distracting thought…",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (draft.isNotBlank()) onSubmit() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedBorderColor = palette.primary,
                unfocusedBorderColor = palette.border
            ),
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = onSubmit,
            enabled = draft.isNotBlank()
        ) {
            Text("Park", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * v3.6.6 G2: Badge indicating unreviewed parked thoughts from past sessions.
 */
@Composable
fun UnreviewedThoughtsBadge(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (count <= 0) return
    val palette = LocalLockedInPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(AmberStreak.copy(alpha = 0.14f))
            .border(1.dp, AmberStreak.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$count unreviewed parked thought${if (count == 1) "" else "s"} from past sessions",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onClick) {
            Text("Review", style = MaterialTheme.typography.labelMedium, color = AmberStreak, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * v3.6.6 G2: Non-blocking inline card surfaced after the focus timer ends or is paused.
 * Lists all parked thoughts with timestamps and one-tap actions:
 * "Move to current note", "Keep for later", and "Discard".
 */
@Composable
fun ParkedThoughtsReviewCard(
    thoughts: List<FocusParkedThoughtEntity>,
    onMoveToNote: (FocusParkedThoughtEntity) -> Unit,
    onKeepForLater: (FocusParkedThoughtEntity) -> Unit,
    onDiscard: (FocusParkedThoughtEntity) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (thoughts.isEmpty()) return
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.primary.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusMd))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Review parked thoughts",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "${thoughts.size} saved locally · not synced until moved to a note",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            TextButton(onClick = onDismiss) {
                Text("Later", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
        }

        thoughts.forEach { thought ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface2.copy(alpha = 0.45f))
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = thought.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    val ts = FocusParkedThoughtsManager.formatTimestamp(thought.createdAt)
                    if (ts.isNotEmpty()) {
                        Box(modifier = Modifier.padding(start = 8.dp)) {
                            Text(
                                text = ts,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { onMoveToNote(thought) },
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text("Move to current note", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { onKeepForLater(thought) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Keep for later", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = { onDiscard(thought) }) {
                        Text("Discard", style = MaterialTheme.typography.labelSmall, color = EmeraldFocus)
                    }
                }
            }
        }
    }
}
