package app.omkar.lockedin.nativeui.ui.leaderboard
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.LockedInEmptyState
import app.omkar.lockedin.nativeui.ui.theme.LockedInSkeletonList
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.LeaderboardEntry
import app.omkar.lockedin.nativeui.data.LeaderboardPeriod
import app.omkar.lockedin.nativeui.data.LeaderboardRepository
import app.omkar.lockedin.nativeui.data.LeaderboardSnapshot
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.PremiumRankBadge
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.tabular
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardSheet(
    repository: LeaderboardRepository,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val scope = rememberCoroutineScope()
    var period by remember { mutableStateOf(LeaderboardPeriod.DAILY) }
    var snapshot by remember { mutableStateOf(LeaderboardSnapshot(period = LeaderboardPeriod.DAILY)) }
    var isLoading by remember { mutableStateOf(true) }

    fun reload(target: LeaderboardPeriod) {
        scope.launch {
            isLoading = true
            snapshot = repository.syncAndFetch(target)
            isLoading = false
        }
    }

    LaunchedEffect(period) {
        reload(period)
    }

    GlassModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.space5, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberStreak) // decorative
                    Column {
                        Text(stringResource(R.string.lb_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (snapshot.isOffline) "Local rank • syncs when online" else "Verified deep-focus minutes & 1.5x Phone-Down bonus",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                IconButton(onClick = { reload(period) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh leaderboard", tint = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright)
                }
            }

            // Daily / Weekly Segmented Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(SlateElevated)
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                    .padding(Dimens.space1),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LeaderboardPeriod.entries.forEach { tab ->
                    val selected = tab == period
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (selected) LocalLockedInPalette.current.primary else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { period = tab }
                            .padding(vertical = Dimens.space2),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) TextPrimary else TextSecondary
                        )
                    }
                }
            }

            // Personal Rank Card
            val self = snapshot.selfEntry
            if (self != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(Brush.linearGradient(listOf(app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim.copy(alpha = 0.45f), EmeraldDim.copy(alpha = 0.25f))))
                        .border(1.dp, app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusMd))
                        .padding(horizontal = 14.dp, vertical = Dimens.space3),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${period.label.uppercase()} PERSONAL RANK",
                            style = MaterialTheme.typography.labelSmall,
                            color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Rank ${snapshot.selfRank} of ${snapshot.entries.size.coerceAtLeast(snapshot.selfRank)} • ${self.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space3), verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.lb_pts, self.points), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AmberStreak)
                            Text(
                                text = "${self.minutes}m focus · ${self.phoneDownMinutes} bonus",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldFocus
                            )
                        }
                    }
                }
            }

            if (isLoading && snapshot.entries.isEmpty()) {
                LockedInSkeletonList(count = 5, modifier = Modifier.fillMaxWidth())
            } else if (snapshot.entries.isEmpty()) {
                LockedInEmptyState(
                    icon = Icons.Rounded.EmojiEvents,
                    message = "No rankings yet. Finish a focus session to appear on the board.",
                    actionLabel = "Refresh",
                    onAction = { reload(period) }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    itemsIndexed(snapshot.entries, key = { _, item -> item.uid }) { index, item ->
                        val ecoState by EconomyAndPetStore.state.collectAsState()
                        LeaderboardRow(
                            rank = index + 1,
                            entry = item,
                            showMaxTierBadge = item.isSelf && ecoState.hasMaxTierBadge
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.padding(bottom = Dimens.space3))
        }
    }
}

@Composable
private fun LeaderboardRow(rank: Int, entry: LeaderboardEntry, showMaxTierBadge: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(if (entry.isSelf) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim.copy(alpha = 0.35f) else SlateElevated)
            .border(
                1.dp,
                if (entry.isSelf) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.55f) else SlateBorder,
                RoundedCornerShape(Dimens.radiusSm)
            )
            .padding(horizontal = Dimens.space3, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PremiumRankBadge(rank = rank)
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (entry.isSelf) LocalLockedInPalette.current.primary else SlateBorder),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = entry.initials.take(2).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (entry.isSelf) "${entry.displayName} (You)" else entry.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showMaxTierBadge) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(AmberDim.copy(alpha = 0.45f))
                            .border(1.dp, AmberStreak, RoundedCornerShape(50))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null, // decorative
                            tint = AmberStreak,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "Lv.30+",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = AmberStreak,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${entry.minutes}m • ${entry.subjectGoal}",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (entry.phoneDownMinutes > 0) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EmeraldDim.copy(alpha = 0.45f))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.PhonelinkLock, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(10.dp)) // decorative
                        Text(
                            text = stringResource(R.string.lb_phone_down_bonus, entry.phoneDownMinutes),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = EmeraldFocus,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(AmberDim.copy(alpha = 0.35f))
                .padding(horizontal = 10.dp, vertical = Dimens.space1)
        ) {
            Text(
                text = "${entry.points} pts",
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = AmberStreak
            )
        }
    }
}
