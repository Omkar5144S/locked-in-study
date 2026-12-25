package app.omkar.lockedin.nativeui.ui.pods
import app.omkar.lockedin.nativeui.motion.Motion

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.R
import app.omkar.lockedin.data.db.PublicProfileEntity
import app.omkar.lockedin.nativeui.data.FriendsRepository
import app.omkar.lockedin.nativeui.data.PodRepository
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.home.ArlunaCanvasPet
import app.omkar.lockedin.nativeui.ui.rooms.PodStore
import app.omkar.lockedin.nativeui.ui.theme.LockedInMotion
import app.omkar.lockedin.nativeui.ui.theme.LockedInColors
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import app.omkar.lockedin.nativeui.ui.theme.staggeredFadeUp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Milestone F1 + v3.3.0.3 Group 1: Peer Study Pods 2.0 screen.
 * Small async check-in groups (3-5 members) with last-active chips, activity ticker,
 * DST-safe weekly goal bar, PetMood status reflection, staggered member entry, and stale nudge.
 * Note: P7 (pod chat "check for new") skipped — Room-backed Pods have no chat view yet.
 */
@Composable
fun StudyPodsDialogContent(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val container = remember(context) {
        (context.applicationContext as? Application)?.getContainer()
    }
    val repo = container?.podRepository
    val profileDao = container?.database?.publicProfileDao()
    val userId = remember(context) { PresenceAuth.getUid(context).ifBlank { "local_user" } }
    val motionScale = rememberMotionDurationScale()

    var pods by remember { mutableStateOf<List<PodRepository.PodSummary>>(emptyList()) }
    var profilesByUid by remember { mutableStateOf<Map<String, PublicProfileEntity>>(emptyMap()) }
    var weeklyBaselines by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var goalsByPodId by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var newPodName by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var goalDialogPodId by remember { mutableStateOf<String?>(null) }
    var goalHoursInput by remember { mutableStateOf("") }

    suspend fun refresh() {
        val r = repo ?: return
        val loaded = withContext(Dispatchers.IO) {
            r.listMyPods(userId).mapNotNull { r.getPodSummary(it.id, days = 7) }
        }
        val memberUids = loaded.flatMap { it.members.map { m -> m.userId } }
            .distinct()
            .take(PodLiveness.MAX_PROFILE_BATCH)
        val profiles = withContext(Dispatchers.IO) {
            if (memberUids.isEmpty() || profileDao == null) emptyMap()
            else profileDao.getByUids(memberUids).associateBy { it.uid }
        }
        val baselines = withContext(Dispatchers.IO) {
            FriendsRepository.readWeeklyBaselines(context)
        }
        val goals = loaded.associate { it.pod.id to PodStore.getWeeklyGoalMinutes(context, it.pod.id) }
        pods = loaded
        profilesByUid = profiles
        weeklyBaselines = baselines
        goalsByPodId = goals
    }

    LaunchedEffect(repo, userId) { refresh() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Study Pods (3-5)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onDismiss) { Text("Close") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = newPodName,
                onValueChange = { newPodName = it },
                label = { Text("New pod name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                val r = repo ?: return@Button
                scope.launch {
                    val pod = withContext(Dispatchers.IO) {
                        r.createPod(newPodName, userId, "You")
                    }
                    newPodName = ""
                    statusMsg = "Created ${pod.name} • Code: ${pod.code}"
                    refresh()
                }
            }) { Text("Create") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = joinCode,
                onValueChange = { joinCode = it.uppercase().take(6) },
                label = { Text("Join code") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = {
                val r = repo ?: return@OutlinedButton
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        r.joinPodByCode(joinCode, userId, "You")
                    }
                    statusMsg = res.fold(
                        onSuccess = { "Joined ${it.name}" },
                        onFailure = { it.message ?: "Could not join" }
                    )
                    if (res.isSuccess) joinCode = ""
                    refresh()
                }
            }) { Text("Join") }
        }

        statusMsg?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall)
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)) {
            items(pods, key = { it.pod.id }) { summary ->
                val isOwner = summary.pod.createdByUserId == userId
                val memberProfiles = summary.members.mapNotNull { profilesByUid[it.userId] }
                val tickerLines = remember(memberProfiles) { PodLiveness.recentActivityTicker(memberProfiles) }
                val goalMinutes = goalsByPodId[summary.pod.id] ?: 0
                val focusByUid = summary.members.associate { m ->
                    m.userId to (profilesByUid[m.userId]?.focusMinutes ?: m.minutesThisWeek)
                }
                val goalProgress = remember(focusByUid, weeklyBaselines, goalMinutes) {
                    PodLiveness.computeWeeklyGoalProgress(focusByUid, weeklyBaselines, goalMinutes)
                }
                val petMood = remember(goalProgress) { PodLiveness.computePodPetMood(goalProgress) }
                val animatedProgress by animateFloatAsState(
                    targetValue = goalProgress?.fraction ?: 0f,
                    animationSpec = if (motionScale <= 0f) {
                        tween(durationMillis = 0)
                    } else {
                        tween(durationMillis = LockedInMotion.duration(LockedInMotion.PROGRESS_BAR_FILL_MS, motionScale))
                    },
                    label = "pod_goal_fill"
                )

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${summary.pod.name} • Code: ${summary.pod.code}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${summary.members.size} member(s) • ${summary.recentCheckIns.size} check-in(s) last 7d",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ArlunaCanvasPet(
                                isFocusing = false,
                                petMood = petMood,
                                collapsible = false,
                                slotSizeDp = 44.dp
                            )
                        }

                        // P2: Recent activity ticker
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (tickerLines.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.pod_ticker_quiet),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    tickerLines.forEach { line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        // P3: Weekly goal progress bar
                        if (goalProgress != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                Text(
                                    text = goalProgress.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // P1 + P5 + P6: Member cards with last-active chip, staggered entry, stale nudge
                        summary.members.forEachIndexed { index, member ->
                            val status = PodLiveness.lastActiveStatus(profilesByUid[member.userId])
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .staggeredFadeUp(index)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (status != null) {
                                            val chipColor = when (status.tier) {
                                                LastActiveTier.TODAY -> LockedInColors.EmeraldFocus
                                                LastActiveTier.YESTERDAY -> LockedInColors.AmberStreak
                                                LastActiveTier.STALE -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Text(
                                                text = status.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = chipColor
                                            )
                                        }
                                    }
                                    if (status?.tier == LastActiveTier.STALE && member.userId != userId) {
                                        TextButton(onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    PodLiveness.buildStaleNudgeIntent(member.displayName, status.daysAgo)
                                                )
                                            }
                                        }) {
                                            Text(stringResource(R.string.pod_nudge))
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                val r = repo ?: return@TextButton
                                scope.launch {
                                    val today = StudyHistoryStore.todayKey()
                                    val mins = withContext(Dispatchers.IO) {
                                        StudyHistoryStore.getDailyMinutesMap(context)[today] ?: 0
                                    }
                                    withContext(Dispatchers.IO) {
                                        r.addCheckIn(summary.pod.id, userId, today, mins, 0)
                                    }
                                    statusMsg = "Checked in: ${mins}m today"
                                    refresh()
                                }
                            }) { Text("Check in today") }
                            if (isOwner) {
                                TextButton(onClick = {
                                    goalDialogPodId = summary.pod.id
                                    goalHoursInput = if (goalMinutes > 0) PodLiveness.formatHours(goalMinutes) else ""
                                }) { Text(stringResource(R.string.pod_set_weekly_goal)) }
                            }
                            TextButton(onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my LockedIn Study Pod '${summary.pod.name}' with code: ${summary.pod.code}"
                                    )
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(share, "Share Pod Code"))
                                }
                            }) { Text("Share code") }
                            TextButton(onClick = {
                                val r = repo ?: return@TextButton
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        r.leavePod(summary.pod.id, userId)
                                    }
                                    refresh()
                                }
                            }) { Text("Leave") }
                        }
                    }
                }
            }
        }
    }

    goalDialogPodId?.let { podId ->
        AlertDialog(
            onDismissRequest = { goalDialogPodId = null },
            title = { Text(stringResource(R.string.pod_set_weekly_goal)) },
            text = {
                OutlinedTextField(
                    value = goalHoursInput,
                    onValueChange = { s -> goalHoursInput = s.filter { it.isDigit() || it == '.' }.take(5) },
                    label = { Text(stringResource(R.string.pod_weekly_goal_hours_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val mins = ((goalHoursInput.toDoubleOrNull() ?: 0.0) * 60.0).toInt().coerceAtLeast(0)
                    PodStore.setWeeklyGoalMinutes(context, podId, mins)
                    goalsByPodId = goalsByPodId + (podId to mins)
                    goalDialogPodId = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { goalDialogPodId = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
