package app.omkar.lockedin.nativeui.ui.navigation
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.PremiumCoinGlyph
import app.omkar.lockedin.nativeui.ui.theme.tabular

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.audio.EqualizerPulse
import app.omkar.lockedin.nativeui.ui.rooms.NotesTabSettingsTrigger
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary

@Composable
fun LockedInTopBar(
    initials: String,
    streakDays: Int,
    coinsLabel: String = "0",
    onAvatarClick: () -> Unit,
    onCoinsClick: () -> Unit = {},
    onLeaderboardClick: () -> Unit = {},
    onAccountBackupClick: () -> Unit = {},
    onSettingsClick: () -> Unit,
    isSoundscapePlaying: Boolean = false,
    onSoundscapesClick: () -> Unit = {},
    isNotesTabActive: Boolean = false,
    onNotebookSettingsClick: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Surface(
        color = palette.bg.copy(alpha = 0.94f),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = Dimens.space4, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Anchor: Circular Student Avatar + Profile Badge
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(onClick = onAvatarClick),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(palette.primary, palette.primaryBright)
                            )
                        )
                        .border(1.5.dp, palette.border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials.ifBlank { "ST" }.take(2).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(EmeraldFocus)
                        .border(1.5.dp, palette.bg, CircleShape)
                )
            }

            // R1 search entry sits left of the wordmark so the right anchor keeps 3 icons.
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(LocalLockedInPalette.current.surface)
                    .border(1.dp, SlateBorder, CircleShape)
                    .clickable(onClick = onSearchClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.today_search),
                    tint = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Center Anchor: LOCKED-IN wordmark + live Streak & Coins pills
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "LOCKED-IN",
                    style = MaterialTheme.typography.titleMedium.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AmberDim.copy(alpha = 0.35f))
                        .border(1.dp, AmberStreak.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = Dimens.space2, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = stringResource(R.string.cd_streak),
                        tint = AmberStreak,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    app.omkar.lockedin.nativeui.ui.theme.AnimatedCounter(
                        value = streakDays,
                        style = MaterialTheme.typography.labelMedium.tabular().copy(fontWeight = FontWeight.Bold),
                        color = AmberStreak
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.elevated)
                        .border(1.dp, AmberStreak.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .clickable(onClick = onCoinsClick)
                        .padding(horizontal = Dimens.space2, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PremiumCoinGlyph(
                        size = 13.dp,
                        tint = AmberStreak
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = coinsLabel,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Right Anchor: Overflow menu (Leaderboard, Soundscapes, Settings) — fits cleanly at 320dp (H-U1)
            var showOverflow by remember { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { showOverflow = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(LocalLockedInPalette.current.surface)
                        .border(1.dp, SlateBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More actions",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showOverflow,
                    onDismissRequest = { showOverflow = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cd_leaderboard)) },
                        leadingIcon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberStreak) },
                        onClick = {
                            showOverflow = false
                            onLeaderboardClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cd_soundscapes)) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Headphones,
                                contentDescription = null, // decorative
                                tint = if (isSoundscapePlaying) EmeraldFocus else app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                            )
                        },
                        onClick = {
                            showOverflow = false
                            onSoundscapesClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isNotesTabActive) "Notebook Settings" else "Settings") },
                        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null, tint = TextPrimary) },
                        onClick = {
                            showOverflow = false
                            if (isNotesTabActive) onNotebookSettingsClick() else onSettingsClick()
                        }
                    )
                }
            }
        }
    }
}
