package app.omkar.lockedin.nativeui.ui.profile

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.data.db.FriendEntity
import app.omkar.lockedin.data.db.FriendRequestEntity
import app.omkar.lockedin.data.db.PublicProfileEntity
import app.omkar.lockedin.nativeui.data.CompareTile
import app.omkar.lockedin.nativeui.data.FriendLeaderboardEntry
import app.omkar.lockedin.nativeui.data.FriendActionResult
import app.omkar.lockedin.nativeui.data.FriendsLogic
import app.omkar.lockedin.nativeui.data.FriendsRepository
import app.omkar.lockedin.nativeui.data.ReferralRepository
import app.omkar.lockedin.nativeui.data.WeeklyChallengeWindow
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FriendsSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var inviteInput by remember { mutableStateOf("") }
    var friends by remember { mutableStateOf<List<FriendEntity>>(emptyList()) }
    var incoming by remember { mutableStateOf<List<FriendRequestEntity>>(emptyList()) }
    var profilesByUid by remember { mutableStateOf<Map<String, PublicProfileEntity>>(emptyMap()) }
    var pendingCount by remember { mutableStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var compareTarget by remember { mutableStateOf<FriendEntity?>(null) }
    var compareProfile by remember { mutableStateOf<PublicProfileEntity?>(null) }
    var challengeWindow by remember { mutableStateOf<WeeklyChallengeWindow?>(FriendsRepository.readWeeklyChallengeWindow(context)) }
    var challengeBaselines by remember { mutableStateOf<Map<String, Int>>(FriendsRepository.readWeeklyBaselines(context)) }
    val myInviteCode = remember { ReferralRepository.getMyInviteCode(context) }

    fun reloadLocal() {
        scope.launch {
            FriendsRepository.readMasteredChaptersCount(context)
            val loadedFriends = FriendsRepository.listFriends(context)
            friends = loadedFriends
            incoming = FriendsRepository.listIncomingRequests(context)
            profilesByUid = FriendsRepository.getPublicProfilesMap(
                context,
                loadedFriends.map { it.friendUid }
            )
            pendingCount = FriendsRepository.getPendingCount(context)
        }
    }

    LaunchedEffect(Unit) {
        reloadLocal()
        FriendsRepository.refreshAll(context)
        reloadLocal()
    }

    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.space5, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.friends_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                TextButton(
                    enabled = !isRefreshing,
                    onClick = {
                        isRefreshing = true
                        scope.launch {
                            FriendsRepository.refreshAll(context)
                            reloadLocal()
                            isRefreshing = false
                        }
                    }
                ) {
                    Text(if (isRefreshing) stringResource(R.string.friends_refreshing) else stringResource(R.string.friends_refresh))
                }
            }

            // Add friend card (invite code or UID)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = palette.surface1)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.friends_add_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    OutlinedTextField(
                        value = inviteInput,
                        onValueChange = { inviteInput = it.trim() },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.friends_invite_input_label)) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotEmpty()) inviteInput = pasted
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.friends_paste))
                        }
                        Button(
                            enabled = inviteInput.isNotBlank(),
                            onClick = {
                                val target = inviteInput
                                scope.launch {
                                    val res = FriendsRepository.sendFriendRequest(context, target)
                                    res.onSuccess { msg ->
                                        inviteInput = ""
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        reloadLocal()
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                        ) {
                            Text(stringResource(R.string.friends_send_request))
                        }
                    }
                    if (pendingCount > 0) {
                        PendingChip(label = stringResource(R.string.friends_pending_chip, pendingCount))
                    }
                }
            }

            // Incoming requests banner
            if (incoming.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    colors = CardDefaults.cardColors(containerColor = palette.surface1)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.friends_incoming_banner, incoming.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        incoming.forEach { req ->
                            val isQueued = FriendsRepository.hasPendingOp(context, FriendsLogic.OP_ACCEPT_REQUEST, req.fromUid) ||
                                FriendsRepository.hasPendingOp(context, FriendsLogic.OP_DECLINE_REQUEST, req.fromUid)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.displayName, color = palette.textPrimary, fontWeight = FontWeight.Medium)
                                    if (isQueued) PendingChip(stringResource(R.string.friends_pending_single))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = {
                                        scope.launch {
                                            when (val res = FriendsRepository.declineRequest(context, req.fromUid)) {
                                                is FriendActionResult.Completed -> Unit
                                                is FriendActionResult.QueuedOffline -> {
                                                    Toast.makeText(context, context.getString(R.string.friends_queued_offline), Toast.LENGTH_SHORT).show()
                                                }
                                                is FriendActionResult.Failed -> {
                                                    val msg = if (res.code == "PERMISSION_DENIED" || FriendsRepository.isPermissionOrAuthError(res.cause)) {
                                                        context.getString(R.string.friends_permission_denied)
                                                    } else {
                                                        context.getString(R.string.friends_decline_failed)
                                                    }
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            reloadLocal()
                                        }
                                    }) { Text(stringResource(R.string.friends_decline)) }
                                    Button(onClick = {
                                        scope.launch {
                                            when (val res = FriendsRepository.acceptRequest(context, req)) {
                                                is FriendActionResult.Completed -> Unit
                                                is FriendActionResult.QueuedOffline -> {
                                                    Toast.makeText(context, context.getString(R.string.friends_queued_offline), Toast.LENGTH_SHORT).show()
                                                }
                                                is FriendActionResult.Failed -> {
                                                    val msg = if (res.code == "PERMISSION_DENIED" || FriendsRepository.isPermissionOrAuthError(res.cause)) {
                                                        context.getString(R.string.friends_permission_denied)
                                                    } else {
                                                        context.getString(R.string.friends_accept_failed)
                                                    }
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            reloadLocal()
                                        }
                                    }) { Text(stringResource(R.string.friends_accept)) }
                                }
                            }
                        }
                    }
                }
            }

            // Mutual friends list
            Text(
                text = stringResource(R.string.friends_list_header, friends.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textSecondary
            )
            if (friends.isEmpty()) {
                Text(
                    text = stringResource(R.string.friends_empty_state),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                friends.forEach { friend ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                compareTarget = friend
                                scope.launch {
                                    compareProfile = FriendsRepository.getPublicProfile(context, friend.friendUid)
                                }
                            },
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
                            val isRemoveQueued = FriendsRepository.hasPendingOp(context, FriendsLogic.OP_REMOVE_FRIEND, friend.friendUid)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(friend.displayName, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${friend.streak}d streak · ${friend.focusMinutes}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                if (isRemoveQueued) PendingChip(stringResource(R.string.friends_pending_single))
                            }
                            TextButton(onClick = {
                                runCatching {
                                    context.startActivity(FriendsLogic.buildWhatsAppNudgeIntent(friend.displayName, myInviteCode))
                                }
                            }) {
                                Text(stringResource(R.string.friends_nudge))
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    when (val res = FriendsRepository.removeFriend(context, friend.friendUid)) {
                                        is FriendActionResult.Completed -> Unit
                                        is FriendActionResult.QueuedOffline -> {
                                            Toast.makeText(context, context.getString(R.string.friends_queued_offline), Toast.LENGTH_SHORT).show()
                                        }
                                        is FriendActionResult.Failed -> {
                                            val msg = if (res.code == "PERMISSION_DENIED" || FriendsRepository.isPermissionOrAuthError(res.cause)) {
                                                context.getString(R.string.friends_permission_denied)
                                            } else {
                                                context.getString(R.string.friends_remove_failed)
                                            }
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    reloadLocal()
                                }
                            }) {
                                Text(stringResource(R.string.friends_remove))
                            }
                        }
                    }
                }
            }
            // Weekly challenge mini-leaderboard (client-computed from public_profiles)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = palette.surface1)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.friends_challenge_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        TextButton(onClick = {
                            scope.launch {
                                challengeWindow = FriendsRepository.startWeeklyChallenge(context)
                                challengeBaselines = FriendsRepository.readWeeklyBaselines(context)
                                profilesByUid = FriendsRepository.getPublicProfilesMap(
                                    context,
                                    friends.map { it.friendUid }
                                )
                            }
                        }) {
                            Text(stringResource(R.string.friends_challenge_start))
                        }
                    }
                    if (friends.isEmpty()) {
                        Text(
                            text = stringResource(R.string.friends_empty_state),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    } else if (challengeWindow != null) {
                        val me = remember(friends, profilesByUid) { FriendsRepository.buildMyPublicProfile(context) }
                        val rows: List<FriendLeaderboardEntry> = FriendsLogic.computeLeaderboardEntries(
                            myProfile = me,
                            mutualFriends = friends,
                            profilesByUid = profilesByUid,
                            baselineMinutesByUid = challengeBaselines
                        )
                        rows.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${if (row.isMe) stringResource(R.string.friends_compare_you) else row.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (row.isMe) FontWeight.Bold else FontWeight.Normal,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "+${row.deltaMinutes}m",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    compareTarget?.let { target ->
        val me = remember(target.friendUid) { FriendsRepository.buildMyPublicProfile(context) }
        CompareFriendDialog(
            friendName = target.displayName,
            me = me,
            friendProfile = compareProfile,
            onDismiss = {
                compareTarget = null
                compareProfile = null
            }
        )
    }
}

@Composable
private fun CompareFriendDialog(
    friendName: String,
    me: PublicProfileEntity,
    friendProfile: PublicProfileEntity?,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.friends_compare_title, friendName)) },
        text = {
            if (friendProfile == null) {
                Text(
                    text = stringResource(R.string.friends_compare_missing),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                val tiles: List<CompareTile> = FriendsLogic.computeCompareTiles(me, friendProfile)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tiles.forEach { tile ->
                        val deltaColor = when {
                            tile.deltaSign > 0 -> palette.primary
                            tile.deltaSign < 0 -> MaterialTheme.colorScheme.error
                            else -> palette.textSecondary
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tile.label, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary, modifier = Modifier.weight(1.2f))
                            Text(tile.mine, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, modifier = Modifier.weight(0.8f))
                            Text(tile.theirs, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, modifier = Modifier.weight(0.8f))
                            Text(tile.deltaText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = deltaColor)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.friends_close))
            }
        }
    )
}

@Composable
internal fun PendingChip(label: String) {
    val palette = LocalLockedInPalette.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = palette.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(palette.primary.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}
