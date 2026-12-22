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
import app.omkar.lockedin.nativeui.data.FriendsLogic
import app.omkar.lockedin.nativeui.data.FriendsRepository
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.launch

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
    var pendingCount by remember { mutableStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }

    fun reloadLocal() {
        scope.launch {
            friends = FriendsRepository.listFriends(context)
            incoming = FriendsRepository.listIncomingRequests(context)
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
                            val isQueued = FriendsRepository.hasPendingOp(context, FriendsLogic.OP_ACCEPT_REQUEST, req.fromUid)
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
                                            FriendsRepository.declineRequest(context, req.fromUid)
                                            reloadLocal()
                                        }
                                    }) { Text(stringResource(R.string.friends_decline)) }
                                    Button(onClick = {
                                        scope.launch {
                                            FriendsRepository.acceptRequest(context, req)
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
                        modifier = Modifier.fillMaxWidth(),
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
                                Text(friend.displayName, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${friend.streak}d streak · ${friend.focusMinutes}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    FriendsRepository.removeFriend(context, friend.friendUid)
                                    reloadLocal()
                                }
                            }) {
                                Text(stringResource(R.string.friends_remove))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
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
