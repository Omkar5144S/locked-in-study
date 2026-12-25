package app.omkar.lockedin.nativeui.ui.usage
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.state.EmptyState
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.LockedInEmptyState
import app.omkar.lockedin.nativeui.ui.theme.LockedInSkeletonList
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.TimelineBucket
import app.omkar.lockedin.nativeui.data.TimelineBucketKind
import app.omkar.lockedin.nativeui.ui.insights.BentoCardPair
import app.omkar.lockedin.nativeui.ui.navigation.PermissionRationaleDialog
import app.omkar.lockedin.nativeui.ui.navigation.openAppDetailsSettings
import app.omkar.lockedin.nativeui.ui.shell.WorkspaceLayoutPolicy
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInRaised
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.SubjectVectorGlyph
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.adaptiveLayoutMetrics
import app.omkar.lockedin.nativeui.ui.theme.tabular
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier

@Composable
fun UsageScreen(
    uiState: UsageUiState,
    onRefresh: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleAppBlocked: (String, Boolean) -> Unit,
    onSetAppDailyLimit: (String, Int) -> Unit,
    onSetAppCategory: (String, AppProductivityCategory) -> Unit = { _, _ -> },
    onSetCategoryFilter: (AppProductivityCategory?) -> Unit = {},
    onToggleShowAllApps: () -> Unit = {},
    onToggleStrictMode: (Boolean) -> Unit = {},
    onOpenAppPicker: () -> Unit = {},
    onSelectBestTimeRange: (BestTimeRange) -> Unit = {},
    onExportCsv: () -> Unit = {},
    onExportPdf: () -> Unit = {},
    applyLandscapeStatusBarPadding: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var limitTargetApp by remember { mutableStateOf<AppUsageItem?>(null) }
    var categoryTarget by remember { mutableStateOf<AppUsageItem?>(null) }
    var pendingRationale by remember { mutableStateOf<String?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefresh()
    }

    val latestUiState by rememberUpdatedState(uiState)
    val maxAppMs by remember {
        derivedStateOf { (latestUiState.apps.maxOfOrNull { it.usageMs } ?: 1L).coerceAtLeast(1L) }
    }
    val filteredApps by remember {
        derivedStateOf { latestUiState.filteredApps }
    }
    val zeroUsageCount by remember {
        derivedStateOf { latestUiState.apps.count { it.usageMinutes <= 0 } }
    }

    // In landscape the app hides LockedInTopBar, so the system status bar sits directly on top
    // of this pane. Inset the header so the title never slips under the clock/battery icons.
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
            top = 12.dp,
            bottom = 148.dp
        ),
        verticalArrangement = Arrangement.spacedBy(metrics.gutterDp.dp)
    ) {
        item(contentType = "usage_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Phone Usage & Blocker",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Today's screen time & instant app shield",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                val palette = LocalLockedInPalette.current
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh usage",
                        tint = palette.primary
                    )
                }
            }
        }

        if (!uiState.hasUsagePermission) {
            item {
                PermissionCard(
                    icon = Icons.Rounded.QueryStats,
                    title = "Usage Access Required",
                    description = "Grant Usage Access so LOCKED-IN can calculate today's screen time locally. Your app usage never leaves your device.",
                    buttonLabel = "Open Usage Access Settings",
                    onClick = { pendingRationale = "usage" }
                )
            }
        }

        if (!uiState.hasAccessibilityPermission && uiState.apps.any { it.dailyLimitMinutes > 0 || it.isBlocked }) {
            item {
                PermissionCard(
                    icon = Icons.Rounded.Security,
                    title = "Enable App Limit Guard",
                    description = "Daily limits and blocked apps are enforced on-device while LOCKED-IN Accessibility Guard is enabled.",
                    buttonLabel = "Open Accessibility Settings",
                    onClick = { pendingRationale = "accessibility" }
                )
            }
        }

        val bentoColumns = WorkspaceLayoutPolicy.bentoColumns(screenWidthDp)
        val bentoGutter = metrics.gutterDp.dp

        item(contentType = "usage_bento_summary_distraction") {
            BentoCardPair(
                columns = bentoColumns,
                gutter = bentoGutter,
                first = {
                    ScreenTimeSummaryCard(
                        totalMinutes = uiState.totalMinutes,
                        productiveMinutes = uiState.displayProductiveMinutes,
                        distractingMinutes = uiState.displayDistractingMinutes
                    )
                },
                second = {
                    DistractionScoreCard(
                        report = uiState.distractionScore,
                        hasUsagePermission = uiState.hasUsagePermission
                    )
                }
            )
        }

        item(contentType = "usage_bento_timeline_besttime") {
            val todayBuckets = remember(uiState.totalMinutes) {
                StudyHistoryStore.build24HourTimeline(context)
            }
            val unifiedTodayStudyMins = remember(uiState.totalMinutes) {
                StudyHistoryStore.getUnifiedDailyStudyMinutes(context)
            }
            BentoCardPair(
                columns = bentoColumns,
                gutter = bentoGutter,
                first = {
                    UsageTimelineBarCard(buckets = todayBuckets, totalStudyMinutes = unifiedTodayStudyMins)
                },
                second = {
                    BestTimeChart(
                        stats = uiState.bestTimeStats,
                        selectedRange = uiState.bestTimeRange,
                        onSelectRange = onSelectBestTimeRange
                    )
                }
            )
        }

        item(contentType = "usage_bento_subject_rhythm") {
            BentoCardPair(
                columns = bentoColumns,
                gutter = bentoGutter,
                first = {
                    SubjectBalanceCard(report = uiState.subjectBalance)
                },
                second = {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
                        .border(1.dp, AmberStreak.copy(alpha = 0.22f), RoundedCornerShape(Dimens.radiusMd)).padding(Dimens.space4),
                        verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        Text(stringResource(R.string.usage_study_rhythm), style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.usage_today_7days, uiState.focusTodayMinutes / 60, uiState.focusTodayMinutes % 60, uiState.focusWeekMinutes / 60, uiState.focusWeekMinutes % 60), style = MaterialTheme.typography.bodyMedium.tabular(), color = AmberStreak)
                        Text(stringResource(R.string.usage_all_time, uiState.allTimeFocusMinutes / 60, uiState.allTimeFocusMinutes % 60), color = TextSecondary, style = MaterialTheme.typography.bodySmall.tabular())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            uiState.focusLastSevenDays.forEach { (day, minutes) ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .width(24.dp)
                                            .height((12 + minutes.coerceAtMost(240) * 0.22f).dp)
                                            .clip(RoundedCornerShape(Dimens.radiusXs))
                                            .background(Brush.verticalGradient(listOf(EmeraldFocus, LocalLockedInPalette.current.primary.copy(alpha = .45f))))
                                    )
                                    Text(
                                        text = UsageInsightsCalculator.shortWeekdayLabel(day),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        if (uiState.focusBySubject.isNotEmpty()) Text(stringResource(R.string.usage_subjects_dot) + uiState.focusBySubject.entries.sortedByDescending { it.value }.take(3).joinToString("   ") { "${it.key} · ${it.value}m" }, color = TextSecondary)
                        if (uiState.focusByIntent.isNotEmpty()) Text(stringResource(R.string.usage_intent_dot) + uiState.focusByIntent.entries.sortedByDescending { it.value }.take(3).joinToString("   ") { "${it.key} · ${it.value}m" }, color = TextSecondary)
                    }
                }
            )
        }

        item(contentType = "usage_export_reports") {
            UsageExportCard(
                onExportCsv = onExportCsv,
                onExportPdf = onExportPdf
            )
        }

        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                listOf(null to "All Apps", AppProductivityCategory.PRODUCTIVE to "Productive", AppProductivityCategory.DISTRACTING to "Distracting", AppProductivityCategory.NEUTRAL to "Others").forEach { (category, label) ->
                    FilterChipPill(label, uiState.categoryFilter == category) { onSetCategoryFilter(category) }
                }
            }
        }

        item {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.usage_search_apps), color = TextMuted) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) // decorative
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = LocalLockedInPalette.current.surface,
                    unfocusedContainerColor = LocalLockedInPalette.current.surface,
                    focusedBorderColor = LocalLockedInPalette.current.primary,
                    unfocusedBorderColor = SlateBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        }

        if (uiState.isLoading && uiState.apps.isEmpty()) {
            item { LockedInSkeletonList(count = 6, modifier = Modifier.fillMaxWidth()) }
        } else {
            if (!uiState.showAllApps) item(contentType = "show_all_button") {
                OutlinedButton(onClick = onToggleShowAllApps, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(Dimens.radiusSm)) {
                    val palette = LocalLockedInPalette.current
                    Text(stringResource(R.string.usage_show_all_apps, zeroUsageCount), color = palette.primary)
                }
            }
            if (filteredApps.isEmpty()) {
                item(contentType = "empty_usage_state") {
                    EmptyState(
                        illustration = {
                            Icon(
                                Icons.Rounded.QueryStats,
                                contentDescription = null, // decorative
                                tint = LocalLockedInPalette.current.textSecondary,
                                modifier = Modifier.size(40.dp)
                            )
                        },
                        title = stringResource(R.string.usage_empty_title),
                        body = stringResource(R.string.usage_empty_body),
                        actionLabel = stringResource(R.string.usage_empty_cta),
                        onAction = { onSetCategoryFilter(null) }
                    )
                }
            } else {
                items(
                    items = filteredApps,
                    key = { it.packageName },
                    contentType = { "app_usage_row" }
                ) { app ->
                    AppUsageRowCard(
                        item = app,
                        maxUsageMs = maxAppMs,
                        onToggleBlock = { blocked -> onToggleAppBlocked(app.packageName, blocked) },
                        onOpenLimitPicker = { limitTargetApp = app },
                        onSetCategory = { onSetAppCategory(app.packageName, it) },
                        onOpenCategoryPicker = { categoryTarget = app }
                    )
                }
            }
        }
    }
    }

    limitTargetApp?.let { target ->
            DailyLimitDialog(
            app = target,
            onSelectLimit = { mins ->
                onSetAppDailyLimit(target.packageName, mins)
                limitTargetApp = null
            },
            onDismiss = { limitTargetApp = null }
        )
    }
    categoryTarget?.let { target ->
        GlassAlertDialog(onDismissRequest = { categoryTarget = null }, containerColor = LocalLockedInPalette.current.surface,
            title = { Text(stringResource(R.string.usage_classify_app, target.appName), color = TextPrimary) },
            text = { Column { AppProductivityCategory.entries.forEach { category ->
                TextButton(onClick = { onSetAppCategory(target.packageName, category); categoryTarget = null }) {
                    Text(when(category) { AppProductivityCategory.PRODUCTIVE -> "Productive (Study)"; AppProductivityCategory.DISTRACTING -> "Distracting"; AppProductivityCategory.NEUTRAL -> "Neutral / Other" })
                }
            } } }, confirmButton = { TextButton(onClick = { categoryTarget = null }) { Text(stringResource(R.string.nb_close)) } })
    }

    when (pendingRationale) {
        "usage" -> PermissionRationaleDialog(
            title = "Usage Access (On-Device Only)",
            explanation = "LOCKED-IN reads Android UsageStats locally to show today's screen time and enforce daily app limits. No app history is uploaded or shared.",
            confirmLabel = "Open Usage Access Settings",
            onConfirm = {
                pendingRationale = null
                context.startActivity(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            },
            onDismiss = { pendingRationale = null }
        )
        "accessibility" -> PermissionRationaleDialog(
            title = "Accessibility Guard (Optional)",
            explanation = "Accessibility Guard enforces your daily app limits and Shorts/Reels blocks on-device during active focus sessions. Zero screen content or history is logged.",
            confirmLabel = "Open Accessibility Settings",
            onConfirm = {
                pendingRationale = null
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            },
            onDismiss = { pendingRationale = null }
        )
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalLockedInPalette.current
    TextButton(onClick = onClick, modifier = Modifier.clip(RoundedCornerShape(Dimens.radiusPill)).background(if (selected) palette.primary else palette.surface2)) {
        Text(label, color = if (selected) palette.textPrimary else palette.textSecondary, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun PermissionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(LocalLockedInPalette.current.primaryDim.copy(alpha = 0.28f))
            .border(1.dp, LocalLockedInPalette.current.primary.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusMd))
            .padding(Dimens.space4)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LocalLockedInPalette.current.primary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = LocalLockedInPalette.current.primaryBright) // decorative
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.radiusSm),
            colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary, contentColor = TextPrimary)
        ) {
            Text(text = buttonLabel, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ScreenTimeSummaryCard(
    totalMinutes: Int,
    productiveMinutes: Int,
    distractingMinutes: Int
) {
    val breakdown = remember(totalMinutes, productiveMinutes, distractingMinutes) {
        UsageInsightsCalculator.computeScreenTimeBreakdown(totalMinutes, productiveMinutes, distractingMinutes)
    }
    val denom = breakdown.totalMinutes.coerceAtLeast(1).toFloat()
    val prodFraction = (breakdown.productiveMinutes / denom).coerceIn(0f, 1f)
    val distFraction = (breakdown.distractingMinutes / denom).coerceIn(0f, 1f)
    val neutralFraction = (breakdown.neutralOtherMinutes / denom).coerceIn(0f, 1f)

    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(Dimens.space4)
    ) {
        Text(
            text = "TODAY'S SCREEN TIME",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = formatDuration(breakdown.totalMinutes),
            style = MaterialTheme.typography.headlineMedium.tabular(),
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BreakdownStat(label = "Productive", minutes = breakdown.productiveMinutes, color = palette.success, alignment = Alignment.Start)
            BreakdownStat(label = "Distracting", minutes = breakdown.distractingMinutes, color = palette.error, alignment = Alignment.CenterHorizontally)
            BreakdownStat(label = "Neutral / Other", minutes = breakdown.neutralOtherMinutes, color = palette.textSecondary, alignment = Alignment.End)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(Dimens.radiusXs))
                .background(palette.surface2)
        ) {
            if (breakdown.totalMinutes > 0) {
                if (prodFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(prodFraction)
                            .height(8.dp)
                            .background(palette.success)
                    )
                }
                if (distFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(distFraction)
                            .height(8.dp)
                            .background(palette.error)
                    )
                }
                if (neutralFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(neutralFraction)
                            .height(8.dp)
                            .background(palette.textSecondary.copy(alpha = 0.6f))
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownStat(
    label: String,
    minutes: Int,
    color: Color,
    alignment: Alignment.Horizontal = Alignment.End
) {
    Column(horizontalAlignment = alignment) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Text(
            text = formatDuration(minutes),
            style = MaterialTheme.typography.titleSmall.tabular(),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun StrictModeCard(
    strictFocusMode: Boolean,
    blockedCount: Int,
    hasAccessibility: Boolean,
    onToggleStrictMode: (Boolean) -> Unit,
    onOpenAppPicker: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
            .border(
                1.dp,
                if (strictFocusMode) LocalLockedInPalette.current.primary.copy(alpha = 0.7f) else SlateBorder,
                RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(Motion.SPACE_12)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(if (strictFocusMode) LocalLockedInPalette.current.primary.copy(alpha = 0.22f) else SlateElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null, // decorative
                        tint = if (strictFocusMode) LocalLockedInPalette.current.primaryBright else TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Strict Focus Mode",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (hasAccessibility) {
                            "$blockedCount app${if (blockedCount == 1) "" else "s"} blocked · Non-study apps shielded during focus"
                        } else {
                            "$blockedCount app${if (blockedCount == 1) "" else "s"} queued · Enable Accessibility Guard"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            Switch(
                checked = strictFocusMode,
                onCheckedChange = onToggleStrictMode,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = LocalLockedInPalette.current.primary,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SlateElevated
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onOpenAppPicker,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.radiusSm)
        ) {
            Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.usage_edit_allowed_apps))
        }
    }
}

@Composable
private fun AppUsageRowCard(
    item: AppUsageItem,
    maxUsageMs: Long,
    onToggleBlock: (Boolean) -> Unit,
    onOpenLimitPicker: () -> Unit,
    onSetCategory: (AppProductivityCategory) -> Unit,
    onOpenCategoryPicker: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val barFraction = (item.usageMs.toFloat() / maxUsageMs.toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        item.isOverLimit || item.isBlocked -> palette.error
        item.isProductive -> palette.success
        else -> palette.textSecondary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(
                1.dp,
                if (item.isBlocked) palette.error.copy(alpha = 0.55f) else palette.border,
                RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(Dimens.space3)
            .clickable(onClick = onOpenCategoryPicker)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.icon != null) {
                Image(
                    bitmap = item.icon,
                    contentDescription = item.appName,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(SlateElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, tint = LocalLockedInPalette.current.primaryBright) // decorative
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                ) {
                    Text(
                        text = item.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.isSystem) {
                        StatusChip(label = "SYSTEM", color = TextMuted)
                    } else if (item.isBlocked) {
                        StatusChip(label = "BLOCKED", color = CrimsonAlert)
                    } else if (item.isOverLimit) {
                        StatusChip(label = "OVER LIMIT", color = AmberStreak)
                    } else if (item.isProductive) {
                        StatusChip(label = "STUDY", color = EmeraldFocus)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    Text(
                        text = formatDuration(item.usageMinutes),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                    if (!item.isSystem) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusXs))
                                .background(SlateElevated)
                                .clickable(onClick = onOpenLimitPicker)
                                .padding(horizontal = Motion.SPACE_8, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null, // decorative
                                    tint = if (item.dailyLimitMinutes > 0) LocalLockedInPalette.current.primaryBright else TextMuted,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (item.dailyLimitMinutes > 0) {
                                        "${item.dailyLimitMinutes}m limit"
                                    } else {
                                        "Set limit"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.dailyLimitMinutes > 0) LocalLockedInPalette.current.primaryBright else TextMuted
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (item.isProtected) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Protected system app",
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Switch(
                        checked = item.isBlocked,
                        onCheckedChange = onToggleBlock,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TextPrimary,
                            checkedTrackColor = CrimsonAlert,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = SlateElevated
                        )
                    )
                }
            }
        }

        if (item.usageMs > 0L) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(Dimens.radiusXs))
                    .background(SlateElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barFraction.coerceAtLeast(0.03f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(Dimens.radiusXs))
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
private fun StatusChip(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(Dimens.radiusXs))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusXs))
            .padding(horizontal = Motion.SPACE_4, vertical = 1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DailyLimitDialog(
    app: AppUsageItem,
    onSelectLimit: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(0, 15, 30, 45, 60, 90, 120)
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLockedInPalette.current.surface,
        titleContentColor = TextPrimary,
        textContentColor = TextPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Block, contentDescription = null, tint = LocalLockedInPalette.current.primaryBright) // decorative
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Daily Limit · ${app.appName}", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                Text(
                    text = "Set a daily usage target for ${app.appName}. Apps exceeding their limit are highlighted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                options.forEach { mins ->
                    val selected = app.dailyLimitMinutes == mins
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (selected) LocalLockedInPalette.current.primary.copy(alpha = 0.22f) else SlateElevated)
                            .border(
                                1.dp,
                                if (selected) LocalLockedInPalette.current.primary else SlateBorder,
                                RoundedCornerShape(Dimens.radiusSm)
                            )
                            .clickable { onSelectLimit(mins) }
                            .padding(horizontal = Motion.SPACE_12, vertical = Motion.SPACE_8),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (mins == 0) "No daily limit" else "$mins minutes / day",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) LocalLockedInPalette.current.primaryBright else TextPrimary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                var customMinutes by remember { mutableStateOf("") }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    OutlinedTextField(value = customMinutes, onValueChange = { customMinutes = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.cal_custom_minutes)) }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = { customMinutes.toIntOrNull()?.takeIf(UsageProductivityLogic::isValidCustomLimit)?.let(onSelectLimit) }, enabled = UsageProductivityLogic.isValidCustomLimit(customMinutes.toIntOrNull())) { Text(stringResource(R.string.usage_set)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.nb_close)) }
        }
    )
}

private fun formatDuration(totalMinutes: Int): String {
    if (totalMinutes <= 0) return "0m"
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun UsageTimelineBarCard(buckets: List<TimelineBucket>, totalStudyMinutes: Int) {
    var inspected by remember { mutableStateOf<TimelineBucket?>(null) }
    val breakMins = remember(buckets) { buckets.count { it.kind == TimelineBucketKind.POWER_BREAK } * 10 }
    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(Motion.SPACE_12),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Today's 24h Study vs. Break Timeline",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${totalStudyMinutes}m / ${breakMins}m brk",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldFocus
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            buckets.forEach { bucket ->
                val color = when (bucket.kind) {
                    TimelineBucketKind.STUDY -> Color(StudyHistoryStore.subjectVisualToken(bucket.subject).colorHex)
                    TimelineBucketKind.POWER_BREAK -> palette.secondary.copy(alpha = 0.72f)
                    TimelineBucketKind.EMPTY -> palette.surface2
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .background(color)
                        .clickable { inspected = bucket }
                )
            }
        }
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Physics", "Chemistry", "Maths", "Biology", "Power Break").forEach { label ->
                val token = StudyHistoryStore.subjectVisualToken(label)
                Row(
                    modifier = Modifier.wrapContentWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SubjectVectorGlyph(
                        subject = label,
                        tint = if (label == "Power Break") palette.secondary else Color(token.colorHex),
                        size = 11.dp
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (label == "Power Break") palette.secondary else Color(token.colorHex),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
        inspected?.let { slot ->
            val desc = when (slot.kind) {
                TimelineBucketKind.STUDY -> "${slot.subject} • ${slot.minutes}m"
                TimelineBucketKind.POWER_BREAK -> "10-Min Power Break"
                TimelineBucketKind.EMPTY -> "Idle"
            }
            Text(
                text = "${slot.timeRangeLabel}: $desc",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun UsageExportCard(
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    LockedInRaised(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            Text(
                text = "Export Insights",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Saved locally on your device and shared only where you choose.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                OutlinedButton(
                    onClick = onExportCsv,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.usage_export_csv_30d), color = LocalLockedInPalette.current.primaryBright)
                }
                Button(
                    onClick = onExportPdf,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LocalLockedInPalette.current.primary,
                        contentColor = Color.White
                    )
                ) {
                    Text(stringResource(R.string.usage_monthly_pdf))
                }
            }
        }
    }
}
