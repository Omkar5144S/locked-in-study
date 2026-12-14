package app.omkar.lockedin.nativeui.ui.home

import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LockedInRaised
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R

/** Landscape home: a bento grid of six raised tiles, no scrolling, one viewport. */
@Composable
fun LandscapeDashboard(
    uiState: FocusUiState,
    lastVideoId: String?,
    lastVideoTitle: String?,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onAcceptStreakRecovery: () -> Unit,
    onOpenDailyPyq: () -> Unit,
    onOpenStudyTab: () -> Unit,
    onContinueLecture: (String) -> Unit,
    onOpenUsage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val hasLecture = !lastVideoId.isNullOrBlank() && !lastVideoTitle.isNullOrBlank()
    val recoveryAvailable = uiState.remainingMonthlyRecoveries > 0

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        // Left column: focus timer tile spans the full height.
        FocusTimerTile(
            uiState = uiState,
            onStartOrResume = { haptics.confirm(); onStartOrResume() },
            onPause = { haptics.confirm(); onPause() },
            modifier = Modifier.weight(1f).fillMaxHeight()
        )

        // Right column: five smaller tiles stacked in three rows.
        Column(
            modifier = Modifier.weight(1f).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
            ) {
                StreakTile(
                    days = uiState.streakDays,
                    recoveryAvailable = recoveryAvailable,
                    onClick = {
                        haptics.confirm()
                        if (recoveryAvailable) onAcceptStreakRecovery() else onStartOrResume()
                    },
                    modifier = Modifier.weight(0.5f).fillMaxHeight()
                )
                PyqTile(onClick = { haptics.confirm(); onOpenDailyPyq() }, modifier = Modifier.weight(0.5f).fillMaxHeight())
            }
            TodaysPlanTile(
                minutes = uiState.todayFocusMinutes,
                onClick = { haptics.confirm(); onOpenStudyTab() },
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
            ) {
                ContinueLearningTile(
                    hasLecture = hasLecture,
                    title = lastVideoTitle ?: "",
                    onClick = {
                        haptics.confirm()
                        if (hasLecture) onContinueLecture(lastVideoId ?: "") else onOpenStudyTab()
                    },
                    modifier = Modifier.weight(0.5f).fillMaxHeight()
                )
                UsageTile(onClick = { haptics.confirm(); onOpenUsage() }, modifier = Modifier.weight(0.5f).fillMaxHeight())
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
    val palette = LocalLockedInPalette.current
    LockedInRaised(
        modifier = modifier.clickable(onClick = onClick),
        active = active,
        content = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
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
                content()
            }
        }
    )
}

@Composable
private fun FocusTimerTile(
    uiState: FocusUiState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    DashboardTile(
        title = stringResource(R.string.nav_focus),
        subtitle = when {
            uiState.isRunning -> stringResource(R.string.focus_state_active)
            uiState.isPaused -> stringResource(R.string.focus_pause)
            else -> stringResource(R.string.focus_state_off)
        },
        active = uiState.isRunning,
        modifier = modifier,
        onClick = { if (uiState.isRunning) onPause() else onStartOrResume() }
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = uiState.formattedTime,
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                color = if (uiState.isRunning) app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus else TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.focus_today_mins, uiState.todayFocusMinutes),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { if (uiState.isRunning) onPause() else onStartOrResume() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isRunning) palette.surface2 else palette.primary,
                    contentColor = TextPrimary
                )
            ) {
                Text(if (uiState.isRunning) stringResource(R.string.focus_pause) else stringResource(R.string.focus_start))
            }
        }
    }
}

@Composable
private fun StreakTile(
    days: Int,
    recoveryAvailable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    DashboardTile(
        title = stringResource(R.string.cd_streak),
        subtitle = "$days ${stringResource(R.string.dashboard_streak_days, days)}" + (if (recoveryAvailable) "  •  ${stringResource(R.string.dashboard_recovery_available)}" else ""),
        modifier = modifier,
        onClick = onClick
    ) {
        if (recoveryAvailable) {
            Box(
                modifier = Modifier
                    .background(app.omkar.lockedin.nativeui.ui.theme.AmberDim.copy(alpha = 0.35f))
                    .border(1.dp, app.omkar.lockedin.nativeui.ui.theme.AmberStreak.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = stringResource(R.string.dashboard_recovery_available),
                    style = MaterialTheme.typography.labelSmall,
                    color = app.omkar.lockedin.nativeui.ui.theme.AmberStreak,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PyqTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    DashboardTile(
        title = stringResource(R.string.study_tab_pyq),
        subtitle = stringResource(R.string.focus_todays_question),
        modifier = modifier,
        onClick = onClick
    ) {
        Icon(
            imageVector = Icons.Rounded.List,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun TodaysPlanTile(
    minutes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    DashboardTile(
        title = stringResource(R.string.dashboard_todays_plan),
        subtitle = stringResource(R.string.focus_today_mins, minutes),
        modifier = modifier,
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.primaryBright, modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(R.string.focus_start_learning),
                style = MaterialTheme.typography.labelMedium,
                color = palette.primaryBright,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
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
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun UsageTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalLockedInPalette.current
    DashboardTile(
        title = stringResource(R.string.dashboard_usage),
        subtitle = stringResource(R.string.dashboard_last_7_days),
        modifier = modifier,
        onClick = onClick
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Sparkline(modifier = Modifier.size(56.dp, 24.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.focus_start_learning),
                style = MaterialTheme.typography.labelMedium,
                color = palette.primaryBright,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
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
