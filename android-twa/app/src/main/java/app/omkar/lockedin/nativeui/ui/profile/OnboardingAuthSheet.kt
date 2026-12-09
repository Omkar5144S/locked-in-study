package app.omkar.lockedin.nativeui.ui.profile

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.IndigoPrimary
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateSurface
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.tactileSheetEntrance
import kotlinx.coroutines.launch

@Composable
fun OnboardingAuthSheet(
    onDismiss: () -> Unit,
    onAuthSuccess: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEmailForm by remember { mutableStateOf(false) }
    var isCreateAccount by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var driveToken by remember { mutableStateOf(AccountMigrationManager.getCachedDriveAccessToken(context)) }
    var showManualToken by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var googleSignInPending by remember { mutableStateOf(false) }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val act = context as? Activity
        if (act != null && activityResult.resultCode == Activity.RESULT_OK) {
            if (googleSignInPending) {
                val authResult = runCatching {
                    com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(act)
                        .getAuthorizationResultFromIntent(activityResult.data)
                }
                val token = authResult.getOrNull()?.accessToken
                if (!token.isNullOrBlank()) {
                    scope.launch {
                        AccountMigrationManager.signInWithGoogleAccessToken(context, token)
                            .onSuccess { message -> statusMsg = message; onAuthSuccess(message); onDismiss() }
                            .onFailure { error -> statusMsg = error.localizedMessage ?: "Google Sign-In failed" }
                        googleSignInPending = false
                        isBusy = false
                    }
                } else {
                    statusMsg = "Google Sign-In cancelled. Offline guest mode remains active."
                    googleSignInPending = false
                    isBusy = false
                }
            } else {
                val res = AccountMigrationManager.handleDriveAuthorizationResult(act, activityResult.data)
                res.onSuccess { token ->
                    driveToken = token
                    statusMsg = "Google Drive appDataFolder authorized!"
                    isBusy = false
                }.onFailure { err ->
                    statusMsg = err.localizedMessage ?: "Drive authorization failed"
                    isBusy = false
                }
            }
        } else {
            statusMsg = if (googleSignInPending) {
                "Google Sign-In cancelled. Offline guest mode remains active."
            } else {
                "Google Drive authorization cancelled."
            }
            googleSignInPending = false
            isBusy = false
        }
    }

    Dialog(onDismissRequest = {
        AccountMigrationManager.dismissFirstLaunchCard(context, asGuest = true)
        onDismiss()
    }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileSheetEntrance()
                .clip(RoundedCornerShape(20.dp))
                .background(SlateSurface)
                .border(1.dp, SlateBorder, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Welcome to LOCKED-IN",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = {
                        AccountMigrationManager.dismissFirstLaunchCard(context, asGuest = true)
                        onDismiss()
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }

            Text(
                text = "Your study logs, notebooks (.json.gz), and focus timer work 100% offline on your device. Sign in or create an account to link your Guest profile and back up to your hidden Google Drive appDataFolder.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            if (!showEmailForm) {
                Button(
                    onClick = {
                        val act = context as? Activity ?: run { statusMsg = "Activity unavailable for Google Sign-In."; return@Button }
                        if (isBusy) return@Button
                        isBusy = true
                        googleSignInPending = true
                        scope.launch {
                            val cmResult = AccountMigrationManager.signInWithGoogleCredentialManager(act)
                            val cmErr = cmResult.exceptionOrNull()?.message.orEmpty()
                            if (cmResult.isSuccess) {
                                val message = cmResult.getOrNull().orEmpty()
                                statusMsg = message
                                googleSignInPending = false
                                isBusy = false
                                onAuthSuccess(message)
                                onDismiss()
                            } else if (cmErr == "WEB_CLIENT_ID_NOT_CONFIGURED" || cmErr == "NO_CREDENTIAL_AVAILABLE") {
                                val result = AccountMigrationManager.requestGoogleIdentityAuthorization(act) { request ->
                                    runCatching { driveAuthLauncher.launch(request) }.onFailure {
                                        googleSignInPending = false; isBusy = false
                                        statusMsg = "Google Sign-In could not be opened. Offline guest mode remains active."
                                    }
                                }
                                result.onSuccess { token ->
                                    if (token.isNotBlank()) {
                                        AccountMigrationManager.signInWithGoogleAccessToken(context, token)
                                            .onSuccess { message -> statusMsg = message; onAuthSuccess(message); onDismiss() }
                                            .onFailure { error -> statusMsg = error.localizedMessage ?: "Google Sign-In failed" }
                                        googleSignInPending = false
                                        isBusy = false
                                    }
                                }.onFailure { error ->
                                    statusMsg = error.localizedMessage ?: "Google Sign-In failed"
                                    googleSignInPending = false; isBusy = false
                                }
                            } else {
                                statusMsg = cmErr.ifBlank { "Google Sign-In failed" }
                                googleSignInPending = false
                                isBusy = false
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = TextPrimary)
                ) { Text(if (isBusy && googleSignInPending) "Connecting Google…" else "Continue with Google", fontWeight = FontWeight.SemiBold) }

                Button(
                    onClick = { showEmailForm = true; isCreateAccount = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SlateSurface, contentColor = TextPrimary)
                ) { Text("Sign In (Email)", fontWeight = FontWeight.SemiBold) }

                OutlinedButton(onClick = { showEmailForm = true; isCreateAccount = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text("Create Account (Email)", color = TextPrimary)
                }

                OutlinedButton(
                    onClick = {
                        AccountMigrationManager.dismissFirstLaunchCard(context, asGuest = true)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Continue as Guest", color = TextPrimary)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { isCreateAccount = true }) {
                        Text("Create / Link", color = if (isCreateAccount) EmeraldFocus else TextMuted)
                    }
                    TextButton(onClick = { isCreateAccount = false }) {
                        Text("Sign In", color = if (!isCreateAccount) EmeraldFocus else TextMuted)
                    }
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (6+ chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        val act = context as? Activity
                        if (act == null) {
                            statusMsg = "Activity unavailable for Google Sign-In."
                            return@OutlinedButton
                        }
                        if (isBusy) return@OutlinedButton
                        isBusy = true
                        scope.launch {
                            val res = AccountMigrationManager.requestDriveAppDataAuthorization(
                                activity = act,
                                onResolutionRequired = { req -> driveAuthLauncher.launch(req) }
                            )
                            res.onSuccess { token ->
                                if (token.isNotBlank()) {
                                    driveToken = token
                                    statusMsg = "Google Drive appDataFolder authorized!"
                                    isBusy = false
                                }
                            }.onFailure { err ->
                                statusMsg = err.localizedMessage ?: "Google Drive auth failed"
                                isBusy = false
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (driveToken.isNotBlank()) "Drive appDataFolder Authorized ✓" else "One-Tap Authorize Google Drive",
                        color = if (driveToken.isNotBlank()) EmeraldFocus else TextPrimary
                    )
                }

                TextButton(onClick = { showManualToken = !showManualToken }) {
                    Text(
                        text = if (showManualToken) "Hide manual OAuth token" else "Or paste OAuth token manually",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                if (showManualToken) {
                    OutlinedTextField(
                        value = driveToken,
                        onValueChange = {
                            driveToken = it
                            AccountMigrationManager.cacheDriveAccessToken(context, it)
                        },
                        label = { Text("Optional Google Drive OAuth Token") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!statusMsg.isNullOrBlank()) {
                    Text(statusMsg!!, style = MaterialTheme.typography.labelSmall, color = EmeraldFocus)
                }

                Button(
                    onClick = {
                        if (isBusy) return@Button
                        isBusy = true
                        scope.launch {
                            val res = AccountMigrationManager.linkGuestOrSignIn(
                                context = context,
                                email = email,
                                password = password,
                                createNew = isCreateAccount
                            )
                            isBusy = false
                            res.onSuccess { msg ->
                                statusMsg = msg
                                onAuthSuccess(msg)
                                onDismiss()
                            }.onFailure { err ->
                                statusMsg = err.localizedMessage ?: "Auth failed"
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isBusy) "Working…" else if (isCreateAccount) "Link & Save Account" else "Sign In")
                }

                if (driveToken.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val r = AccountMigrationManager.uploadBackupToGoogleDriveAppData(context, driveToken)
                                    statusMsg = r.getOrElse { it.localizedMessage ?: "Backup failed" }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Backup Drive") }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val r = AccountMigrationManager.restoreBackupFromGoogleDriveAppData(context, driveToken)
                                    statusMsg = r.getOrElse { it.localizedMessage ?: "Restore failed" }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Restore Drive") }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Privacy: Study data stays local unless you opt in to cloud sync or Drive appDataFolder backup.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}
