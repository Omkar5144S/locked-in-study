package app.omkar.lockedin.nativeui.ui.settings
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.DriveSyncStatusKind
import app.omkar.lockedin.nativeui.data.DriveSyncUiState
import app.omkar.lockedin.nativeui.data.FirestoreSyncManager
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.LockedInPalette
import kotlinx.coroutines.launch

/**
 * Human-readable badge distinguishing local-only persistence from cloud convergence.
 */
object CloudSyncStatusCopy {
    fun badgeLabel(state: DriveSyncUiState): String {
        val hasPending = state.localModifiedAtMs > state.lastSyncAtMs && state.localModifiedAtMs > 0L
        return when {
            state.kind == DriveSyncStatusKind.SYNCING -> "Syncing..."
            state.kind == DriveSyncStatusKind.NOT_SIGNED_IN -> "Saved Locally · Sign in to sync"
            state.kind == DriveSyncStatusKind.OFFLINE -> "Offline · Saved Locally"
            state.kind == DriveSyncStatusKind.ERROR -> "Sync paused · Saved Locally"
            hasPending -> "Pending... · Saved Locally"
            state.kind == DriveSyncStatusKind.SYNCED && state.lastSyncAtMs > 0L -> "Synced to Cloud"
            else -> "Saved Locally"
        }
    }
}

@Composable
fun CloudSyncDialog(
    palette: LockedInPalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val state by FirestoreSyncManager.uiState.collectAsStateWithLifecycle()
    var showConfirmRedownload by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        FirestoreSyncManager.refreshUiState(context)
        FirestoreSyncManager.startMetaListener(context)
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (activity != null && result.resultCode == Activity.RESULT_OK) {
            AccountMigrationManager.handleDriveAuthorizationResult(activity, result.data)
                .onSuccess { token ->
                    scope.launch {
                        val res = AccountMigrationManager.uploadBackupToGoogleDriveAppData(context, token)
                        Toast.makeText(
                            context,
                            res.getOrElse { it.message ?: "Backup failed" },
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .onFailure {
                    Toast.makeText(context, it.message ?: "Cloud auth failed", Toast.LENGTH_SHORT).show()
                }
        }
    }

    if (showConfirmRedownload) {
        GlassAlertDialog(
            onDismissRequest = { showConfirmRedownload = false },
            title = { Text("Force redownload from Firestore?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This clears local synced tables and pulls the latest backup from Cloud Firestore. Unsynced local settings remain untouched.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    onClick = {
                        showConfirmRedownload = false
                        scope.launch {
                            val res = FirestoreSyncManager.forceRedownloadFromCloud(context)
                            Toast.makeText(
                                context,
                                res.getOrElse {
                                    it.message ?: "Could not refresh cloud backup. Your local notes are safe — check your connection and try again."
                                },
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                ) { Text("Redownload") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmRedownload = false }) { Text("Cancel") }
            }
        )
        return
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cloud Sync (Firestore)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val badge = CloudSyncStatusCopy.badgeLabel(state)
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = when (state.kind) {
                        DriveSyncStatusKind.SYNCED -> palette.primary
                        DriveSyncStatusKind.ERROR -> CrimsonAlert
                        else -> palette.textPrimary
                    },
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        stateDescription = badge
                    }
                )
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
                    text = "Last Synced: ${FirestoreSyncManager.formatRelativeAgo(state.lastSyncAtMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                if (state.kind == DriveSyncStatusKind.NOT_SIGNED_IN || state.firebaseAuthUid.isBlank()) {
                    Text(
                        text = "Single-user local mode active: changes are saved locally only until you sign in.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonAlert
                    )
                }
                if (state.signedInEmail.isNotBlank()) {
                    Text(
                        text = "Signed in as ${state.signedInEmail}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Text(
                    text = state.firebaseAuthUid.takeIf { it.isNotBlank() }
                        ?.let { "Firebase Auth UID: $it" }
                        ?: "Firebase Auth UID: no Firebase Auth session — sign in again",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.firebaseAuthUid.isBlank()) CrimsonAlert else palette.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto-sync", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = state.autoSyncEnabled,
                        onCheckedChange = { FirestoreSyncManager.setAutoSyncEnabled(context, it) }
                    )
                }

                Spacer(Modifier.height(4.dp))
                app.omkar.lockedin.nativeui.ui.theme.PremiumGradientButton(
                    text = if (state.kind == DriveSyncStatusKind.SYNCING) "Syncing..." else "Sync now",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.kind != DriveSyncStatusKind.SYNCING && state.kind != DriveSyncStatusKind.NOT_SIGNED_IN,
                    onClick = {
                        scope.launch {
                            val res = FirestoreSyncManager.syncNow(context, userInitiated = true)
                            Toast.makeText(context, res.getOrElse { it.message ?: "Sync failed" }, Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.kind != DriveSyncStatusKind.SYNCING && state.kind != DriveSyncStatusKind.NOT_SIGNED_IN,
                    onClick = { showConfirmRedownload = true }
                ) {
                    Text("Force redownload", color = CrimsonAlert)
                }

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            val token = AccountMigrationManager.getCachedDriveAccessToken(context)
                            if (token.isBlank() && activity != null) {
                                val auth = AccountMigrationManager.requestDriveAppDataAuthorization(activity) { req ->
                                    driveAuthLauncher.launch(req)
                                }
                                if (auth.isSuccess && !auth.getOrNull().isNullOrBlank()) {
                                    val res = AccountMigrationManager.uploadBackupToGoogleDriveAppData(context, auth.getOrNull()!!)
                                    Toast.makeText(context, res.getOrElse { it.message ?: "Backup failed" }, Toast.LENGTH_SHORT).show()
                                }
                            } else if (token.isNotBlank()) {
                                val res = AccountMigrationManager.uploadBackupToGoogleDriveAppData(context, token)
                                Toast.makeText(context, res.getOrElse { it.message ?: "Backup failed" }, Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Sign in with Google first", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Backup to Cloud (manual)")
                }

                if (state.kind != DriveSyncStatusKind.NOT_SIGNED_IN) {
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            AccountMigrationManager.signOutToGuest(context)
                            Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    ) {
                        Text("Sign out", color = CrimsonAlert)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
