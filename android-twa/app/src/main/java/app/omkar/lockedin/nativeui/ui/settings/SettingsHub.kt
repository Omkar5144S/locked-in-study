package app.omkar.lockedin.nativeui.ui.settings

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.BuildConfig
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.LockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.tactileSheetEntrance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHub(
    onOpenAccount: () -> Unit,
    onOpenStudy: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenData: () -> Unit,
    onOpenAbout: () -> Unit,
    onDismiss: () -> Unit = {},
) {
    val palette = LocalLockedInPalette.current
    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileSheetEntrance()
                .verticalScroll(rememberScrollState())
                .padding(start = Dimens.space5, end = Dimens.space5, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.padding(bottom = Dimens.space4)
            )

            SettingsCard(stringResource(R.string.card_account), AccountSummary(), Icons.Rounded.Person, onOpenAccount, palette)
            SettingsCard(stringResource(R.string.card_study), StudySummary(), Icons.Rounded.Book, onOpenStudy, palette)
            SettingsCard(stringResource(R.string.card_focus), FocusSummary(), Icons.Rounded.Timer, onOpenFocus, palette)
            SettingsCard(stringResource(R.string.card_appearance), AppearanceSummary(), Icons.Rounded.Palette, onOpenAppearance, palette)
            SettingsCard(stringResource(R.string.card_notifications), NotificationsSummary(), Icons.Rounded.Notifications, onOpenNotifications, palette)
            SettingsCard(stringResource(R.string.card_data), DataSummary(), Icons.Rounded.Info, onOpenData, palette)
            SettingsCard(stringResource(R.string.card_about), AboutSummary(), Icons.Rounded.Info, onOpenAbout, palette)
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    summary: String,
    icon: ImageVector,
    onClick: () -> Unit,
    palette: LockedInPalette
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(Dimens.radiusMd),
        colors = CardDefaults.cardColors(
            containerColor = palette.surface1,
            contentColor = palette.textPrimary
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 2
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 2
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.primaryBright,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun AccountSummary(): String {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("lockedin_auth_onboarding_v1", Context.MODE_PRIVATE)
    }
    val isGuest = prefs.getBoolean("is_guest", true)
    return if (isGuest) {
        stringResource(R.string.summary_guest)
    } else {
        stringResource(R.string.summary_account, prefs.getString("signed_in_email", "—") ?: "—")
    }
}

@Composable
private fun StudySummary(): String {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("academic_streams_prefs", Context.MODE_PRIVATE)
    }
    return stringResource(R.string.summary_study, AcademicStreams.getAllStreams(prefs).size)
}

@Composable
private fun FocusSummary(): String {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("focus_prefs", Context.MODE_PRIVATE)
    }
    return stringResource(R.string.summary_focus, prefs.getInt("default_pomodoro_mins", 25))
}

@Composable
private fun AppearanceSummary(): String {
    val state = EconomyAndPetStore.state.value
    return stringResource(R.string.summary_theme, state.activeTheme.displayName, state.petCustomName)
}

@Composable
private fun NotificationsSummary(): String = stringResource(R.string.summary_notifications)

@Composable
private fun DataSummary(): String = stringResource(R.string.summary_data, 0)

@Composable
private fun AboutSummary(): String = stringResource(R.string.summary_about, BuildConfig.VERSION_NAME)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
    appVersion: String,
    updateStatus: String,
    updateProgress: Int?,
    availableApkUrl: String?,
    availableVersionLabel: String?,
    onCheckUpdates: () -> Unit,
    onInstallAvailableUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileSheetEntrance()
                .verticalScroll(rememberScrollState())
                .padding(start = Dimens.space5, end = Dimens.space5, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.card_about),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = CardDefaults.cardColors(
                    containerColor = palette.surface1,
                    contentColor = palette.textPrimary
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_updates_title, appVersion),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 2
                    )
                    Text(
                        text = stringResource(R.string.settings_updates_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2
                    )
                    if (updateStatus.isNotBlank()) {
                        Text(
                            text = updateStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    if (updateProgress != null) {
                        LinearProgressIndicator(
                            progress = { updateProgress.coerceIn(0, 100) / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = EmeraldFocus,
                            trackColor = palette.surface
                        )
                    }
                    Button(
                        onClick = onCheckUpdates,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_check_updates),
                            maxLines = 2
                        )
                    }
                    if (!availableApkUrl.isNullOrBlank()) {
                        Button(
                            onClick = onInstallAvailableUpdate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_install_apk, availableVersionLabel ?: "APK"),
                                color = ObsidianBg,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }
}