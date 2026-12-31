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
 * v3.6.11 G1: Explicit 4-state room sync lifecycle surfaced in [RoomPresenceAwarenessBanner]
 * so collaboration never silently falls back to single-user mode.
 */
enum class RoomConnectionState(val label: String) {
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    RECONNECTING("Reconnecting"),
    OFFLINE("Offline")
}

/**
 * v3.6.9 G3 / v3.6.11 G1: Explicit room presence awareness strip surfacing connection state
 * (`Connecting -> Connected -> Reconnecting -> Offline`), active editors, and queued strokes.
 */
@Composable
fun RoomPresenceAwarenessBanner(
    participantNames: List<String>,
    activeEditorNames: List<String>,
    isOfflineFallback: Boolean,
    pendingStrokeCount: Int = 0,
    connectionState: RoomConnectionState? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val count = participantNames.size
    val effectiveState = connectionState ?: when {
        isOfflineFallback -> RoomConnectionState.OFFLINE
        count > 1 || activeEditorNames.isNotEmpty() -> RoomConnectionState.CONNECTED
        else -> RoomConnectionState.CONNECTING
    }
    val isDegraded = effectiveState == RoomConnectionState.OFFLINE || effectiveState == RoomConnectionState.RECONNECTING
    val statusDotColor = when (effectiveState) {
        RoomConnectionState.OFFLINE -> AmberStreak
        RoomConnectionState.RECONNECTING -> AmberStreak
        RoomConnectionState.CONNECTED -> EmeraldFocus
        RoomConnectionState.CONNECTING -> palette.primaryBright
    }
    val headlineText = when (effectiveState) {
        RoomConnectionState.OFFLINE -> "Offline · Sync paused (local fallback)"
        RoomConnectionState.RECONNECTING -> "Reconnecting · Syncing room…"
        RoomConnectionState.CONNECTING -> "Connecting · $count in room"
        RoomConnectionState.CONNECTED -> "$count active in room"
    }
    val summaryText = when {
        effectiveState == RoomConnectionState.OFFLINE && pendingStrokeCount > 0 ->
            "Offline fallback — $pendingStrokeCount stroke(s) queued to sync"
        effectiveState == RoomConnectionState.OFFLINE ->
            "Single-user offline mode — changes will not reach peers until reconnect"
        effectiveState == RoomConnectionState.RECONNECTING && pendingStrokeCount > 0 ->
            "Reconnecting — $pendingStrokeCount stroke(s) ready to replay"
        effectiveState == RoomConnectionState.RECONNECTING ->
            "Restoring live WebRTC connection…"
        activeEditorNames.isNotEmpty() ->
            "Editing now: ${activeEditorNames.take(3).joinToString(", ")}"
        effectiveState == RoomConnectionState.CONNECTING ->
            "Establishing peer connection · Waiting for peer to join"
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
                if (isDegraded) AmberStreak.copy(alpha = 0.14f)
                else palette.surface1
            )
            .border(
                width = 1.dp,
                color = if (isDegraded) AmberStreak.copy(alpha = 0.55f) else palette.border,
                shape = RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = "${effectiveState.label}: $summaryText" },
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
                text = headlineText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isDegraded) AmberStreak else palette.textPrimary,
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
        if (pendingStrokeCount > 0 && effectiveState != RoomConnectionState.CONNECTED) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(AmberStreak.copy(alpha = 0.2f))
                    .border(1.dp, AmberStreak.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "$pendingStrokeCount queued",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = AmberStreak,
                    maxLines = 1
                )
            }
        } else if (activeEditorNames.isNotEmpty() && !isDegraded) {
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
