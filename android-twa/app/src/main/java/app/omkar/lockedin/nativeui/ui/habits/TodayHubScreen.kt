package app.omkar.lockedin.nativeui.ui.habits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import app.omkar.lockedin.nativeui.ui.state.SkeletonShimmer
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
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
    senseiSuggestion: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf(TodayHubSnapshot()) }
    var loaded by remember { mutableStateOf(false) }
    var aiSuggestion by remember { mutableStateOf(senseiSuggestion) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(context, resumeTick) {
        snapshot = withContext(Dispatchers.IO) {
            TodayHubLogic.loadSnapshot(context)
        }
        loaded = true
    }

    LaunchedEffect(context, resumeTick, senseiSuggestion) {
        if (!senseiSuggestion.isNullOrBlank()) {
            aiSuggestion = senseiSuggestion
        } else {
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
            .padding(horizontal = windowSize.contentHorizontalPaddingDp.dp, vertical = Dimens.space3),
        verticalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        if (!loaded) {
            repeat(3) {
                SkeletonShimmer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp),
                    cornerRadius = Dimens.radiusMd
                )
            }
        } else if (!snapshot.hasAnyHistory) {
            Surface(
                shape = RoundedCornerShape(Dimens.radiusMd),
                color = palette.surface1,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.today_hub_empty_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary,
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
            // a. Streak card
            val hasStreak = snapshot.currentStreak > 0
            Surface(
                shape = RoundedCornerShape(Dimens.radiusMd),
                color = if (hasStreak) palette.primary.copy(alpha = 0.1f) else palette.surface1,
                border = BorderStroke(
                    1.dp,
                    if (hasStreak) palette.primary.copy(alpha = 0.35f) else palette.border
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (hasStreak) {
                                stringResource(R.string.today_hub_streak_active, snapshot.currentStreak)
                            } else {
                                stringResource(R.string.today_hub_streak_zero)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.today_hub_streak_longest, snapshot.longestStreak),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    if (hasStreak) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            // b. Due cards block
            Surface(
                shape = RoundedCornerShape(Dimens.radiusMd),
                color = palette.surface1,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (snapshot.dueCardCount > 0) {
                        Text(
                            text = stringResource(R.string.today_hub_due_cards, snapshot.dueCardCount),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = onReviewNow) {
                            Text(stringResource(R.string.today_hub_review_now))
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.today_hub_all_caught_up),
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            // c. Recent errors block
            if (snapshot.recentErrors.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    color = palette.surface1,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.today_hub_struggled_with),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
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

            // d. Suggested focus block (+ optional G4 Sensei line)
            Surface(
                shape = RoundedCornerShape(Dimens.radiusMd),
                color = palette.surface1,
                border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.today_hub_suggested_focus),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!aiSuggestion.isNullOrBlank()) {
                        Text(
                            text = aiSuggestion.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = palette.textSecondary
                        )
                    }
                    Text(
                        text = snapshot.suggestedFocus.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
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
                    }
                }
            }

            // e. Next chapter block
            snapshot.nextChapter?.let { next ->
                Surface(
                    shape = RoundedCornerShape(Dimens.radiusMd),
                    color = palette.surface1,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChapter(next.chapterId) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.today_hub_next_up, next.chapterId),
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = next.statusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = palette.textSecondary
                        )
                    }
                }
            }
        }

        // f. Quick actions row
        Text(
            text = stringResource(R.string.today_hub_quick_actions),
            style = MaterialTheme.typography.labelLarge,
            color = palette.textSecondary,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                onClick = onOpenNotes,
                modifier = Modifier.weight(1f)
            )
            TodayQuickActionButton(
                icon = Icons.Rounded.Bookmark,
                label = stringResource(R.string.today_hub_quick_cheat_sheet),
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
        Spacer(Modifier.height(16.dp))
    }
}

internal val TODAY_QUICK_ACTION_CONTENT_PADDING = PaddingValues(horizontal = 4.dp, vertical = 8.dp)

@Composable
private fun TodayQuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val view = LocalView.current
    OutlinedButton(
        onClick = {
            runCatching { Haptics.select(view) }
            onClick()
        },
        shape = RoundedCornerShape(Dimens.radiusSm),
        border = BorderStroke(1.dp, palette.border),
        contentPadding = TODAY_QUICK_ACTION_CONTENT_PADDING,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = palette.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
