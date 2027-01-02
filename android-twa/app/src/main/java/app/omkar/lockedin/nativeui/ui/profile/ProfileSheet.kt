package app.omkar.lockedin.nativeui.ui.profile

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.omkar.lockedin.nativeui.ui.state.NumberTicker
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import app.omkar.lockedin.nativeui.data.ExamCountdownLogic
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.toImageVector
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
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
import androidx.compose.foundation.layout.PaddingValues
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
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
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
    initialClassLevel: String = app.omkar.lockedin.nativeui.data.ClassLevelFilter.DEFAULT_CLASS,
    initialCoachingBatch: String = "",
    totalFocusMinutes: Int,
    streakDays: Int,
    onSave: (
        displayName: String,
        examTarget: String,
        initials: String,
        streamId: String,
        customStreamName: String,
        customSubjectsRaw: String,
        classLevel: String,
        coachingBatch: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var displayName by remember(initialName) { mutableStateOf(initialName) }
    var examTarget by remember(initialTarget) { mutableStateOf(initialTarget) }
    var initials by remember(initialInitials) { mutableStateOf(initialInitials) }
    var selectedStreamId by remember(initialStreamId) { mutableStateOf(initialStreamId) }
    var customStreamName by remember(initialCustomStreamName) { mutableStateOf(initialCustomStreamName) }
    var customSubjectsRaw by remember(initialCustomSubjects) { mutableStateOf(initialCustomSubjects) }
    var selectedClassLevel by remember(initialClassLevel) {
        mutableStateOf(app.omkar.lockedin.nativeui.data.ClassLevelFilter.normalizeClass(initialClassLevel))
    }
    var coachingBatch by remember(initialCoachingBatch) {
        mutableStateOf(app.omkar.lockedin.nativeui.data.ClassLevelFilter.sanitizeCoachingBatch(initialCoachingBatch))
    }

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
    val palette = LocalLockedInPalette.current
    val clipboard = LocalClipboardManager.current
    val motionScale = rememberMotionDurationScale()
    var showAchievementsSheet by remember { mutableStateOf(false) }

    if (showAchievementsSheet) {
        app.omkar.lockedin.nativeui.ui.habits.AchievementsDetailSheet(
            onDismiss = { showAchievementsSheet = false }
        )
    }
    val economyState by EconomyAndPetStore.state.collectAsState()
    var petRenameInput by remember(economyState.petCustomName, economyState.activePet) {
        mutableStateOf(economyState.petCustomName)
    }
    var editExpanded by remember { mutableStateOf(false) }
    var themePickerExpanded by remember { mutableStateOf(false) }
    var showAccountBackupSheet by remember { mutableStateOf(false) }
    var signedInEmail by remember { mutableStateOf(AccountMigrationManager.getSignedInEmail(context)) }
    var justSignedOutLabel by remember { mutableStateOf(false) }
    val signOutCardAlpha = remember { Animatable(1f) }
    val heroEnter = remember { Animatable(if (motionScale <= 0f) 1f else 0f) }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (motionScale > 0f) {
            heroEnter.animateTo(1f, tween((200 * motionScale).toInt().coerceAtLeast(1)))
        }
    }
    LaunchedEffect(showAccountBackupSheet) {
        if (!showAccountBackupSheet) {
            signedInEmail = AccountMigrationManager.getSignedInEmail(context)
        }
    }
    val hasDriveToken = !AccountMigrationManager.getCachedDriveAccessToken(context).isNullOrBlank()
    val daysToExam = remember(context) {
        ExamCountdownLogic.daysUntilExam(
            StudyHistoryStore.getExamDateKey(context),
            StudyHistoryStore.todayKey()
        )
    }

    val previewInitials = initials.ifBlank { deriveInitials(displayName) }.take(2).uppercase()
    val heroBorderBrush = Brush.linearGradient(listOf(palette.primary, palette.accent))
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current

    GlassModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileSheetEntrance()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = Motion.spaceCardPaddingDp.dp,
                    end = Motion.spaceCardPaddingDp.dp,
                    top = Motion.spaceCardGapDp.dp,
                    bottom = Motion.spaceSectionDp.dp
                ),
            verticalArrangement = Arrangement.spacedBy(Motion.spaceSectionDp.dp)
        ) {
            // Identity Header Card (48dp avatar, 16dp horizontal spacing, titleLarge name, bodyMedium subtitle)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = heroEnter.value
                        val s = 0.98f + 0.02f * heroEnter.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(palette.surface1)
                    .border(1.dp, palette.border.copy(alpha = 0.2f), RoundedCornerShape(Dimens.radiusLg))
                    .padding(Motion.spaceCardPaddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(Motion.spaceCardGapDp.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Motion.spaceCardPaddingDp.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(palette.primary, palette.accent)))
                            .border(1.dp, palette.surface0, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = previewInitials,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (palette.isLight) androidx.compose.ui.graphics.Color.White else palette.textPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                        ) {
                            Text(
                                text = displayName.ifBlank { stringResource(R.string.profile_default_name) },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                            text = "Lv.${economyState.petLevel} ${economyState.effectivePetName} · ${economyState.petEvolutionTier.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatProfileSubtitle(
                                classLevel = selectedClassLevel,
                                examTarget = examTarget.ifBlank { stringResource(R.string.profile_default_target) }
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (coachingBatch.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.surface2)
                            .border(1.dp, palette.border.copy(alpha = 0.2f), RoundedCornerShape(50))
                            .padding(horizontal = Motion.SPACE_8, vertical = 4.dp)
                    ) {
                        Text(
                            text = coachingBatch,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Overview section: 2-column grid of stat cards (12dp gap, surfaceContainer bg, 1px hairline border, 16dp padding)
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.profile_section_overview),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(Motion.spaceHeaderBelowDp.dp))
                Column(verticalArrangement = Arrangement.spacedBy(Motion.spaceCardGapDp.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Motion.spaceCardGapDp.dp)
                    ) {
                        StatCard(
                            modifier = Modifier.weight(1f),
                            icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.FOCUS_TIMER.toImageVector(),
                            iconTint = palette.primary,
                            badgeBg = palette.primaryDim,
                            label = "FOCUS",
                            value = formatMinutes(totalFocusMinutes),
                            numericValue = totalFocusMinutes,
                            numericFormat = ::formatMinutes,
                            sublabel = "≈ ${(totalFocusMinutes / 25).coerceAtLeast(0)} sessions"
                        )
                        StatCard(
                            modifier = Modifier.weight(1f),
                            icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.STREAK.toImageVector(),
                            iconTint = palette.accent,
                            badgeBg = palette.accent.copy(alpha = 0.16f),
                            label = "STREAK",
                            value = "${streakDays}d",
                            numericValue = streakDays,
                            numericFormat = { "${it}d" },
                            sublabel = if (streakDays > 0) "Active" else "Start today"
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Motion.spaceCardGapDp.dp)
                    ) {
                        StatCard(
                            modifier = Modifier.weight(1f),
                            icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.CALENDAR.toImageVector(),
                            iconTint = palette.success,
                            badgeBg = palette.secondaryDim,
                            label = "EXAM",
                            value = if (daysToExam != null) "${daysToExam}d" else "—",
                            numericValue = daysToExam,
                            numericFormat = { "${it}d" },
                            sublabel = if (daysToExam != null) "Days left" else "Set date"
                        )
                        StatCard(
                            modifier = Modifier
                                .weight(1f)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "View badges and achievements"
                                }
                                .clickable(role = Role.Button, onClickLabel = "View badges") {
                                    runCatching { Haptics.select(view) }
                                    showAchievementsSheet = true
                                },
                            icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.STREAK.toImageVector(),
                            iconTint = palette.accent,
                            badgeBg = palette.accent.copy(alpha = 0.16f),
                            label = "BADGES",
                            value = "View",
                            numericValue = null,
                            numericFormat = { it.toString() },
                            sublabel = "Achievements"
                        )
                    }
                }
            }

            // Appearance & Account section header
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Motion.spaceHeaderBelowDp.dp)
            ) {
                Text(
                    text = stringResource(R.string.profile_section_appearance),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // W5 Appearance Preview Strip: Current Theme swatch + Equipped Pet mini-preview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, palette.border.copy(alpha = 0.2f), RoundedCornerShape(Dimens.radiusMd))
                    .semantics {
                        role = Role.Button
                        stateDescription = if (themePickerExpanded) "Expanded" else "Collapsed"
                    }
                    .clickable(role = Role.Button, onClickLabel = "Toggle theme picker") {
                        Haptics.select(view)
                        themePickerExpanded = !themePickerExpanded
                    }
                    .padding(horizontal = Motion.spaceCardPaddingDp.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
            ) {
                app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                    icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.PALETTE,
                    contentDescription = null,
                    tint = palette.primary,
                    size = 18.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.profile_theme_overline),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                    Text(
                        text = economyState.activeTheme.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(palette.primary))
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(palette.accent))
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(palette.surface2)
                        .border(1.dp, palette.primary.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusSm)),
                    contentAlignment = Alignment.Center
                ) {
                    StudyPetPreview(
                        petId = economyState.activePet,
                        petMood = economyState.petMood,
                        petLevel = economyState.petLevel,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = themePickerExpanded,
                enter = fadeIn(Motion.fast) + expandVertically(
                    spring(dampingRatio = Motion.GENTLE_DAMPING, stiffness = Motion.GENTLE_STIFFNESS)
                ),
                exit = fadeOut(Motion.fast) + shrinkVertically(
                    spring(dampingRatio = Motion.GENTLE_DAMPING, stiffness = Motion.GENTLE_STIFFNESS)
                )
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    AppThemeId.PREMIUM_THEMES.forEach { themeId ->
                        val selected = economyState.activeTheme == themeId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (selected) palette.primary else palette.surface2)
                                .border(1.dp, if (selected) palette.primary else palette.border, RoundedCornerShape(Dimens.radiusSm))
                                .semantics {
                                    role = Role.Button
                                    stateDescription = if (selected) "Selected" else "Not selected"
                                }
                                .clickable(role = Role.Button) {
                                    runCatching { Haptics.select(view) }
                                    EconomyAndPetStore.purchaseOrSelectTheme(context, themeId)
                                }
                                .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_8)
                        ) {
                            Text(
                                text = themeId.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected && !palette.isLight) palette.surface0 else if (selected) androidx.compose.ui.graphics.Color.White else palette.textSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // W5 Collapsible "Edit Profile" Section (default collapsed; all existing fields preserved)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(palette.surface1)
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
                    .semantics {
                        role = Role.Button
                        stateDescription = if (editExpanded) "Expanded" else "Collapsed"
                    }
                    .clickable(role = Role.Button, onClickLabel = "Toggle profile editor") {
                        Haptics.select(view)
                        editExpanded = !editExpanded
                    }
                    .padding(horizontal = Motion.SPACE_12, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.profile_edit_toggle),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                    icon = if (editExpanded) app.omkar.lockedin.nativeui.ui.theme.IconKey.EXPAND_LESS else app.omkar.lockedin.nativeui.ui.theme.IconKey.EXPAND_MORE,
                    contentDescription = if (editExpanded) "Collapse" else "Expand",
                    tint = palette.textSecondary
                )
            }

            AnimatedVisibility(
                visible = editExpanded,
                enter = fadeIn(Motion.fast) + expandVertically(
                    spring(dampingRatio = Motion.GENTLE_DAMPING, stiffness = Motion.GENTLE_STIFFNESS)
                ),
                exit = fadeOut(Motion.fast) + shrinkVertically(
                    spring(dampingRatio = Motion.GENTLE_DAMPING, stiffness = Motion.GENTLE_STIFFNESS)
                )
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Companion Rename
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusMd))
                            .background(palette.surface2)
                            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
                            .padding(Dimens.space3),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                            Text(
                                text = stringResource(
                                    R.string.profile_pet_level_title,
                                    economyState.effectivePetName,
                                    economyState.petLevel,
                                    economyState.petEvolutionTier.title
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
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

            // Editable Display Name + Initials
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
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
                            .semantics {
                                role = Role.Button
                                stateDescription = if (selected) "Selected" else "Not selected"
                            }
                            .clickable(role = Role.Button) {
                                runCatching { Haptics.select(view) }
                                selectedStreamId = stream.id
                                if (stream.targetPresets.isNotEmpty()) {
                                    examTarget = stream.targetPresets.first()
                                }
                            }
                            .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_4)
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
                        .semantics {
                            role = Role.Button
                            stateDescription = if (isCustomSelected) "Selected" else "Not selected"
                        }
                        .clickable(role = Role.Button) {
                            runCatching { Haptics.select(view) }
                            selectedStreamId = AcademicStreamId.CUSTOM.id
                        }
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_4)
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

            // Milestone V: class level selector + optional coaching/batch.
            Column(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                Text(
                    text = stringResource(R.string.profile_class_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    listOf(
                        app.omkar.lockedin.nativeui.data.ClassLevelFilter.CLASS_11 to stringResource(R.string.profile_class_11),
                        app.omkar.lockedin.nativeui.data.ClassLevelFilter.CLASS_12 to stringResource(R.string.profile_class_12)
                    ).forEach { (value, label) ->
                        val selected = selectedClassLevel == value
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) LocalLockedInPalette.current.primary else SlateElevated)
                                .border(
                                    1.dp,
                                    if (selected) LocalLockedInPalette.current.primaryBright else SlateBorder,
                                    RoundedCornerShape(50)
                                )
                                .semantics {
                                    role = Role.Button
                                    stateDescription = if (selected) "Selected" else "Not selected"
                                }
                                .clickable(role = Role.Button) {
                                    runCatching { Haptics.select(view) }
                                    selectedClassLevel = value
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) TextPrimary else TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = coachingBatch,
                onValueChange = {
                    coachingBatch = app.omkar.lockedin.nativeui.data.ClassLevelFilter
                        .sanitizeCoachingBatch(it)
                },
                label = { Text(stringResource(R.string.profile_coaching_batch)) },
                placeholder = { Text(stringResource(R.string.profile_coaching_batch_placeholder)) },
                singleLine = true,
                colors = profileTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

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
                            .background(if (selected) palette.primary else palette.surface2)
                            .border(
                                1.dp,
                                if (selected) palette.primaryBright else palette.border,
                                RoundedCornerShape(50)
                            )
                            .semantics {
                                role = Role.Button
                                stateDescription = if (selected) "Selected" else "Not selected"
                            }
                            .clickable(role = Role.Button) {
                                runCatching { Haptics.select(view) }
                                examTarget = preset
                            }
                            .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_4)
                    ) {
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.textPrimary else palette.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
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
                    .semantics {
                        role = Role.Button
                        contentDescription = "Open account backup and sync"
                    }
                    .clickable(role = Role.Button, onClickLabel = "Open account backup") {
                        runCatching { Haptics.select(view) }
                        showAccountBackupSheet = true
                    }
                    .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(EmeraldFocus.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                        icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.PROFILE,
                        contentDescription = stringResource(R.string.profile_cd_drive_backup),
                        tint = EmeraldFocus,
                        size = 18.dp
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
                        color = palette.textPrimary,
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
                        .background(palette.surface2)
                        .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
                        .semantics {
                            role = Role.Button
                            contentDescription = "Sign out to guest mode"
                        }
                        .clickable(role = Role.Button, onClickLabel = "Sign out") {
                            runCatching { Haptics.select(view) }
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
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
                ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AmberDim.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                        icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.LOGOUT,
                        contentDescription = stringResource(R.string.profile_sign_out),
                        tint = AmberStreak,
                        size = 18.dp
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.profile_sign_out),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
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
            Column(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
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
                                .background(if (selected) LocalLockedInPalette.current.primary else SlateElevated)
                                .border(
                                    1.dp,
                                    if (selected) LocalLockedInPalette.current.primaryBright else SlateBorder,
                                    RoundedCornerShape(Dimens.radiusSm)
                                )
                                .semantics {
                                    role = Role.Button
                                    stateDescription = if (selected) "Selected" else "Not selected"
                                }
                                .clickable(role = Role.Button) {
                                    runCatching { Haptics.select(view) }
                                    EconomyAndPetStore.purchaseOrSelectTheme(context, themeId)
                                }
                                .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_8)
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
            var showFriendsSheet by remember { mutableStateOf(false) }
            var showGuildSheet by remember { mutableStateOf(false) }
            var showBodyDetailSheet by remember { mutableStateOf(false) }
            var referralCount by remember { mutableIntStateOf(ReferralRepository.getKnownReferralCount(context)) }
            LaunchedEffect(Unit) {
                val syncResult = ReferralRepository.syncReferrerRewards(context)
                referralCount = ReferralRepository.getKnownReferralCount(context)
                if (syncResult.success && syncResult.coinsAwarded > 0) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.referral_coins_earned_toast, syncResult.coinsAwarded),
                        Toast.LENGTH_SHORT
                    ).show()
                } else if (!syncResult.success && !syncResult.error.isNullOrBlank() &&
                    ReferralRepository.shouldShowErrorToast()
                ) {
                    Toast.makeText(context, syncResult.error, Toast.LENGTH_SHORT).show()
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(SlateElevated)
                    .border(1.dp, LocalLockedInPalette.current.primary.copy(alpha = 0.22f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(Dimens.space3),
                verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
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
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(inviteCode))
                                Toast.makeText(context, "Invite code copied", Toast.LENGTH_SHORT).show()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(Dimens.radiusXs)
                        ) {
                            app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                                icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.COPY,
                                contentDescription = "Copy invite code",
                                size = 16.dp
                            )
                        }
                        OutlinedButton(
                            onClick = { ReferralRepository.shareInviteCode(context) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(Dimens.radiusXs)
                        ) {
                            app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                                icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.SHARE,
                                contentDescription = null, // decorative
                                size = 16.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.referral_share_cta), maxLines = 1, softWrap = false)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showFriendsSheet = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(Dimens.radiusXs)
                    ) {
                        Text(stringResource(R.string.friends_add_cta), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showGuildSheet = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(Dimens.radiusXs)
                    ) {
                        Text(stringResource(R.string.guild_entry_cta), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = { showBodyDetailSheet = true },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(Dimens.radiusXs)
                ) {
                    Text(stringResource(R.string.body_tile_title), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
            if (showFriendsSheet) {
                FriendsSheet(onDismiss = { showFriendsSheet = false })
            }
            if (showGuildSheet) {
                GuildSheet(onDismiss = { showGuildSheet = false })
            }
            if (showBodyDetailSheet) {
                app.omkar.lockedin.nativeui.ui.body.BodyDetailSheet(
                    onDismiss = { showBodyDetailSheet = false }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.settings_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val saveInteraction = remember { MutableInteractionSource() }
                val savePressed by saveInteraction.collectIsPressedAsState()
                val saveScale by animateFloatAsState(
                    targetValue = if (savePressed && !reducedMotion) Motion.pressScale else 1f,
                    animationSpec = if (reducedMotion) snap() else Motion.springSnappy,
                    label = "profile_save_scale"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = saveScale
                            scaleY = saveScale
                        }
                ) {
                    app.omkar.lockedin.nativeui.ui.theme.PremiumGradientButton(
                        text = stringResource(R.string.profile_save),
                        onClick = {
                            Haptics.confirm(view)
                            val cleanName = displayName.trim().ifBlank { context.getString(R.string.profile_default_name) }
                        val cleanTarget = examTarget.trim().ifBlank { context.getString(R.string.profile_default_target) }
                        val cleanInitials = initials.ifBlank { deriveInitials(cleanName) }.take(2).uppercase()
                        onSave(
                            cleanName,
                            cleanTarget,
                            cleanInitials,
                            selectedStreamId,
                            customStreamName.trim(),
                            customSubjectsRaw.trim(),
                            selectedClassLevel,
                            coachingBatch
                        )
                        },
                        topColor = palette.primary,
                        bottomColor = palette.primary.copy(alpha = 0.8f),
                        modifier = Modifier.fillMaxWidth()
                    )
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
    modifier: Modifier = Modifier,
    numericValue: Int? = null,
    numericFormat: (Int) -> String = { it.toString() }
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, palette.border.copy(alpha = 0.2f), RoundedCornerShape(Dimens.radiusMd))
            .padding(Motion.spaceCardPaddingDp.dp),
        verticalArrangement = Arrangement.spacedBy(Motion.spaceHeaderBelowDp.dp)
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
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp)) // decorative
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (numericValue != null) {
            NumberTicker(
                value = numericFormat(numericValue),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        } else {
            NumberTicker(
                value = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        }
        Text(
            text = sublabel,
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldFocus.copy(alpha = 0.9f)
        )
    }
}

@Composable
private fun profileTextFieldColors(): androidx.compose.material3.TextFieldColors {
    val palette = LocalLockedInPalette.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedBorderColor = palette.primaryBright,
        unfocusedBorderColor = palette.border,
        focusedLabelColor = palette.primaryBright,
        unfocusedLabelColor = palette.textSecondary,
        cursorColor = palette.primaryBright,
        focusedContainerColor = palette.surface0.copy(alpha = 0.5f),
        unfocusedContainerColor = palette.surface0.copy(alpha = 0.35f)
    )
}

/** v3.3.0.8.1.1 G1a: Avoid duplicate "Class 11 · Class 11 • JEE 2028" subtitle. */
internal fun formatProfileSubtitle(classLevel: String, examTarget: String): String {
    val cleanClass = classLevel.trim()
    val cleanTarget = examTarget.trim()
    if (cleanClass.isEmpty()) return cleanTarget
    if (cleanTarget.isEmpty()) return "Class $cleanClass"
    val prefix = "Class $cleanClass"
    return if (cleanTarget.startsWith(prefix, ignoreCase = true)) {
        cleanTarget
    } else {
        "$prefix · $cleanTarget"
    }
}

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
