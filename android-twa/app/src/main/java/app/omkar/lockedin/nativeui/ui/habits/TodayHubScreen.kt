package app.omkar.lockedin.nativeui.ui.habits

import app.omkar.lockedin.nativeui.haptics.hapticClickable

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.state.SkeletonShimmer
import app.omkar.lockedin.nativeui.ui.theme.ElevationLevel
import app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles
import app.omkar.lockedin.nativeui.ui.theme.LocalRadius
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing
import app.omkar.lockedin.nativeui.ui.theme.NoiseOverlay
import app.omkar.lockedin.nativeui.ui.theme.elevationSurface
import app.omkar.lockedin.nativeui.ui.theme.heroGradientWash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * v3.4.1.6 G2: Daily ritual landing hub — streak, due cards, recent errors,
 * deterministic suggested focus (+ optional G4 Sensei line), next chapter, and quick actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayHubScreen(
    onStartFocus: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenCheatSheet: () -> Unit,
    onOpenSensei: () -> Unit,
    onReviewNow: () -> Unit,
    onOpenErrorTag: (cardId: String, label: String) -> Unit,
    onOpenChapter: (chapterId: String) -> Unit,
    onOpenByokSettings: () -> Unit = {},
    senseiSuggestion: String? = null,
    snapshotOverride: TodayHubSnapshot? = null,
    @VisibleForTesting frozenStreakGlowAlpha: Float? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val roles = LocalColorRoles.current
    val spacing = LocalSpacing.current
    val radius = LocalRadius.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    val (initialSnapshot, initialLoaded) = remember(snapshotOverride) {
        resolveInitialTodayHubState(snapshotOverride)
    }
    var snapshot by remember(snapshotOverride) { mutableStateOf(initialSnapshot) }
    var loaded by remember(snapshotOverride) { mutableStateOf(initialLoaded) }
    var aiSuggestion by remember { mutableStateOf(senseiSuggestion) }
    var showAchievementsSheet by remember { mutableStateOf(false) }
    val showInvalidKeyBanner by app.omkar.lockedin.nativeui.ai.AiDiagnostics.invalidKeyBannerVisible.collectAsState()

    if (showAchievementsSheet) {
        AchievementsDetailSheet(onDismiss = { showAchievementsSheet = false })
    }

    if (shouldObserveTodayHubLifecycle(snapshotOverride)) {
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    resumeTick++
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }

    LaunchedEffect(context, resumeTick, snapshotOverride) {
        if (snapshotOverride != null) {
            snapshot = snapshotOverride
            loaded = true
            return@LaunchedEffect
        }
        snapshot = withContext(Dispatchers.IO) {
            TodayHubLogic.loadSnapshot(context)
        }
        loaded = true
    }

    LaunchedEffect(context, resumeTick, senseiSuggestion, snapshotOverride) {
        if (!senseiSuggestion.isNullOrBlank()) {
            aiSuggestion = senseiSuggestion
        } else if (snapshotOverride == null) {
            val fetched = withContext(Dispatchers.IO) {
                app.omkar.lockedin.nativeui.habits.SenseiSuggestionEngine.getOrFetchDailySuggestion(context)
            }
            if (!fetched.isNullOrBlank()) {
                aiSuggestion = fetched
            }
        }
    }

    val windowSize = LocalWindowSize.current
    val maxWidthModifier = windowSize.maxContentWidthDp?.let { Modifier.widthIn(max = it.dp) } ?: Modifier
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .then(maxWidthModifier)
            .padding(horizontal = windowSize.contentHorizontalPaddingDp.dp, vertical = spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.m)
    ) {
        if (showInvalidKeyBanner) {
            app.omkar.lockedin.nativeui.ui.ai.InvalidByokKeyBanner(
                onOpenSettings = onOpenByokSettings,
                onDismiss = { app.omkar.lockedin.nativeui.ai.AiDiagnostics.dismissInvalidKey() }
            )
        }
        if (!loaded) {
            repeat(3) {
                SkeletonShimmer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp),
                    cornerRadius = radius.l
                )
            }
        } else if (!snapshot.hasAnyHistory) {
            val emptyShape = RoundedCornerShape(radius.l)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .elevationSurface(
                        level = ElevationLevel.L1,
                        shape = emptyShape,
                        surfaceColor = roles.surface,
                        borderColor = roles.outline
                    )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.m)
                ) {
                    Text(
                        text = stringResource(R.string.today_hub_empty_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = roles.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = onStartFocus,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.today_hub_quick_focus))
                    }
                }
            }
        } else {
            // a. Streak hero card (L2 + hero gradient wash + subtle noise overlay + breathing glow)
            val hasStreak = snapshot.currentStreak > 0
            val reducedMotion = LocalReducedMotion.current
            val heroShape = RoundedCornerShape(radius.l)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .elevationSurface(
                        level = ElevationLevel.L2,
                        shape = heroShape,
                        surfaceColor = if (hasStreak) roles.primary.copy(alpha = 0.10f) else roles.surface,
                        borderColor = if (hasStreak) roles.primary.copy(alpha = 0.35f) else roles.outline
                    )
                    .clip(heroShape)
                    .heroGradientWash(deltaFraction = 0.03f)
                    .hapticClickable {
                        showAchievementsSheet = true
                    }
            ) {
                if (hasStreak && (!reducedMotion || frozenStreakGlowAlpha != null)) {
                    StreakBreathingGlowLayer(
                        accentColor = roles.primary.copy(alpha = 0.14f),
                        freezeAlpha = frozenStreakGlowAlpha,
                        modifier = Modifier.matchParentSize()
                    )
                }
                NoiseOverlay(
                    modifier = Modifier.matchParentSize(),
                    alpha = 0.04f
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.l),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        Text(
                            text = if (hasStreak) {
                                stringResource(R.string.today_hub_streak_active, snapshot.currentStreak)
                            } else {
                                stringResource(R.string.today_hub_streak_zero)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = roles.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.today_hub_streak_longest, snapshot.longestStreak),
                            style = MaterialTheme.typography.bodySmall,
                            color = roles.onSurfaceVariant
                        )
                    }
                    if (hasStreak) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = roles.primary,
                            modifier = Modifier.size(spacing.xxl)
                        )
                    }
                }
            }

            // b. Due cards block (L1)
            val cardShape = RoundedCornerShape(radius.l)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .elevationSurface(
                        level = ElevationLevel.L1,
                        shape = cardShape,
                        surfaceColor = roles.surface,
                        borderColor = roles.outline
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.l),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (snapshot.dueCardCount > 0) {
                        Text(
                            text = stringResource(R.string.today_hub_due_cards, snapshot.dueCardCount),
                            style = MaterialTheme.typography.titleMedium,
                            color = roles.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = onReviewNow) {
                            Text(stringResource(R.string.today_hub_review_now))
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.s)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = roles.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (snapshot.totalRevisionCards > 0 && snapshot.nextDueInHours != null) {
                                    stringResource(R.string.today_hub_all_caught_up_next, snapshot.nextDueInHours!!)
                                } else {
                                    stringResource(R.string.today_hub_all_caught_up)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = roles.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // c. Recent errors block (L1)
            if (snapshot.recentErrors.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .elevationSurface(
                            level = ElevationLevel.L1,
                            shape = cardShape,
                            surfaceColor = roles.surface,
                            borderColor = roles.outline
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.l),
                        verticalArrangement = Arrangement.spacedBy(spacing.s)
                    ) {
                        Text(
                            text = stringResource(R.string.today_hub_struggled_with),
                            style = MaterialTheme.typography.titleSmall,
                            color = roles.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.s),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            snapshot.recentErrors.forEach { chip ->
                                key(chip.cardId, chip.label) {
                                    val onChipClick = remember(chip.cardId, chip.label, onOpenErrorTag) {
                                        { onOpenErrorTag(chip.cardId, "error tag: ${chip.label}") }
                                    }
                                    AssistChip(
                                        onClick = onChipClick,
                                        label = {
                                            Text(
                                                text = chip.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // d. Suggested focus block (+ optional G4 Sensei line) (L1)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .elevationSurface(
                        level = ElevationLevel.L1,
                        shape = cardShape,
                        surfaceColor = roles.surface,
                        borderColor = roles.primary.copy(alpha = 0.25f)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(spacing.l),
                    verticalArrangement = Arrangement.spacedBy(spacing.s)
                ) {
                    Text(
                        text = stringResource(R.string.today_hub_suggested_focus),
                        style = MaterialTheme.typography.labelLarge,
                        color = roles.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!aiSuggestion.isNullOrBlank()) {
                        Text(
                            text = aiSuggestion.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = roles.onSurfaceVariant
                        )
                    }
                    Text(
                        text = snapshot.suggestedFocus.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = roles.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = {
                            when (snapshot.suggestedFocus.action) {
                                SuggestedFocusAction.REVIEW_CARDS -> onReviewNow()
                                SuggestedFocusAction.WORK_ON_ERROR -> {
                                    val firstErr = snapshot.recentErrors.firstOrNull()
                                    if (firstErr != null) {
                                        onOpenErrorTag(firstErr.cardId, "error tag: ${firstErr.label}")
                                    } else {
                                        onStartFocus()
                                    }
                                }
                                SuggestedFocusAction.CONTINUE_CHAPTER -> {
                                    val ch = snapshot.nextChapter?.chapterId.orEmpty()
                                    if (ch.isNotBlank()) onOpenChapter(ch) else onStartFocus()
                                }
                                SuggestedFocusAction.START_FOCUS -> onStartFocus()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.today_hub_start_cta))
                        Spacer(Modifier.size(6.dp))
                        FocusSuggestionArrow(reducedMotion = reducedMotion)
                    }
                }
            }

            // e. Next chapter block (L1)
            snapshot.nextChapter?.let { next ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .elevationSurface(
                            level = ElevationLevel.L1,
                            shape = cardShape,
                            surfaceColor = roles.surface,
                            borderColor = roles.outline
                        )
                        .hapticClickable { onOpenChapter(next.chapterId) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.l),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.today_hub_next_up, next.chapterId),
                                style = MaterialTheme.typography.titleSmall,
                                color = roles.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = next.statusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = roles.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = roles.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // f. Quick actions row
        Text(
            text = stringResource(R.string.today_hub_quick_actions),
            style = MaterialTheme.typography.labelLarge,
            color = roles.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.s)
        ) {
            TodayQuickActionButton(
                icon = Icons.Rounded.Timer,
                label = stringResource(R.string.today_hub_quick_focus),
                onClick = onStartFocus,
                modifier = Modifier.weight(1f)
            )
            TodayQuickActionButton(
                icon = Icons.Rounded.MenuBook,
                label = stringResource(R.string.today_hub_quick_notes),
                enabled = !loaded || snapshot.hasNotes,
                tooltip = if (loaded && !snapshot.hasNotes) stringResource(R.string.today_hub_empty_tooltip) else null,
                onClick = onOpenNotes,
                modifier = Modifier.weight(1f)
            )
            TodayQuickActionButton(
                icon = Icons.Rounded.Bookmark,
                label = stringResource(R.string.today_hub_quick_cheat_sheet),
                enabled = !loaded || snapshot.hasCheatSheetItems,
                tooltip = if (loaded && !snapshot.hasCheatSheetItems) stringResource(R.string.today_hub_empty_tooltip) else null,
                onClick = onOpenCheatSheet,
                modifier = Modifier.weight(1f)
            )
            TodayQuickActionButton(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.today_hub_quick_sensei),
                onClick = onOpenSensei,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(spacing.l))
    }
}

internal val TODAY_QUICK_ACTION_CONTENT_PADDING = PaddingValues(horizontal = 4.dp, vertical = 8.dp)

@Composable
private fun StreakBreathingGlowLayer(
    accentColor: Color,
    modifier: Modifier = Modifier,
    freezeAlpha: Float? = null
) {
    val glowAlpha = if (freezeAlpha != null) {
        freezeAlpha.coerceIn(0f, 1f)
    } else {
        val transition = rememberInfiniteTransition(label = "today_streak_glow")
        transition.animateFloat(
            initialValue = 0.6f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3000, easing = EaseInOut),
                repeatMode = RepeatMode.Reverse
            ),
            label = "today_streak_glow_alpha"
        ).value
    }
    Box(
        modifier = modifier
            .graphicsLayer { alpha = glowAlpha }
            .background(accentColor)
    )
}

@Composable
private fun FocusSuggestionArrow(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    if (reducedMotion) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            modifier = modifier.size(18.dp)
        )
        return
    }
    val maxShiftPx = with(LocalDensity.current) { 4.dp.toPx() }
    val transition = rememberInfiniteTransition(label = "today_focus_arrow")
    val shiftPx = transition.animateFloat(
        initialValue = 0f,
        targetValue = maxShiftPx,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "today_focus_arrow_tx"
    )
    Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
        contentDescription = null,
        modifier = modifier
            .size(18.dp)
            .graphicsLayer { translationX = shiftPx.value }
    )
}

@Composable
private fun TodayQuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tooltip: String? = null
) {
    val roles = LocalColorRoles.current
    val radius = LocalRadius.current
    val spacing = LocalSpacing.current
    val view = LocalView.current
    OutlinedButton(
        onClick = {
            if (enabled) {
                runCatching { Haptics.select(view) }
                onClick()
            }
        },
        enabled = enabled,
        shape = RoundedCornerShape(radius.m),
        border = BorderStroke(1.dp, if (enabled) roles.outline else roles.outlineVariant),
        contentPadding = TODAY_QUICK_ACTION_CONTENT_PADDING,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (tooltip != null) "$label ($tooltip)" else label,
                tint = if (enabled) roles.primary else roles.onSurfaceMuted,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) roles.onSurface else roles.onSurfaceMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
