package app.omkar.lockedin.nativeui.ui.profile
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics
import androidx.compose.runtime.LaunchedEffect
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.settings.PrivacyPolicyScreen
import app.omkar.lockedin.nativeui.ui.settings.TermsScreen
import androidx.compose.ui.graphics.Color
import app.omkar.lockedin.nativeui.ui.theme.tactileSheetEntrance

import android.app.Activity
import android.provider.Settings
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.audio.UiSoundPlayer
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.ReferralLogic
import app.omkar.lockedin.nativeui.data.ReferralRepository
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import app.omkar.lockedin.nativeui.ui.settings.PrivacyPolicyContent
import app.omkar.lockedin.nativeui.ui.settings.TermsContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AuthUiPhase {
    IDLE,
    WORKING,
    SUCCESS,
    FAILURE
}

internal object AuthStateMachine {
    fun startWorking(): AuthUiPhase = AuthUiPhase.WORKING
    fun onResult(success: Boolean): AuthUiPhase = if (success) AuthUiPhase.SUCCESS else AuthUiPhase.FAILURE
    fun shouldCloseSheet(phase: AuthUiPhase): Boolean = phase == AuthUiPhase.SUCCESS
}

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
    var authPhase by remember { mutableStateOf(AuthUiPhase.IDLE) }
    var pendingSuccessMessage by remember { mutableStateOf<String?>(null) }
    val isBusy = authPhase == AuthUiPhase.WORKING
    var consentGiven by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
    var inviteCodeInput by remember { mutableStateOf(ReferralRepository.getPendingReferralCode(context)) }
    val referralClaimed = remember { ReferralRepository.isReferralClaimed(context) }
    val haptics = rememberLockedInHaptics()

    val cardScale = remember { Animatable(1f) }
    val shakeOffsetX = remember { Animatable(0f) }
    val errorBorderAlpha = remember { Animatable(0f) }
    val checkAlpha = remember { Animatable(0f) }

    LaunchedEffect(authPhase) {
        val animatorScale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        when (authPhase) {
            AuthUiPhase.SUCCESS -> {
                haptics.confirm()
                UiSoundPlayer.playSuccess(context)
                if (animatorScale > 0f) {
                    cardScale.animateTo(1.04f, tween(140))
                    cardScale.animateTo(1f, tween(140))
                    checkAlpha.animateTo(1f, tween(160))
                    delay(160L)
                } else {
                    checkAlpha.snapTo(1f)
                }
                pendingSuccessMessage?.let(onAuthSuccess)
                if (AuthStateMachine.shouldCloseSheet(authPhase)) {
                    onDismiss()
                }
            }
            AuthUiPhase.FAILURE -> {
                haptics.reject()
                UiSoundPlayer.playError(context)
                if (animatorScale > 0f) {
                    errorBorderAlpha.snapTo(1f)
                    val offsets = listOf(14f, -14f, 12f, -12f, 8f, -8f, 0f)
                    offsets.forEach { target ->
                        shakeOffsetX.animateTo(target, tween(40))
                    }
                    errorBorderAlpha.animateTo(0f, tween(160))
                } else {
                    errorBorderAlpha.snapTo(0f)
                    shakeOffsetX.snapTo(0f)
                }
                authPhase = AuthUiPhase.IDLE
            }
            else -> Unit
        }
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
                        .onSuccess { message ->
                            statusMsg = message
                            pendingSuccessMessage = message
                            authPhase = AuthStateMachine.onResult(true)
                        }
                        .onFailure { error ->
                            statusMsg = error.localizedMessage ?: context.getString(R.string.auth_err_google_failed)
                            authPhase = AuthStateMachine.onResult(false)
                        }
                }
            } else {
                val err = authResult.exceptionOrNull()
                val apiEx = err as? com.google.android.gms.common.api.ApiException
                statusMsg = when {
                    apiEx != null -> context.getString(R.string.auth_err_google_failed_code, apiEx.statusCode, apiEx.localizedMessage ?: "error")
                    err != null -> err.localizedMessage ?: context.getString(R.string.auth_err_google_failed)
                    else -> context.getString(R.string.auth_err_google_no_token)
                }
                authPhase = AuthStateMachine.onResult(false)
            }
        } else {
            // Graceful cancel: stay in guest mode, no error state or sound.
            statusMsg = null
            authPhase = AuthUiPhase.IDLE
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
                authPhase = AuthUiPhase.IDLE
            }.onFailure { err ->
                statusMsg = err.localizedMessage ?: context.getString(R.string.auth_err_drive_failed)
                authPhase = AuthStateMachine.onResult(false)
            }
        } else {
            statusMsg = context.getString(R.string.auth_err_drive_cancelled)
            authPhase = AuthStateMachine.onResult(false)
        }
    }

    Dialog(onDismissRequest = {
        // Scrim / back tap only closes the sheet. It must NOT dismiss the first-launch
        // card as guest — only an explicit "Continue as Guest" does that.
        onDismiss()
    }) {
        val cardBorderColor = when {
            authPhase == AuthUiPhase.SUCCESS -> EmeraldFocus
            errorBorderAlpha.value > 0f -> lerp(SlateBorder, CrimsonAlert, errorBorderAlpha.value)
            else -> SlateBorder
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .graphicsLayer {
                    scaleX = cardScale.value
                    scaleY = cardScale.value
                    translationX = shakeOffsetX.value
                }
                .tactileSheetEntrance()
                .clip(RoundedCornerShape(Dimens.radiusLg))
                .background(LocalLockedInPalette.current.surface)
                .border(1.dp, cardBorderColor, RoundedCornerShape(Dimens.radiusLg))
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
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(18.dp)) // decorative
                    Text(
                        text = stringResource(R.string.onboarding_welcome_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    if (authPhase == AuthUiPhase.SUCCESS) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null, // decorative
                            tint = EmeraldFocus,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { alpha = checkAlpha.value }
                        )
                    }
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

            Text(
                text = stringResource(R.string.onboarding_signin_sync_hint),
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldFocus,
                fontWeight = FontWeight.SemiBold
            )

            if (!statusMsg.isNullOrBlank()) {
                Text(statusMsg!!, style = MaterialTheme.typography.labelSmall, color = EmeraldFocus)
            }

            Text(
                text = stringResource(R.string.onboarding_consent_agree_prefix),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )

            // 0. Consent for Privacy Policy & Terms of Service
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.space3),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { consentGiven = !consentGiven },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (consentGiven) EmeraldFocus else LocalLockedInPalette.current.surface,
                        contentColor = if (consentGiven) TextPrimary else TextSecondary
                    )
                ) {
                    Text(
                        text = if (consentGiven) stringResource(R.string.onboarding_consent_agreed) else stringResource(R.string.onboarding_consent_unagreed),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(verticalArrangement = Arrangement.Bottom, modifier = Modifier.padding(start = Dimens.space2)) {
                    OutlinedButton(
                        onClick = { showPrivacy = true },
                        modifier = Modifier.align(Alignment.End),
                        shape = RoundedCornerShape(Dimens.radiusXs),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = TextMuted
                        )
                    ) {
                        Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.bodySmall, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showTerms = true },
                        modifier = Modifier.align(Alignment.End),
                        shape = RoundedCornerShape(Dimens.radiusXs),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = TextMuted
                        )
                    ) {
                        Text(stringResource(R.string.terms_title), style = MaterialTheme.typography.bodySmall, overflow = TextOverflow.Ellipsis)
                    }
                }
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
                        if (!consentGiven) {
                            statusMsg = context.getString(R.string.onboarding_consent_required)
                            haptics.reject()
                            return@Button
                        }
                        authPhase = AuthStateMachine.startWorking()
                        scope.launch {
                            val result = AccountMigrationManager.requestGoogleIdentityAuthorization(act) { request ->
                                runCatching { googleAuthLauncher.launch(request) }.onFailure {
                                    statusMsg = context.getString(R.string.auth_err_google_open_failed)
                                    authPhase = AuthStateMachine.onResult(false)
                                }
                            }
                            result.onSuccess { token ->
                                if (token.isNotBlank()) {
                                    AccountMigrationManager.signInWithGoogleAccessToken(context, token)
                                        .onSuccess { message ->
                                            statusMsg = message
                                            pendingSuccessMessage = message
                                            authPhase = AuthStateMachine.onResult(true)
                                        }
                                        .onFailure { error ->
                                            statusMsg = error.localizedMessage ?: context.getString(R.string.auth_err_google_failed)
                                            authPhase = AuthStateMachine.onResult(false)
                                        }
                                }
                            }.onFailure { error ->
                                val cancelled = error.message?.contains("code 16") == true ||
                                    error.cause?.let { it is com.google.android.gms.common.api.ApiException && it.statusCode == 16 } == true
                                if (cancelled) {
                                    statusMsg = null
                                    authPhase = AuthUiPhase.IDLE
                                } else {
                                    statusMsg = error.localizedMessage ?: context.getString(R.string.auth_err_google_failed)
                                    authPhase = AuthStateMachine.onResult(false)
                                }
                            }
                        }
                    },
                    enabled = consentGiven && !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary, contentColor = TextPrimary)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.onboarding_connecting), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Text(stringResource(R.string.onboarding_continue_google), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Button(
                    onClick = { showEmailForm = true; isCreateAccount = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = if (consentGiven) LocalLockedInPalette.current.surface else LocalLockedInPalette.current.surface.copy(alpha = 0.5f), contentColor = if (consentGiven) TextPrimary else TextMuted),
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
                        authPhase = AuthStateMachine.startWorking()
                        scope.launch {
                            val res = AccountMigrationManager.sendPasswordReset(context, email)
                            res.onSuccess {
                                statusMsg = it
                                authPhase = AuthUiPhase.IDLE
                            }.onFailure { err ->
                                statusMsg = err.localizedMessage ?: context.getString(R.string.auth_err_password_reset_failed)
                                authPhase = AuthStateMachine.onResult(false)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.onboarding_forgot_password), color = LocalLockedInPalette.current.primary)
                }
                OutlinedButton(
                    onClick = {
                        val act = context as? Activity
                        if (act == null) {
                            statusMsg = context.getString(R.string.auth_err_activity_unavailable)
                            return@OutlinedButton
                        }
                        if (isBusy) return@OutlinedButton
                        authPhase = AuthStateMachine.startWorking()
                        scope.launch {
                            val res = AccountMigrationManager.requestDriveAppDataAuthorization(
                                activity = act,
                                onResolutionRequired = { req -> driveAuthLauncher.launch(req) }
                            )
                            res.onSuccess { token ->
                                if (token.isNotBlank()) {
                                    driveToken = token
                                    statusMsg = context.getString(R.string.auth_msg_drive_authorized)
                                    authPhase = AuthUiPhase.IDLE
                                }
                            }.onFailure { err ->
                                statusMsg = err.localizedMessage ?: context.getString(R.string.auth_err_drive_failed)
                                authPhase = AuthStateMachine.onResult(false)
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
                            authPhase = AuthStateMachine.onResult(false)
                            return@Button
                        }
                        if (password.length < 6) {
                            statusMsg = context.getString(R.string.auth_err_short_password)
                            authPhase = AuthStateMachine.onResult(false)
                            return@Button
                        }
                        if (isCreateAccount && password != confirmPassword) {
                            statusMsg = context.getString(R.string.auth_err_password_mismatch)
                            authPhase = AuthStateMachine.onResult(false)
                            return@Button
                        }
                        authPhase = AuthStateMachine.startWorking()
                        scope.launch {
                            val res = AccountMigrationManager.linkGuestOrSignIn(
                                context = context,
                                email = cleanEmail,
                                password = password,
                                createNew = isCreateAccount
                            )
                            res.onSuccess { msg ->
                                statusMsg = msg
                                pendingSuccessMessage = msg
                                authPhase = AuthStateMachine.onResult(true)
                            }.onFailure { err ->
                                statusMsg = err.localizedMessage ?: context.getString(R.string.auth_err_generic)
                                authPhase = AuthStateMachine.onResult(false)
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.onboarding_connecting))
                    } else {
                        Text(
                            if (isCreateAccount) stringResource(R.string.onboarding_link_save_account)
                            else stringResource(R.string.onboarding_tab_sign_in)
                        )
                    }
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

    if (showPrivacy) {
        Dialog(onDismissRequest = { showPrivacy = false }) {
            Surface(
                shape = RoundedCornerShape(Dimens.radiusLg),
                color = LocalLockedInPalette.current.surface
            ) {
                PrivacyPolicyContent(Modifier.heightIn(max = 560.dp))
            }
        }
    }
    if (showTerms) {
        Dialog(onDismissRequest = { showTerms = false }) {
            Surface(
                shape = RoundedCornerShape(Dimens.radiusLg),
                color = LocalLockedInPalette.current.surface
            ) {
                TermsContent(Modifier.heightIn(max = 560.dp))
            }
        }
    }
}
