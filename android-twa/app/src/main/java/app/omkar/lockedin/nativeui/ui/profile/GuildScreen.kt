package app.omkar.lockedin.nativeui.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import app.omkar.lockedin.R
import app.omkar.lockedin.data.db.GuildEntity
import app.omkar.lockedin.data.db.GuildMemberEntity
import app.omkar.lockedin.data.db.PublicProfileEntity
import app.omkar.lockedin.nativeui.data.GuildActionResult
import app.omkar.lockedin.nativeui.data.GuildExamTarget
import app.omkar.lockedin.nativeui.data.GuildLogic
import app.omkar.lockedin.nativeui.data.GuildRepository
import app.omkar.lockedin.nativeui.ui.pods.LastActiveTier
import app.omkar.lockedin.nativeui.ui.pods.PodLiveness
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInMotion
import app.omkar.lockedin.nativeui.ui.theme.LockedInColors
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * v3.3.0.3 Group 3: Guilds bottom sheet (list, create, join by code, detail + leaderboard).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuildSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val myUid = remember { runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty() }

    val guilds by remember(context) { GuildRepository.observeMyGuilds(context) }
        .collectAsState(initial = emptyList())
    val lastError by GuildRepository.lastError.collectAsState()
    var pendingGuildIds by remember { mutableStateOf(GuildRepository.getPendingGuildIds(context)) }
    var isRefreshing by remember { mutableStateOf(false) }
    var selectedGuild by remember { mutableStateOf<GuildEntity?>(null) }
    var createdCodeGuild by remember { mutableStateOf<GuildEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var joinCode by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lastError) {
        val err = lastError
        if (!err.isNullOrBlank()) {
            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            GuildRepository.clearLastError()
        }
    }

    suspend fun runReconcile() {
        isRefreshing = true
        try {
            val res = GuildRepository.reconcileMyGuilds(context)
            res.kickedGuildNames.forEach { gName ->
                Toast.makeText(context, context.getString(R.string.guild_removed_toast, gName), Toast.LENGTH_SHORT).show()
            }
            res.dissolvedGuildNames.forEach { gName ->
                Toast.makeText(context, context.getString(R.string.guild_dissolved_toast, gName), Toast.LENGTH_SHORT).show()
            }
            pendingGuildIds = GuildRepository.getPendingGuildIds(context)
            val current = selectedGuild
            if (current != null && guilds.none { it.guildId == current.guildId }) {
                selectedGuild = null
            }
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { runReconcile() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface0
    ) {
        val detail = selectedGuild
        if (detail != null) {
            GuildDetailContent(
                guild = detail,
                myUid = myUid,
                onBack = {
                    selectedGuild = null
                    pendingGuildIds = GuildRepository.getPendingGuildIds(context)
                },
                onGuildUpdated = { updated ->
                    selectedGuild = updated
                    pendingGuildIds = GuildRepository.getPendingGuildIds(context)
                },
                onGuildRemoved = {
                    selectedGuild = null
                    pendingGuildIds = GuildRepository.getPendingGuildIds(context)
                }
            )
        } else {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { scope.launch { runReconcile() } },
                modifier = Modifier.fillMaxWidth()
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.guild_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.friends_close)) }
                }

                // Join by invite code (G3c)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    colors = CardDefaults.cardColors(containerColor = palette.surface1)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.guild_join_header),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = joinCode,
                                onValueChange = { joinCode = GuildLogic.normalizeCode(it) },
                                label = { Text(stringResource(R.string.guild_code_hint)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val pasted = cm?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                                joinCode = GuildLogic.normalizeCode(pasted)
                            }) { Text(stringResource(R.string.guild_paste)) }
                            Button(onClick = {
                                scope.launch {
                                    when (val res = GuildRepository.joinGuild(context, joinCode)) {
                                        is GuildActionResult.Success -> {
                                            joinCode = ""
                                            statusText = null
                                            pendingGuildIds = GuildRepository.getPendingGuildIds(context)
                                            if (res.data.guildId in pendingGuildIds) {
                                                Toast.makeText(context, context.getString(R.string.guild_queued_offline), Toast.LENGTH_SHORT).show()
                                            }
                                            selectedGuild = res.data
                                        }
                                        is GuildActionResult.QueuedOffline -> {
                                            joinCode = ""
                                            statusText = null
                                            pendingGuildIds = GuildRepository.getPendingGuildIds(context)
                                            Toast.makeText(context, context.getString(R.string.guild_queued_offline), Toast.LENGTH_SHORT).show()
                                            selectedGuild = res.data
                                        }
                                        is GuildActionResult.Error -> {
                                            statusText = when (res.code) {
                                                "GUILD_FULL" -> context.getString(R.string.guild_full_error)
                                                "INVALID_CODE" -> context.getString(R.string.guild_invalid_code)
                                                else -> res.message
                                            }
                                        }
                                    }
                                }
                            }) { Text(stringResource(R.string.guild_join_cta)) }
                        }
                        statusText?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                // Create guild button (G3b)
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.guild_create_cta))
                }

                // My guilds list (G3a)
                Text(
                    text = stringResource(R.string.guild_my_guilds_header, guilds.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                if (guilds.isEmpty()) {
                    Text(
                        text = stringResource(R.string.guild_empty_state),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                } else {
                    guilds.forEach { guild ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedGuild = guild },
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            colors = CardDefaults.cardColors(containerColor = palette.surface1)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(guild.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${guild.examTarget} · Class ${guild.classLevel} · ${guild.inviteCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (guild.guildId in pendingGuildIds) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.guild_pending_chip),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                    if (guild.ownerUid == myUid) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.guild_owner_chip),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showCreateDialog) {
        CreateGuildDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, exam, classLevel, goalMinutes ->
                showCreateDialog = false
                scope.launch {
                    when (val res = GuildRepository.createGuild(context, name, exam, classLevel, goalMinutes)) {
                        is GuildActionResult.Success -> {
                            createdCodeGuild = res.data
                            pendingGuildIds = GuildRepository.getPendingGuildIds(context)
                            if (res.data.guildId in pendingGuildIds) {
                                Toast.makeText(context, context.getString(R.string.guild_queued_offline), Toast.LENGTH_SHORT).show()
                            }
                        }
                        is GuildActionResult.QueuedOffline -> {
                            createdCodeGuild = res.data
                            pendingGuildIds = GuildRepository.getPendingGuildIds(context)
                            Toast.makeText(context, context.getString(R.string.guild_queued_offline), Toast.LENGTH_SHORT).show()
                        }
                        is GuildActionResult.Error -> {
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        )
    }

    createdCodeGuild?.let { guild ->
        AlertDialog(
            onDismissRequest = { createdCodeGuild = null },
            title = { Text(guild.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.guild_invite_code_label, guild.inviteCode))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            copyToClipboard(context, guild.inviteCode)
                            Toast.makeText(context, context.getString(R.string.guild_copied), Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.guild_copy)) }
                        Button(onClick = {
                            runCatching {
                                context.startActivity(GuildLogic.buildShareInviteIntent(guild.name, guild.inviteCode))
                            }
                        }) { Text(stringResource(R.string.guild_share)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val g = guild
                    createdCodeGuild = null
                    selectedGuild = g
                }) { Text(stringResource(R.string.guild_open)) }
            }
        )
    }
}

@Composable
private fun CreateGuildDialog(
    onDismiss: () -> Unit,
    onCreate: (String, GuildExamTarget, String, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var exam by remember { mutableStateOf(GuildExamTarget.JEE) }
    var classLevel by remember { mutableStateOf(GuildLogic.CLASS_LEVELS[0]) }
    var goalHours by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.guild_create_cta)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(GuildLogic.MAX_NAME_LEN) },
                    label = { Text(stringResource(R.string.guild_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuildExamTarget.entries.forEach { target ->
                        FilterChip(
                            selected = exam == target,
                            onClick = { exam = target },
                            label = { Text(target.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuildLogic.CLASS_LEVELS.forEach { level ->
                        FilterChip(
                            selected = classLevel == level,
                            onClick = { classLevel = level },
                            label = { Text(level) }
                        )
                    }
                }
                OutlinedTextField(
                    value = goalHours,
                    onValueChange = { s -> goalHours = s.filter { it.isDigit() || it == '.' }.take(5) },
                    label = { Text(stringResource(R.string.guild_goal_hours_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val mins = ((goalHours.toDoubleOrNull() ?: 0.0) * 60.0).toInt().coerceAtLeast(0)
                    onCreate(name.trim(), exam, classLevel, mins)
                }
            ) { Text(stringResource(R.string.guild_create_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun GuildDetailContent(
    guild: GuildEntity,
    myUid: String,
    onBack: () -> Unit,
    onGuildUpdated: (GuildEntity) -> Unit,
    onGuildRemoved: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val scope = rememberCoroutineScope()
    val motionScale = rememberMotionDurationScale()
    val isOwner = guild.ownerUid == myUid

    val members by remember(context, guild.guildId) { GuildRepository.observeMembers(context, guild.guildId) }
        .collectAsState(initial = emptyList())
    var profilesByUid by remember(guild.guildId) { mutableStateOf<Map<String, PublicProfileEntity>>(emptyMap()) }
    var baselines by remember(guild.guildId) { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var kickTargetUid by remember { mutableStateOf<String?>(null) }
    var pendingKickUids by remember(guild.guildId) { mutableStateOf<Set<String>>(emptySet()) }
    var pendingUpdate by remember(guild.guildId) { mutableStateOf(false) }
    var showDissolveDialog by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var goalInput by remember { mutableStateOf("") }

    suspend fun loadDetail(forceRefresh: Boolean = false) {
        if (forceRefresh) {
            val rec = GuildRepository.reconcileMyGuilds(context)
            rec.kickedGuildNames.forEach { gName ->
                Toast.makeText(context, context.getString(R.string.guild_removed_toast, gName), Toast.LENGTH_SHORT).show()
            }
            rec.dissolvedGuildNames.forEach { gName ->
                Toast.makeText(context, context.getString(R.string.guild_dissolved_toast, gName), Toast.LENGTH_SHORT).show()
            }
            if (guild.guildId in rec.kickedGuildIds || guild.guildId in rec.dissolvedGuildIds) {
                onGuildRemoved()
                return
            }
        }
        val currentMembers = if (members.isNotEmpty()) members else GuildRepository.listMembers(context, guild.guildId)
        val loadedProfiles = GuildRepository.refreshGuildProfiles(context, currentMembers.map { it.uid })
        val loadedBaselines = GuildRepository.getOrInitWeeklyBaselines(
            context = context,
            guildId = guild.guildId,
            memberProfiles = loadedProfiles,
            forceRefresh = forceRefresh
        )
        profilesByUid = loadedProfiles
        baselines = loadedBaselines
    }

    LaunchedEffect(guild.guildId, members.map { it.uid }) { loadDetail() }

    val leaderboard = remember(guild, members, profilesByUid, baselines, myUid) {
        GuildLogic.computeLeaderboard(guild, members, profilesByUid, baselines, myUid)
    }
    val goalProgress = remember(profilesByUid, baselines, guild.weeklyGoalMinutes) {
        PodLiveness.computeWeeklyGoalProgress(
            memberFocusMinutesByUid = profilesByUid.mapValues { it.value.focusMinutes },
            baselineMinutesByUid = baselines,
            goalMinutes = guild.weeklyGoalMinutes
        )
    }
    val animatedProgress by animateFloatAsState(
        targetValue = goalProgress?.fraction ?: 0f,
        animationSpec = if (motionScale <= 0f) {
            tween(durationMillis = 0)
        } else {
            tween(durationMillis = LockedInMotion.duration(LockedInMotion.PROGRESS_BAR_FILL_MS, motionScale))
        },
        label = "guild_goal_fill"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.guild_back)) }
            TextButton(onClick = { scope.launch { loadDetail(forceRefresh = true) } }) {
                Text(stringResource(R.string.guild_refresh))
            }
        }

        // Header (G3d)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = guild.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "${members.size}/${GuildLogic.MAX_MEMBERS} · ${guild.examTarget} · Class ${guild.classLevel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            if (isOwner) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.guild_owner_chip),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Invite code row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.guild_invite_code_label, guild.inviteCode),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = {
                copyToClipboard(context, guild.inviteCode)
                Toast.makeText(context, context.getString(R.string.guild_copied), Toast.LENGTH_SHORT).show()
            }) { Text(stringResource(R.string.guild_copy)) }
            Button(onClick = {
                runCatching {
                    context.startActivity(GuildLogic.buildShareInviteIntent(guild.name, guild.inviteCode))
                }
            }) { Text(stringResource(R.string.guild_share)) }
        }

        // Weekly goal progress bar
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
                    color = palette.textSecondary
                )
            }
        }

        // Leaderboard (G3d + G3e)
        Text(
            text = stringResource(R.string.guild_leaderboard_header),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.textSecondary
        )
        leaderboard.forEachIndexed { idx, row ->
            val status = PodLiveness.lastActiveStatus(profilesByUid[row.uid])
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = palette.surface1)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "#${idx + 1} ${row.displayName}${if (row.isMe) " (You)" else ""}",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "+${row.deltaMinutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            if (status != null) {
                                val chipColor = when (status.tier) {
                                    LastActiveTier.TODAY -> LockedInColors.EmeraldFocus
                                    LastActiveTier.YESTERDAY -> LockedInColors.AmberStreak
                                    LastActiveTier.STALE -> palette.textSecondary
                                }
                                Text(
                                    text = status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chipColor
                                )
                            }
                            if (row.uid in pendingKickUids) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.guild_pending_chip),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                    Row {
                        if (status?.tier == LastActiveTier.STALE && !row.isMe) {
                            TextButton(onClick = {
                                runCatching {
                                    context.startActivity(
                                        PodLiveness.buildStaleNudgeIntent(row.displayName, status.daysAgo)
                                    )
                                }
                            }) { Text(stringResource(R.string.pod_nudge)) }
                        }
                        if (isOwner && !row.isOwner) {
                            TextButton(onClick = { kickTargetUid = row.uid }) {
                                Text(stringResource(R.string.guild_kick))
                            }
                        }
                    }
                }
            }
        }

        // Owner / Member actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isOwner) {
                OutlinedButton(
                    onClick = {
                        goalInput = if (guild.weeklyGoalMinutes > 0) PodLiveness.formatHours(guild.weeklyGoalMinutes) else ""
                        showGoalDialog = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.guild_edit_goal))
                    if (pendingUpdate) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.guild_pending_chip),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showDissolveDialog = true },
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.guild_dissolve)) }
            } else {
                OutlinedButton(
                    onClick = { showLeaveDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.guild_leave)) }
            }
        }
    }

    kickTargetUid?.let { target ->
        AlertDialog(
            onDismissRequest = { kickTargetUid = null },
            title = { Text(stringResource(R.string.guild_kick_confirm_title)) },
            confirmButton = {
                Button(onClick = {
                    kickTargetUid = null
                    scope.launch {
                        when (val res = GuildRepository.kickMember(context, guild.guildId, target)) {
                            is GuildActionResult.Success -> {
                                pendingKickUids = pendingKickUids - target
                                loadDetail()
                            }
                            is GuildActionResult.QueuedOffline -> {
                                pendingKickUids = pendingKickUids + target
                                Toast.makeText(context, context.getString(R.string.guild_queued_offline), Toast.LENGTH_SHORT).show()
                                loadDetail()
                            }
                            is GuildActionResult.Error -> {
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }) { Text(stringResource(R.string.guild_kick)) }
            },
            dismissButton = {
                TextButton(onClick = { kickTargetUid = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showDissolveDialog) {
        AlertDialog(
            onDismissRequest = { showDissolveDialog = false },
            title = { Text(stringResource(R.string.guild_dissolve_confirm_title)) },
            confirmButton = {
                Button(onClick = {
                    showDissolveDialog = false
                    scope.launch {
                        when (val res = GuildRepository.dissolveGuild(context, guild.guildId)) {
                            is GuildActionResult.Success -> onGuildRemoved()
                            is GuildActionResult.QueuedOffline -> {
                                Toast.makeText(context, context.getString(R.string.guild_queued_offline), Toast.LENGTH_SHORT).show()
                                onGuildRemoved()
                            }
                            is GuildActionResult.Error -> {
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }) { Text(stringResource(R.string.guild_dissolve)) }
            },
            dismissButton = {
                TextButton(onClick = { showDissolveDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text(stringResource(R.string.guild_leave_confirm_title)) },
            confirmButton = {
                Button(onClick = {
                    showLeaveDialog = false
                    scope.launch {
                        when (val res = GuildRepository.leaveGuild(context, guild.guildId)) {
                            is GuildActionResult.Success -> onGuildRemoved()
                            is GuildActionResult.QueuedOffline -> {
                                Toast.makeText(context, context.getString(R.string.guild_queued_offline), Toast.LENGTH_SHORT).show()
                                onGuildRemoved()
                            }
                            is GuildActionResult.Error -> {
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }) { Text(stringResource(R.string.guild_leave)) }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text(stringResource(R.string.guild_edit_goal)) },
            text = {
                OutlinedTextField(
                    value = goalInput,
                    onValueChange = { s -> goalInput = s.filter { it.isDigit() || it == '.' }.take(5) },
                    label = { Text(stringResource(R.string.guild_goal_hours_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val mins = ((goalInput.toDoubleOrNull() ?: 0.0) * 60.0).toInt().coerceAtLeast(0)
                    showGoalDialog = false
                    scope.launch {
                        when (val res = GuildRepository.updateGuild(context, guild.guildId, weeklyGoalMinutes = mins)) {
                            is GuildActionResult.Success -> {
                                pendingUpdate = false
                                onGuildUpdated(res.data)
                            }
                            is GuildActionResult.QueuedOffline -> {
                                pendingUpdate = true
                                Toast.makeText(context, context.getString(R.string.guild_queued_offline), Toast.LENGTH_SHORT).show()
                                onGuildUpdated(res.data)
                            }
                            is GuildActionResult.Error -> {
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("guild_code", text))
}
