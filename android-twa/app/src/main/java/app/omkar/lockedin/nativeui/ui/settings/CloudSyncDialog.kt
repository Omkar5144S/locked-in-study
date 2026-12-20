package app.omkar.lockedin.nativeui.ui.settings

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.ConflictResolutionChoice
import app.omkar.lockedin.nativeui.data.DriveSyncStatusKind
import app.omkar.lockedin.nativeui.data.SyncRepository
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.LockedInPalette
import kotlinx.coroutines.launch

@Composable
fun CloudSyncDialog(
    palette: LockedInPalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val state by SyncRepository.uiState.collectAsStateWithLifecycle()
    var showConfirmRedownload by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        SyncRepository.refreshUiState(context)
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (activity != null && result.resultCode == Activity.RESULT_OK) {
            AccountMigrationManager.handleDriveAuthorizationResult(activity, result.data)
                .onSuccess {
                    scope.launch {
                        val res = SyncRepository.syncNow(context, userInitiated = true)
                        Toast.makeText(
                            context,
                            res.getOrElse { it.message ?: "Sync failed" },
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .onFailure {
                    Toast.makeText(context, it.message ?: "Drive auth failed", Toast.LENGTH_SHORT).show()
                }
        }
    }

    val activeConflict = state.conflict
    if (activeConflict != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Sync conflict", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Both this device and Google Drive changed since the last sync.\n" +
                        "Local updated: ${SyncRepository.formatRelativeAgo(activeConflict.localModifiedAtMs)}\n" +
                        "Cloud updated: ${SyncRepository.formatRelativeAgo(activeConflict.cloudUpdatedAtMs)}"
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        scope.launch {
                            val res = SyncRepository.resolveConflict(context, ConflictResolutionChoice.USE_CLOUD)
                            Toast.makeText(context, res.getOrElse { it.message ?: "Failed" }, Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("Use cloud") }
                    TextButton(onClick = {
                        scope.launch {
                            val res = SyncRepository.resolveConflict(context, ConflictResolutionChoice.USE_LOCAL)
                            Toast.makeText(context, res.getOrElse { it.message ?: "Failed" }, Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("Use local") }
                    Button(onClick = {
                        scope.launch {
                            val res = SyncRepository.resolveConflict(context, ConflictResolutionChoice.MERGE)
                            Toast.makeText(context, res.getOrElse { it.message ?: "Failed" }, Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("Merge") }
                }
            }
        )
        return
    }

    if (showConfirmRedownload) {
        AlertDialog(
            onDismissRequest = { showConfirmRedownload = false },
            title = { Text("Force re-download from cloud?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This replaces local synced preferences with the latest Google Drive backup. Local data not in cloud sync is untouched.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    onClick = {
                        showConfirmRedownload = false
                        scope.launch {
                            val res = SyncRepository.forceRedownloadFromCloud(context)
                            Toast.makeText(context, res.getOrElse { it.message ?: "Download failed" }, Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("Re-download") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmRedownload = false }) { Text("Cancel") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cloud Sync (Google Drive)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.titleSmall,
                    color = when (state.kind) {
                        DriveSyncStatusKind.SYNCED -> palette.primary
                        DriveSyncStatusKind.ERROR -> CrimsonAlert
                        else -> palette.textPrimary
                    }
                )
                Text(
                    text = "Last sync: ${SyncRepository.formatRelativeAgo(state.lastSyncAtMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                if (state.signedInEmail.isNotBlank()) {
                    Text(
                        text = "Signed in as ${state.signedInEmail}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                if (state.pendingQueueSize > 0) {
                    Text(
                        text = "Pending offline writes: ${state.pendingQueueSize}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                if (state.lastPayloadBytes > 0L) {
                    val kb = (state.lastPayloadBytes / 1024L).coerceAtLeast(1L)
                    Text(
                        text = "Payload size: $kb KB",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                if (state.queueOverflowed) {
                    Text(
                        text = "Some older offline changes may not have synced.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonAlert
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto-sync", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = state.autoSyncEnabled,
                        onCheckedChange = { SyncRepository.setAutoSyncEnabled(context, it) }
                    )
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.kind != DriveSyncStatusKind.SYNCING && state.kind != DriveSyncStatusKind.NOT_SIGNED_IN,
                    onClick = {
                        scope.launch {
                            val token = AccountMigrationManager.getCachedDriveAccessToken(context)
                            if (token.isBlank() && activity != null) {
                                val auth = AccountMigrationManager.requestDriveAppDataAuthorization(activity) { req ->
                                    driveAuthLauncher.launch(req)
                                }
                                if (auth.isSuccess && !auth.getOrNull().isNullOrBlank()) {
                                    val res = SyncRepository.syncNow(context, userInitiated = true)
                                    Toast.makeText(context, res.getOrElse { it.message ?: "Sync failed" }, Toast.LENGTH_SHORT).show()
                                } else if (auth.isFailure) {
                                    Toast.makeText(context, auth.exceptionOrNull()?.message ?: "Drive auth failed", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                val res = SyncRepository.syncNow(context, userInitiated = true)
                                Toast.makeText(context, res.getOrElse { it.message ?: "Sync failed" }, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text(if (state.kind == DriveSyncStatusKind.SYNCING) "Syncing..." else "Sync now")
                }

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.kind != DriveSyncStatusKind.SYNCING && state.kind != DriveSyncStatusKind.NOT_SIGNED_IN,
                    onClick = { showConfirmRedownload = true }
                ) {
                    Text("Force re-download from cloud", color = CrimsonAlert)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
