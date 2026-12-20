package app.omkar.lockedin.nativeui.ui.usage

import android.app.Application
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.FocusAccessibilityService
import app.omkar.lockedin.FocusConfigStore
import app.omkar.lockedin.FocusMonitorService
import app.omkar.lockedin.UsageStatsCalculator
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale

data class AppUsageItem(
    val packageName: String,
    val appName: String,
    val icon: ImageBitmap?,
    val usageMinutes: Int,
    val usageMs: Long,
    val isProductive: Boolean,
    val category: AppProductivityCategory = if (isProductive) AppProductivityCategory.PRODUCTIVE else AppProductivityCategory.DISTRACTING,
    val isBlocked: Boolean,
    val isProtected: Boolean,
    val isSystem: Boolean = false,
    val dailyLimitMinutes: Int
) {
    val isOverLimit: Boolean
        get() = dailyLimitMinutes > 0 && usageMinutes >= dailyLimitMinutes
}

enum class AppProductivityCategory { PRODUCTIVE, DISTRACTING, NEUTRAL }

internal object UsageProductivityLogic {
    fun isValidCustomLimit(minutes: Int?): Boolean = minutes != null && minutes in 1..1440
    fun percentages(items: List<AppUsageItem>): Pair<Int, Int> {
        val used = items.filter { it.usageMs > 0L && !it.isSystem }
        val total = used.sumOf { it.usageMs }.coerceAtLeast(1L)
        val productive = used.filter { it.category == AppProductivityCategory.PRODUCTIVE }.sumOf { it.usageMs }
        val distracting = used.filter { it.category == AppProductivityCategory.DISTRACTING }.sumOf { it.usageMs }
        return ((productive * 100L / total).toInt()) to ((distracting * 100L / total).toInt())
    }
}

data class UsageUiState(
    val hasUsagePermission: Boolean = false,
    val hasAccessibilityPermission: Boolean = false,
    val totalMinutes: Int = 0,
    val productiveMinutes: Int = 0,
    val distractingMinutes: Int = 0,
    val strictFocusMode: Boolean = false,
    val blockedCount: Int = 0,
    val apps: List<AppUsageItem> = emptyList(),
    val searchQuery: String = "",
    val appCategories: Map<String, AppProductivityCategory> = emptyMap(),
    val categoryFilter: AppProductivityCategory? = null,
    val showAllApps: Boolean = false,
    val isLoading: Boolean = true,
    val focusTodayMinutes: Int = 0,
    val allTimeFocusMinutes: Int = 0,
    val focusWeekMinutes: Int = 0,
    val focusBySubject: Map<String, Int> = emptyMap(),
    val focusByIntent: Map<String, Int> = emptyMap(),
    val focusLastSevenDays: List<Pair<String, Int>> = emptyList(),
    val heatmap: HeatmapData = HeatmapData(emptyList(), emptyList(), 0, 0),
    val bestTimeRange: BestTimeRange = BestTimeRange.THIS_WEEK,
    val bestTimeStats: BestTimeStats = BestTimeStats(List(24) { 0f }, 6, 8, "", false),
    val subjectBalance: SubjectBalanceReport = SubjectBalanceReport(emptyList(), emptyList()),
    val distractionScore: DistractionScoreReport = DistractionScoreReport(100, "Locked in", "", List(7) { 100 }, 0, 0, 0, emptyList()),
    val cachedSessionsByDate: Map<String, List<app.omkar.lockedin.nativeui.data.StudySessionRecord>> = emptyMap(),
    val cachedDailyMinutes: Map<String, Int> = emptyMap()
) {
    val displayProductiveMinutes: Int get() = apps.filter { it.usageMs > 0L && !it.isSystem && it.category == AppProductivityCategory.PRODUCTIVE }.sumOf { (it.usageMs / 60_000L).toInt() }
    val displayDistractingMinutes: Int get() = apps.filter { it.usageMs > 0L && !it.isSystem && it.category == AppProductivityCategory.DISTRACTING }.sumOf { (it.usageMs / 60_000L).toInt() }
    val filteredApps: List<AppUsageItem>
        get() {
            val q = searchQuery.trim().lowercase(Locale.US)
            val base = apps.filter { (categoryFilter == null || it.category == categoryFilter) && (showAllApps || it.usageMinutes > 0 || it.isBlocked || it.dailyLimitMinutes > 0) }
            if (q.isEmpty()) return base
            return base.filter {
                it.appName.lowercase(Locale.US).contains(q) ||
                    it.packageName.lowercase(Locale.US).contains(q)
            }
        }
}

class UsageViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(UsageUiState())
    val uiState: StateFlow<UsageUiState> = _uiState.asStateFlow()

    private val iconCache = mutableMapOf<String, ImageBitmap?>()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val currentRange = _uiState.value.bestTimeRange
            _uiState.update { it.copy(isLoading = true) }
            val loaded = withContext(Dispatchers.IO) {
                loadUsageSnapshot(getApplication(), currentRange)
            }
            _uiState.update {
                loaded.copy(searchQuery = it.searchQuery, isLoading = false)
            }
        }
    }

    fun setBestTimeRange(range: BestTimeRange) {
        _uiState.update { state ->
            state.copy(
                bestTimeRange = range,
                bestTimeStats = UsageInsightsCalculator.computeBestTime(
                    sessionsByDate = state.cachedSessionsByDate,
                    range = range
                )
            )
        }
    }

    fun exportCsv(context: Context): Result<java.io.File> {
        val state = _uiState.value
        val today = StudyHistoryStore.todayKey()
        val csv = UsageInsightsCalculator.buildLast30DaysCsv(
            dailyMinutes = state.cachedDailyMinutes,
            sessionsByDate = state.cachedSessionsByDate,
            todayKey = today
        )
        return UsageExportManager.exportCsvAndShare(context, csv, today)
    }

    fun exportMonthlyPdf(context: Context): Result<java.io.File> {
        val state = _uiState.value
        val today = StudyHistoryStore.todayKey()
        val monthlyBestTime = UsageInsightsCalculator.computeBestTime(
            sessionsByDate = state.cachedSessionsByDate,
            range = BestTimeRange.THIS_MONTH,
            todayKey = today
        )
        return UsageExportManager.exportMonthlyPdfAndShare(
            context = context,
            heatmap = state.heatmap,
            bestTime = monthlyBestTime,
            subjectBalance = state.subjectBalance,
            distractionScore = state.distractionScore,
            todayKey = today
        )
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setCategoryFilter(category: AppProductivityCategory?) { _uiState.update { it.copy(categoryFilter = category) } }
    fun toggleShowAllApps() { _uiState.update { it.copy(showAllApps = !it.showAllApps) } }
    fun setAppCategory(packageName: String, category: AppProductivityCategory) {
        val ctx = getApplication<Application>()
        val categories = HashMap(_uiState.value.appCategories).apply { put(packageName, category) }
        ctx.getSharedPreferences("lockedin_usage_categories", Context.MODE_PRIVATE).edit { putString(packageName, category.name) }
        _uiState.update { state -> state.copy(appCategories = categories, apps = state.apps.map { item ->
            if (item.packageName == packageName) item.copy(category = category, isProductive = category == AppProductivityCategory.PRODUCTIVE) else item
        }.sortedWith(compareByDescending<AppUsageItem> { it.usageMs }.thenBy { it.appName.lowercase(Locale.US) })) }
    }

    fun toggleAppBlocked(packageName: String, blocked: Boolean) {
        val ctx = getApplication<Application>()
        if (blocked && FocusConfigStore.isProtectedPackage(ctx, packageName)) return
        FocusConfigStore.setPackageBlocked(ctx, packageName, blocked)
        _uiState.update { state ->
            val updatedApps = state.apps.map { item ->
                if (item.packageName == packageName) item.copy(isBlocked = blocked) else item
            }
            state.copy(
                apps = updatedApps,
                blockedCount = updatedApps.count { it.isBlocked }
            )
        }
    }

    fun setAppDailyLimit(packageName: String, limitMinutes: Int) {
        val ctx = getApplication<Application>()
        FocusConfigStore.setAppDailyLimit(ctx, packageName, limitMinutes)
        _uiState.update { state ->
            val updatedApps = state.apps.map { item ->
                if (item.packageName == packageName) item.copy(dailyLimitMinutes = limitMinutes) else item
            }
            state.copy(apps = updatedApps)
        }
    }

    fun setStrictFocusMode(enabled: Boolean): Boolean {
        val ctx = getApplication<Application>()
        val a11yEnabled = FocusAccessibilityService.isServiceEnabled(ctx)
        if (enabled && !a11yEnabled) {
            return false
        }
        FocusConfigStore.setStrictFocusMode(ctx, enabled)
        FocusConfigStore.setBlockShorts(ctx, enabled)
        if (!enabled) {
            FocusConfigStore.setYoutubeStudyOnly(ctx, false)
        }
        _uiState.update {
            it.copy(
                strictFocusMode = enabled,
                hasAccessibilityPermission = a11yEnabled
            )
        }
        return true
    }

    private fun loadUsageSnapshot(
        ctx: Context,
        bestTimeRange: BestTimeRange = BestTimeRange.THIS_WEEK
    ): UsageUiState {
        val hasUsage = FocusMonitorService.hasUsageStatsPermission(ctx)
        val hasA11y = FocusAccessibilityService.isServiceEnabled(ctx)
        val strictMode = FocusConfigStore.isStrictFocusMode(ctx) && hasA11y
        val blockedSet = FocusConfigStore.getBlockedPackages(ctx)
        val allowSet = FocusConfigStore.getAllowlist(ctx)
        val protectedSet = FocusConfigStore.getProtectedPackages(ctx)
        val limitsMap = FocusConfigStore.getAppDailyLimits(ctx)
        val savedCategories = ctx.getSharedPreferences("lockedin_usage_categories", Context.MODE_PRIVATE)

        val usageTotalsMs = if (hasUsage) queryTodayUsageTotals(ctx) else emptyMap()

        val pm = ctx.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homePackages = pm.queryIntentActivities(homeIntent, 0)
            .mapNotNull { it.activityInfo?.packageName?.trim() }
            .toSet()
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(launcherIntent, 0)
        val discoveredPackages = LinkedHashSet<String>()
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName?.trim()
            if (!pkg.isNullOrEmpty()) {
                discoveredPackages.add(pkg)
            }
        }
        discoveredPackages.addAll(usageTotalsMs.keys)
        discoveredPackages.addAll(blockedSet)

        val selfPkg = ctx.packageName
        val items = mutableListOf<AppUsageItem>()
        var productiveMs = 0L
        var distractingMs = 0L
        var totalMs = 0L

        for (pkg in discoveredPackages) {
            if (pkg == selfPkg && (usageTotalsMs[pkg] ?: 0L) <= 0L) continue
            val isSystemLauncher = isSystemLauncherPackage(pkg, homePackages)
            val isProtected = protectedSet.contains(pkg) || isSystemLauncher
            val appName = resolveAppName(pm, pkg)
            val ms = (usageTotalsMs[pkg] ?: 0L).coerceAtLeast(0L)
            val mins = Math.round(ms / 60_000.0).toInt()
            val category = runCatching { AppProductivityCategory.valueOf(savedCategories.getString(pkg, null) ?: "") }.getOrNull()
                ?: if (isProductivePackage(pkg, allowSet, blockedSet)) AppProductivityCategory.PRODUCTIVE else AppProductivityCategory.DISTRACTING
            val isProductive = !isSystemLauncher && category == AppProductivityCategory.PRODUCTIVE
            val isBlocked = !isSystemLauncher && blockedSet.contains(pkg)

            if (ms > 0L && !isSystemLauncher) {
                totalMs += ms
                if (isProductive) {
                    productiveMs += ms
                } else {
                    distractingMs += ms
                }
            }

            // Filter out raw unlabelled system packages / background services without launch intents
            val inLauncher = resolved.any { it.activityInfo?.packageName == pkg }
            val hasLaunchIntent = inLauncher || pm.getLaunchIntentForPackage(pkg) != null
            if (!hasLaunchIntent && !isBlocked) continue
            if (appName == pkg && !inLauncher && !isBlocked) continue

            val icon = getOrLoadIcon(pm, pkg)
            items.add(
                AppUsageItem(
                    packageName = pkg,
                    appName = appName,
                    icon = icon,
                    usageMinutes = mins,
                    usageMs = ms,
                    isProductive = isProductive,
                    category = if (isSystemLauncher) AppProductivityCategory.NEUTRAL else category,
                    isBlocked = isBlocked,
                    isProtected = isProtected,
                    isSystem = isSystemLauncher,
                    dailyLimitMinutes = if (isSystemLauncher) 0 else (limitsMap[pkg] ?: 0)
                )
            )
        }

        val sorted = items.sortedWith(
            compareByDescending<AppUsageItem> { it.usageMs }
                .thenByDescending { it.isBlocked }
                .thenBy { it.appName.lowercase(Locale.US) }
        )

        val totalMins = (totalMs / 60_000L).toInt()
        val prodMins = (productiveMs / 60_000L).toInt()
        val distMins = (distractingMs / 60_000L).toInt()

        val focus = StudyHistoryStore.analytics(ctx)
        val categories = items.associate { it.packageName to it.category }
        val appNamesByPkg = items.associate { it.packageName to it.appName }
        val dailyMinutes = StudyHistoryStore.getDailyMinutesMap(ctx)
        val sessionsByDate = StudyHistoryStore.getAllSessionsByDate(ctx)
        val checkpointsByDate = StudyHistoryStore.getAllLectureCheckpointsByDate(ctx)
        val recoveredDates = StudyHistoryStore.getRecoveredDates(ctx)
        val todayKey = StudyHistoryStore.todayKey()

        val heatmap = UsageInsightsCalculator.buildHeatmapGrid(
            dailyMinutes = dailyMinutes,
            sessionsByDate = sessionsByDate,
            recoveredDates = recoveredDates,
            todayKey = todayKey
        )
        val bestTimeStats = UsageInsightsCalculator.computeBestTime(
            sessionsByDate = sessionsByDate,
            range = bestTimeRange,
            todayKey = todayKey
        )
        val subjectBalance = UsageInsightsCalculator.computeSubjectBalance(
            sessionsByDate = sessionsByDate,
            checkpointsByDate = checkpointsByDate,
            todayKey = todayKey
        )
        val distractionEvents = if (hasUsage) {
            querySevenDayDistractionEvents(ctx, categories, appNamesByPkg, homePackages, selfPkg)
        } else {
            emptyList()
        }
        val distractionScore = UsageInsightsCalculator.computeDistractionScore(
            sessionsByDate = sessionsByDate,
            distractionEvents = distractionEvents,
            todayKey = todayKey
        )

        return UsageUiState(
            hasUsagePermission = hasUsage,
            hasAccessibilityPermission = hasA11y,
            totalMinutes = totalMins,
            productiveMinutes = prodMins,
            distractingMinutes = distMins,
            strictFocusMode = strictMode,
            blockedCount = sorted.count { it.isBlocked },
            apps = sorted,
            appCategories = categories,
            focusTodayMinutes = focus.todayMinutes,
            allTimeFocusMinutes = StudyHistoryStore.getTotalFocusMinutes(ctx),
            focusWeekMinutes = focus.weekMinutes,
            focusBySubject = focus.todayBySubject,
            focusByIntent = focus.todayByIntent,
            focusLastSevenDays = focus.lastSevenDays,
            heatmap = heatmap,
            bestTimeRange = bestTimeRange,
            bestTimeStats = bestTimeStats,
            subjectBalance = subjectBalance,
            distractionScore = distractionScore,
            cachedSessionsByDate = sessionsByDate,
            cachedDailyMinutes = dailyMinutes
        )
    }

    private fun querySevenDayDistractionEvents(
        ctx: Context,
        categories: Map<String, AppProductivityCategory>,
        appNamesByPkg: Map<String, String>,
        homePackages: Set<String>,
        selfPkg: String
    ): List<DistractionEvent> {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyList()
        val endMs = System.currentTimeMillis()
        val startMs = endMs - 7L * 24L * 60L * 60L * 1000L
        val events = usm.queryEvents(startMs, endMs) ?: return emptyList()
        val pm = ctx.packageManager
        val result = mutableListOf<DistractionEvent>()
        val lastOpenByPkg = HashMap<String, Long>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg == selfPkg || isSystemLauncherPackage(pkg, homePackages)) continue
            val isResumed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            if (!isResumed) continue
            val cat = categories[pkg]
            val isDistracting = cat == AppProductivityCategory.DISTRACTING ||
                (cat == null && DISTRACTING_HINTS.any { pkg.lowercase(Locale.US).contains(it) })
            if (isDistracting) {
                val prevTs = lastOpenByPkg[pkg] ?: 0L
                if (event.timeStamp - prevTs >= 30_000L) {
                    lastOpenByPkg[pkg] = event.timeStamp
                    val appName = appNamesByPkg[pkg] ?: resolveAppName(pm, pkg)
                    result.add(DistractionEvent(packageName = pkg, appName = appName, timestampMs = event.timeStamp))
                }
            }
        }
        return result
    }

    private fun queryTodayUsageTotals(ctx: Context): Map<String, Long> {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
        val dayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = dayStart.timeInMillis
        val endMs = System.currentTimeMillis()
        val queryStartMs = UsageStatsCalculator.lookbackStartMs(startMs)
        val events = usm.queryEvents(queryStartMs, endMs) ?: return emptyMap()
        val records = mutableListOf<UsageStatsCalculator.UsageEventRecord>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val type = event.eventType
            val resumed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                type == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                type == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            val paused = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                type == UsageEvents.Event.ACTIVITY_PAUSED
            } else {
                @Suppress("DEPRECATION")
                type == UsageEvents.Event.MOVE_TO_BACKGROUND
            }
            if (resumed) {
                records.add(UsageStatsCalculator.UsageEventRecord(pkg, UsageStatsCalculator.EVENT_RESUMED, event.timeStamp))
            } else if (paused) {
                records.add(UsageStatsCalculator.UsageEventRecord(pkg, UsageStatsCalculator.EVENT_PAUSED, event.timeStamp))
            }
        }
        return UsageStatsCalculator.computeDailyTotals(records, startMs, endMs, startMs, 1)
    }

    private fun resolveAppName(pm: PackageManager, pkg: String): String {
        return try {
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString().ifBlank { pkg }
        } catch (_: Exception) {
            pkg
        }
    }

    private fun getOrLoadIcon(pm: PackageManager, pkg: String): ImageBitmap? {
        iconCache[pkg]?.let { return it }
        val loaded = try {
            drawableToImageBitmap(pm.getApplicationIcon(pkg))
        } catch (_: Exception) {
            null
        }
        iconCache[pkg] = loaded
        return loaded
    }

    private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
        val size = 96
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            return if (bmp.width > size || bmp.height > size) {
                bmp.scale(size, size, true).asImageBitmap()
            } else {
                bmp.asImageBitmap()
            }
        }
        val bitmap = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }

    private fun isSystemLauncherPackage(pkg: String, homePackages: Set<String>): Boolean {
        if (pkg in homePackages) return true
        val lower = pkg.lowercase(Locale.US)
        return SYSTEM_LAUNCHER_PREFIXES.any { lower.startsWith(it) }
    }

    private fun isProductivePackage(
        pkg: String,
        allowSet: Set<String>,
        blockedSet: Set<String>
    ): Boolean {
        if (blockedSet.contains(pkg)) return false
        val lower = pkg.lowercase(Locale.US)
        if (DISTRACTING_HINTS.any { lower.contains(it) }) return false
        if (PRODUCTIVE_HINTS.any { lower.contains(it) }) return true
        return allowSet.contains(pkg)
    }

    companion object {
        private val SYSTEM_LAUNCHER_PREFIXES = listOf(
            "com.android.launcher",
            "com.google.android.apps.nexuslauncher",
            "com.miui.home",
            "com.sec.android.app.launcher",
            "com.bbk.launcher",
            "com.oppo.launcher",
            "com.oneplus.launcher",
            "com.huawei.android.launcher",
            "com.realme.launcher",
            "com.vivo.launcher"
        )

        private val PRODUCTIVE_HINTS = listOf(
            "lockedin", "docs", "sheets", "slides", "office", "word", "excel", "powerpoint",
            "notion", "anki", "quizlet", "khan", "duolingo", "wolfram", "desmos", "overleaf",
            "adobe.reader", "pdf", "classroom", "coursera", "udemy", "edx", "physicswallah",
            "unacademy", "vedantu", "byjus", "allen", "chatgpt", "gemini", "claude",
            "calculator", "calendar", "notes", "keep"
        )

        private val DISTRACTING_HINTS = listOf(
            "instagram", "facebook", "snapchat", "tiktok", "musically", "twitter", "x.android",
            "reddit", "whatsapp", "telegram", "discord", "twitch", "netflix", "primevideo",
            "hotstar", "jiocinema", "spotify", "youtube", "pubg", "bgmi", "freefire",
            "roblox", "minecraft", "clash", "supercell", "genshin", "pinterest", "threads"
        )
    }
}
