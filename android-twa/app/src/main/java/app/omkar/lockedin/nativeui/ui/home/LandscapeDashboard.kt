package app.omkar.lockedin.nativeui.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.DailyMissionEngine
import app.omkar.lockedin.nativeui.data.TodaySnapshot
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInRaised
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.adaptiveLayoutMetrics
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ui.theme.tabular

/** Landscape home: 32/38/30 three-column bento grid, no scrolling, one viewport. */
@Composable
fun LandscapeDashboard(
    uiState: FocusUiState,
    reducedMotion: Boolean = false,
    microGoal: String = "",
    today: TodaySnapshot = TodaySnapshot(),
    onOpenMission: (DailyMissionEngine.Mission) -> Unit = {},
    lastVideoId: String?,
    lastVideoTitle: String?,
    onSelectPreset: (FocusPreset) -> Unit = {},
    onUpdateSubjectTag: (String) -> Unit = {},
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onAcceptStreakRecovery: () -> Unit,
    onOpenDailyPyq: () -> Unit,
    onOpenStudyTab: () -> Unit,
    onContinueLecture: (String) -> Unit,
    onOpenUsage: () -> Unit,
    currentDateLabel: String = "",
    modifier: Modifier = Modifier
) {
    val haptics = rememberLockedInHaptics()
    val hasLecture = !lastVideoId.isNullOrBlank() && !lastVideoTitle.isNullOrBlank()
    val recoveryAvailable = uiState.remainingMonthlyRecoveries > 0
    val windowSize = LocalWindowSize.current
    val screenWidthDp = windowSize.widthDp
    val screenHeightDp = windowSize.heightDp
    val isShortLandscape = screenHeightDp < 420
    val metrics = adaptiveLayoutMetrics(screenWidthDp)
    val gutter = if (isShortLandscape) (metrics.gutterDp * 0.7f).coerceAtLeast(6f).dp else metrics.gutterDp.dp

    Box(modifier = modifier.fillMaxSize()) {
        if (currentDateLabel.isNotBlank()) {
            val palette = LocalLockedInPalette.current
            Text(
                text = currentDateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(start = if (isShortLandscape) 10.dp else 14.dp, top = 6.dp)
            )
        }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .statusBarsPadding()
            .padding(
                start = if (isShortLandscape) 8.dp else 12.dp,
                end = if (isShortLandscape) 8.dp else 12.dp,
                top = if (currentDateLabel.isNotBlank()) (if (isShortLandscape) 22.dp else 26.dp) else (if (isShortLandscape) 4.dp else 8.dp),
                bottom = if (isShortLandscape) 4.dp else 8.dp
            ),
        horizontalArrangement = Arrangement.spacedBy(gutter)
    ) {
        // Column 1 (32%): Kinetic Focus Engine
        Column(
            modifier = Modifier
                .weight(FocusEngineLogic.COLUMN_WEIGHT_FOCUS)
                .fillMaxHeight()
        ) {
            FocusEngineTile(
                uiState = uiState,
                reducedMotion = reducedMotion,
                onSelectPreset = onSelectPreset,
                onUpdateSubjectTag = onUpdateSubjectTag,
                onStartOrResume = onStartOrResume,
                onPause = onPause,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Column 2 (38%): Today's Plan + Continue Learning
        Column(
            modifier = Modifier
                .weight(FocusEngineLogic.COLUMN_WEIGHT_PLAN)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(gutter)
        ) {
            TodaysPlanTile(
                minutes = uiState.todayFocusMinutes,
                questionsSolved = uiState.sessionQuestionsSolved,
                subjectTag = microGoal.ifBlank { uiState.subjectTag },
                onOpenStudyTab = { haptics.confirm(); onOpenStudyTab() },
                onOpenDailyPyq = { haptics.confirm(); onOpenDailyPyq() },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.9f)
            )
            if (today.missions.isNotEmpty()) {
                TodayMissionsStrip(
                    today = today,
                    reducedMotion = reducedMotion,
                    onOpenMission = onOpenMission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.5f)
                )
            }
            ContinueLearningTile(
                hasLecture = hasLecture,
                title = lastVideoTitle ?: "",
                onClick = {
                    haptics.confirm()
                    if (hasLecture) onContinueLecture(lastVideoId ?: "") else onOpenStudyTab()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.55f)
            )
        }

        // Column 3 (30%): Streak + Usage + Recovery
        Column(
            modifier = Modifier
                .weight(FocusEngineLogic.COLUMN_WEIGHT_METRICS)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(gutter)
        ) {
            StreakTile(
                days = uiState.streakDays,
                onClick = { haptics.confirm(); onStartOrResume() },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.8f)
            )
            UsageTile(
                todayMinutes = uiState.todayFocusMinutes,
                onClick = { haptics.confirm(); onOpenUsage() },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            RecoveryTile(
                remainingRecoveries = uiState.remainingMonthlyRecoveries,
                recoveryAvailable = recoveryAvailable,
                onClick = {
                    haptics.confirm()
                    if (recoveryAvailable) onAcceptStreakRecovery() else onOpenDailyPyq()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.6f)
            )
        }
    }
    }
}

/** A raised bento tile: never blank — always shows a title and a real action. */
@Composable
private fun DashboardTile(
    title: String,
    subtitle: String? = null,
    active: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit
) {
    LockedInRaised(
        modifier = modifier.clickable(onClick = onClick),
        active = active,
        content = {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) TextPrimary else TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                subtitle?.let {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                content()
            }
        }
    )
}

@Composable
private fun TodaysPlanTile(
    minutes: Int,
    questionsSolved: Int,
    subjectTag: String,
    onOpenStudyTab: () -> Unit,
    onOpenDailyPyq: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    DashboardTile(
        title = stringResource(R.string.dashboard_todays_plan),
        subtitle = buildString {
            append(stringResource(R.string.focus_today_mins, minutes))
            if (subjectTag.isNotBlank()) append(" • $subjectTag")
        },
        modifier = modifier,
        onClick = onOpenStudyTab
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null, // decorative
                    tint = palette.primaryBright,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.focus_start_learning),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primaryBright,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.surface2)
                    .clickable(onClick = onOpenDailyPyq)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.List,
                    contentDescription = null, // decorative
                    tint = TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${stringResource(R.string.study_tab_pyq)} • $questionsSolved",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ContinueLearningTile(
    hasLecture: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    DashboardTile(
        title = stringResource(R.string.dashboard_continue_learning),
        subtitle = if (hasLecture) title else stringResource(R.string.dashboard_no_lecture_yet),
        modifier = modifier,
        onClick = onClick
    ) {
        Icon(
            imageVector = if (hasLecture) Icons.Rounded.PlayArrow else Icons.Rounded.Place,
            contentDescription = null, // decorative
            tint = TextSecondary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun StreakTile(
    days: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dayLabel = if (days == 1) {
        stringResource(R.string.dashboard_streak_day_singular)
    } else {
        stringResource(R.string.dashboard_streak_days, days)
    }
    DashboardTile(
        title = stringResource(R.string.cd_streak),
        subtitle = stringResource(R.string.dashboard_streak_subtitle),
        modifier = modifier,
        onClick = onClick
    ) {
        Text(
            text = dayLabel,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = AmberStreak,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun UsageTile(
    todayMinutes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    DashboardTile(
        title = stringResource(R.string.dashboard_usage),
        subtitle = "${stringResource(R.string.dashboard_last_7_days)} • ${todayMinutes}m",
        modifier = modifier,
        onClick = onClick
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Sparkline(modifier = Modifier.size(64.dp, 24.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.focus_start_learning),
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryBright,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecoveryTile(
    remainingRecoveries: Int,
    recoveryAvailable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    DashboardTile(
        title = "RECOVERY",
        subtitle = if (recoveryAvailable) {
            stringResource(R.string.dashboard_recovery_available)
        } else {
            "0 shields left"
        },
        modifier = modifier,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .background(
                    if (recoveryAvailable) AmberDim.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.06f),
                    RoundedCornerShape(50)
                )
                .border(
                    1.dp,
                    if (recoveryAvailable) AmberStreak.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f),
                    RoundedCornerShape(50)
                )
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null, // decorative
                    tint = if (recoveryAvailable) AmberStreak else TextSecondary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "$remainingRecoveries left",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (recoveryAvailable) AmberStreak else TextSecondary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

/** Flat seven-day sparkline: honest "no usage recorded yet" state, never fabricated data. */
@Composable
private fun Sparkline(modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val midY = height / 2f
        val barW = with(density) { 3.dp.toPx() }
        val gap = width / 8f
        drawLine(
            color = Color.White.copy(alpha = 0.12f),
            start = Offset(0f, midY),
            end = Offset(width, midY),
            strokeWidth = 1f,
            cap = StrokeCap.Round
        )
        repeat(7) { i ->
            val x = gap * (i + 1)
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(x, midY),
                end = Offset(x, midY - barW * 2f),
                strokeWidth = barW,
                cap = StrokeCap.Round
            )
        }
    }
}
