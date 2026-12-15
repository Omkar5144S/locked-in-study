package app.omkar.lockedin.nativeui.ui.profile
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.content.FileProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.AcademicStreamId
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.ReferralLogic
import app.omkar.lockedin.nativeui.data.ReferralRepository
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.AppThemeId
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.ProgressSyncCoordinator
import app.omkar.lockedin.nativeui.ui.home.StudyPetPreview
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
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
import app.omkar.lockedin.nativeui.ui.theme.tactileSheetEntrance

private val TARGET_PRESETS = listOf(
    "Class 11 • JEE 2028",
    "Class 12 • JEE 2027",
    "Class 11",
    "Class 12",
    "Dropper",
    "JEE 2028",
    "NEET",
    "Boards",
    "Coding",
    "NEET 2028",
    "Boards / College"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileSheet(
    initialName: String,
    initialTarget: String,
    initialInitials: String,
    initialStreamId: String = AcademicStreamId.SCIENCE_JEE_NEET.id,
    initialCustomStreamName: String = "",
    initialCustomSubjects: String = "",
    totalFocusMinutes: Int,
    streakDays: Int,
    onSave: (
        displayName: String,
        examTarget: String,
        initials: String,
        streamId: String,
        customStreamName: String,
        customSubjectsRaw: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var displayName by remember(initialName) { mutableStateOf(initialName) }
    var examTarget by remember(initialTarget) { mutableStateOf(initialTarget) }
    var initials by remember(initialInitials) { mutableStateOf(initialInitials) }
    var selectedStreamId by remember(initialStreamId) { mutableStateOf(initialStreamId) }
    var customStreamName by remember(initialCustomStreamName) { mutableStateOf(initialCustomStreamName) }
    var customSubjectsRaw by remember(initialCustomSubjects) { mutableStateOf(initialCustomSubjects) }

    val streamChoices = remember {
        listOf(
            AcademicStreams.SCIENCE_STREAM,
            AcademicStreams.COMMERCE_STREAM,
            AcademicStreams.ARTS_STREAM,
            AcademicStreams.CODING_STREAM
        )
    }
    val activeTargetPresets = when (selectedStreamId) {
        AcademicStreamId.COMMERCE.id -> AcademicStreams.COMMERCE_STREAM.targetPresets
        AcademicStreamId.ARTS_HUMANITIES.id -> AcademicStreams.ARTS_STREAM.targetPresets
        AcademicStreamId.CODING_CS_IP.id -> AcademicStreams.CODING_STREAM.targetPresets
        AcademicStreamId.CUSTOM.id -> listOf("Custom Goal", "Self-Study", "Exam Prep", "Certification")
        else -> TARGET_PRESETS
    }

    val context = LocalContext.current
    val economyState by EconomyAndPetStore.state.collectAsState()
    var petRenameInput by remember(economyState.petCustomName, economyState.activePet) {
        mutableStateOf(economyState.petCustomName)
    }
    var showAccountBackupSheet by remember { mutableStateOf(false) }
    var signedInEmail by remember { mutableStateOf(AccountMigrationManager.getSignedInEmail(context)) }
    var justSignedOutLabel by remember { mutableStateOf(false) }
    val signOutCardAlpha = remember { Animatable(1f) }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(showAccountBackupSheet) {
        if (!showAccountBackupSheet) {
            signedInEmail = AccountMigrationManager.getSignedInEmail(context)
        }
    }
    val hasDriveToken = !AccountMigrationManager.getCachedDriveAccessToken(context).isNullOrBlank()

    val previewInitials = initials.ifBlank { deriveInitials(displayName) }.take(2).uppercase()

    GlassModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileSheetEntrance()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.space5, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Avatar + Title Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(IndigoPrimary, IndigoBright)))
                        .border(2.dp, SlateBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = previewInitials,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = displayName.ifBlank { stringResource(R.string.profile_default_name) },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        if (economyState.hasMaxTierBadge) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(AmberDim.copy(alpha = 0.45f))
                                    .border(1.dp, AmberStreak, RoundedCornerShape(50))
                                    .padding(horizontal = Dimens.space2, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.profile_celestial_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberStreak,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = examTarget.ifBlank { stringResource(R.string.profile_default_target) },
                        style = MaterialTheme.typography.bodySmall,
                        color = IndigoBright
                    )
                }
            }

            // Active Companion Evolution & Custom Naming Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(SlateElevated)
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
                    .padding(Dimens.space3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(SlateSurface.copy(alpha = 0.75f))
                        .border(1.dp, IndigoBright.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusMd)),
                    contentAlignment = Alignment.Center
                ) {
                    StudyPetPreview(
                        petId = economyState.activePet,
                        petMood = economyState.petMood,
                        petLevel = economyState.petLevel,
                        modifier = Modifier.size(50.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                    Text(
                        text = stringResource(
                            R.string.profile_pet_level_title,
                            economyState.effectivePetName,
                            economyState.petLevel,
                            economyState.petEvolutionTier.title
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = petRenameInput,
                            onValueChange = { if (it.length <= 24) petRenameInput = it },
                            placeholder = { Text(economyState.activePet.displayName) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val (_, msg) = EconomyAndPetStore.renamePet(context, petRenameInput)
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(stringResource(R.string.profile_rename), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Live Stats Row: Total Focus Minutes + Current Streak
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Timer,
                    iconTint = IndigoBright,
                    badgeBg = IndigoDim.copy(alpha = 0.4f),
                    label = stringResource(R.string.profile_stat_total_focus),
                    value = formatMinutes(totalFocusMinutes),
                    sublabel = stringResource(R.string.profile_stat_mins_logged, totalFocusMinutes)
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.LocalFireDepartment,
                    iconTint = AmberStreak,
                    badgeBg = AmberDim.copy(alpha = 0.35f),
                    label = stringResource(R.string.profile_stat_current_streak),
                    value = if (streakDays == 1) stringResource(R.string.profile_streak_day, streakDays) else stringResource(R.string.profile_streak_days, streakDays),
                    sublabel = if (streakDays > 0) stringResource(R.string.profile_streak_keep_going) else stringResource(R.string.profile_streak_start_today)
                )
            }

            // Editable Display Name + Initials
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { next ->
                        displayName = next.take(36)
                    },
                    label = { Text(stringResource(R.string.profile_display_name)) },
                    placeholder = { Text(stringResource(R.string.profile_default_name)) },
                    singleLine = true,
                    colors = profileTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = initials,
                    onValueChange = { next ->
                        initials = next.filter { it.isLetterOrDigit() }.take(2).uppercase()
                    },
                    label = { Text(stringResource(R.string.profile_badge)) },
                    placeholder = { Text(stringResource(R.string.profile_badge_placeholder)) },
                    singleLine = true,
                    colors = profileTextFieldColors(),
                    modifier = Modifier.width(88.dp)
                )
            }

            // Academic Stream Selector
            Text(
                text = stringResource(R.string.profile_academic_stream),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                streamChoices.forEach { stream ->
                    val selected = selectedStreamId == stream.id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) EmeraldDim.copy(alpha = 0.65f) else SlateElevated)
                            .border(
                                1.dp,
                                if (selected) EmeraldFocus else SlateBorder,
                                RoundedCornerShape(50)
                            )
                            .clickable {
                                selectedStreamId = stream.id
                                if (stream.targetPresets.isNotEmpty()) {
                                    examTarget = stream.targetPresets.first()
                                }
                            }
                            .padding(horizontal = Dimens.space3, vertical = 6.dp)
                    ) {
                        Text(
                            text = stream.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) EmeraldFocus else TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                val isCustomSelected = selectedStreamId == AcademicStreamId.CUSTOM.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isCustomSelected) EmeraldDim.copy(alpha = 0.65f) else SlateElevated)
                        .border(
                            1.dp,
                            if (isCustomSelected) EmeraldFocus else SlateBorder,
                            RoundedCornerShape(50)
                        )
                        .clickable { selectedStreamId = AcademicStreamId.CUSTOM.id }
                        .padding(horizontal = Dimens.space3, vertical = 6.dp)
                ) {
                    Text(
                        text = AcademicStreamId.CUSTOM.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCustomSelected) EmeraldFocus else TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (selectedStreamId == AcademicStreamId.CUSTOM.id) {
                OutlinedTextField(
                    value = customStreamName,
                    onValueChange = { customStreamName = it.take(36) },
                    label = { Text(stringResource(R.string.profile_custom_stream_name)) },
                    placeholder = { Text(stringResource(R.string.profile_custom_stream_placeholder)) },
                    singleLine = true,
                    colors = profileTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customSubjectsRaw,
                    onValueChange = { customSubjectsRaw = it.take(240) },
                    label = { Text(stringResource(R.string.profile_custom_subjects)) },
                    placeholder = { Text(stringResource(R.string.profile_custom_subjects_placeholder)) },
                    singleLine = true,
                    colors = profileTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Editable Class / Exam Target
            OutlinedTextField(
                value = examTarget,
                onValueChange = { examTarget = it.take(48) },
                label = { Text(stringResource(R.string.profile_exam_target)) },
                placeholder = { Text(stringResource(R.string.profile_default_target)) },
                singleLine = true,
                colors = profileTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Quick Target Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                activeTargetPresets.forEach { preset ->
                    val selected = examTarget == preset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) IndigoPrimary else SlateElevated)
                            .border(
                                1.dp,
                                if (selected) IndigoBright else SlateBorder,
                                RoundedCornerShape(50)
                            )
                            .clickable { examTarget = preset }
                            .padding(horizontal = Dimens.space3, vertical = 6.dp)
                    ) {
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) TextPrimary else TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Sign-In & One-Tap Google Drive appDataFolder Backup Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = signOutCardAlpha.value }
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(EmeraldDim.copy(alpha = 0.25f))
                    .border(1.dp, EmeraldFocus.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusMd))
                    .clickable { showAccountBackupSheet = true }
                    .padding(horizontal = Dimens.space3, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(EmeraldFocus.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = stringResource(R.string.profile_cd_drive_backup),
                        tint = EmeraldFocus,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            justSignedOutLabel -> stringResource(R.string.profile_signed_out_label)
                            signedInEmail.isNotBlank() -> stringResource(R.string.profile_signed_in_as, signedInEmail)
                            else -> stringResource(R.string.profile_signin_drive_title)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (signedInEmail.isNotBlank()) {
                            stringResource(R.string.profile_signed_in_subtitle)
                        } else {
                            stringResource(R.string.profile_signin_subtitle)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus
                    )
                }
            }

            // Sign out — hidden for guests; clears Firebase presence token, email, and Drive token
            if (AccountMigrationManager.shouldShowSignOut(signedInEmail)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(SlateElevated)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
                        .clickable {
                            AccountMigrationManager.signOutToGuest(context)
                            signedInEmail = ""
                            justSignedOutLabel = true
                            coroutineScope.launch {
                                val scale = runCatching {
                                    Settings.Global.getFloat(
                                        context.contentResolver,
                                        Settings.Global.ANIMATOR_DURATION_SCALE,
                                        1f
                                    )
                                }.getOrDefault(1f)
                                if (scale > 0f) {
                                    signOutCardAlpha.animateTo(0.6f, tween(140))
                                    signOutCardAlpha.animateTo(1f, tween(140))
                                }
                                kotlinx.coroutines.delay(300L)
                                justSignedOutLabel = false
                            }
                            Toast.makeText(context, context.getString(R.string.profile_signed_out_toast), Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = Dimens.space3, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AmberDim.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExitToApp,
                        contentDescription = stringResource(R.string.profile_sign_out),
                        tint = AmberStreak,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.profile_sign_out),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.profile_sign_out_desc),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            }

            // Curated OLED & Eye-Comfort Theme Switcher
            val economyState by EconomyAndPetStore.state.collectAsState()
            val curatedThemes = listOf(
                AppThemeId.OBSIDIAN_TACTICAL,
                AppThemeId.E_INK_PAPER,
                AppThemeId.NORDIC_SLATE,
                AppThemeId.AMBER_TERMINAL
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.profile_theme_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    curatedThemes.forEach { themeId ->
                        val selected = economyState.activeTheme == themeId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (selected) IndigoPrimary else SlateElevated)
                                .border(
                                    1.dp,
                                    if (selected) IndigoBright else SlateBorder,
                                    RoundedCornerShape(Dimens.radiusSm)
                                )
                                .clickable {
                                    EconomyAndPetStore.purchaseOrSelectTheme(context, themeId)
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = themeId.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) TextPrimary else TextSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Invite Friends (one-level referral, capped at 10)
            val inviteCode = remember(signedInEmail) { ReferralRepository.getMyInviteCode(context) }
            var referralCount by remember { mutableIntStateOf(ReferralRepository.getKnownReferralCount(context)) }
            LaunchedEffect(Unit) {
                val coinsAwarded = ReferralRepository.syncReferrerRewards(context)
                referralCount = ReferralRepository.getKnownReferralCount(context)
                if (coinsAwarded > 0) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.referral_coins_earned_toast, coinsAwarded),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(SlateElevated)
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                    .padding(Dimens.space3),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.referral_card_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.referral_count_badge, referralCount, ReferralLogic.MAX_REFERRALS),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = stringResource(R.string.referral_card_subtitle, ReferralLogic.REFERRAL_REWARD_COINS),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.referral_your_code, inviteCode),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { ReferralRepository.shareInviteCode(context) },
                        shape = RoundedCornerShape(Dimens.radiusXs)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.referral_share_cta), maxLines = 1)
                    }
                }
            }

            // Crash Log Visibility (offline-first, never auto-uploaded)
            val lastCrashDate = remember { app.omkar.lockedin.CrashLogger.getLastCrashDateWithinDays(context, 7) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(SlateElevated)
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                    .clickable {
                        val latest = app.omkar.lockedin.CrashLogger.getLatestCrashFile(context)
                        if (latest == null) {
                            Toast.makeText(context, context.getString(R.string.profile_no_crash_logs), Toast.LENGTH_SHORT).show()
                        } else {
                            try {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    latest
                                )
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.profile_crash_subject))
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, context.getString(R.string.profile_share_crash_log)))
                            } catch (e: Exception) {
                                Toast.makeText(context, context.getString(R.string.profile_crash_share_failed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .padding(horizontal = Dimens.space3, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.profile_share_crash_log),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    if (lastCrashDate != null) {
                        Text(
                            text = stringResource(R.string.profile_last_crash, lastCrashDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = stringResource(R.string.profile_share_crash_log),
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.settings_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = {
                        val cleanName = displayName.trim().ifBlank { context.getString(R.string.profile_default_name) }
                        val cleanTarget = examTarget.trim().ifBlank { context.getString(R.string.profile_default_target) }
                        val cleanInitials = initials.ifBlank { deriveInitials(cleanName) }.take(2).uppercase()
                        onSave(
                            cleanName,
                            cleanTarget,
                            cleanInitials,
                            selectedStreamId,
                            customStreamName.trim(),
                            customSubjectsRaw.trim()
                        )
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IndigoPrimary,
                        contentColor = TextPrimary
                    )
                ) {
                    Text(stringResource(R.string.profile_save), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAccountBackupSheet) {
        OnboardingAuthSheet(
            onDismiss = { showAccountBackupSheet = false },
            onAuthSuccess = { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                ProgressSyncCoordinator.retryNow(context)
            }
        )
    }
}

@Composable
private fun StatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    badgeBg: androidx.compose.ui.graphics.Color,
    label: String,
    value: String,
    sublabel: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(SlateElevated)
            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
            .padding(Dimens.space3),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldFocus.copy(alpha = 0.9f)
        )
    }
}

@Composable
private fun profileTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = IndigoBright,
    unfocusedBorderColor = SlateBorder,
    focusedLabelColor = IndigoBright,
    unfocusedLabelColor = TextSecondary,
    cursorColor = IndigoBright,
    focusedContainerColor = ObsidianBg.copy(alpha = 0.5f),
    unfocusedContainerColor = ObsidianBg.copy(alpha = 0.35f)
)

private fun deriveInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "OM"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts[0].first()}${parts[1].first()}".uppercase()
    }
}

private fun formatMinutes(minutes: Int): String {
    if (minutes < 60) return "${minutes}m"
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}
