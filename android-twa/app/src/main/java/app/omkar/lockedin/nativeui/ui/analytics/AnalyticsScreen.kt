package app.omkar.lockedin.nativeui.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import app.omkar.lockedin.nativeui.ui.insights.BentoCardPair
import app.omkar.lockedin.nativeui.ui.shell.WorkspaceLayoutPolicy
import app.omkar.lockedin.nativeui.ui.theme.AdaptiveWidthClass
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.GeometricFocusOrb
import app.omkar.lockedin.nativeui.ui.theme.LockedInChip
import app.omkar.lockedin.nativeui.ui.theme.LockedInRaised
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.adaptiveLayoutMetrics
import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ui.theme.tabular
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier
import app.omkar.lockedin.nativeui.ui.usage.StudyHeatmap
import app.omkar.lockedin.nativeui.ui.usage.UsageInsightsCalculator

/**
 * Dedicated Study Analytics & Insights screen.
 *
 * Read-only: it renders the aggregated [AnalyticsEngine.AnalyticsReport] computed from existing
 * study history. Heavy aggregation happens in [AnalyticsViewModel]; charts and the heatmap grid are
 * memoised with remember() keyed on the source snapshot so tab switches and range toggles stay cheap.
 */
@Composable
fun AnalyticsScreen(
    state: AnalyticsUiState,
    onSelectWindow: (AnalyticsEngine.TrendWindow) -> Unit,
    onRefresh: () -> Unit,
    applyLandscapeStatusBarPadding: Boolean = true,
    footerContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val report = state.report
    val source = state.source

    // Refresh on every return so midnight rollovers and new sessions are reflected immediately.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefresh()
    }

    // Memoised yearly consistency heatmap (heavy: 371 cells) — recomputed only when history changes.
    val heatmap = remember(source.todayKey, source.dailyMinutes, source.sessionsByDate, source.recoveredDates) {
        if (source.todayKey.isBlank()) {
            null
        } else {
            UsageInsightsCalculator.buildHeatmapGrid(
                dailyMinutes = AnalyticsEngine.unifiedDailyMinutes(
                    source.dailyMinutes,
                    source.sessionsByDate
                ),
                sessionsByDate = source.sessionsByDate,
                recoveredDates = source.recoveredDates,
                todayKey = source.todayKey
            )
        }
    }

    val config = LocalConfiguration.current
    val screenWidthDp = config.screenWidthDp
    val isLandscape = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE ||
        windowWidthTier(screenWidthDp) == WindowWidthTier.STUDY_DECK_720
    val isLandscapeDeck = applyLandscapeStatusBarPadding && isLandscape
    val metrics = adaptiveLayoutMetrics(screenWidthDp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (isLandscape) Modifier.displayCutoutPadding() else Modifier)
            .then(if (isLandscapeDeck) Modifier.statusBarsPadding() else Modifier),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = metrics.maxContentWidthDp.dp),
        contentPadding = PaddingValues(
            start = metrics.horizontalPaddingDp.dp,
            end = metrics.horizontalPaddingDp.dp,
            top = Dimens.space3,
            bottom = 148.dp
        ),
        verticalArrangement = Arrangement.spacedBy(metrics.gutterDp.dp)
    ) {
        item(key = "analytics_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Study Analytics",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Focus trends, subject balance & streaks",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh analytics",
                        tint = palette.primaryBright
                    )
                }
            }
        }

        when {
            report == null -> {
                item(key = "analytics_loading", contentType = "state") {
                    AnalyticsMessageCard(
                        title = "Crunching your focus history…",
                        body = "Streaks, subject balance and trends are being calculated on this device."
                    )
                }
            }

            !report.hasData -> {
                item(key = "analytics_empty", contentType = "state") {
                    AnalyticsEmptyState()
                }
            }

            else -> {
                val bentoColumns = WorkspaceLayoutPolicy.bentoColumns(screenWidthDp)
                val bentoGutter = metrics.gutterDp.dp
                item(key = "analytics_totals", contentType = "totals") {
                    TotalsGrid(
                        totals = report.totals,
                        columns = if (metrics.widthClass == AdaptiveWidthClass.COMPACT) 2 else 4
                    )
                }
                item(key = "analytics_bento_streaks_trend", contentType = "bento_pair") {
                    BentoCardPair(
                        columns = bentoColumns,
                        gutter = bentoGutter,
                        first = { StreakCard(streaks = report.streaks) },
                        second = {
                            FocusTrendCard(
                                trend = report.trend,
                                window = report.window,
                                windowTotal = when (report.window) {
                                    AnalyticsEngine.TrendWindow.WEEK -> report.totals.lastSevenDaysMinutes
                                    AnalyticsEngine.TrendWindow.MONTH -> report.totals.lastThirtyDaysMinutes
                                },
                                onSelectWindow = onSelectWindow
                            )
                        }
                    )
                }
                if (report.subjects.isNotEmpty() || report.modes.isNotEmpty()) {
                    item(key = "analytics_bento_breakdowns", contentType = "bento_pair") {
                        when {
                            report.subjects.isNotEmpty() && report.modes.isNotEmpty() -> {
                                BentoCardPair(
                                    columns = bentoColumns,
                                    gutter = bentoGutter,
                                    first = {
                                        BreakdownCard(
                                            title = "Subject Distribution",
                                            subtitle = "All-time focus split by subject",
                                            slices = report.subjects
                                        )
                                    },
                                    second = {
                                        BreakdownCard(
                                            title = "Focus Modes",
                                            subtitle = "How you spent your focus sessions",
                                            slices = report.modes
                                        )
                                    }
                                )
                            }
                            report.subjects.isNotEmpty() -> BreakdownCard(
                                title = "Subject Distribution",
                                subtitle = "All-time focus split by subject",
                                slices = report.subjects
                            )
                            else -> BreakdownCard(
                                title = "Focus Modes",
                                subtitle = "How you spent your focus sessions",
                                slices = report.modes
                            )
                        }
                    }
                }
                heatmap?.let { data ->
                    item(key = "analytics_heatmap", contentType = "heatmap") {
                        StudyHeatmap(heatmap = data)
                    }
                }
                footerContent?.let { footer ->
                    item(key = "analytics_footer", contentType = "footer") {
                        footer()
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun TotalsGrid(totals: AnalyticsEngine.FocusTotals, columns: Int = 2) {
    val cells = listOf(
        Triple("Today", formatMinutes(totals.todayMinutes), null),
        Triple("Last 7 days", formatMinutes(totals.lastSevenDaysMinutes), null),
        Triple("All-time", formatMinutes(totals.allTimeMinutes), null),
        Triple(
            "Avg on active days",
            formatMinutes(totals.averagePerActiveDayMinutes),
            "${totals.activeDays} active ${if (totals.activeDays == 1) "day" else "days"} / 7"
        )
    )
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space3)) {
        cells.chunked(columns.coerceAtLeast(2)).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
            ) {
                row.forEach { (label, value, subtext) ->
                    StatTile(
                        label = label,
                        value = value,
                        subtext = subtext,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    subtext: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    LockedInRaised(modifier = modifier) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space1)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.tabular(),
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (!subtext.isNullOrBlank()) {
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StreakCard(streaks: AnalyticsEngine.StreakSummary) {
    val palette = LocalLockedInPalette.current
    LockedInRaised(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Study Streak",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(Dimens.radiusPill))
                        .background(
                            if (streaks.studiedToday) {
                                EmeraldFocus.copy(alpha = 0.14f)
                            } else {
                                palette.surface2
                            }
                        )
                        .border(
                            1.dp,
                            if (streaks.studiedToday) {
                                EmeraldFocus.copy(alpha = 0.55f)
                            } else {
                                palette.border
                            },
                            RoundedCornerShape(Dimens.radiusPill)
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when {
                            streaks.studiedToday -> "Studied today"
                            streaks.currentDays > 0 -> "Study today to extend"
                            else -> "Study today to restart"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (streaks.studiedToday) EmeraldFocus else palette.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
            ) {
                StreakMetric(
                    label = "Current",
                    value = "${streaks.currentDays}",
                    unit = if (streaks.currentDays == 1) "day" else "days",
                    accent = AmberStreak,
                    modifier = Modifier.weight(1f)
                )
                StreakMetric(
                    label = "Longest",
                    value = "${streaks.longestDays}",
                    unit = if (streaks.longestDays == 1) "day" else "days",
                    accent = palette.primaryBright,
                    modifier = Modifier.weight(1f)
                )
            }
            streaks.lastStudyDateKey?.let { lastDate ->
                Text(
                    text = "Last session recorded on $lastDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun StreakMetric(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface2)
            .padding(horizontal = Dimens.space3, vertical = Dimens.space3),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.tabular(),
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(Dimens.space1))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun FocusTrendCard(
    trend: List<AnalyticsEngine.DailyFocusPoint>,
    window: AnalyticsEngine.TrendWindow,
    windowTotal: Int,
    onSelectWindow: (AnalyticsEngine.TrendWindow) -> Unit
) {
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    var selectedIndex by remember(trend, window) {
        androidx.compose.runtime.mutableIntStateOf(trend.indexOfLast { it.minutes > 0 }.takeIf { it >= 0 } ?: trend.lastIndex)
    }
    val maxMinutes = (trend.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
    val selectedPoint = trend.getOrNull(selectedIndex)

    LockedInRaised(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Focus Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${formatMinutes(windowTotal)} in the last ${window.days} days",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = palette.textSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    AnalyticsEngine.TrendWindow.entries.forEach { option ->
                        LockedInChip(
                            selected = option == window,
                            onClick = {
                                haptics.textureTick()
                                onSelectWindow(option)
                            },
                            label = option.label
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                horizontalArrangement = Arrangement.spacedBy(if (window.days <= 7) 6.dp else 2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                trend.forEachIndexed { index, point ->
                    val ratio = point.minutes.toFloat() / maxMinutes.toFloat()
                    val barHeight = (6f + ratio.coerceIn(0f, 1f) * 94f).dp
                    val isSelected = index == selectedIndex
                    val barColor = when {
                        point.minutes <= 0 -> palette.surface2
                        isSelected -> palette.primaryBright
                        else -> palette.primary.copy(alpha = 0.55f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable {
                                haptics.textureTick()
                                selectedIndex = index
                            }
                            .semantics {
                                contentDescription =
                                    "${point.dateKey}: ${point.minutes} minutes"
                            },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(barHeight)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(barColor)
                        )
                    }
                }
            }

            // Sparse axis labels so the 30-day chart stays legible on narrow phones.
            Row(modifier = Modifier.fillMaxWidth()) {
                trend.forEachIndexed { index, point ->
                    val step = if (window.days <= 7) 1 else 5
                    val showLabel = index % step == 0 || index == trend.lastIndex && window.days <= 7
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (showLabel) {
                            Text(
                                text = point.label,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = palette.textMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            selectedPoint?.let { point ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(palette.surface2)
                        .padding(horizontal = Dimens.space3, vertical = Dimens.space2)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = point.dateKey,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatMinutes(point.minutes),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = if (point.minutes > 0) EmeraldFocus else palette.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakdownCard(
    title: String,
    subtitle: String,
    slices: List<AnalyticsEngine.BreakdownSlice>
) {
    val palette = LocalLockedInPalette.current
    LockedInRaised(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            // Stacked distribution bar.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(Dimens.radiusPill))
                    .background(palette.surface2)
            ) {
                slices.forEach { slice ->
                    val weight = slice.fraction.coerceAtLeast(0.02f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxSize()
                            .background(Color(slice.colorHex))
                    )
                }
            }

            slices.forEach { slice ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(slice.colorHex))
                    )
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${(slice.fraction * 100f).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = palette.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = formatMinutes(slice.minutes),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(64.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyticsEmptyState() {
    AnalyticsMessageCard(
        title = "No study sessions yet",
        body = "Finish your first focus session and this space will fill up with focus trends, " +
            "subject balance, consistency heatmap and streaks — all computed on your device."
    )
}

@Composable
private fun AnalyticsMessageCard(
    title: String,
    body: String
) {
    val palette = LocalLockedInPalette.current
    LockedInRaised(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.space6),
            verticalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                GeometricFocusOrb(size = 28.dp, active = false)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    if (safe < 60) return "${safe}m"
    val hours = safe / 60
    val rest = safe % 60
    return if (rest == 0) "${hours}h" else "${hours}h ${rest}m"
}
