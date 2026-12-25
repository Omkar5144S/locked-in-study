package app.omkar.lockedin.nativeui.ui.settings
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.ProgressSyncCoordinator
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.LockedInOverlay
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.tactileSheetEntrance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmation by remember { mutableStateOf("") }
    var showingDeleteDialog by remember { mutableStateOf(false) }
    var alsoDeleteLocal by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    val typedConfirmed = confirmation.trim() == "DELETE"

    GlassModalBottomSheet(onDismissRequest = onBack) {
        LockedInOverlay(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.space5)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactileSheetEntrance()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.account_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                // Delete account action
                Text(
                    text = stringResource(R.string.account_delete_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrimsonAlert
                )

                // Confirmation entry
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    label = { Text(stringResource(R.string.account_confirm_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CrimsonAlert,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = alsoDeleteLocal,
                        onCheckedChange = { alsoDeleteLocal = it },
                        enabled = !isDeleting
                    )
                    Text(
                        text = stringResource(R.string.account_delete_local_notes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                // Delete button - primary action (enabled only after typing DELETE)
                Button(
                    onClick = { showingDeleteDialog = true },
                    enabled = typedConfirmed && !isDeleting,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) {
                    Text(stringResource(R.string.account_delete_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Delete confirmation dialog
    if (showingDeleteDialog) {
        GlassAlertDialog(
            onDismissRequest = { if (!isDeleting) showingDeleteDialog = false },
            title = { Text(stringResource(R.string.account_delete_confirm_title)) },
            text = { Text(stringResource(R.string.account_delete_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        if (isDeleting || !typedConfirmed) return@Button
                        isDeleting = true
                        showingDeleteDialog = false
                        ProgressSyncCoordinator.setPaused(true)
                        scope.launch(Dispatchers.IO) {
                            val result = AccountMigrationManager.deleteAccount(context)
                            when (result) {
                                is AccountMigrationManager.DeleteAccountResult.Failure -> {
                                    ProgressSyncCoordinator.setPaused(false)
                                    withContext(Dispatchers.Main) {
                                        isDeleting = false
                                        Toast.makeText(
                                            context.applicationContext,
                                            R.string.account_delete_failed_toast,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                                else -> {
                                    val requiresRecentLogin =
                                        result is AccountMigrationManager.DeleteAccountResult.RequiresRecentLogin
                                    if (alsoDeleteLocal) {
                                        NotesStorage.clearAllNotebooks(context)
                                        StudyHistoryStore.clearAllHistory(context)
                                    }
                                    EconomyAndPetStore.resetAccountEconomyDefaults()
                                    AccountMigrationManager.signOutToGuest(context)
                                    ProgressSyncCoordinator.setPaused(false)
                                    withContext(Dispatchers.Main) {
                                        isDeleting = false
                                        Toast.makeText(
                                            context.applicationContext,
                                            if (requiresRecentLogin) {
                                                R.string.account_delete_recent_login_toast
                                            } else {
                                                R.string.account_deleted_toast
                                            },
                                            Toast.LENGTH_LONG
                                        ).show()
                                        onBack()
                                    }
                                }
                            }
                        }
                    },
                    enabled = typedConfirmed && !isDeleting,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus)
                ) {
                    Text(stringResource(R.string.account_delete_confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                Button(
                    onClick = { showingDeleteDialog = false },
                    enabled = !isDeleting,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.surface)
                ) {
                    Text(stringResource(R.string.account_delete_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        )
    }
}
