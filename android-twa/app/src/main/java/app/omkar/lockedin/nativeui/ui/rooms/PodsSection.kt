package app.omkar.lockedin.nativeui.ui.rooms
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.ReferralRepository
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PodsLobbySection(
    savedPods: List<StudyPod>,
    lowBandwidthMode: Boolean,
    onCreatePod: (name: String, examGoal: String, weeklyTargetMinutes: Int, scheduleText: String, isPrivate: Boolean, lowBandwidth: Boolean) -> Unit,
    onOpenPod: (StudyPod) -> Unit,
    onToggleLowBandwidth: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberLockedInHaptics()
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Study Pods 2.0",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Private squads • 7-day focus target • async check-ins",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = {
                    haptics.confirm()
                    showCreateDialog = true
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Pod", maxLines = 1, softWrap = false)
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null, // decorative
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Low-bandwidth text mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Text check-ins & timer sync only (mic/cam off)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = lowBandwidthMode,
                    onCheckedChange = {
                        haptics.toggleOn()
                        onToggleLowBandwidth(it)
                    }
                )
            }
        }

        if (savedPods.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "No Study Pod yet — start small",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Create a private pod with 2–5 friends, pick a 7-day target (e.g. 900m), and check in async after every session.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Create private pod")
                    }
                }
            }
        } else {
            savedPods.take(5).forEach { pod ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (pod.isPrivate) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = "Private pod",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = pod.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${pod.examGoal} • ${pod.weeklyTargetMinutes}m/7d • ${pod.podId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    haptics.confirm()
                                    val code = ReferralRepository.getMyInviteCode(context)
                                    val text = PodLogic.buildInviteShareText(pod, code)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Invite to Study Pod"))
                                }
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share pod invite")
                            }
                            Button(
                                onClick = {
                                    haptics.confirm()
                                    onOpenPod(pod)
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Open", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePodDialog(
            defaultLowBandwidth = lowBandwidthMode,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, goal, target, schedule, isPrivate, lowBw ->
                showCreateDialog = false
                onCreatePod(name, goal, target, schedule, isPrivate, lowBw)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreatePodDialog(
    defaultLowBandwidth: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int, String, Boolean, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var examGoal by remember { mutableStateOf(PodLogic.DEFAULT_EXAM_GOALS.first()) }
    var targetMinutes by remember { mutableIntStateOf(900) }
    var scheduleText by remember { mutableStateOf("Daily 7:00 PM • 50/10") }
    var isPrivate by remember { mutableStateOf(true) }
    var lowBandwidth by remember { mutableStateOf(defaultLowBandwidth) }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Study Pod") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(50) },
                    label = { Text("Pod name") },
                    placeholder = { Text("e.g. JEE 99%ile Squad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Exam goal", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PodLogic.DEFAULT_EXAM_GOALS.forEach { goal ->
                        FilterChip(
                            selected = examGoal == goal,
                            onClick = { examGoal = goal },
                            label = { Text(goal, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Text("7-day shared focus target", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PodLogic.DEFAULT_WEEKLY_TARGETS.forEach { mins ->
                        FilterChip(
                            selected = targetMinutes == mins,
                            onClick = { targetMinutes = mins },
                            label = { Text("${mins / 60}h (${mins}m)", maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = scheduleText,
                    onValueChange = { scheduleText = it.take(120) },
                    label = { Text("Schedule") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Private (invite code only)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Low-bandwidth text mode", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = lowBandwidth, onCheckedChange = { lowBandwidth = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        name.ifBlank { "$examGoal Pod" },
                        examGoal,
                        targetMinutes,
                        scheduleText,
                        isPrivate,
                        lowBandwidth
                    )
                }
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ActivePodBar(
    room: StudyRoom,
    checkIns: List<PodCheckIn>,
    blockedUids: Set<String>,
    lowBandwidthMode: Boolean,
    onPostCheckIn: (minutes: Int, note: String) -> Unit,
    onToggleLowBandwidth: (Boolean) -> Unit,
    onBlockOrReport: (targetId: String, reason: String, alsoBlock: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberLockedInHaptics()
    val todayKey = remember { StudyHistoryStore.todayKey() }
    val summary = remember(checkIns, room.podWeeklyTargetMinutes, blockedUids, todayKey) {
        PodLogic.computeSevenDaySummary(
            checkIns = checkIns,
            weeklyTargetMinutes = room.podWeeklyTargetMinutes,
            blockedUids = blockedUids,
            todayKey = todayKey
        )
    }
    var showCheckInDialog by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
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
                        text = "${room.podGoal.ifBlank { room.subject }} • ${summary.podStreakDays}d pod streak",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${summary.totalMinutes}/${summary.targetMinutes}m this week • ${summary.todayCheckInCount} check-ins today",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            val code = ReferralRepository.getMyInviteCode(context)
                            val pod = StudyPod(
                                podId = room.code,
                                name = room.name,
                                examGoal = room.podGoal.ifBlank { room.subject },
                                weeklyTargetMinutes = room.podWeeklyTargetMinutes,
                                scheduleText = room.podScheduleText,
                                isPrivate = room.isPrivate,
                                lowBandwidthMode = lowBandwidthMode
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, PodLogic.buildInviteShareText(pod, code))
                            }
                            context.startActivity(Intent.createChooser(intent, "Invite to Study Pod"))
                        }
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "Invite to pod")
                    }
                    IconButton(onClick = { showSafetyDialog = true }) {
                        Icon(Icons.Outlined.Warning, contentDescription = "Report or block")
                    }
                }
            }

            LinearProgressIndicator(
                progress = { summary.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        haptics.confirm()
                        showCheckInDialog = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Async Check-in", maxLines = 1, softWrap = false)
                }
                FilterChip(
                    selected = lowBandwidthMode,
                    onClick = {
                        haptics.toggleOn()
                        onToggleLowBandwidth(!lowBandwidthMode)
                    },
                    label = { Text(if (lowBandwidthMode) "Text-only ON" else "Low-bandwidth", maxLines = 1, softWrap = false) }
                )
            }

            if (checkIns.isNotEmpty()) {
                val latest = checkIns.first()
                Text(
                    text = "Latest: ${latest.senderName} +${latest.minutesStudied}m${if (latest.note.isNotBlank()) " — ${latest.note}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showCheckInDialog) {
        var minsText by remember { mutableStateOf("25") }
        var noteText by remember { mutableStateOf("") }
        GlassAlertDialog(
            onDismissRequest = { showCheckInDialog = false },
            title = { Text("Pod Check-in") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minsText,
                        onValueChange = { minsText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Minutes studied") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(180) },
                        label = { Text("What did you finish? (optional)") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mins = (minsText.toIntOrNull() ?: 25).coerceIn(1, 1440)
                        showCheckInDialog = false
                        onPostCheckIn(mins, noteText)
                    }
                ) { Text("Post Check-in") }
            },
            dismissButton = {
                TextButton(onClick = { showCheckInDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSafetyDialog) {
        var target by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("Spam or off-topic") }
        var alsoBlock by remember { mutableStateOf(true) }
        GlassAlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            title = { Text("Report or Block") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it.take(64) },
                        label = { Text("Peer name or UID (blank = this pod)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(200) },
                        label = { Text("Reason") },
                        singleLine = false,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Block messages from this user", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = alsoBlock, onCheckedChange = { alsoBlock = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanTarget = target.trim().ifBlank { room.id }
                        showSafetyDialog = false
                        onBlockOrReport(cleanTarget, reason, alsoBlock && target.isNotBlank())
                    }
                ) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showSafetyDialog = false }) { Text("Cancel") }
            }
        )
    }
}
