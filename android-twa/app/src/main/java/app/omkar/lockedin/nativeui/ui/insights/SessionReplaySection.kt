package app.omkar.lockedin.nativeui.ui.insights
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.nativeui.data.SessionReplayLogic
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Milestone G2: Session Replay section in Insights Overview. */
@Composable
fun SessionReplaySection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var expanded by remember { mutableStateOf(false) }
    var sessions by remember { mutableStateOf<List<SessionEntity>>(emptyList()) }
    var activeReplay by remember { mutableStateOf<SessionReplayLogic.Replay?>(null) }

    LaunchedEffect(expanded) {
        if (expanded) {
            sessions = withContext(Dispatchers.IO) {
                (context.applicationContext as? Application)
                    ?.getContainer()?.database?.sessionEntityDao()?.getAll()
                    ?.sortedByDescending { it.timestampMs }
                    ?.take(10)
                    .orEmpty()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Session Replay", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text("Tap a recent session for timeline view", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
            Text(if (expanded) "Hide" else "Open", style = MaterialTheme.typography.labelMedium, color = palette.primary, fontWeight = FontWeight.Bold)
        }
        if (expanded) {
            var selectedSession by remember { mutableStateOf<SessionEntity?>(null) }
            LaunchedEffect(selectedSession) {
                val s = selectedSession ?: return@LaunchedEffect
                activeReplay = withContext(Dispatchers.IO) {
                    val db = (context.applicationContext as? Application)?.getContainer()?.database
                    val attempts = db?.pyqAttemptEntityDao()?.getAll().orEmpty()
                    SessionReplayLogic.buildReplay(s, attempts)
                }
            }
            if (sessions.isEmpty()) {
                Text("No sessions logged yet.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            } else {
                sessions.forEach { s ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.surface2.copy(alpha = 0.4f))
                            .clickable { selectedSession = s }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${s.subject} · ${s.mode}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                        Text("${s.minutes}m · ${s.dateKey}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
            }
        }
    }

    activeReplay?.let { replay ->
        GlassAlertDialog(
            onDismissRequest = { activeReplay = null },
            title = { Text("${replay.subject} (${replay.totalMinutes}m)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                    ) {
                        replay.segments.forEach { seg ->
                            val color = when (seg.type) {
                                SessionReplayLogic.SegmentType.FOCUS -> app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                                SessionReplayLogic.SegmentType.QUESTION -> EmeraldFocus
                                SessionReplayLogic.SegmentType.MISTAKE -> CrimsonAlert
                                SessionReplayLogic.SegmentType.BREAK -> AmberStreak
                                SessionReplayLogic.SegmentType.PARKED -> palette.textSecondary
                            }
                            val weight = ((seg.endMs - seg.startMs).coerceAtLeast(10_000L)).toFloat()
                            Box(Modifier.weight(weight).height(14.dp).background(color))
                        }
                    }
                    replay.segments.take(12).forEach { seg ->
                        Text("• ${seg.label}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { activeReplay = null }) { Text("Close") } }
        )
    }
}
