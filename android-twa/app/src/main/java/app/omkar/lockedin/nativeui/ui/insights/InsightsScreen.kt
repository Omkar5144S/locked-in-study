package app.omkar.lockedin.nativeui.ui.insights

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.motion.Motion

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.ui.analytics.AnalyticsEngine
import app.omkar.lockedin.nativeui.ui.analytics.AnalyticsScreen
import app.omkar.lockedin.nativeui.ui.analytics.AnalyticsUiState
import app.omkar.lockedin.nativeui.ui.calendar.CalendarScreen
import app.omkar.lockedin.nativeui.ui.calendar.CalendarUiState
import app.omkar.lockedin.nativeui.ui.calendar.CalendarViewMode
import app.omkar.lockedin.nativeui.ui.mock.MockHistorySection
import app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles
import app.omkar.lockedin.nativeui.ui.theme.LocalRadius
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.adaptive.AdaptiveTwoPane
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier
import app.omkar.lockedin.nativeui.ui.usage.AppProductivityCategory
import app.omkar.lockedin.nativeui.ui.usage.BestTimeRange
import app.omkar.lockedin.nativeui.ui.usage.UsageScreen
import app.omkar.lockedin.nativeui.ui.usage.UsageUiState

enum class InsightsSubTab(
    val key: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
) {
    OVERVIEW("overview", R.string.insights_tab_overview, Icons.Rounded.QueryStats),
    CALENDAR("calendar", R.string.insights_tab_calendar, Icons.Rounded.CalendarMonth),
    APP_USAGE("usage", R.string.insights_tab_app_usage, Icons.Rounded.BarChart),
    CONSTELLATION("constellation", R.string.insights_tab_constellation, Icons.Rounded.Star)
}

@Composable
internal fun BentoCardPair(
    columns: Int,
    gutter: androidx.compose.ui.unit.Dp,
    first: @Composable () -> Unit,
    second: (@Composable () -> Unit)? = null
) {
    if (columns >= 2 && second != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gutter),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(1f)) { first() }
            Box(modifier = Modifier.weight(1f)) { second() }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(gutter)
        ) {
            first()
            second?.invoke()
        }
    }
}

@Composable
fun InsightsScreen(
    selectedTab: InsightsSubTab,
    onSelectTab: (InsightsSubTab) -> Unit,
    hasPinnedTopBar: Boolean = false,
    analyticsState: AnalyticsUiState,
    onSelectAnalyticsWindow: (AnalyticsEngine.TrendWindow) -> Unit,
    onRefreshAnalytics: () -> Unit,
    calendarState: CalendarUiState,
    onRefreshCalendar: () -> Unit,
    onSelectCalendarDate: (String) -> Unit,
    onSetCalendarViewMode: (CalendarViewMode) -> Unit,
    onShiftCalendarMonth: (Int) -> Unit,
    onLogManualSession: (dateKey: String, minutes: Int, subject: String) -> Unit,
    onLaunchTenMinRevision: (subjectFilter: String?) -> Unit,
    usageState: UsageUiState,
    onRefreshUsage: () -> Unit,
    onSearchUsageQueryChange: (String) -> Unit,
    onToggleAppBlocked: (String, Boolean) -> Unit,
    onSetAppDailyLimit: (String, Int) -> Unit,
    onSetAppCategory: (String, AppProductivityCategory) -> Unit,
    onSetCategoryFilter: (AppProductivityCategory?) -> Unit,
    onToggleShowAllApps: () -> Unit,
    onSelectBestTimeRange: (BestTimeRange) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onPracticeChapter: (subject: String, chapter: String) -> Unit = { _, _ -> },
    onOpenNotes: () -> Unit = {},
    onOpenFormulaBank: () -> Unit = {},
    onOpenCheatSheet: () -> Unit = {},
    onAskDoubt: (subject: String, chapter: String) -> Unit = { _, _ -> },
    onStartMock: () -> Unit = {},
    onOpenMockResult: (mockTestId: String) -> Unit = {},
    liveStrokesProvider: () -> List<app.omkar.lockedin.nativeui.ui.rooms.SharedStroke> = { emptyList() },
    modifier: Modifier = Modifier
) {
    val roles = LocalColorRoles.current
    val spacing = LocalSpacing.current
    val radius = LocalRadius.current
    val windowSize = LocalWindowSize.current
    val isLandscapeDeck = !hasPinnedTopBar && windowSize.useNavRail
    val detailContent: @Composable (Modifier) -> Unit = { detailMod ->
        Box(modifier = detailMod.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxSize()) {
        when (selectedTab) {
            InsightsSubTab.OVERVIEW -> AnalyticsScreen(
                state = analyticsState,
                onSelectWindow = onSelectAnalyticsWindow,
                onRefresh = onRefreshAnalytics,
                applyLandscapeStatusBarPadding = false,
                footerContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FormulaBankEntryCard(onClick = onOpenFormulaBank)
                        CheatSheetEntryCard(onClick = onOpenCheatSheet)
                        ConceptGraphSection()
                        RoughWorkHistorySection()
                        SessionReplaySection()
                        DefinitionBankSection()
                        PredictionBreakdownSection(onStartMock = onStartMock)
                        StudyJournalSection()
                        MockHistorySection(
                            onStartMock = onStartMock,
                            onOpenResult = onOpenMockResult
                        )
                        CrashFreeSection()
                        app.omkar.lockedin.nativeui.ui.dashboards.CoreDashboardsHubSection(
                            liveStrokesProvider = liveStrokesProvider
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
            InsightsSubTab.CALENDAR -> CalendarScreen(
                uiState = calendarState,
                onRefresh = onRefreshCalendar,
                onSelectDate = onSelectCalendarDate,
                onSetViewMode = onSetCalendarViewMode,
                onShiftMonth = onShiftCalendarMonth,
                onLogManualSession = onLogManualSession,
                onLaunchTenMinRevision = onLaunchTenMinRevision,
                applyLandscapeStatusBarPadding = false,
                modifier = Modifier.weight(1f)
            )
            InsightsSubTab.APP_USAGE -> UsageScreen(
                uiState = usageState,
                onRefresh = onRefreshUsage,
                onSearchQueryChange = onSearchUsageQueryChange,
                onToggleAppBlocked = onToggleAppBlocked,
                onSetAppDailyLimit = onSetAppDailyLimit,
                onSetAppCategory = onSetAppCategory,
                onSetCategoryFilter = onSetCategoryFilter,
                onToggleShowAllApps = onToggleShowAllApps,
                onSelectBestTimeRange = onSelectBestTimeRange,
                onExportCsv = onExportCsv,
                onExportPdf = onExportPdf,
                applyLandscapeStatusBarPadding = false,
                modifier = Modifier.weight(1f)
            )
            InsightsSubTab.CONSTELLATION -> ConstellationScreen(
                onPracticeChapter = onPracticeChapter,
                onOpenNotes = onOpenNotes,
                onAskDoubt = onAskDoubt,
                modifier = Modifier.weight(1f)
            )
        }
        }
        app.omkar.lockedin.nativeui.ui.theme.EdgeGradientScrim(
            backgroundColor = roles.background,
            isTop = true,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        app.omkar.lockedin.nativeui.ui.theme.EdgeGradientScrim(
            backgroundColor = roles.background,
            isTop = false,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        }
    }

    if (windowSize.supportsTwoPane) {
        AdaptiveTwoPane(
            windowSize = windowSize,
            dividerColor = roles.outline,
            listWeight = 0.28f,
            detailWeight = 0.72f,
            modifier = modifier.fillMaxSize(),
            listPane = { listMod ->
                Column(
                    modifier = listMod
                        .fillMaxSize()
                        .then(if (isLandscapeDeck) Modifier.statusBarsPadding() else Modifier)
                        .padding(horizontal = spacing.m, vertical = spacing.m),
                    verticalArrangement = Arrangement.spacedBy(spacing.s)
                ) {
                    val view = LocalView.current
                    InsightsSubTab.entries.forEach { seg ->
                        val selected = selectedTab == seg
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(radius.l))
                                .background(if (selected) roles.primary else roles.surface)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) roles.primary else roles.outline,
                                    shape = RoundedCornerShape(radius.l)
                                )
                                .hapticClickable {
                                    runCatching { Haptics.select(view) }
                                    onSelectTab(seg)
                                }
                                .padding(horizontal = spacing.m, vertical = spacing.m),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.s)
                        ) {
                            Icon(
                                imageVector = seg.icon,
                                contentDescription = stringResource(seg.labelRes),
                                tint = if (selected) roles.onSurface else roles.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(seg.labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) roles.onSurface else roles.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            detailPane = detailContent
        )
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            InsightsSegmentedControl(
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
                primaryColor = roles.primary,
                surfaceColor = roles.surface,
                borderColor = roles.outline,
                textPrimary = roles.onSurface,
                textSecondary = roles.onSurfaceVariant,
                applyLandscapeStatusBarPadding = isLandscapeDeck
            )
            detailContent(Modifier.weight(1f))
        }
    }
}

@Composable
private fun InsightsSegmentedControl(
    selectedTab: InsightsSubTab,
    onSelectTab: (InsightsSubTab) -> Unit,
    primaryColor: Color,
    surfaceColor: Color,
    borderColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    applyLandscapeStatusBarPadding: Boolean,
    modifier: Modifier = Modifier
) {
    val spacing = LocalSpacing.current
    val radius = LocalRadius.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyLandscapeStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(horizontal = spacing.m, vertical = Motion.SPACE_4)
            .heightIn(max = 44.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(radius.l))
            .background(surfaceColor)
            .border(1.dp, borderColor, RoundedCornerShape(radius.l))
            .padding(3.dp)
    ) {
        val useScroll = maxWidth < 330.dp
        val rowModifier = if (useScroll) {
            Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxSize()
        }
        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InsightsSubTab.entries.forEach { seg ->
                val selected = selectedTab == seg
                val contentColor = if (selected) textPrimary else textSecondary
                val itemModifier = if (useScroll) {
                    Modifier
                        .widthIn(min = 96.dp)
                        .fillMaxHeight()
                } else {
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                }
                Row(
                    modifier = itemModifier
                        .clip(RoundedCornerShape(radius.m))
                        .background(if (selected) primaryColor else Color.Transparent)
                        .hapticClickable { onSelectTab(seg) }
                        .padding(horizontal = Motion.SPACE_4),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = seg.icon,
                        contentDescription = null, // decorative
                        tint = contentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(seg.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (useScroll) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(24.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, surfaceColor)
                        )
                    )
            )
        }
    }
}
