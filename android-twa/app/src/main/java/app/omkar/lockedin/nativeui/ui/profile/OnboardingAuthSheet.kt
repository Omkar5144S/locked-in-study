package app.omkar.lockedin.nativeui.ui.profile
import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics
import androidx.compose.runtime.LaunchedEffect
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import android.app.Activity
import android.util.Patterns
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.ReferralLogic
import app.omkar.lockedin.nativeui.data.ReferralRepository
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
    var confirmPassword by remember { mutableStateOf("") }
    var driveToken by remember { mutableStateOf(AccountMigrationManager.getCachedDriveAccessToken(context)) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var inviteCodeInput by remember { mutableStateOf(ReferralRepository.getPendingReferralCode(context)) }
    val referralClaimed = remember { ReferralRepository.isReferralClaimed(context) }
    val haptics = rememberLockedInHaptics()
    LaunchedEffect(statusMsg) {
        val msg = statusMsg ?: return@LaunchedEffect
        val isError = listOf("failed", "cancel", "unavailable", "could not", "no access token")
            .any { msg.contains(it, ignoreCase = true) }
        if (isError) haptics.reject() else haptics.confirm()
    }

    // Google identity authorization (sign-in). One launcher, no shared flag.
    val googleAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val act = context as? Activity
        if (act != null && activityResult.resultCode == Activity.RESULT_OK) {
            val authResult = runCatching {
                com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(act)
                    .getAuthorizationResultFromIntent(activityResult.data)
            }
            val token = authResult.getOrNull()?.accessToken
            if (!token.isNullOrBlank()) {
                scope.launch {
                    AccountMigrationManager.signInWithGoogleAccessToken(context, token)
                        .onSuccess { message -> statusMsg = message; onAuthSuccess(message); onDismiss() }
                        .onFailure { error -> statusMsg = error.localizedMessage ?: context.getString(R.string.auth_err_google_failed) }
                    isBusy = false
                }
            } else {
                val err = authResult.exceptionOrNull()
                val apiEx = err as? com.google.android.gms.common.api.ApiException
                statusMsg = when {
                    apiEx != null -> context.getString(R.string.auth_err_google_failed_code, apiEx.statusCode, apiEx.localizedMessage ?: "error")
                    err != null -> err.localizedMessage ?: context.getString(R.string.auth_err_google_failed)
                    else -> context.getString(R.string.auth_err_google_no_token)
                }
                isBusy = false
            }
        } else {
            statusMsg = context.getString(R.string.auth_err_google_cancelled)
            isBusy = false
        }
    }

    // Google Drive appDataFolder authorization (backup/restore only). Separate launcher.
    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val act = context as? Activity
        if (act != null && activityResult.resultCode == Activity.RESULT_OK) {
            val res = AccountMigrationManager.handleDriveAuthorizationResult(act, activityResult.data)
            res.onSuccess { token ->
                driveToken = token
                statusMsg = context.getString(R.string.auth_msg_drive_authorized)
                isBusy = false
            }.onFailure { err ->
                statusMsg = err.localizedMessage ?: context.getString(R.string.auth_err_drive_failed)
                isBusy = false
            }
        } else {
            statusMsg = context.getString(R.string.auth_err_drive_cancelled)
            isBusy = false
        }
    }

    Dialog(onDismissRequest = {
        // Scrim / back tap only closes the sheet. It must NOT dismiss the first-launch
        // card as guest — only an explicit "Continue as Guest" does that.
        onDismiss()
    }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileSheetEntrance()
                .clip(RoundedCornerShape(Dimens.radiusLg))
                .background(SlateSurface)
                .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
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
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.onboarding_welcome_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = {
                        // X button only closes the sheet; it does not dismiss the card as guest.
                        onDismiss()
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.onboarding_dismiss), tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }

            Text(
                text = stringResource(R.string.onboarding_intro_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            if (!statusMsg.isNullOrBlank()) {
                Text(statusMsg!!, style = MaterialTheme.typography.labelSmall, color = EmeraldFocus)
            }

            if (!referralClaimed && !showEmailForm) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inviteCodeInput,
                        onValueChange = { inviteCodeInput = ReferralLogic.normalizeCode(it) },
                        label = { Text(stringResource(R.string.onboarding_invite_code_label)) },
                        placeholder = { Text(stringResource(R.string.onboarding_invite_code_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            ReferralRepository.savePendingReferralCode(context, inviteCodeInput)
                                .onSuccess { code ->
                                    inviteCodeInput = code
                                    statusMsg = context.getString(R.string.referral_code_saved_msg, code)
                                }
                                .onFailure { err ->
                                    statusMsg = err.message ?: context.getString(R.string.referral_err_invalid_code)
                                }
                        },
                        enabled = inviteCodeInput.length == ReferralLogic.CODE_LENGTH,
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    ) {
                        Text(stringResource(R.string.onboarding_invite_apply), maxLines = 1)
                    }
                }
            }

            if (!showEmailForm) {
                Button(
                    onClick = {
                        val act = context as? Activity ?: run { statusMsg = context.getString(R.string.auth_err_activity_unavailable); return@Button }
                        if (isBusy) return@Button
                        isBusy = true
                        scope.launch {
                            val result = AccountMigrationManager.requestGoogleIdentityAuthorization(act) { request ->
                                runCatching { googleAuthLauncher.launch(request) }.onFailure {
                                    isBusy = false
                                    statusMsg = context.getString(R.string.auth_err_google_open_failed)
                                }
                            }
                            result.onSuccess { token ->
                                if (token.isNotBlank()) {
                                    AccountMigrationManager.signInWithGoogleAccessToken(context, token)
                                        .onSuccess { message -> statusMsg = message; onAuthSuccess(message); onDismiss() }
                                        .onFailure { error -> statusMsg = error.localizedMessage ?: context.getString(R.string.auth_err_google_failed) }
                                    isBusy = false
                                }
                            }.onFailure { error ->
                                isBusy = false
                                statusMsg = error.localizedMessage ?: context.getString(R.string.auth_err_google_failed)
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = TextPrimary)
                ) { Text(if (isBusy) stringResource(R.string.onboarding_connecting_google) else stringResource(R.string.onboarding_continue_google), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }

                Button(
                    onClick = { showEmailForm = true; isCreateAccount = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = SlateSurface, contentColor = TextPrimary)
                ) { Text(stringResource(R.string.onboarding_sign_in_email), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }

                OutlinedButton(onClick = { showEmailForm = true; isCreateAccount = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(Dimens.radiusSm)) {
                    Text(stringResource(R.string.onboarding_create_account_email), color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        AccountMigrationManager.dismissFirstLaunchCard(context, asGuest = true)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.onboarding_continue_guest), color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    TextButton(onClick = { isCreateAccount = true }) {
                        Text(stringResource(R.string.onboarding_tab_create_link), color = if (isCreateAccount) EmeraldFocus else TextMuted)
                    }
                    TextButton(onClick = { isCreateAccount = false }) {
                        Text(stringResource(R.string.onboarding_tab_sign_in), color = if (!isCreateAccount) EmeraldFocus else TextMuted)
                    }
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.onboarding_label_email)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.onboarding_label_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text(stringResource(R.string.onboarding_label_confirm_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        val act = context as? Activity ?: run { statusMsg = context.getString(R.string.auth_err_activity_generic); return@TextButton }
                        if (isBusy) return@TextButton
                        isBusy = true
                        scope.launch {
                            val res = AccountMigrationManager.sendPasswordReset(context, email)
                            isBusy = false
                            res.onSuccess { statusMsg = it }
                            .onFailure { err -> statusMsg = err.localizedMessage ?: context.getString(R.string.auth_err_password_reset_failed) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.onboarding_forgot_password), color = IndigoPrimary)
                }
                OutlinedButton(
                    onClick = {
                        val act = context as? Activity
                        if (act == null) {
                            statusMsg = context.getString(R.string.auth_err_activity_unavailable)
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
                                    statusMsg = context.getString(R.string.auth_msg_drive_authorized)
                                    isBusy = false
                                }
                            }.onFailure { err ->
                                statusMsg = err.localizedMessage ?: context.getString(R.string.auth_err_drive_failed)
                                isBusy = false
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(
                        text = if (driveToken.isNotBlank()) stringResource(R.string.onboarding_drive_authorized) else stringResource(R.string.onboarding_drive_authorize_cta),
                        color = if (driveToken.isNotBlank()) EmeraldFocus else TextPrimary
                    )
                }

                Button(
                    onClick = {
                        if (isBusy) return@Button
                        val cleanEmail = email.trim()
                        if (cleanEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                            statusMsg = context.getString(R.string.auth_err_invalid_email)
                            return@Button
                        }
                        if (password.length < 6) {
                            statusMsg = context.getString(R.string.auth_err_short_password)
                            return@Button
                        }
                        if (isCreateAccount && password != confirmPassword) {
                            statusMsg = context.getString(R.string.auth_err_password_mismatch)
                            return@Button
                        }
                        isBusy = true
                        scope.launch {
                            val res = AccountMigrationManager.linkGuestOrSignIn(
                                context = context,
                                email = cleanEmail,
                                password = password,
                                createNew = isCreateAccount
                            )
                            isBusy = false
                            res.onSuccess { msg ->
                                statusMsg = msg
                                onAuthSuccess(msg)
                                onDismiss()
                            }.onFailure { err ->
                                statusMsg = err.localizedMessage ?: context.getString(R.string.auth_err_generic)
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(
                        when {
                            isBusy -> stringResource(R.string.onboarding_working)
                            isCreateAccount -> stringResource(R.string.onboarding_link_save_account)
                            else -> stringResource(R.string.onboarding_tab_sign_in)
                        }
                    )
                }

                if (driveToken.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val r = AccountMigrationManager.uploadBackupToGoogleDriveAppData(context, driveToken)
                                    statusMsg = r.getOrElse { it.localizedMessage ?: context.getString(R.string.auth_err_backup_failed) }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.onboarding_backup_drive), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val r = AccountMigrationManager.restoreBackupFromGoogleDriveAppData(context, driveToken)
                                    statusMsg = r.getOrElse { it.localizedMessage ?: context.getString(R.string.auth_err_restore_failed) }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.onboarding_restore_drive), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.onboarding_privacy_note),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}
