package app.omkar.lockedin.nativeui.ui.rooms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.9 G3: Explicit room presence awareness strip surfacing who is currently in the room,
 * who is actively editing the shared board, and when sync falls back to offline/single-user mode.
 */
@Composable
fun RoomPresenceAwarenessBanner(
    participantNames: List<String>,
    activeEditorNames: List<String>,
    isOfflineFallback: Boolean,
    pendingStrokeCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val count = participantNames.size
    val statusDotColor = when {
        isOfflineFallback -> AmberStreak
        activeEditorNames.isNotEmpty() -> EmeraldFocus
        count > 1 -> EmeraldFocus
        else -> palette.primaryBright
    }
    val summaryText = when {
        isOfflineFallback && pendingStrokeCount > 0 ->
            "Offline fallback — $pendingStrokeCount stroke(s) queued to sync"
        isOfflineFallback ->
            "Single-user offline mode — changes will not reach peers until reconnect"
        activeEditorNames.isNotEmpty() ->
            "Editing now: ${activeEditorNames.take(3).joinToString(", ")}"
        count <= 1 ->
            "1 in room · Waiting for peer to join"
        else ->
            "$count in room: ${participantNames.take(4).joinToString(", ")}"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(
                if (isOfflineFallback) AmberStreak.copy(alpha = 0.14f)
                else palette.surface1
            )
            .border(
                width = 1.dp,
                color = if (isOfflineFallback) AmberStreak.copy(alpha = 0.55f) else palette.border,
                shape = RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = summaryText },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(statusDotColor)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (isOfflineFallback) "Sync paused (local fallback)" else "$count active in room",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isOfflineFallback) AmberStreak else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (activeEditorNames.isNotEmpty() && !isOfflineFallback) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(EmeraldFocus.copy(alpha = 0.18f))
                    .border(1.dp, EmeraldFocus.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "LIVE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldFocus,
                    maxLines = 1
                )
            }
        }
    }
}
