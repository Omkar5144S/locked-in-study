package app.omkar.lockedin.nativeui.ui.placeholders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.IndigoBright
import app.omkar.lockedin.nativeui.ui.theme.IndigoDim
import app.omkar.lockedin.nativeui.ui.theme.IndigoPrimary
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.SlateSurface
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary

@Composable
fun UsagePlaceholderScreen(
    onOpenAppPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    PlaceholderScaffold(
        icon = Icons.Rounded.BarChart,
        title = "App Blocker & Screen Time",
        subtitle = "Native per-app screen time insights and distraction blocker rules are rolling out in Milestone 2.",
        actionLabel = "Pick Allowed Study Apps",
        actionIcon = Icons.Rounded.Apps,
        onActionClick = onOpenAppPicker,
        modifier = modifier
    )
}

@Composable
fun RoomsPlaceholderScreen(
    onOpenLegacyWebRooms: () -> Unit,
    modifier: Modifier = Modifier
) {
    PlaceholderScaffold(
        icon = Icons.Rounded.Groups,
        title = "Study Rooms",
        subtitle = "Native co-study rooms with live WebRTC & presence sync are coming in Milestone 3. Need a room right now?",
        actionLabel = "Open in Web Fallback",
        actionIcon = Icons.Rounded.Language,
        onActionClick = onOpenLegacyWebRooms,
        modifier = modifier
    )
}

@Composable
fun CalendarPlaceholderScreen(
    modifier: Modifier = Modifier
) {
    PlaceholderScaffold(
        icon = Icons.Rounded.CalendarMonth,
        title = "Heatmap & Schedule",
        subtitle = "Native 365-day study heatmap and daily exam schedule planner are coming in Milestone 4.",
        actionLabel = null,
        actionIcon = null,
        onActionClick = null,
        modifier = modifier
    )
}

@Composable
private fun PlaceholderScaffold(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String?,
    actionIcon: ImageVector?,
    onActionClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(IndigoDim.copy(alpha = 0.45f))
                .border(1.dp, IndigoPrimary.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = IndigoBright,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && actionIcon != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onActionClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = IndigoPrimary,
                    contentColor = TextPrimary
                )
            ) {
                Icon(actionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NativeSettingsSheet(
    appVersion: String,
    useLegacyWebView: Boolean,
    updateStatus: String,
    updateProgress: Int?,
    availableApkUrl: String?,
    availableVersionLabel: String?,
    onToggleLegacyWebView: (Boolean) -> Unit,
    onOpenLegacyWebViewNow: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallAvailableUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            // Legacy Web View (Fallback) Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateElevated)
                    .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Legacy Web View (Fallback)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Launch classic WebView UI instead of native Compose",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = useLegacyWebView,
                    onCheckedChange = onToggleLegacyWebView,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBg,
                        checkedTrackColor = IndigoPrimary,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = SlateSurface
                    )
                )
            }

            OutlinedButton(
                onClick = onOpenLegacyWebViewNow,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Legacy Web View Now")
            }

            OutlinedButton(
                onClick = onOpenSetupGuide,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Focus Guard Permissions Guide")
            }

            HorizontalDivider(color = SlateBorder)

            // In-App GitHub Release Updater
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateElevated)
                    .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "App Updates (v$appVersion)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = IndigoBright,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (updateStatus.isNotBlank()) {
                    Text(
                        text = updateStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                if (updateProgress != null) {
                    LinearProgressIndicator(
                        progress = { (updateProgress.coerceIn(0, 100)) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = EmeraldFocus,
                        trackColor = SlateSurface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onCheckUpdates,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                    ) {
                        Text("Check Updates")
                    }
                    if (!availableApkUrl.isNullOrBlank()) {
                        Button(
                            onClick = onInstallAvailableUpdate,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus)
                        ) {
                            Text("Install ${availableVersionLabel ?: "APK"}", color = ObsidianBg)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
