package app.omkar.lockedin.nativeui

import app.omkar.lockedin.R
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.omkar.lockedin.AppPickerActivity
import app.omkar.lockedin.FocusOverlayActivity
import app.omkar.lockedin.OnboardingActivity
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.StreamingApkUpdater
import app.omkar.lockedin.core.model.AdaptiveShellResolver
import app.omkar.lockedin.core.model.CopilotContext
import app.omkar.lockedin.core.model.EntitlementsProvider
import app.omkar.lockedin.core.model.ProFeature
import app.omkar.lockedin.core.model.resolveSubjectAmbientTheme
import app.omkar.lockedin.feature.copilot.CopilotOverlayHost
import app.omkar.lockedin.feature.copilot.CopilotTriggerChip
import app.omkar.lockedin.nativeui.ai.CopilotController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.omkar.lockedin.nativeui.data.DailyPyqScheduler
import app.omkar.lockedin.nativeui.data.LeaderboardRepository
import app.omkar.lockedin.nativeui.ui.ai.PyqBankScreen
import app.omkar.lockedin.nativeui.audio.SoundscapeController
import app.omkar.lockedin.nativeui.data.AcademicStreamId
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.AppLanguageManager
import app.omkar.lockedin.nativeui.data.AccountSyncManager
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.FirstWinOnboardingStore
import app.omkar.lockedin.nativeui.data.GlobalSearchEngine
import app.omkar.lockedin.nativeui.data.ProductMetricsStore
import app.omkar.lockedin.nativeui.data.ProgressSyncCoordinator
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.UpdateAvailabilityStore
import app.omkar.lockedin.nativeui.data.WeeklyReviewRepository
import app.omkar.lockedin.nativeui.data.ExamModeLogic
import app.omkar.lockedin.nativeui.data.StudyVideo
import app.omkar.lockedin.nativeui.data.YouTubeStudyLogic
import app.omkar.lockedin.nativeui.ui.ai.AiDoubtScreen
import app.omkar.lockedin.nativeui.ui.ai.AiDoubtViewModel
import app.omkar.lockedin.nativeui.ui.ai.StudyDoubtsHistoryPane
import app.omkar.lockedin.nativeui.ui.ai.StudyPlayer
import app.omkar.lockedin.nativeui.ui.ai.StudySegmentedControl
import app.omkar.lockedin.nativeui.ui.ai.YouTubeStudyScreen
import app.omkar.lockedin.nativeui.ui.audio.SoundscapesSheet
import app.omkar.lockedin.nativeui.ui.analytics.AnalyticsViewModel
import app.omkar.lockedin.nativeui.ui.calendar.CalendarViewModel
import app.omkar.lockedin.nativeui.ui.cbt.CbtScreen
import app.omkar.lockedin.nativeui.ui.home.ArlunaCanvasPet
import app.omkar.lockedin.nativeui.ui.home.MascotVisibilityPrefs
import app.omkar.lockedin.nativeui.ui.home.FocusHomeScreen
import app.omkar.lockedin.nativeui.ui.mock.MockTestScreen
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import app.omkar.lockedin.nativeui.ui.onboarding.FirstWinOnboardingSheet
import app.omkar.lockedin.nativeui.ui.insights.InsightsScreen
import app.omkar.lockedin.nativeui.ui.ai.SplitTab
import app.omkar.lockedin.nativeui.ui.insights.InsightsSubTab
import app.omkar.lockedin.nativeui.ui.search.GlobalSearchPalette
import app.omkar.lockedin.nativeui.ui.settings.AboutSheet
import app.omkar.lockedin.nativeui.ui.settings.AccountScreen
import app.omkar.lockedin.nativeui.ui.settings.SettingsHub
import app.omkar.lockedin.nativeui.ui.home.PetWardrobeSheet
import app.omkar.lockedin.nativeui.ui.home.WeeklyReviewDialog
import app.omkar.lockedin.nativeui.focus.FocusOverlayService
import app.omkar.lockedin.nativeui.ui.leaderboard.LeaderboardSheet
import app.omkar.lockedin.nativeui.ui.navigation.CaptureActionSheet
import app.omkar.lockedin.nativeui.ui.navigation.HardwareShortcutAction
import app.omkar.lockedin.nativeui.ui.navigation.HardwareShortcutLogic
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import app.omkar.lockedin.nativeui.ui.navigation.LockedInLandscapeRail
import app.omkar.lockedin.nativeui.ui.navigation.LockedInNavBar
import app.omkar.lockedin.nativeui.ui.navigation.LockedInTopBar
import app.omkar.lockedin.nativeui.ui.navigation.PermissionRationaleDialog
import app.omkar.lockedin.nativeui.ui.placeholders.NativeSettingsSheet
import app.omkar.lockedin.nativeui.ui.shell.LandscapeCommandTopBar
import app.omkar.lockedin.nativeui.ui.shell.StatusLine
import app.omkar.lockedin.nativeui.ui.shell.WorkspaceController
import app.omkar.lockedin.nativeui.ui.shell.WorkspaceLayoutPolicy
import app.omkar.lockedin.nativeui.ui.profile.OnboardingAuthSheet
import app.omkar.lockedin.nativeui.ui.profile.ProfileSheet
import app.omkar.lockedin.nativeui.ui.revision.RevisionScreen
import app.omkar.lockedin.nativeui.ui.notebook.FullScreenNotebookDialog
import app.omkar.lockedin.nativeui.ui.notebook.ProNotebookStudio
import app.omkar.lockedin.nativeui.ui.rooms.RoomsScreen
import app.omkar.lockedin.nativeui.ui.notebook.NotebookUiState
import app.omkar.lockedin.nativeui.ui.notebook.NotebookViewModel
import app.omkar.lockedin.nativeui.ui.rooms.RoomsViewModel
import app.omkar.lockedin.nativeui.ui.store.StudyStoreSheet
import app.omkar.lockedin.nativeui.ui.settings.AppearanceScreen
import app.omkar.lockedin.nativeui.ui.theme.AmbientBackground
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInMotion
import androidx.compose.runtime.CompositionLocalProvider
import app.omkar.lockedin.nativeui.adaptive.AdaptiveScaffold
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import app.omkar.lockedin.nativeui.adaptive.WindowSize
import app.omkar.lockedin.nativeui.adaptive.rememberWindowSize
import app.omkar.lockedin.nativeui.adaptive.resolveAuthoritativeWindowSize
import app.omkar.lockedin.nativeui.adaptive.windowSizeFromConfiguration
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.resolveAmbientFocusState
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier
import app.omkar.lockedin.nativeui.ui.usage.UsageViewModel
import androidx.core.content.edit

class NativeMainActivity : ComponentActivity() {

    private val focusViewModel: FocusViewModel by viewModels()
    private val usageViewModel: UsageViewModel by viewModels()
    private val analyticsViewModel: AnalyticsViewModel by viewModels()
    private val roomsViewModel: RoomsViewModel by viewModels()
    private val notebookViewModel: NotebookViewModel by viewModels()
    private val aiDoubtViewModel: AiDoubtViewModel by viewModels()
    private val calendarViewModel: CalendarViewModel by viewModels()

    private var pendingRouteFromIntent by mutableStateOf<String?>(null)
    private var openPyqDailyTrigger by mutableIntStateOf(0)
    private var openReviewHubTrigger by mutableIntStateOf(0)
    private var pendingShareImageUri by mutableStateOf<String?>(null)
    private var pendingSharePdfUri by mutableStateOf<String?>(null)
    private var pendingPyqSubTabTrigger by mutableIntStateOf(0)
    private var pendingQuickCaptureTrigger by mutableIntStateOf(0)
    private var windowInsetsRefreshTick by mutableIntStateOf(0)
    private var isInMultiWindowModeState by mutableStateOf(false)
    private var configWindowSizeOverride by mutableStateOf<WindowSize?>(null)
    private var configChangeTick by mutableIntStateOf(0)

    private var pendingMediaAction: (() -> Unit)? = null
    private val mediaPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        roomsViewModel.refreshMediaPermissions()
        pendingMediaAction?.invoke()
        pendingMediaAction = null
    }

    private val habitNotifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.rescheduleAll(this)
        app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.catchUpMissed(this)
    }

    private var unknownSourcesCallback: ((Boolean) -> Unit)? = null
    private val unknownSourcesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val granted = StreamingApkUpdater.canInstallPackages(this)
        app.omkar.lockedin.nativeui.data.UpdateAvailabilityStore.recordUnknownSourcesResult(this, granted)
        val cb = unknownSourcesCallback
        unknownSourcesCallback = null
        if (granted) {
            val cachedApk = StreamingApkUpdater.getLastDownloadedApk(this)
            if (cachedApk != null) {
                StreamingApkUpdater.launchApkInstaller(this, cachedApk, null)
            } else {
                cb?.invoke(true)
            }
        } else {
            cb?.invoke(false)
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isInMultiWindowModeState = isInMultiWindowMode
        enableEdgeToEdge()
        requestHighestRefreshRate()
        roomsViewModel.bindNotebook(notebookViewModel)
        StudyHistoryStore.recordAppOpened(this)
        // Milestone D10: one-time notice after a corrupted DB was rebuilt.
        if (app.omkar.lockedin.data.db.DbCorruptionRecovery.consumeNotice(this)) {
            android.widget.Toast.makeText(
                this,
                "Storage issue detected — app rebuilt. Some recent data may be lost.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
        if (PresenceAuth.getApiKey(this).isBlank()) {
            PresenceAuth.configure(this, LeaderboardRepository.WEB_API_KEY)
        }
        pendingRouteFromIntent = intent?.getStringExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION)
        intent?.getStringExtra(app.omkar.lockedin.nativeui.habits.HabitNotificationPolicy.EXTRA_OPEN_HABIT_DEST)
            ?.takeIf { it.isNotBlank() }
            ?.let { pendingRouteFromIntent = it }
        app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.rescheduleAll(this)
        app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.catchUpMissed(this)
        if (intent?.getBooleanExtra(DailyPyqScheduler.EXTRA_OPEN_PYQ_DAILY, false) == true) {
            pendingRouteFromIntent = LockedInDestination.Study.route
            openPyqDailyTrigger++
        }
        if (intent?.getBooleanExtra(DailyPyqScheduler.EXTRA_OPEN_TODAY, false) == true) {
            pendingRouteFromIntent = LockedInDestination.Focus.route
        }
        if (intent?.getBooleanExtra(app.omkar.lockedin.TodaysThreeWidgetProvider.EXTRA_START_25M, false) == true) {
            pendingRouteFromIntent = LockedInDestination.Focus.route
            val currentMin = (focusViewModel.uiState.value.totalDurationMs / 60_000L).toInt()
            if (currentMin != 25) focusViewModel.adjustDurationMinutes(25 - currentMin)
        }
        if (intent?.getBooleanExtra(app.omkar.lockedin.nativeui.data.ReviewReminderScheduler.EXTRA_OPEN_REVIEW_HUB, false) == true) {
            pendingRouteFromIntent = LockedInDestination.Study.route
            openReviewHubTrigger++
        }
        app.omkar.lockedin.nativeui.ui.rooms.PodLogic.parsePodDeepLink(intent?.dataString)?.let { podCode ->
            roomsViewModel.updateJoinCode(podCode)
            pendingRouteFromIntent = LockedInDestination.Rooms.route
        }
        if (intent?.getStringExtra(FocusOverlayActivity.EXTRA_OPEN_DESTINATION) == LockedInDestination.Study.route ||
            intent?.getStringExtra(FocusOverlayActivity.EXTRA_OPEN_DESTINATION) == "ai") {
            aiDoubtViewModel.prefillFromFocusCheckIn(
                intent.getStringExtra(FocusOverlayActivity.EXTRA_SUBJECT).orEmpty(),
                intent.getStringExtra(FocusOverlayActivity.EXTRA_OPEN_DOUBT_APP).orEmpty()
            )
            pendingRouteFromIntent = LockedInDestination.Study.route
        }
        handleDeepLink(intent)
        handleIncomingShare(intent)

        val prefs = getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
        // H2: check before first frame; fresh install persists silently, downgrade never shows.
        val shouldShowChangelogOnStart = app.omkar.lockedin.nativeui.data.ChangelogStore
            .checkAndMarkIfFreshInstall(this)

        setContent {
            // H2: show dismissible post-update changelog sheet only after the first frame renders.
            var showChangelogDialog by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(shouldShowChangelogOnStart) {
                if (shouldShowChangelogOnStart) {
                    androidx.compose.runtime.withFrameNanos { }
                    showChangelogDialog = true
                }
            }
            // Initialize non-essential services after UI is displayed to improve cold start.
            LaunchedEffect(Unit) {
                SoundscapeController.init(this@NativeMainActivity)
                EconomyAndPetStore.init(this@NativeMainActivity)
                ProgressSyncCoordinator.start(applicationContext)
                // H1: real auto-sync trigger (connectivity callback + once-per-UID 5s cold-start sync).
                app.omkar.lockedin.nativeui.data.AutoSyncTrigger.start(applicationContext)
                val authUid = runCatching {
                    com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                }.getOrNull()
                app.omkar.lockedin.nativeui.data.AutoSyncTrigger.onColdStartAuthReady(applicationContext, authUid)
            }

            val economyState by EconomyAndPetStore.state.collectAsStateWithLifecycle()
            LockedInTheme(activeTheme = economyState.activeTheme) {
                val density = LocalDensity.current.density
                val rememberedConfigWindowSize = rememberWindowSize()
                val effectiveConfigWindowSize = configWindowSizeOverride ?: rememberedConfigWindowSize
                var rootSizePx by remember(configChangeTick) { mutableStateOf<IntSize?>(null) }
                val windowSize = remember(rootSizePx, density, effectiveConfigWindowSize) {
                    resolveAuthoritativeWindowSize(
                        measuredPx = rootSizePx,
                        density = density,
                        configurationWindowSize = effectiveConfigWindowSize
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { measured ->
                            if (measured.width > 0 && measured.height > 0 && measured != rootSizePx) {
                                rootSizePx = measured
                            }
                        }
                ) {
                CompositionLocalProvider(
                    LocalReducedMotion provides (rememberMotionDurationScale() == 0f),
                    LocalWindowSize provides windowSize
                ) {
                val palette = LocalLockedInPalette.current
                // Milestone C2: root collects a non-ticking projection; timer consumers isolate ticks.
                val uiState by focusViewModel.rootUiState.collectAsStateWithLifecycle()
                val soundscapeState by SoundscapeController.state.collectAsStateWithLifecycle()
                val workspaceController = remember { WorkspaceController.createForContext(this@NativeMainActivity) }
                val workspaceState by workspaceController.state.collectAsStateWithLifecycle()
                var currentDestination by rememberSaveable { mutableStateOf(LockedInDestination.Focus) }
                // v3.4.1.6 G2: Today Hub is the default landing screen (Option A — keeps 5-tab nav cap).
                var showTodayHub by rememberSaveable { mutableStateOf(true) }
                var insightsSubTab by rememberSaveable { mutableStateOf(InsightsSubTab.OVERVIEW) }
                var pendingStudySubTab by rememberSaveable { mutableStateOf<String?>(null) }
                LaunchedEffect(pendingPyqSubTabTrigger) {
                    if (pendingPyqSubTabTrigger > 0) pendingStudySubTab = "pyq"
                }
                var pendingYouTubeVideoId by rememberSaveable { mutableStateOf<String?>(null) }
                var focusAiInputTrigger by remember { mutableIntStateOf(0) }
                var showCommandPalette by rememberSaveable { mutableStateOf(false) }
                var showCaptureSheet by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(pendingQuickCaptureTrigger) {
                    if (pendingQuickCaptureTrigger > 0) showCaptureSheet = true
                }
                // v3.3.0.8.1 G0b-1: First-launch 5-slide onboarding gate before Today.
                val onboardingFlagStore = remember {
                    app.omkar.lockedin.nativeui.ui.onboarding.OnboardingFlagStore(
                        app.omkar.lockedin.nativeui.ui.onboarding.SharedPrefsOnboardingBackend(
                            this@NativeMainActivity
                        )
                    )
                }
                val onboardingController = remember {
                    app.omkar.lockedin.nativeui.ui.onboarding.OnboardingController(onboardingFlagStore)
                }
                var showOnboardingPager by rememberSaveable {
                    mutableStateOf(!onboardingFlagStore.isCompleted())
                }
                // v3.3.0.8.1 G0b-2: Post-session Micro-Retro overlay controller.
                val pendingMicroRetroSessionId by focusViewModel.pendingMicroRetroSessionId.collectAsStateWithLifecycle()
                val microRetroController = remember {
                    app.omkar.lockedin.nativeui.focus.MicroRetroController(
                        writer = { path, fields ->
                            if (path.contains("/local/", ignoreCase = true)) {
                                android.util.Log.d(
                                    "SessionRetroSync",
                                    "user not authenticated — local save only"
                                )
                                return@MicroRetroController
                            }
                            runCatching {
                                val parts = path.split("/")
                                if (parts.size >= 4) {
                                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                        .document(path)
                                        .set(fields)
                                        .addOnFailureListener { e ->
                                            val user = runCatching {
                                                com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                                            }.getOrNull()
                                            val uid = user?.uid ?: "null"
                                            val isAnon = user?.isAnonymous?.toString() ?: "null"
                                            val tokenPresent = runCatching {
                                                user?.getIdToken(false)?.isSuccessful == true
                                            }.getOrDefault(false)
                                            val appCheckState = runCatching {
                                                val ac = com.google.firebase.appcheck.FirebaseAppCheck.getInstance()
                                                "initialized(${ac.javaClass.simpleName})"
                                            }.getOrElse { "unknown(${it.javaClass.simpleName})" }
                                            android.util.Log.e(
                                                "SessionRetroSync",
                                                "Write failed path=$path keys=${fields.keys.sorted()} " +
                                                    "auth.uid=$uid auth.isAnonymous=$isAnon " +
                                                    "tokenPresent=$tokenPresent appCheck=$appCheckState " +
                                                    "error=${e.javaClass.simpleName}: ${e.message}",
                                                e
                                            )
                                        }
                                } else {
                                    android.util.Log.e(
                                        "SessionRetroSync",
                                        "Skipped malformed path=$path keys=${fields.keys.sorted()}"
                                    )
                                }
                            }.onFailure { e ->
                                android.util.Log.e(
                                    "SessionRetroSync",
                                    "Write threw synchronously path=$path keys=${fields.keys.sorted()} error=${e.message}",
                                    e
                                )
                            }
                        },
                        onRecorded = { record ->
                            app.omkar.lockedin.nativeui.focus.MicroRetroRingBufferStore.record(
                                this@NativeMainActivity,
                                record
                            )
                        },
                        onLocalOnly = {
                            android.util.Log.d(
                                "SessionRetroSync",
                                "user not authenticated — local save only"
                            )
                        }
                    )
                }
                LaunchedEffect(showOnboardingPager) {
                    if (!showOnboardingPager && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@NativeMainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            runCatching {
                                habitNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                }
                if (showOnboardingPager) {
                    app.omkar.lockedin.nativeui.ui.onboarding.OnboardingPagerScreen(
                        controller = onboardingController,
                        streamlined = true,
                        onDone = {
                            FirstWinOnboardingStore.save(
                                this@NativeMainActivity,
                                streamId = onboardingController.state.exam,
                                examYear = "2027",
                                examDate = "",
                                subjects = emptyList()
                            )
                            showOnboardingPager = false
                        },
                        onStartFirstSession = {
                            FirstWinOnboardingStore.save(
                                this@NativeMainActivity,
                                streamId = onboardingController.state.exam,
                                examYear = "2027",
                                examDate = "",
                                subjects = emptyList()
                            )
                            showOnboardingPager = false
                            currentDestination = LockedInDestination.Focus
                        },
                        onOpenSampleNote = {
                            FirstWinOnboardingStore.save(
                                this@NativeMainActivity,
                                streamId = onboardingController.state.exam,
                                examYear = "2027",
                                examDate = "",
                                subjects = emptyList()
                            )
                            showOnboardingPager = false
                            currentDestination = LockedInDestination.Notes
                            notebookViewModel.openNotebookDeckAtPage(
                                app.omkar.lockedin.nativeui.ui.notebook.StarterSampleNoteFactory.STARTER_DECK_ID,
                                0
                            )
                        }
                    )
                    return@CompositionLocalProvider
                }
                if (pendingMicroRetroSessionId != null) {
                    val retroSessionId = pendingMicroRetroSessionId.orEmpty()
                    if (microRetroController.shouldShowFor(retroSessionId)) {
                        androidx.compose.material3.Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                app.omkar.lockedin.nativeui.focus.PostSessionMicroRetroCard(
                                    onSubmit = { rating, note ->
                                        val uid = runCatching {
                                            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                                        }.getOrNull()
                                        microRetroController.submit(uid, retroSessionId, rating, note)
                                        focusViewModel.dismissMicroRetro()
                                    },
                                    onSkip = {
                                        microRetroController.skip(retroSessionId)
                                        focusViewModel.dismissMicroRetro()
                                    }
                                )
                            }
                        }
                    }
                }
                // R2: Mastery Loop full-screen overlays (capture + review hub).
                var showMasteryCapture by rememberSaveable { mutableStateOf(false) }
                var showMasteryReview by rememberSaveable { mutableStateOf(false) }
                var showWeeklyReview by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    val reviewCtx = this@NativeMainActivity.applicationContext
                    WeeklyReviewRepository.flushQueue(reviewCtx)
                    val nowReviewMs = System.currentTimeMillis()
                    if (WeeklyReviewRepository.shouldShow(reviewCtx, nowReviewMs)) {
                        WeeklyReviewRepository.markShown(reviewCtx, nowReviewMs)
                        showWeeklyReview = true
                    }
                }
                LaunchedEffect(openReviewHubTrigger) {
                    if (openReviewHubTrigger > 0) showMasteryReview = true
                }
                var showFirstWin by rememberSaveable {
                    mutableStateOf(!FirstWinOnboardingStore.isComplete(this@NativeMainActivity))
                }
                val currentRoute = currentDestination.route
                // Milestone D1: compute-on-render exam mode (auto-reverts at 14+ days or no exam).
                val examModeActive = ExamModeLogic.isExamModeActive(
                    app.omkar.lockedin.nativeui.data.ExamCountdownLogic.daysUntilExam(
                        StudyHistoryStore.getExamDateKey(this@NativeMainActivity),
                        StudyHistoryStore.todayKey()
                    )
                )
                val hiddenDestinations: Set<LockedInDestination> =
                    if (examModeActive) setOf(LockedInDestination.Rooms) else emptySet()
                val navigateTo: (LockedInDestination) -> Unit = { dest ->
                    if (!ExamModeLogic.isRouteHidden(dest.route, examModeActive)) {
                        showTodayHub = false
                        currentDestination = dest
                    }
                }
                val crossLinkSnackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
                val crossLinkScope = rememberCoroutineScope()
                var pendingPyqQuestionId by rememberSaveable { mutableStateOf<String?>(null) }
                var activeCrossLinkDetail by remember {
                    mutableStateOf<app.omkar.lockedin.nativeui.ui.navigation.CrossLinkDetail?>(null)
                }
                var welcomeBackSnapshot by remember {
                    mutableStateOf<app.omkar.lockedin.nativeui.ui.habits.WelcomeBackSnapshot?>(null)
                }
                LaunchedEffect(Unit) {
                    val wb = withContext(Dispatchers.IO) {
                        app.omkar.lockedin.nativeui.ui.habits.WelcomeBackLogic
                            .checkAndUpdateOnOpen(this@NativeMainActivity)
                    }
                    if (wb != null) welcomeBackSnapshot = wb
                }
                val onNavigateRoute: (String, String?, String?) -> Unit = { route, label, entityId ->
                    val dest = LockedInDestination.entries.firstOrNull { it.route == route }
                    if (dest != null) {
                        val isPyqDeepLink = dest == LockedInDestination.Study &&
                            !entityId.isNullOrBlank() &&
                            label?.startsWith("PYQ", ignoreCase = true) == true
                        val detailKind = app.omkar.lockedin.nativeui.ui.navigation.CrossLinkDetailResolver
                            .classify(route, label, entityId)
                        if (isPyqDeepLink) {
                            pendingPyqQuestionId = entityId
                            pendingStudySubTab = "pyq"
                            navigateTo(dest)
                        } else if (detailKind != null && !entityId.isNullOrBlank()) {
                            navigateTo(dest)
                            crossLinkScope.launch {
                                val loaded = withContext(Dispatchers.IO) {
                                    app.omkar.lockedin.nativeui.ui.navigation.CrossLinkDetailResolver
                                        .loadDetail(this@NativeMainActivity, detailKind, entityId)
                                }
                                if (loaded != null) {
                                    activeCrossLinkDetail = loaded
                                } else {
                                    val fallback = when (detailKind) {
                                        app.omkar.lockedin.nativeui.ui.navigation.CrossLinkEntityKind.RETRO ->
                                            getString(R.string.crosslink_retro_opened)
                                        else -> label?.takeIf { it.isNotBlank() }?.let {
                                            getString(R.string.block_opened_entity_hint, it)
                                        }
                                    }
                                    if (!fallback.isNullOrBlank()) {
                                        crossLinkSnackbarHostState.showSnackbar(fallback)
                                    }
                                }
                            }
                        } else {
                            navigateTo(dest)
                            if (!label.isNullOrBlank()) {
                                crossLinkScope.launch {
                                    crossLinkSnackbarHostState.showSnackbar(
                                        getString(R.string.block_opened_entity_hint, label)
                                    )
                                }
                            }
                        }
                    }
                }
                LaunchedEffect(examModeActive, currentDestination) {
                    if (ExamModeLogic.isRouteHidden(currentDestination.route, examModeActive)) {
                        currentDestination = LockedInDestination.Focus
                    }
                }
                val activeWindowSize = LocalWindowSize.current
                val activeTier = WorkspaceLayoutPolicy.tierFor(activeWindowSize.widthDp)
                val isLandscape = activeWindowSize.useNavRail || activeWindowSize.isLandscape
                val motionScale = app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale()
                LaunchedEffect(activeWindowSize.widthDp, activeWindowSize.heightDp, motionScale) {
                    workspaceController.updateViewport(
                        widthDp = activeWindowSize.widthDp,
                        heightDp = activeWindowSize.heightDp,
                        reducedMotion = motionScale == 0f
                    )
                }
                LaunchedEffect(currentDestination) {
                    workspaceController.setDestination(currentDestination)
                }

                LaunchedEffect(pendingRouteFromIntent) {
                    val target = pendingRouteFromIntent ?: return@LaunchedEffect
                    when (target) {
                        "today_hub" -> showTodayHub = true
                        "ai" -> {
                            showTodayHub = false
                            currentDestination = LockedInDestination.Study
                        }
                        "usage" -> {
                            showTodayHub = false
                            insightsSubTab = InsightsSubTab.APP_USAGE
                            currentDestination = LockedInDestination.Insights
                        }
                        "analytics" -> {
                            showTodayHub = false
                            insightsSubTab = InsightsSubTab.OVERVIEW
                            currentDestination = LockedInDestination.Insights
                        }
                        "calendar" -> {
                            showTodayHub = false
                            insightsSubTab = InsightsSubTab.CALENDAR
                            currentDestination = LockedInDestination.Insights
                        }
                        else -> {
                            LockedInDestination.entries.firstOrNull { it.route == target }?.let { dest ->
                                showTodayHub = false
                                currentDestination = dest
                            }
                        }
                    }
                    pendingRouteFromIntent = null
                }

                var lastBackPressMs by remember { mutableLongStateOf(0L) }

                BackHandler(enabled = currentDestination == LockedInDestination.Focus) {
                    if (uiState.isRunning) {
                        Toast.makeText(
                            this@NativeMainActivity,
                            "Focus session active — pause timer to exit, or press Home to run in background.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        val now = System.currentTimeMillis()
                        if (now - lastBackPressMs <= 2000L) {
                            finish()
                        } else {
                            lastBackPressMs = now
                            Toast.makeText(
                                this@NativeMainActivity,
                                "Press Back again to exit LOCKED-IN",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }

                BackHandler(enabled = currentDestination != LockedInDestination.Focus) {
                    currentDestination = LockedInDestination.Focus
                }

                LaunchedEffect(currentRoute) {
                    roomsViewModel.setRoomsTabVisible(currentRoute == LockedInDestination.Rooms.route)
                    if (currentRoute == LockedInDestination.Notes.route) {
                        notebookViewModel.ensureNotebookLoaded()
                    }
                }

                var showSettings by remember { mutableStateOf(false) }
                var settingsSheetTitleRes by remember { mutableIntStateOf(R.string.settings_title) }
                var showSettingsHub by remember { mutableStateOf(false) }
                var showFormulaBank by remember { mutableStateOf(false) }
                var showCheatSheet by remember { mutableStateOf(false) }
                var formulaBankEntries by remember {
                    mutableStateOf<List<app.omkar.lockedin.data.db.FormulaBankEntryEntity>>(emptyList())
                }
                // Milestone D3: load banked formulas when the Insights entry opens.
                LaunchedEffect(showFormulaBank) {
                    if (showFormulaBank) {
                        formulaBankEntries = withContext(Dispatchers.IO) {
                            runCatching {
                                (this@NativeMainActivity.application as? app.omkar.lockedin.Application)
                                    ?.getContainer()?.formulaBankRepository?.getAll()
                            }.getOrNull()
                        }.orEmpty()
                    }
                }
                var showAboutSheet by remember { mutableStateOf(false) }
                var showAppearanceSheet by remember { mutableStateOf(false) }
                var showAccessibilityRationale by remember { mutableStateOf(false) }
                var showProfileSheet by remember { mutableStateOf(false) }
                var showSoundscapesSheet by remember { mutableStateOf(false) }
                var showStoreSheet by remember { mutableStateOf(false) }
                var showWardrobeSheet by remember { mutableStateOf(false) }
                var evolutionCeremonyTrigger by remember { mutableIntStateOf(0) }
                var showLeaderboardSheet by remember { mutableStateOf(false) }
                var showAccountSheet by remember { mutableStateOf(false) }
                var showOnboardingAuth by remember {
                    mutableStateOf(AccountMigrationManager.shouldShowFirstLaunchCard(this@NativeMainActivity))
                }
                var profileName by remember {
                    mutableStateOf(prefs.getString(FocusViewModel.KEY_STUDENT_NAME, "Scholar") ?: "Scholar")
                }
                var profileTarget by remember {
                    mutableStateOf(
                        prefs.getString(FocusViewModel.KEY_STUDENT_TARGET, "Class 11 • JEE 2028")
                            ?: "Class 11 • JEE 2028"
                    )
                }
                var profileTotalMinutes by remember { androidx.compose.runtime.mutableIntStateOf(0) }

                var updateStatus by remember { mutableStateOf("") }
                var updateProgress by remember { mutableStateOf<Int?>(null) }
                var availableApkUrl by remember { mutableStateOf<String?>(null) }
                var availableVersionLabel by remember { mutableStateOf<String?>(null) }
                var showUnknownSourcesDialog by remember { mutableStateOf(false) }
                var signatureMismatchUrl by remember { mutableStateOf<String?>(null) }
                var activeRevisionDeck by remember { mutableStateOf<RevisionDeck?>(null) }
                var activeStudyVideo by remember { mutableStateOf<StudyVideo?>(null) }
                var activeStudyNextVideos by remember { mutableStateOf<List<StudyVideo>>(emptyList()) }
                var activeStudyVideoSeconds by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
                var showCbtSimulator by remember { mutableStateOf(false) }
                var showMockTest by remember { mutableStateOf(false) }
                var mockResultTestId by remember { mutableStateOf<String?>(null) }
                var cbtInitialSubject by remember { mutableStateOf<String?>(null) }
                var cbtInitialChapter by remember { mutableStateOf<String?>(null) }
                var pyqInitialSubject by remember { mutableStateOf<String?>(null) }
                var pyqInitialChapter by remember { mutableStateOf<String?>(null) }
                var isNotesImmersive by rememberSaveable { mutableStateOf(false) }
                var autoImmersiveActive by rememberSaveable { mutableStateOf(false) }
                var prevLandscapeForAutoImmersive by rememberSaveable { mutableStateOf(isLandscape) }
                var isNotebookMidStroke by remember { mutableStateOf(false) }
                val autoImmersiveKey = app.omkar.lockedin.nativeui.ui.notebook.AutoImmersivePolicy.KEY_DISMISSED_IN_LANDSCAPE
                var notebookImmersiveDismissedInLandscape by rememberSaveable {
                    mutableStateOf(prefs.getBoolean(autoImmersiveKey, false))
                }
                val globalNotebookState by notebookViewModel.state.collectAsStateWithLifecycle()
                val hideGlobalTopBarForNotebookEditor =
                    app.omkar.lockedin.nativeui.ui.notebook.NotebookEditorChromeLogic.shouldHideGlobalTopBar(
                        isNotesTab = currentDestination == LockedInDestination.Notes,
                        shelfLevel = globalNotebookState.notesShelfLevel,
                        isImmersive = isNotesImmersive
                    )
                var topBarDialogOpen by remember { mutableStateOf(false) }
                val copilotScope = rememberCoroutineScope()
                val copilotController = remember { CopilotController(this@NativeMainActivity, copilotScope) }
                val copilotState by copilotController.state.collectAsStateWithLifecycle()
                val adaptiveShell = AdaptiveShellResolver.resolve(
                    widthDp = activeWindowSize.widthDp,
                    heightDp = activeWindowSize.heightDp
                )
                val currentCopilotContext = CopilotContext(
                    destinationRoute = currentDestination.route,
                    destinationLabel = currentDestination.label,
                    activeSubject = uiState.subjectTag,
                    activeTopic = workspaceState.microGoal,
                    isFocusing = uiState.isRunning
                )
                val anyModalOrDialogOpen = showOnboardingAuth || showFirstWin || showCommandPalette || showCaptureSheet ||
                    showSettings || showSettingsHub || showFormulaBank || showCheatSheet ||
                    showAboutSheet || showAppearanceSheet || showAccountSheet || showProfileSheet ||
                    showSoundscapesSheet || showStoreSheet || showWardrobeSheet || showLeaderboardSheet ||
                    showCbtSimulator || showMockTest || activeRevisionDeck != null || showAccessibilityRationale || topBarDialogOpen ||
                    copilotState.isOpen

                LaunchedEffect(Unit) {
                    withContext(Dispatchers.IO) {
                        runCatching { DailyPyqScheduler.refreshAdaptiveScheduleIfNeeded(this@NativeMainActivity) }
                    }
                }

                // U1 + v3.3.0.8.1.2 G2: silent throttled GitHub Releases auto-update check on cold start
                // (12h, IO, never blocks UI) and hydrate Download button state immediately when newer release exists.
                LaunchedEffect(Unit) {
                    runCatching {
                        val st = withContext(Dispatchers.IO) {
                            UpdateAvailabilityStore.checkAndAwait(this@NativeMainActivity)
                        }
                        val installed = StreamingApkUpdater.getInstalledVersionName(this@NativeMainActivity)
                        val action = app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.resolveDownloadAction(
                            remoteVersion = st.latestVersion,
                            installedVersion = installed,
                            apkUrl = st.apkUrl
                        )
                        android.util.Log.d(
                            "AutoUpdater",
                            "cold-start check installed=$installed latest=${st.latestVersion} apkUrlPresent=${!st.apkUrl.isNullOrBlank()} action=$action"
                        )
                        when (action) {
                            app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.DOWNLOAD_APK -> {
                                availableApkUrl = st.apkUrl
                                availableVersionLabel = "v${st.latestVersion}"
                                updateStatus = "Update available: v${st.latestVersion}"
                            }
                            app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.OPEN_RELEASE_PAGE -> {
                                availableApkUrl = null
                                availableVersionLabel = "v${st.latestVersion}"
                                updateStatus = "Update available: v${st.latestVersion} (open GitHub release)"
                            }
                            app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.UP_TO_DATE -> {
                                availableApkUrl = null
                                availableVersionLabel = null
                            }
                        }
                    }
                }

                LaunchedEffect(currentDestination) {
                    if (currentDestination != LockedInDestination.Notes && isNotesImmersive) {
                        isNotesImmersive = false
                        autoImmersiveActive = false
                    }
                }

                // v3.5.16 G2: Auto-enter notebook immersive fullscreen on landscape (skip in split-screen).
                val isNotebookCanvasActive = currentDestination == LockedInDestination.Notes &&
                    globalNotebookState.notesShelfLevel == app.omkar.lockedin.nativeui.ui.rooms.NotesShelfLevel.CANVAS
                LaunchedEffect(
                    isLandscape,
                    isInMultiWindowModeState,
                    isNotebookCanvasActive,
                    anyModalOrDialogOpen,
                    isNotebookMidStroke
                ) {
                    val decision = app.omkar.lockedin.nativeui.ui.notebook.AutoImmersivePolicy.evaluate(
                        isLandscape = isLandscape,
                        wasLandscape = prevLandscapeForAutoImmersive,
                        isInMultiWindowMode = isInMultiWindowModeState,
                        isNotebookCanvasActive = isNotebookCanvasActive,
                        hasModalOpen = anyModalOrDialogOpen,
                        isMidStroke = isNotebookMidStroke,
                        isCurrentlyImmersive = isNotesImmersive,
                        autoImmersiveActive = autoImmersiveActive,
                        dismissedInLandscape = notebookImmersiveDismissedInLandscape
                    )
                    prevLandscapeForAutoImmersive = isLandscape
                    if (decision.nextImmersive != isNotesImmersive) {
                        isNotesImmersive = decision.nextImmersive
                    }
                    autoImmersiveActive = decision.nextAutoImmersiveActive
                    if (decision.nextDismissedInLandscape != notebookImmersiveDismissedInLandscape) {
                        notebookImmersiveDismissedInLandscape = decision.nextDismissedInLandscape
                        prefs.edit { putBoolean(autoImmersiveKey, decision.nextDismissedInLandscape) }
                    }
                }

                LaunchedEffect(
                    currentDestination,
                    uiState.subjectTag,
                    activeRevisionDeck?.deckId,
                    uiState.streakDays,
                    uiState.isRunning
                ) {
                    val examKey = StudyHistoryStore.getExamDateKey(this@NativeMainActivity)
                    val daysToExam = app.omkar.lockedin.nativeui.data.ExamCountdownLogic.daysUntilExam(
                        examKey,
                        StudyHistoryStore.todayKey()
                    )
                    app.omkar.lockedin.CrashlyticsReporter.updateStudyContext(
                        currentScreen = currentDestination.route,
                        sessionSubject = uiState.subjectTag,
                        activeDeck = activeRevisionDeck?.deckId.orEmpty(),
                        streakDays = uiState.streakDays,
                        daysToExam = daysToExam,
                        isFocusing = uiState.isRunning
                    )
                }

                // v3.5.12 G3: Global ZenLandscapePolicy hook (user-opt-in toggle preserved:
                // OFF -> UNSPECIFIED auto-rotate, ON -> SENSOR_LANDSCAPE across all tabs).
                val zenPrefs = remember {
                    getSharedPreferences(
                        app.omkar.lockedin.nativeui.ui.home.ZenLandscapePolicy.PREFS_NAME,
                        Context.MODE_PRIVATE
                    )
                }
                var zenLandscapeEnabled by remember {
                    mutableStateOf(
                        app.omkar.lockedin.nativeui.ui.home.ZenLandscapePolicy.isEnabled(this@NativeMainActivity)
                    )
                }
                androidx.compose.runtime.DisposableEffect(zenPrefs) {
                    val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                        if (key == app.omkar.lockedin.nativeui.ui.home.ZenLandscapePolicy.KEY_ZEN_LANDSCAPE_ENABLED) {
                            zenLandscapeEnabled = app.omkar.lockedin.nativeui.ui.home.ZenLandscapePolicy
                                .isEnabled(this@NativeMainActivity)
                        }
                    }
                    zenPrefs.registerOnSharedPreferenceChangeListener(listener)
                    onDispose { zenPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
                }
                LaunchedEffect(zenLandscapeEnabled) {
                    requestedOrientation = app.omkar.lockedin.nativeui.ui.home.ZenLandscapePolicy
                        .requestedOrientationFor(zenLandscapeEnabled)
                }

                LaunchedEffect(isLandscape, isNotesImmersive, windowInsetsRefreshTick) {
                    val controller = WindowInsetsControllerCompat(window, window.decorView)
                    if (isLandscape || isNotesImmersive) {
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }

                BackHandler(enabled = copilotState.isOpen) {
                    copilotController.dismiss()
                }
                BackHandler(enabled = isNotesImmersive) {
                    isNotesImmersive = false
                    autoImmersiveActive = false
                    val dismissed = app.omkar.lockedin.nativeui.ui.notebook.AutoImmersivePolicy.onManualDismiss(isLandscape)
                    notebookImmersiveDismissedInLandscape = dismissed
                    prefs.edit { putBoolean(autoImmersiveKey, dismissed) }
                }

                val openProfileAction = {
                    profileName = prefs.getString(FocusViewModel.KEY_STUDENT_NAME, "Scholar") ?: "Scholar"
                    profileTarget = prefs.getString(
                        FocusViewModel.KEY_STUDENT_TARGET,
                        "Class 11 • JEE 2028"
                    ) ?: "Class 11 • JEE 2028"
                    profileTotalMinutes = StudyHistoryStore.getTotalFocusMinutes(this@NativeMainActivity)
                    showProfileSheet = true
                }

                val ambientState = resolveAmbientFocusState(
                    isRunning = uiState.isRunning,
                    isPowerBreak = uiState.isPowerBreak,
                    streakDays = uiState.streakDays,
                    sessionJustCompleted = uiState.sessionJustCompleted
                )

                val subjectAmbient = resolveSubjectAmbientTheme(uiState.subjectTag)
                AmbientBackground(
                    focusState = ambientState,
                    subject = subjectAmbient,
                    modifier = Modifier
                        .fillMaxSize()
                        .onKeyEvent { keyEvent ->
                            AppShortcutHandler.handleKeyEvent(
                                keyEvent = keyEvent,
                                currentDestination = currentDestination,
                                isTextFieldFocused = workspaceState.isTextInputFocused,
                                isDialogOpen = anyModalOrDialogOpen,
                                isVideoPlayerActive = activeStudyVideo != null,
                                isCopilotOpen = copilotState.isOpen,
                                onUndoStroke = notebookViewModel::undoWhiteboardStroke,
                                onRedoStroke = notebookViewModel::redoWhiteboardStroke,
                                onToggleCopilot = { copilotController.toggle(currentCopilotContext) },
                                onDismissCopilot = copilotController::dismiss,
                                onOpenCommandPalette = { showCommandPalette = true },
                                onFocusAiDoubt = {
                                    pendingStudySubTab = "ai"
                                    currentDestination = LockedInDestination.Study
                                    focusAiInputTrigger++
                                },
                                onSwitchDestination = { dest ->
                                    currentDestination = dest
                                    workspaceController.setDestination(dest)
                                },
                                onSwitchSplitTab = workspaceController::setSplitTab,
                                onToggleVideoPlayPause = workspaceController::requestVideoPlayPauseToggle,
                                onOpenTimestampNote = {
                                    if (activeStudyVideo != null) {
                                        workspaceController.requestOpenTimestampNote()
                                    } else {
                                        currentDestination = LockedInDestination.Notes
                                        workspaceController.setDestination(LockedInDestination.Notes)
                                    }
                                },
                                onToggleFocusTimer = {
                                    if (uiState.isRunning) focusViewModel.pause() else focusViewModel.startOrResume()
                                }
                            )
                        }
                ) {
                    AdaptiveScaffold(
                        windowSize = activeWindowSize,
                        containerColor = Color.Transparent,
                        contentColor = palette.textPrimary,
                        snackbarHost = { androidx.compose.material3.SnackbarHost(crossLinkSnackbarHostState) },
                        showBottomBar = activeStudyVideo == null,
                        showNavigationRail = activeStudyVideo == null,
                        isImmersive = hideGlobalTopBarForNotebookEditor,
                        topBar = {
                            if (activeStudyVideo != null) {
                                // Full-screen player hides status line & top bar
                            } else if (WorkspaceLayoutPolicy.pinnedTopBarVisible(
                                    tier = activeTier,
                                    isLandscape = isLandscape,
                                    isNotesImmersive = hideGlobalTopBarForNotebookEditor,
                                    hasActiveVideo = false
                                ) && workspaceState.showPinnedFocusBar
                            ) {
                                TimerTickContent(focusViewModel.timerTick) { tick ->
                                    LandscapeCommandTopBar(
                                        isFocusRunning = uiState.isRunning,
                                        formattedTimer = tick.formattedTime,
                                        microGoal = workspaceState.microGoal,
                                        fallbackSubjectTag = uiState.subjectTag,
                                        soundscapeState = soundscapeState,
                                        soundscapeMiniPillExpanded = workspaceState.soundscapeMiniPillExpanded,
                                        onToggleFocusTimer = {
                                            if (uiState.isRunning) focusViewModel.pause() else focusViewModel.startOrResume()
                                        },
                                        onUpdateMicroGoal = workspaceController::setMicroGoal,
                                        onToggleSoundscapePlayPause = {
                                            SoundscapeController.togglePlayPause(this@NativeMainActivity)
                                        },
                                        onToggleSoundscapeMiniPill = workspaceController::setSoundscapeMiniPillExpanded,
                                        onPrimaryVolumeChange = { vol ->
                                            SoundscapeController.setPrimaryVolume(this@NativeMainActivity, vol)
                                        },
                                        onToggleSecondaryLayer = { enabled ->
                                            SoundscapeController.setSecondaryEnabled(this@NativeMainActivity, enabled)
                                        },
                                        onSecondaryVolumeChange = { vol ->
                                            SoundscapeController.setSecondaryVolume(this@NativeMainActivity, vol)
                                        },
                                        onOpenSoundscapesSheet = { showSoundscapesSheet = true },
                                        onDialogOpenChanged = { topBarDialogOpen = it }
                                    )
                                }
                            } else if (isLandscape && !hideGlobalTopBarForNotebookEditor) {
                                TimerTickContent(focusViewModel.timerTick) { tick ->
                                    StatusLine(
                                        isFocusRunning = uiState.isRunning,
                                        elapsedMs = tick.elapsedMs
                                    )
                                }
                            } else if (!hideGlobalTopBarForNotebookEditor) {
                                LockedInTopBar(
                                    initials = uiState.studentInitials,
                                    streakDays = uiState.streakDays,
                                    coinsLabel = if (economyState.isAdminUnlimited) "∞" else economyState.coins.toString(),
                                    onAvatarClick = openProfileAction,
                                    onCoinsClick = { showStoreSheet = true },
                                    onLeaderboardClick = { showLeaderboardSheet = true },
                                    onSearchClick = { showCommandPalette = true },
                                    onSettingsClick = { showSettingsHub = true },
                                    isSoundscapePlaying = soundscapeState.isPlaying,
                                    onSoundscapesClick = { showSoundscapesSheet = true },
                                    isNotesTabActive = currentDestination == LockedInDestination.Notes,
                                    onNotebookSettingsClick = notebookViewModel::openNotebookSettings
                                )
                            }
                        },
                        bottomBar = {
                            LockedInNavBar(
                                currentRoute = if (showTodayHub) "" else currentRoute,
                                onOpenCapture = { showCaptureSheet = true },
                                hiddenDestinations = hiddenDestinations,
                                onNavigate = navigateTo
                            )
                        },
                        navigationRail = {
                            LockedInLandscapeRail(
                                initials = uiState.studentInitials,
                                streakDays = uiState.streakDays,
                                coins = economyState.coins,
                                currentRoute = if (showTodayHub) "" else currentRoute,
                                isSoundscapePlaying = soundscapeState.isPlaying,
                                onNavigate = navigateTo,
                                onAvatarClick = openProfileAction,
                                onCoinsClick = { showStoreSheet = true },
                                onSoundscapesClick = { showSoundscapesSheet = true },
                                onSettingsClick = { showSettings = true },
                                hiddenDestinations = hiddenDestinations
                            )
                        }
                    ) { paneModifier, _ ->
                        val saveableStateHolder = rememberSaveableStateHolder()
                        val contentPane: @Composable (Modifier) -> Unit = { paneModifier ->
                        val motionScale = remember {
                            runCatching {
                                Settings.Global.getFloat(
                                    contentResolver,
                                    Settings.Global.ANIMATOR_DURATION_SCALE,
                                    1f
                                )
                            }.getOrDefault(1f)
                        }
                        val isReducedMotion = LocalReducedMotion.current
                        if (showTodayHub) {
                            app.omkar.lockedin.nativeui.ui.habits.TodayHubScreen(
                                onStartFocus = {
                                    showTodayHub = false
                                    currentDestination = LockedInDestination.Focus
                                },
                                onOpenNotes = {
                                    showTodayHub = false
                                    currentDestination = LockedInDestination.Notes
                                },
                                onOpenCheatSheet = {
                                    showTodayHub = false
                                    showCheatSheet = true
                                },
                                onOpenSensei = {
                                    showTodayHub = false
                                    pendingStudySubTab = "ai"
                                    currentDestination = LockedInDestination.Study
                                    focusAiInputTrigger++
                                },
                                onReviewNow = {
                                    showTodayHub = false
                                    showMasteryReview = true
                                },
                                onOpenErrorTag = { cardId, errLabel ->
                                    onNavigateRoute(LockedInDestination.Study.route, errLabel, cardId)
                                },
                                onOpenChapter = {
                                    showTodayHub = false
                                    pendingStudySubTab = "pyq"
                                    currentDestination = LockedInDestination.Study
                                },
                                onOpenByokSettings = {
                                    showTodayHub = false
                                    settingsSheetTitleRes = R.string.settings_byok_title
                                    showSettings = true
                                },
                                modifier = paneModifier
                            )
                        } else AnimatedContent(
                            targetState = currentDestination,
                            modifier = paneModifier,
                            transitionSpec = {
                                val forward = targetState.ordinal >= initialState.ordinal
                                Motion.sharedAxisX(forward = forward, reducedMotion = isReducedMotion)
                            },
                            label = "main_tab_transition"
                        ) { dest ->
                            saveableStateHolder.SaveableStateProvider(dest.route) {
                                when (dest) {
                                LockedInDestination.Focus -> {
                                // Milestone C2: full ticking state is collected only inside Focus destination.
                                val focusUiState by focusViewModel.uiState.collectAsStateWithLifecycle()
                                val hasByokKey by focusViewModel.hasByokKey.collectAsStateWithLifecycle()
                                FocusHomeScreen(
                                    uiState = focusUiState,
                                    hasByokKey = hasByokKey,
                                    economyState = economyState,
                                    microGoal = workspaceState.microGoal,
                                    today = focusUiState.today,
                                    onOpenSearch = { showCommandPalette = true },
                                    onSelectMode = focusViewModel::selectMode,
                                    onSelectPreset = focusViewModel::selectPreset,
                                    onAdjustCustomMinutes = focusViewModel::adjustCustomMinutes,
                                    onAdjustDurationMinutes = focusViewModel::adjustDurationMinutes,
                                    onSubjectChange = focusViewModel::updateSubjectTag,
                                    onStartOrResume = focusViewModel::startOrResume,
                                    onPause = focusViewModel::pause,
                                    onReset = focusViewModel::reset,
                                    onToggleStrictMode = { enabled ->
                                        val ok = focusViewModel.setStrictMode(enabled)
                                        if (!ok && enabled) {
                                            showAccessibilityRationale = true
                                        }
                                    },
                                    onToggleAllowYouTube = focusViewModel::setAllowYouTubeStudy,
                                    onToggleAllowPw = focusViewModel::setAllowPhysicsWallah,
                                    onToggleBlockShorts = focusViewModel::setBlockShortsInFocus,
                                    onToggleFloatingHud = focusViewModel::setFloatingHudEnabled,
                                    onOpenAppPicker = {
                                        startActivity(Intent(this@NativeMainActivity, AppPickerActivity::class.java))
                                    },
                                    onRefreshPermissions = focusViewModel::refreshAccessibilityStatus,
                                    onOpenLeaderboard = { showLeaderboardSheet = true },
                                    onFeedOrCheerPet = {
                                        val (_, msg) = EconomyAndPetStore.feedOrCheerPet(this@NativeMainActivity)
                                        Toast.makeText(this@NativeMainActivity, msg, Toast.LENGTH_SHORT).show()
                                    },
                                    onOpenStore = { showStoreSheet = true },
                                    onLogQuestionLap = focusViewModel::logQuestionLap,
                                    onFlagMistake = focusViewModel::flagSessionMistake,
                                    onToggleLectureSession = focusViewModel::setLectureSession,
                                    onLogLectureCheckpoint = { focusViewModel.logLectureCheckpoint() },
                                    onStartPowerBreak = focusViewModel::startPowerBreak,
                                    onResumeSameSubjectFromBreak = focusViewModel::resumeSameSubjectFromBreak,
                                    onSkipPowerBreak = focusViewModel::skipPowerBreak,
                                    onSetCustomFocusMinutes = focusViewModel::setCustomFocusMinutes,
                                    onSetCustomBreakMinutes = focusViewModel::setCustomBreakMinutes,
                                    onSetBreaksPerSessionLimit = focusViewModel::setBreaksPerSessionLimit,
                                    onEmergencyExitStrictSession = focusViewModel::emergencyExitStrictSession,
                                    onOpenNotebook = notebookViewModel::openNotebookMode,
                                    onLaunchCbtMock = { showCbtSimulator = true },
                                    onContinueLecture = { videoId ->
                                        pendingYouTubeVideoId = videoId
                                        pendingStudySubTab = "youtube"
                                        currentDestination = LockedInDestination.Study
                                    },
                                    onOpenDailyPyq = {
                                        openPyqDailyTrigger++
                                        pendingStudySubTab = "pyq"
                                        currentDestination = LockedInDestination.Study
                                    },
                                    onOpenRevisitChapter = { subj, chap ->
                                        pyqInitialSubject = subj
                                        pyqInitialChapter = chap
                                        pendingStudySubTab = "pyq"
                                        currentDestination = LockedInDestination.Study
                                    },
                                    onDrillPattern = { subject, chapter ->
                                        pyqInitialSubject = subject
                                        pyqInitialChapter = chapter.ifBlank { null }
                                        pendingStudySubTab = "pyq"
                                        currentDestination = LockedInDestination.Study
                                    },
                                    onDismissPattern = focusViewModel::dismissPatternSpotter,
                                    onStartBacklogChapter = { subject, chapter ->
                                        pyqInitialSubject = subject
                                        pyqInitialChapter = chapter
                                        pendingStudySubTab = "pyq"
                                        currentDestination = LockedInDestination.Study
                                    },
                                    onDismissBacklog = focusViewModel::dismissBacklogBuster,
                                    onOpenStudyTab = {
                                        currentDestination = LockedInDestination.Study
                                    },
                                    onOpenUsage = {
                                        insightsSubTab = InsightsSubTab.APP_USAGE
                                        currentDestination = LockedInDestination.Insights
                                    },
                                    onAcceptStreakRecovery = focusViewModel::acceptStreakRecovery,
                                    onDismissStreakRecovery = focusViewModel::dismissStreakRecovery,
                                    onDismissReplay = focusViewModel::dismissFocusReplay,
                                    onResumeFromChip = focusViewModel::resumeFromChip,
                                    onAcceptGraceResume = focusViewModel::acceptGraceResume,
                                    onDismissGraceResume = focusViewModel::dismissGraceResume
                                )
                                }
                                LockedInDestination.Insights -> {
                                val usageState by usageViewModel.uiState.collectAsStateWithLifecycle()
                                val analyticsState by analyticsViewModel.uiState.collectAsStateWithLifecycle()
                                val calendarState by calendarViewModel.uiState.collectAsStateWithLifecycle()
                                InsightsScreen(
                                    selectedTab = insightsSubTab,
                                    onSelectTab = { insightsSubTab = it },
                                    hasPinnedTopBar = isLandscape && !isNotesImmersive,
                                    analyticsState = analyticsState,
                                    onSelectAnalyticsWindow = analyticsViewModel::selectWindow,
                                    onRefreshAnalytics = analyticsViewModel::refresh,
                                    calendarState = calendarState,
                                    onRefreshCalendar = calendarViewModel::refresh,
                                    onSelectCalendarDate = calendarViewModel::selectDate,
                                    onSetCalendarViewMode = calendarViewModel::setViewMode,
                                    onShiftCalendarMonth = calendarViewModel::shiftMonth,
                                    onLogManualSession = { dateKey, mins, subject ->
                                        calendarViewModel.logManualSession(dateKey, mins, subject)
                                        focusViewModel.refreshFromPrefs()
                                    },
                                    onLaunchTenMinRevision = { subjectFilter ->
                                        activeRevisionDeck = RevisionDeckStore.syncMistakeRevisionDeck(
                                            this@NativeMainActivity,
                                            subjectFilter
                                        )
                                    },
                                    usageState = usageState,
                                    onRefreshUsage = usageViewModel::refresh,
                                    onSearchUsageQueryChange = usageViewModel::updateSearchQuery,
                                    onToggleAppBlocked = usageViewModel::toggleAppBlocked,
                                    onSetAppDailyLimit = usageViewModel::setAppDailyLimit,
                                    onSetAppCategory = usageViewModel::setAppCategory,
                                    onSetCategoryFilter = usageViewModel::setCategoryFilter,
                                    onToggleShowAllApps = usageViewModel::toggleShowAllApps,
                                    onSelectBestTimeRange = usageViewModel::setBestTimeRange,
                                    onExportCsv = { usageViewModel.exportCsv(this@NativeMainActivity) },
                                    onExportPdf = { usageViewModel.exportMonthlyPdf(this@NativeMainActivity) },
                                    onStartMock = {
                                        mockResultTestId = null
                                        showMockTest = true
                                    },
                                    onOpenMockResult = { testId ->
                                        mockResultTestId = testId
                                        showMockTest = true
                                    },
                                    onPracticeChapter = { subj, chap ->
                                        pyqInitialSubject = subj
                                        pyqInitialChapter = chap
                                        pendingStudySubTab = "pyq"
                                        currentDestination = LockedInDestination.Study
                                    },
                                    onOpenNotes = {
                                        currentDestination = LockedInDestination.Notes
                                    },
                                    onOpenFormulaBank = { showFormulaBank = true },
                                    onOpenCheatSheet = { showCheatSheet = true },
                                    onAskDoubt = { subj, chap ->
                                        aiDoubtViewModel.selectSubject(subj)
                                        aiDoubtViewModel.updateQuestion("Explain key concepts and traps in $chap ($subj)")
                                        pendingStudySubTab = "ai"
                                        currentDestination = LockedInDestination.Study
                                    },
                                    liveStrokesProvider = {
                                        val deckStrokes = notebookViewModel.state.value.activeDeck?.activePage?.strokes.orEmpty()
                                        if (deckStrokes.isNotEmpty()) {
                                            deckStrokes
                                        } else {
                                            notebookViewModel.whiteboardState.value.personalStrokes
                                        }
                                    }
                                )
                                }
                                LockedInDestination.Rooms -> {
                                val roomsState by roomsViewModel.uiState.collectAsStateWithLifecycle()
                                val mediaState by roomsViewModel.mediaState.collectAsStateWithLifecycle()
                                RoomsScreen(
                                    uiState = roomsState,
                                    mediaState = mediaState,
                                    webRtcClient = roomsViewModel.webRtcClient,
                                    roomRemainingSecondsFlow = roomsViewModel.roomRemainingSeconds,
                                    diagnosticsFlow = roomsViewModel.diagnosticsText,
                                    whiteboardStateFlow = notebookViewModel.whiteboardState,
                                    onRefreshDirectory = { roomsViewModel.refreshDirectory(force = true) },
                                    onRefreshIdentity = roomsViewModel::refreshIdentity,
                                    onSyncRoom = roomsViewModel::syncActiveRoomNow,
                                    onJoinCodeChange = roomsViewModel::updateJoinCode,
                                    onJoinByCode = { roomsViewModel.joinByCode() },
                                    onJoinPublicRoom = roomsViewModel::joinPublicRoom,
                                    onCreateRoom = { name, subject, isPrivate ->
                                        roomsViewModel.createRoom(name, subject, isPrivate)
                                    },
                                    onCancelJoin = roomsViewModel::cancelJoin,
                                    onRetryJoin = roomsViewModel::retryJoin,
                                    onDismissJoinFailure = roomsViewModel::dismissJoinFailure,
                                    onLeaveRoom = roomsViewModel::leaveActiveRoom,
                                    onToggleRoomTimer = roomsViewModel::toggleRoomTimer,
                                    onResetRoomTimer = { roomsViewModel.resetRoomTimer() },
                                    onResetCustomTimer = { roomsViewModel.resetRoomTimer(it) },
                                    onToggleMic = {
                                        val hasAudio = ContextCompat.checkSelfPermission(
                                            this@NativeMainActivity,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasAudio) {
                                            roomsViewModel.toggleMic()
                                        } else {
                                            pendingMediaAction = { roomsViewModel.toggleMic() }
                                            mediaPermissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                        }
                                    },
                                    onToggleCamera = {
                                        val hasCam = ContextCompat.checkSelfPermission(
                                            this@NativeMainActivity,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasCam) {
                                            roomsViewModel.toggleCamera()
                                        } else {
                                            pendingMediaAction = { roomsViewModel.toggleCamera() }
                                            mediaPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                        }
                                    },
                                    onToggleSpeaker = roomsViewModel::toggleSpeaker,
                                    onToggleTimerShare = roomsViewModel::toggleTimerShare,
                                    onSetIntent = roomsViewModel::setStudyIntent,
                                    onSetPreset = roomsViewModel::setTimerPreset,
                                    onSetDeskDim = roomsViewModel::setDeskDimEnabled,
                                    onSetNoise = roomsViewModel::setNoiseEnabled,
                                    onSetNoiseColor = roomsViewModel::setNoiseColor,
                                    onSetNoiseVolume = roomsViewModel::setNoiseVolume,
                                    onSetBatterySaver = roomsViewModel::setBatterySaver,
                                    onSetAudioRoute = roomsViewModel.webRtcClient::setAudioRoute,
                                    onSwitchCamera = roomsViewModel.webRtcClient::switchCamera,
                                    onChatInputChange = roomsViewModel::updateChatInput,
                                    onSendMessage = roomsViewModel::sendChatMessage,
                                    onSaveRoomSession = roomsViewModel::saveRoomSession,
                                    onWbSelectMode = notebookViewModel::setWhiteboardMode,
                                    onWbSelectTool = notebookViewModel::setWhiteboardTool,
                                    onWbSelectColor = notebookViewModel::setWhiteboardColor,
                                    onWbCycleThickness = notebookViewModel::cycleWhiteboardThickness,
                                    onWbCycleGrid = notebookViewModel::cycleWhiteboardGrid,
                                    onWbCommitStroke = notebookViewModel::commitWhiteboardStroke,
                                    onWbUpdateStroke = notebookViewModel::updateWhiteboardStroke,
                                    onWbUndo = notebookViewModel::undoWhiteboardStroke,
                                    onWbRedo = notebookViewModel::redoWhiteboardStroke,
                                    onWbClear = notebookViewModel::clearActiveWhiteboard,
                                    onWbToggleFullscreen = notebookViewModel::toggleWhiteboardFullscreen,
                                    onWbToggleCollapsed = notebookViewModel::toggleWhiteboardCollapsed,
                                    onWbResizeHeight = notebookViewModel::setWhiteboardHeightDp,
                                    onWbZoomPan = notebookViewModel::setWhiteboardZoomPan,
                                    onWbResetZoom = notebookViewModel::resetWhiteboardZoomPan,
                                    onWbCommitText = notebookViewModel::commitTextNote,
                                    onWbCommitPhoto = notebookViewModel::commitPhotoAttachment,
                                    onWbEmitLaser = notebookViewModel::emitLaserPointer,
                                    onWbSnapShape = notebookViewModel::snapLastStrokeGeometry,
                                    onWbRecognizeInk = notebookViewModel::recognizeInkToText,
                                    onOpenNotebook = notebookViewModel::openNotebookMode,
                                    onCloseNotebook = notebookViewModel::closeNotebookMode,
                                    onSelectNoteFolder = notebookViewModel::selectNoteFolder,
                                    onCreateNoteFolder = notebookViewModel::createNoteFolder,
                                    onPrevNotePage = notebookViewModel::prevNotePage,
                                    onNextNotePage = notebookViewModel::nextNotePage,
                                    onAddNotePage = notebookViewModel::addNotePage,
                                    onToggleShareLiveActivity = { enabled ->
                                        val trackTitle = if (soundscapeState.isPlaying) {
                                            soundscapeState.activeTrack.title
                                        } else {
                                            uiState.subjectTag
                                        }
                                        roomsViewModel.setShareLiveActivity(enabled, trackTitle)
                                    },
                                    onSendSilentCheer = roomsViewModel::sendSilentCheer,
                                    onCreatePod = { name, goal, targetMins, schedule, isPrivate, lowBw ->
                                        roomsViewModel.createPod(name, goal, targetMins, schedule, isPrivate, lowBw)
                                    },
                                    onOpenPod = roomsViewModel::openPod,
                                    onPostPodCheckIn = { mins, note ->
                                        val activeId = roomsState.activeRoom?.id ?: return@RoomsScreen
                                        roomsViewModel.postPodCheckIn(activeId, mins, note)
                                    },
                                    onToggleLowBandwidth = roomsViewModel::setLowBandwidthMode,
                                    onBlockOrReportPod = { targetId, reason, alsoBlock ->
                                        val activeId = roomsState.activeRoom?.id ?: return@RoomsScreen
                                        if (alsoBlock) roomsViewModel.blockPeer(targetId)
                                        roomsViewModel.reportPeerOrPod(activeId, targetId, reason)
                                    }
                                )
                                }
                                LockedInDestination.Notes -> {
                                val notesLaserPulses by roomsViewModel.laserPulsesState.collectAsStateWithLifecycle()
                                val notesState by notebookViewModel.state.collectAsStateWithLifecycle()
                                val notesWbState by notebookViewModel.whiteboardState.collectAsStateWithLifecycle()
                                ProNotebookStudio(
                                    uiState = notesState,
                                    laserPulses = notesLaserPulses,
                                    wbState = notesWbState,
                                    showCloseButton = false,
                                    isImmersiveFullscreen = isNotesImmersive,
                                    onToggleImmersiveFullscreen = { enter ->
                                        isNotesImmersive = enter
                                        autoImmersiveActive = false
                                        val dismissed = if (enter) {
                                            false
                                        } else {
                                            app.omkar.lockedin.nativeui.ui.notebook.AutoImmersivePolicy.onManualDismiss(isLandscape)
                                        }
                                        notebookImmersiveDismissedInLandscape = dismissed
                                        prefs.edit { putBoolean(autoImmersiveKey, dismissed) }
                                    },
                                    onCanvasDrawingChanged = { isNotebookMidStroke = it },
                                    onSelectFolder = notebookViewModel::selectNoteFolder,
                                    onCreateFolder = notebookViewModel::createNoteFolder,
                                    onPrevPage = notebookViewModel::prevNotePage,
                                    onNextPage = notebookViewModel::nextNotePage,
                                    onAddPage = notebookViewModel::addNotePage,
                                    onSelectTool = notebookViewModel::setWhiteboardTool,
                                    onSelectColor = notebookViewModel::setWhiteboardColor,
                                    onCycleThickness = notebookViewModel::cycleWhiteboardThickness,
                                    onCycleGrid = notebookViewModel::cycleWhiteboardGrid,
                                    onCommitStroke = notebookViewModel::commitWhiteboardStroke,
                                    onCommitStrokeWithWidths = notebookViewModel::commitWhiteboardStrokeWithWidths,
                                    onUpdateStroke = notebookViewModel::updateWhiteboardStroke,
                                    onUpdateStrokeGroup = notebookViewModel::updateWhiteboardStrokeGroup,
                                    onUndo = notebookViewModel::undoWhiteboardStroke,
                                    onRedo = notebookViewModel::redoWhiteboardStroke,
                                    onClear = notebookViewModel::clearActiveWhiteboard,
                                    onZoomPan = notebookViewModel::setWhiteboardZoomPan,
                                    onResetZoom = notebookViewModel::resetWhiteboardZoomPan,
                                    onCommitText = notebookViewModel::commitTextNote,
                                    onCommitPhoto = notebookViewModel::commitPhotoAttachment,
                                    onEmitLaser = notebookViewModel::emitLaserPointer,
                                    onSnapShape = notebookViewModel::snapLastStrokeGeometry,
                                    onRecognizeInk = notebookViewModel::recognizeInkToText,
                                    onCommitCustomItem = notebookViewModel::commitCustomItem,
                                    onCommitMindMap = notebookViewModel::commitMindMap,
                                    onLaunchFlashcards = { deck -> activeRevisionDeck = deck },
                                    onToggleZoomWindow = notebookViewModel::toggleZoomWindow,
                                    onToggleZoomAutoAdvance = notebookViewModel::toggleZoomAutoAdvance,
                                    onUpdateZoomViewfinder = notebookViewModel::updateZoomViewfinder,
                                    onToggleRecallView = notebookViewModel::toggleRecallView,
                                    onTogglePalmGuard = notebookViewModel::togglePalmGuard,
                                    onSetGridMode = notebookViewModel::setWhiteboardGridMode,
                                    onCommitSnappedStroke = notebookViewModel::commitSnappedStroke,
                                    onJumpToPage = notebookViewModel::jumpToNotePage,
                                    onDuplicatePage = notebookViewModel::duplicateNotePage,
                                    onInsertPageAfter = notebookViewModel::insertNotePageAfter,
                                    onDeletePage = notebookViewModel::deleteNotePage,
                                    onMovePage = notebookViewModel::moveNotePage,
                                    onSetPageTemplateAt = notebookViewModel::setPageTemplateAt,
                                    onSetCanvasFormat = notebookViewModel::setCanvasFormat,
                                    onFlagLassoMistake = notebookViewModel::flagLassoSelectionAsMistake,
                                    onOpenFolderInShelf = notebookViewModel::openFolderInShelf,
                                    onOpenNotebookDeck = notebookViewModel::openNotebookDeck,
                                    onOpenDeckAtPage = { deckId, pageIdx ->
                                        notebookViewModel.openNotebookDeckAtPage(deckId, pageIdx)
                                    },
                                    onNavigateBackInShelf = notebookViewModel::navigateBackInShelf,
                                    onCreateCustomNotebook = notebookViewModel::createCustomNotebook,
                                    onUpdateNotebookPreferences = notebookViewModel::updateNotebookPreferences,
                                    onSetPinnedFormula = notebookViewModel::setPinnedFormula,
                                    onNavigateRoute = onNavigateRoute,
                                    onSummarizeWithSensei = { prompt ->
                                        aiDoubtViewModel.prefillSharedText(prompt)
                                        pendingStudySubTab = "ai"
                                        currentDestination = LockedInDestination.Study
                                        focusAiInputTrigger++
                                    },
                                    onOpenAiSettings = {
                                        settingsSheetTitleRes = R.string.settings_byok_title
                                        showSettings = true
                                    }
                                )
                                }
                                LockedInDestination.Study -> {
                                val aiState by aiDoubtViewModel.uiState.collectAsStateWithLifecycle()
                                val studyPrefs = remember {
                                    getSharedPreferences(
                                        app.omkar.lockedin.nativeui.ui.onboarding.OnboardingFlagStore.PREFS_NAME,
                                        Context.MODE_PRIVATE
                                    )
                                }
                                var showAiStudioSpotlight by rememberSaveable {
                                    mutableStateOf(!studyPrefs.getBoolean("ai_studio_spotlight_seen_v1", false))
                                }
                                var studySubTab by rememberSaveable { mutableStateOf("ai") }
                                LaunchedEffect(openPyqDailyTrigger) {
                                    if (openPyqDailyTrigger > 0) {
                                        studySubTab = "pyq"
                                    }
                                }
                                LaunchedEffect(pendingStudySubTab) {
                                    val targetSubTab = pendingStudySubTab ?: return@LaunchedEffect
                                    studySubTab = targetSubTab
                                    pendingStudySubTab = null
                                }
                                Box(modifier = Modifier.fillMaxSize()) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    StudySegmentedControl(
                                        selectedTab = studySubTab,
                                        onSelectTab = { studySubTab = it },
                                        primaryColor = palette.primary,
                                        surfaceColor = palette.surface,
                                        borderColor = palette.border,
                                        textPrimary = palette.textPrimary,
                                        textSecondary = palette.textSecondary
                                    )
                                    // N9: Quick JEE/NEET symbol & constant sheet at top of Study tab.
                                    app.omkar.lockedin.nativeui.ui.stem.SymbolSheetCard(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                    when (studySubTab) {
                                        "youtube" -> YouTubeStudyScreen(
                                            modifier = Modifier.weight(1f),
                                            initialVideoId = pendingYouTubeVideoId,
                                            onInitialVideoHandled = { pendingYouTubeVideoId = null },
                                            onOpenVideo = { video, nextList ->
                                                val ytPrefs = getSharedPreferences("youtube_study", Context.MODE_PRIVATE)
                                                YouTubeStudyLogic.saveLastWatched(ytPrefs, video)
                                                activeStudyVideoSeconds = YouTubeStudyLogic.progress(ytPrefs, video.id)
                                                activeStudyNextVideos = nextList
                                                activeStudyVideo = video
                                            }
                                        )
                                        "pyq" -> PyqBankScreen(
                                            openDailyTrigger = openPyqDailyTrigger,
                                            initialSubject = pyqInitialSubject,
                                            initialChapter = pyqInitialChapter,
                                            initialQuestionId = pendingPyqQuestionId,
                                            onInitialQuestionHandled = { pendingPyqQuestionId = null },
                                            initialShareImageUri = pendingShareImageUri,
                                            onInitialShareImageHandled = { pendingShareImageUri = null },
                                            initialSharePdfUri = pendingSharePdfUri,
                                            onInitialSharePdfHandled = { pendingSharePdfUri = null },
                                            onLaunchCbtArena = { subj, chap ->
                                                cbtInitialSubject = subj
                                                cbtInitialChapter = chap
                                                showCbtSimulator = true
                                            },
                                            onLaunchRevisionDeck = { deck ->
                                                val appCtx = this@NativeMainActivity.applicationContext
                                                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                                                    RevisionDeckStore.saveDeck(appCtx, deck)
                                                }
                                                activeRevisionDeck = deck
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        "mistakes" -> app.omkar.lockedin.nativeui.ui.ai.StudyMistakeLogPane(
                                            onLaunchTenMinRevision = { subjectFilter ->
                                                activeRevisionDeck = RevisionDeckStore.syncMistakeRevisionDeck(
                                                    this@NativeMainActivity,
                                                    subjectFilter
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        "doubts" -> StudyDoubtsHistoryPane(
                                            history = aiState.history,
                                            onOpenEntry = { entry ->
                                                aiDoubtViewModel.openHistoryEntry(entry)
                                                studySubTab = "ai"
                                            },
                                            onSaveToRevision = aiDoubtViewModel::saveEntryToRevisionDeck,
                                            onClearHistory = aiDoubtViewModel::clearHistory,
                                            onAskNewDoubt = { studySubTab = "ai" },
                                            modifier = Modifier.weight(1f)
                                        )
                                        else -> AiDoubtScreen(
                                            uiState = aiState,
                                            onRefresh = aiDoubtViewModel::refreshConfigAndStream,
                                            onSelectSubject = aiDoubtViewModel::selectSubject,
                                            onSelectMode = aiDoubtViewModel::selectMode,
                                            onQuestionChange = aiDoubtViewModel::updateQuestion,
                                            onSubmitDoubt = aiDoubtViewModel::submitDoubt,
                                            onCancelDoubt = aiDoubtViewModel::cancelDoubt,
                                            onSaveToRevision = aiDoubtViewModel::saveEntryToRevisionDeck,
                                            onOpenHistoryEntry = aiDoubtViewModel::openHistoryEntry,
                                            onOpenSampleDoubt = aiDoubtViewModel::openSampleDoubt,
                                            onClearHistory = aiDoubtViewModel::clearHistory,
                                            onOpenByokSettings = {
                                                settingsSheetTitleRes = R.string.settings_byok_title
                                                showSettings = true
                                            },
                                            onToggleSearchAllNotesOffline = aiDoubtViewModel::setSearchAllNotesOffline,
                                            onOpenCitation = { noteId ->
                                                notebookViewModel.openDeckAtBlock(noteId, 0, "")
                                                currentDestination = LockedInDestination.Notes
                                            },
                                            focusInputTrigger = focusAiInputTrigger,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                if (showAiStudioSpotlight && studySubTab == "ai") {
                                    app.omkar.lockedin.nativeui.ui.components.ThemeAwareSpotlightOverlay(
                                        title = "Offline AI Studio",
                                        body = "Try offline sample doubts now — no API key required. Add a free Gemini key or download a local model anytime when you are ready.",
                                        ctaLabel = "Explore AI Studio",
                                        onDismiss = {
                                            studyPrefs.edit().putBoolean("ai_studio_spotlight_seen_v1", true).apply()
                                            showAiStudioSpotlight = false
                                        }
                                    )
                                }
                                }
                                }
                            }
                        }
                        }
                        }
                        contentPane(paneModifier)
                    }

                    val globalRoomsState by roomsViewModel.uiState.collectAsStateWithLifecycle()
                    val globalLaserPulses by roomsViewModel.laserPulsesState.collectAsStateWithLifecycle()
                    val anySheetOrModalOpen = showOnboardingAuth || showSettings || showSettingsHub ||
                        showAboutSheet || showAppearanceSheet || showAccountSheet || showProfileSheet ||
                        showSoundscapesSheet || showStoreSheet || showWardrobeSheet || showLeaderboardSheet ||
                        showCbtSimulator || activeRevisionDeck != null || globalNotebookState.isNotebookOpen ||
                        showAccessibilityRationale

                    val mascotVisiblePref by MascotVisibilityPrefs.visibleFlow.collectAsStateWithLifecycle()
                    val isMascotVisible = mascotVisiblePref ?: MascotVisibilityPrefs.isVisible(this@NativeMainActivity)

                    val hideMascotOverlay = !isMascotVisible ||
                        currentDestination != LockedInDestination.Focus ||
                        globalNotebookState.isNotebookOpen ||
                        showCbtSimulator ||
                        activeStudyVideo != null ||
                        anySheetOrModalOpen

                    val companionDensity = LocalDensity.current
                    val companionLayoutDirection = LocalLayoutDirection.current
                    val navBarBottomInsetPx = WindowInsets.navigationBars.getBottom(companionDensity)
                    val sideSystemInsetPx =
                        WindowInsets.safeDrawing.getRight(companionDensity, companionLayoutDirection)
                    val companionDockBottom = with(companionDensity) {
                        val navBarDp = navBarBottomInsetPx.toDp().value
                        val safeDp = if (isLandscape || isNotesImmersive) {
                            app.omkar.lockedin.nativeui.ui.ai.companion.CompanionMascotLogic.safeBottomMarginDp(
                                navBarHeightDp = navBarDp,
                                senseiPillHeightDp = 44f,
                                extraMarginDp = 16f
                            )
                        } else {
                            app.omkar.lockedin.nativeui.ui.ai.companion.CompanionMascotLogic.safeBottomMarginDp(
                                navBarHeightDp = navBarDp + 80f,
                                senseiPillHeightDp = 48f,
                                extraMarginDp = 84f
                            )
                        }
                        safeDp.coerceAtLeast(0f).dp
                    }
                    val companionDockEnd = with(companionDensity) {
                        val sideInsetDp = sideSystemInsetPx.toDp().value
                        app.omkar.lockedin.nativeui.ui.ai.companion.CompanionMascotLogic
                            .safeEndMarginDp(sideInsetDp)
                            .dp
                    }

                    // 120Hz Physics-Enabled Swept-Flame Arluna Mascot (hidden on workspace-intensive screens)
                    // R5: a tier-up is a moment — one ceremony per tier, persisted so it never repeats.
                    LaunchedEffect(economyState.petLevel) {
                        val tier = EconomyAndPetStore.noteTierReached(this@NativeMainActivity) ?: return@LaunchedEffect
                        evolutionCeremonyTrigger += 1
                        repeat(3) { pulse ->
                            this@NativeMainActivity.window?.decorView?.performHapticFeedback(
                                if (pulse % 2 == 0) {
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                        android.view.HapticFeedbackConstants.CONFIRM
                                    } else {
                                        android.view.HapticFeedbackConstants.CLOCK_TICK
                                    }
                                } else {
                                    android.view.HapticFeedbackConstants.LONG_PRESS
                                }
                            )
                            kotlinx.coroutines.delay(110)
                        }
                        Toast.makeText(
                            this@NativeMainActivity,
                            "Arluna reached ${tier.title.uppercase()}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    // CELEBRATING is a transient overlay: fall back to IDLE so "Hyped!" never sticks.
                    LaunchedEffect(economyState.petMood) {
                        if (economyState.petMood == PetMood.CELEBRATING) {
                            kotlinx.coroutines.delay(EconomyAndPetStore.PET_CELEBRATE_RESET_MS)
                            EconomyAndPetStore.setPetMood(PetMood.IDLE)
                        }
                    }
                    // Milestone V: transient EXCITED/PROUD/THINKING moods settle back to IDLE.
                    LaunchedEffect(economyState.petMood) {
                        val mood = economyState.petMood
                        val resetMs = when (mood) {
                            PetMood.EXCITED, PetMood.PROUD -> 2_500L
                            PetMood.THINKING -> 15_000L
                            else -> 0L
                        }
                        if (resetMs > 0L) {
                            kotlinx.coroutines.delay(resetMs)
                            if (EconomyAndPetStore.state.value.petMood == mood) {
                                EconomyAndPetStore.setPetMood(PetMood.IDLE)
                            }
                        }
                    }
                    // U3: SAD reaction (broken streak) falls back to IDLE after 2s.
                    var mascotSparkleTrigger by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                    var mascotLastXp by remember { androidx.compose.runtime.mutableIntStateOf(economyState.totalXp) }
                    LaunchedEffect(economyState.totalXp) {
                        val gain = economyState.totalXp - mascotLastXp
                        mascotLastXp = economyState.totalXp
                        if (gain > 0) mascotSparkleTrigger++
                    }
                    LaunchedEffect(economyState.petMood) {
                        if (economyState.petMood == PetMood.SAD) {
                            kotlinx.coroutines.delay(app.omkar.lockedin.nativeui.ui.home.MascotReactionLogic.SAD_REACTION_MS)
                            if (EconomyAndPetStore.state.value.petMood == PetMood.SAD) {
                                EconomyAndPetStore.setPetMood(PetMood.IDLE)
                            }
                        }
                    }
                    // U3: streak broken -> SAD (2s -> IDLE). Remembers the last observed streak.
                    LaunchedEffect(Unit) {
                        val streakPrefs = getSharedPreferences(StudyHistoryStore.PREFS_NAME, MODE_PRIVATE)
                        val prevStreak = streakPrefs.getInt("mascot_last_streak_days", 0)
                        val curStreak = StudyHistoryStore.getStreakDays(this@NativeMainActivity)
                        if (app.omkar.lockedin.nativeui.ui.home.MascotReactionLogic.shouldPlaySadReaction(prevStreak, curStreak)) {
                            EconomyAndPetStore.setPetMood(PetMood.SAD)
                        }
                        if (curStreak != prevStreak) {
                            streakPrefs.edit { putInt("mascot_last_streak_days", curStreak) }
                        }
                    }
                    if (!hideMascotOverlay && !uiState.isPhoneDownActive) {
                        ArlunaCanvasPet(
                            isFocusing = uiState.isRunning,
                            isPaused = uiState.isPaused,
                            petId = economyState.activePet,
                            petMood = economyState.petMood,
                            petLevel = economyState.petLevel,
                            petDisplayName = economyState.effectivePetName,
                            isStandby = uiState.isPhoneDownActive,
                            equippedAccessories = economyState.equippedAccessories,
                            ceremonyTrigger = evolutionCeremonyTrigger,
                            sparkleTrigger = mascotSparkleTrigger,
                            freeRoam = true,
                            initialEndPaddingDp = companionDockEnd + 8.dp,
                            initialBottomPaddingDp = maxOf(companionDockBottom, 100.dp),
                            modifier = Modifier.fillMaxSize(),
                            onDoubleTap = { showStoreSheet = true }
                        )
                    }

                    if (showAccessibilityRationale) {
                        PermissionRationaleDialog(
                            title = "Accessibility Guard (Optional)",
                            explanation = "Strict Focus Mode uses LOCKED-IN Accessibility Guard to pause Shorts/Reels and block distracting apps only while your focus timer runs. Zero browsing history is logged or uploaded. You can exit Lockdown anytime by pausing/completing the timer or using Emergency Exit.",
                            confirmLabel = "Open Accessibility Settings",
                            onConfirm = {
                                showAccessibilityRationale = false
                                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            },
                            onDismiss = { showAccessibilityRationale = false }
                        )
                    }

                    BackHandler(enabled = anySheetOrModalOpen) {
                        when {
                            showAccessibilityRationale -> showAccessibilityRationale = false
                            showOnboardingAuth -> {
                                AccountMigrationManager.dismissFirstLaunchCard(this@NativeMainActivity, asGuest = true)
                                showOnboardingAuth = false
                            }
                            showAboutSheet -> showAboutSheet = false
                            showAppearanceSheet -> showAppearanceSheet = false
                            showAccountSheet -> showAccountSheet = false
                            showSettingsHub -> showSettingsHub = false
                            showFormulaBank -> showFormulaBank = false
                            showCheatSheet -> showCheatSheet = false
                            showSettings -> showSettings = false
                            showProfileSheet -> showProfileSheet = false
                            showSoundscapesSheet -> showSoundscapesSheet = false
                            showWardrobeSheet -> showWardrobeSheet = false
                            showStoreSheet -> showStoreSheet = false
                            showLeaderboardSheet -> showLeaderboardSheet = false
                            showCbtSimulator -> showCbtSimulator = false
                            showMockTest -> {
                                showMockTest = false
                                mockResultTestId = null
                            }
                            activeRevisionDeck != null -> activeRevisionDeck = null
                            globalNotebookState.isNotebookOpen -> notebookViewModel.closeNotebookMode()
                        }
                    }

                    if (showStoreSheet) {
                        StudyStoreSheet(
                            economyState = economyState,
                            onDismiss = { showStoreSheet = false },
                            onOpenWardrobe = {
                                showStoreSheet = false
                                showWardrobeSheet = true
                            }
                        )
                    }

                    if (showCommandPalette) {
                        GlobalSearchPalette(
                            onDismiss = { showCommandPalette = false },
                            onOpenResult = { result ->
                                when {
                                    result.payload == "action:focus" -> currentDestination = LockedInDestination.Focus
                                    result.payload == "action:doubt" || result.type == GlobalSearchEngine.ResultType.DOUBT -> {
                                        pendingStudySubTab = "ai"
                                        currentDestination = LockedInDestination.Study
                                        focusAiInputTrigger++
                                    }
                                    result.id.startsWith("pyq:") -> {
                                        pendingStudySubTab = "pyq"
                                        currentDestination = LockedInDestination.Study
                                    }
                                    result.id.startsWith("video:") -> {
                                        pendingYouTubeVideoId = result.id.removePrefix("video:")
                                        pendingStudySubTab = "youtube"
                                        currentDestination = LockedInDestination.Study
                                    }
                                    result.id.startsWith("note:") -> {
                                        notebookViewModel.openNotebookMode()
                                        currentDestination = LockedInDestination.Notes
                                    }
                                    result.payload.startsWith("settings:") -> {
                                        showSettings = true
                                        showSettingsHub = true
                                    }
                                    else -> currentDestination = LockedInDestination.Study
                                }
                            }
                        )
                    }

                    if (showFirstWin && !showOnboardingAuth) {
                        FirstWinOnboardingSheet(
                            reducedMotion = motionScale == 0f,
                            onStartFocus = {
                                showFirstWin = false
                                currentDestination = LockedInDestination.Focus
                            },
                            onScan = {
                                showFirstWin = false
                                notebookViewModel.openNotebookMode()
                                currentDestination = LockedInDestination.Notes
                            }
                        )
                    }

                    if (showCaptureSheet) {
                        CaptureActionSheet(
                            onDismiss = { showCaptureSheet = false },
                            expanded = isLandscape,
                            reducedMotion = motionScale == 0f,
                            onScan = {
                                ProductMetricsStore.record(this@NativeMainActivity, ProductMetricsStore.Event.CAPTURE)
                                notebookViewModel.openNotebookMode()
                                currentDestination = LockedInDestination.Notes
                            },
                            onNewNote = {
                                ProductMetricsStore.record(this@NativeMainActivity, ProductMetricsStore.Event.CAPTURE)
                                notebookViewModel.openNotebookMode()
                                currentDestination = LockedInDestination.Notes
                            },
                            onAskDoubt = {
                                ProductMetricsStore.record(this@NativeMainActivity, ProductMetricsStore.Event.CAPTURE)
                                pendingStudySubTab = "ai"
                                currentDestination = LockedInDestination.Study
                                focusAiInputTrigger++
                            },
                            onStartFocus = {
                                currentDestination = LockedInDestination.Focus
                            },
                            onMasteryCapture = {
                                ProductMetricsStore.record(this@NativeMainActivity, ProductMetricsStore.Event.CAPTURE)
                                showMasteryCapture = true
                            }
                        )
                    }

                    if (showMasteryCapture) {
                        Box(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            app.omkar.lockedin.nativeui.ui.ai.mastery.CaptureHubScreen(
                                onBack = { showMasteryCapture = false },
                                onOpenLesson = { _, _ ->
                                    showMasteryCapture = false
                                    pendingStudySubTab = "ai"
                                    currentDestination = LockedInDestination.Study
                                },
                                onOpenDeck = { drafts ->
                                    val byId = LinkedHashMap<String, app.omkar.lockedin.nativeui.data.FlashcardItem>()
                                    app.omkar.lockedin.nativeui.data.RevisionDeckStore
                                        .loadDeck(this@NativeMainActivity, "mastery")?.cards
                                        ?.forEach { byId[it.id] = it }
                                    drafts.forEach { draft ->
                                        byId[draft.id] = app.omkar.lockedin.nativeui.data.FlashcardItem(
                                            id = draft.id,
                                            deckId = "mastery",
                                            subject = draft.topic.ifBlank { "General" },
                                            front = draft.front,
                                            back = draft.back,
                                            sourceTag = "Mastery Capture"
                                        )
                                    }
                                    val masteryDeck = app.omkar.lockedin.nativeui.data.RevisionDeck(
                                        deckId = "mastery",
                                        title = "Mastery Practice",
                                        subject = "All",
                                        cards = byId.values.toList()
                                    )
                                    val appCtx = this@NativeMainActivity.applicationContext
                                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                                        app.omkar.lockedin.nativeui.data.RevisionDeckStore.saveDeck(
                                            appCtx,
                                            masteryDeck
                                        )
                                    }
                                    showMasteryCapture = false
                                    showMasteryReview = true
                                }
                            )
                        }
                    }

                    if (showMasteryReview) {
                        Box(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            app.omkar.lockedin.nativeui.ui.ai.mastery.ReviewHubScreen(
                                onBack = { showMasteryReview = false },
                                onOpenRevision = {
                                    showMasteryReview = false
                                    pendingStudySubTab = "revision"
                                    currentDestination = LockedInDestination.Study
                                }
                            )
                        }
                    }

                    if (showWardrobeSheet) {
                        PetWardrobeSheet(
                            economyState = economyState,
                            onDismiss = { showWardrobeSheet = false }
                        )
                    }

                    if (showWeeklyReview) {
                        WeeklyReviewDialog(onDismiss = { showWeeklyReview = false })
                    }

                    if (showOnboardingAuth) {
                        OnboardingAuthSheet(
                            onDismiss = { showOnboardingAuth = false },
                            onAuthSuccess = { msg ->
                                Toast.makeText(this@NativeMainActivity, msg, Toast.LENGTH_SHORT).show()
                                roomsViewModel.refreshIdentity()
                                ProgressSyncCoordinator.retryNow(this@NativeMainActivity)
                            }
                        )
                    }

                    if (globalNotebookState.isNotebookOpen) {
                        val globalWbState by notebookViewModel.whiteboardState.collectAsStateWithLifecycle()
                        val notebookState by notebookViewModel.state.collectAsStateWithLifecycle()
                        FullScreenNotebookDialog(
                            uiState = notebookState,
                            laserPulses = globalLaserPulses,
                            wbState = globalWbState,
                            onDismiss = notebookViewModel::closeNotebookMode,
                            onSelectFolder = notebookViewModel::selectNoteFolder,
                            onCreateFolder = notebookViewModel::createNoteFolder,
                            onPrevPage = notebookViewModel::prevNotePage,
                            onNextPage = notebookViewModel::nextNotePage,
                            onAddPage = notebookViewModel::addNotePage,
                            onSelectTool = notebookViewModel::setWhiteboardTool,
                            onSelectColor = notebookViewModel::setWhiteboardColor,
                            onCycleThickness = notebookViewModel::cycleWhiteboardThickness,
                            onCycleGrid = notebookViewModel::cycleWhiteboardGrid,
                            onCommitStroke = notebookViewModel::commitWhiteboardStroke,
                            onCommitStrokeWithWidths = notebookViewModel::commitWhiteboardStrokeWithWidths,
                            onUpdateStroke = notebookViewModel::updateWhiteboardStroke,
                            onUpdateStrokeGroup = notebookViewModel::updateWhiteboardStrokeGroup,
                            onUndo = notebookViewModel::undoWhiteboardStroke,
                            onRedo = notebookViewModel::redoWhiteboardStroke,
                            onClear = notebookViewModel::clearActiveWhiteboard,
                            onZoomPan = notebookViewModel::setWhiteboardZoomPan,
                            onResetZoom = notebookViewModel::resetWhiteboardZoomPan,
                            onCommitText = notebookViewModel::commitTextNote,
                            onCommitPhoto = notebookViewModel::commitPhotoAttachment,
                            onEmitLaser = notebookViewModel::emitLaserPointer,
                            onSnapShape = notebookViewModel::snapLastStrokeGeometry,
                            onRecognizeInk = notebookViewModel::recognizeInkToText,
                            onCommitCustomItem = notebookViewModel::commitCustomItem,
                            onCommitMindMap = notebookViewModel::commitMindMap,
                            onLaunchFlashcards = { deck -> activeRevisionDeck = deck }
                        )
                    }

                    activeRevisionDeck?.let { deck ->
                        RevisionScreen(
                            initialDeck = deck,
                            onDismiss = { activeRevisionDeck = null }
                        )
                    }

                    if (showCbtSimulator) {
                        CbtScreen(
                            onDismiss = {
                                showCbtSimulator = false
                                cbtInitialSubject = null
                                cbtInitialChapter = null
                            },
                            onSessionLogged = {
                                calendarViewModel.refresh()
                                focusViewModel.refreshFromPrefs()
                            },
                            onOpenMistakeRevision = {
                                activeRevisionDeck = RevisionDeckStore.syncMistakeRevisionDeck(this@NativeMainActivity)
                            },
                            initialSubject = cbtInitialSubject,
                            initialChapter = cbtInitialChapter
                        )
                    }

                    if (showMockTest) {
                        MockTestScreen(
                            initialResultTestId = mockResultTestId,
                            onClose = {
                                showMockTest = false
                                mockResultTestId = null
                                focusViewModel.refreshFromPrefs()
                            },
                            onReviseWeakChapters = { weakChapters ->
                                showMockTest = false
                                mockResultTestId = null
                                pyqInitialChapter = weakChapters.firstOrNull()
                                currentDestination = LockedInDestination.Study
                            }
                        )
                    }

                    if (showLeaderboardSheet) {
                        LeaderboardSheet(
                            repository = focusViewModel.leaderboardRepository,
                            onDismiss = { showLeaderboardSheet = false }
                        )
                    }

                    if (showSoundscapesSheet) {
                        SoundscapesSheet(
                            state = soundscapeState,
                            onSelectTrack = { track ->
                                SoundscapeController.playTrack(this@NativeMainActivity, track)
                            },
                            onTogglePlayPause = {
                                SoundscapeController.togglePlayPause(this@NativeMainActivity)
                            },
                            onVolumeChange = { volume ->
                                SoundscapeController.setVolume(this@NativeMainActivity, volume)
                            },
                            onToggleAutoStopWithTimer = { enabled ->
                                SoundscapeController.setAutoStopWithTimer(this@NativeMainActivity, enabled)
                            },
                            onPrimaryVolumeChange = { vol ->
                                SoundscapeController.setPrimaryVolume(this@NativeMainActivity, vol)
                            },
                            onToggleSecondaryEnabled = { enabled ->
                                SoundscapeController.setSecondaryEnabled(this@NativeMainActivity, enabled)
                            },
                            onSelectSecondaryTrack = { track ->
                                SoundscapeController.setSecondaryTrack(this@NativeMainActivity, track)
                            },
                            onSecondaryVolumeChange = { vol ->
                                SoundscapeController.setSecondaryVolume(this@NativeMainActivity, vol)
                            },
                            onLayerBalanceChange = { balance ->
                                SoundscapeController.setLayerBalance(this@NativeMainActivity, balance)
                            },
                            onDismiss = { showSoundscapesSheet = false }
                        )
                    }

                    if (showAppearanceSheet) {
                        AppearanceScreen(
                            onOpenThemeStore = { showStoreSheet = true },
                            onDismiss = { showAppearanceSheet = false }
                        )
                    }

                    val checkForUpdatesAction: () -> Unit = {
                        updateStatus = "Checking for updates…"
                        updateProgress = null
                        Toast.makeText(this@NativeMainActivity, "Checking for updates...", Toast.LENGTH_SHORT).show()
                        StreamingApkUpdater.checkLatestRelease(
                            this@NativeMainActivity,
                            object : StreamingApkUpdater.ReleaseCheckCallback {
                                override fun onResult(info: StreamingApkUpdater.ReleaseInfo) {
                                    runOnUiThread {
                                        val action = app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.resolveDownloadAction(
                                            remoteVersion = info.version,
                                            installedVersion = info.installedVersion,
                                            apkUrl = info.apkUrl
                                        )
                                        android.util.Log.d(
                                            "AutoUpdater",
                                            "manual check installed=${info.installedVersion} latest=${info.version} apkUrlPresent=${info.apkUrl.isNotBlank()} action=$action"
                                        )
                                        when (action) {
                                            app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.DOWNLOAD_APK -> {
                                                availableApkUrl = info.apkUrl
                                                availableVersionLabel = "v${info.version}"
                                                updateStatus = "Update available: v${info.version}"
                                                Toast.makeText(this@NativeMainActivity, "Update available: v${info.version}", Toast.LENGTH_SHORT).show()
                                            }
                                            app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.OPEN_RELEASE_PAGE -> {
                                                availableApkUrl = null
                                                availableVersionLabel = "v${info.version}"
                                                updateStatus = "Update available: v${info.version} (open GitHub release)"
                                                Toast.makeText(this@NativeMainActivity, "Update available: v${info.version}", Toast.LENGTH_SHORT).show()
                                            }
                                            app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.UP_TO_DATE -> {
                                                availableApkUrl = null
                                                availableVersionLabel = null
                                                updateStatus = "You're on the latest version (v${info.installedVersion})."
                                                Toast.makeText(this@NativeMainActivity, "You're on the latest version (v${info.installedVersion})", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }

                                override fun onError(message: String) {
                                    runOnUiThread {
                                        updateStatus = message
                                        Toast.makeText(this@NativeMainActivity, message, Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        )
                    }

                    val startInAppApkInstall: (String) -> Unit = { url ->
                        app.omkar.lockedin.nativeui.data.UpdateAvailabilityStore.setPendingApkUrl(this@NativeMainActivity, url)
                        updateStatus = "Downloading update… 0%"
                        updateProgress = 0
                        StreamingApkUpdater.downloadAndInstall(
                            this@NativeMainActivity,
                            url,
                            object : StreamingApkUpdater.DownloadCallback {
                                override fun onProgress(percent: Int, status: String) {
                                    runOnUiThread {
                                        if (percent >= 0) {
                                            updateProgress = percent
                                            updateStatus = if (status == "completed") {
                                                "Download complete. Launching installer…"
                                            } else {
                                                "Downloading update… $percent%"
                                            }
                                        }
                                    }
                                }

                                override fun onError(message: String) {
                                    runOnUiThread {
                                        updateProgress = null
                                        updateStatus = message
                                    }
                                }

                                override fun onPermissionRequired() {
                                    runOnUiThread {
                                        updateProgress = null
                                        updateStatus = getString(R.string.updater_unknown_sources_title)
                                        // Prevent re-prompt loops when user already declined this session.
                                        if (!app.omkar.lockedin.nativeui.data.UpdateAvailabilityStore.isUnknownSourcesDeclinedInSession(this@NativeMainActivity)) {
                                            showUnknownSourcesDialog = true
                                        } else {
                                            updateStatus = "Install permission declined — enable 'Install unknown apps' in Settings to install."
                                        }
                                    }
                                }

                                override fun onSignatureMismatch(releasePageUrl: String) {
                                    runOnUiThread {
                                        updateProgress = null
                                        updateStatus = getString(R.string.updater_sig_mismatch_title)
                                        signatureMismatchUrl = releasePageUrl
                                    }
                                }
                            }
                        )
                    }

                    val installAvailableUpdateAction: () -> Unit = {
                        val url = availableApkUrl
                        if (url != null) {
                            startInAppApkInstall(url)
                        }
                    }

                    if (showChangelogDialog) {
                        app.omkar.lockedin.nativeui.data.ChangelogDialog(
                            onDismiss = { showChangelogDialog = false }
                        )
                    }

                    if (showUnknownSourcesDialog) {
                        val oemStepsRes = when (StreamingApkUpdater.resolveOemType()) {
                            StreamingApkUpdater.OemType.MIUI -> R.string.updater_oem_steps_miui
                            StreamingApkUpdater.OemType.VIVO -> R.string.updater_oem_steps_vivo
                            StreamingApkUpdater.OemType.IQOO -> R.string.updater_oem_steps_iqoo
                            StreamingApkUpdater.OemType.STOCK -> R.string.updater_oem_steps_stock
                        }
                        app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog(
                            onDismissRequest = { showUnknownSourcesDialog = false },
                            title = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.updater_unknown_sources_title)) },
                            text = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(oemStepsRes)) },
                            confirmButton = {
                                androidx.compose.material3.TextButton(onClick = {
                                    showUnknownSourcesDialog = false
                                    app.omkar.lockedin.nativeui.data.UpdateAvailabilityStore.clearUnknownSourcesDeclinedForRetry(this@NativeMainActivity)
                                    val pendingUrl = app.omkar.lockedin.nativeui.data.UpdateAvailabilityStore.getPendingApkUrl(this@NativeMainActivity)
                                        ?: availableApkUrl
                                    unknownSourcesCallback = { granted ->
                                        runOnUiThread {
                                            if (granted) {
                                                updateStatus = "Permission granted. Launching installer…"
                                                if (!pendingUrl.isNullOrBlank()) {
                                                    startInAppApkInstall(pendingUrl)
                                                }
                                            } else {
                                                updateStatus = "Install permission declined — enable 'Install unknown apps' in Settings to install."
                                            }
                                        }
                                    }
                                    runCatching {
                                        unknownSourcesLauncher.launch(
                                            StreamingApkUpdater.buildUnknownAppSourcesIntent(this@NativeMainActivity)
                                                .apply { flags = 0 }
                                        )
                                    }.onFailure {
                                        unknownSourcesCallback = null
                                        runCatching {
                                            startActivity(StreamingApkUpdater.buildUnknownAppSourcesIntent(this@NativeMainActivity))
                                        }
                                    }
                                }) {
                                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.updater_open_settings))
                                }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = {
                                    showUnknownSourcesDialog = false
                                    app.omkar.lockedin.nativeui.data.UpdateAvailabilityStore.recordUnknownSourcesResult(this@NativeMainActivity, false)
                                    updateStatus = "Install cancelled. Tap Update Now whenever you're ready."
                                }) {
                                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.updater_cancel))
                                }
                            }
                        )
                    }

                    signatureMismatchUrl?.let { releaseUrl ->
                        app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog(
                            onDismissRequest = { signatureMismatchUrl = null },
                            title = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.updater_sig_mismatch_title)) },
                            text = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.updater_sig_mismatch_body)) },
                            confirmButton = {
                                androidx.compose.material3.TextButton(onClick = {
                                    signatureMismatchUrl = null
                                    runCatching {
                                        startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(releaseUrl)))
                                    }
                                }) {
                                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.updater_open_github))
                                }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = { signatureMismatchUrl = null }) {
                                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.updater_cancel))
                                }
                            }
                        )
                    }

                    if (showAboutSheet) {
                        AboutSheet(
                            appVersion = StreamingApkUpdater.getInstalledVersionName(this@NativeMainActivity),
                            updateStatus = updateStatus,
                            updateProgress = updateProgress,
                            availableApkUrl = availableApkUrl,
                            availableVersionLabel = availableVersionLabel,
                            onCheckUpdates = checkForUpdatesAction,
                            onInstallAvailableUpdate = installAvailableUpdateAction,
                            onOpenData = {
                                showAboutSheet = false
                                settingsSheetTitleRes = R.string.card_data
                                showSettings = true
                            },
                            onDismiss = { showAboutSheet = false }
                        )
                    }

                    if (showAccountSheet) {
                        AccountScreen(onBack = { showAccountSheet = false })
                    }

                    if (showCheatSheet) {
                        app.omkar.lockedin.nativeui.ui.insights.CheatSheetScreen(
                            onBack = { showCheatSheet = false },
                            onOpenEntry = { entry ->
                                showCheatSheet = false
                                currentDestination = LockedInDestination.Notes
                                notebookViewModel.openDeckAtBlock(
                                    deckId = entry.deckId,
                                    pageIndex = entry.pageIndex,
                                    blockId = entry.blockId
                                )
                            }
                        )
                    }

                    if (showFormulaBank) {
                        val scope = rememberCoroutineScope()
                        app.omkar.lockedin.nativeui.ui.insights.FormulaBankScreen(
                            entries = formulaBankEntries,
                            onBack = { showFormulaBank = false },
                            onAddFormula = { entity ->
                                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                    val repo = (this@NativeMainActivity.application as? app.omkar.lockedin.Application)
                                        ?.getContainer()?.formulaBankRepository ?: return@launch
                                    repo.addIfMissing(entity)
                                    val updated = repo.getAll()
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        formulaBankEntries = updated
                                    }
                                }
                            }
                        )
                    }

                    if (showSettingsHub) {
                        SettingsHub(
                            onOpenAccount = {
                                showSettingsHub = false
                                showAccountSheet = true
                            },
                            onOpenStudy = {
                                showSettingsHub = false
                                settingsSheetTitleRes = R.string.card_study
                                showSettings = true
                            },
                            onOpenFocus = {
                                showSettingsHub = false
                                settingsSheetTitleRes = R.string.card_focus
                                showSettings = true
                            },
                            onOpenAppearance = {
                                showSettingsHub = false
                                showAppearanceSheet = true
                            },
                            onOpenNotifications = {
                                showSettingsHub = false
                                settingsSheetTitleRes = R.string.card_notifications
                                showSettings = true
                            },
                            onOpenData = {
                                showSettingsHub = false
                                settingsSheetTitleRes = R.string.card_data
                                showSettings = true
                            },
                            onOpenAbout = {
                                showSettingsHub = false
                                showAboutSheet = true
                            },
                            strictModeEnabled = uiState.strictModeEnabled,
                            onToggleStrictMode = { enabled ->
                                val ok = focusViewModel.setStrictMode(enabled)
                                if (!ok && enabled) {
                                    showSettingsHub = false
                                    showAccessibilityRationale = true
                                }
                            },
                            onInstallApk = startInAppApkInstall,
                            updateStatus = updateStatus,
                            updateProgress = updateProgress,
                            onDismiss = { showSettingsHub = false }
                        )
                    } else if (showSettings) {
                        NativeSettingsSheet(
                            appVersion = StreamingApkUpdater.getInstalledVersionName(this@NativeMainActivity),
                            updateStatus = updateStatus,
                            updateProgress = updateProgress,
                            availableApkUrl = availableApkUrl,
                            availableVersionLabel = availableVersionLabel,
                            economyState = economyState,
                            strictModeEnabled = uiState.strictModeEnabled,
                            onToggleStrictMode = { enabled ->
                                val ok = focusViewModel.setStrictMode(enabled)
                                if (!ok && enabled) {
                                    showAccessibilityRationale = true
                                }
                            },
                            floatingHudEnabled = uiState.floatingHudEnabled,
                            hasOverlayPermission = uiState.hasOverlayPermission,
                            onToggleFloatingHud = focusViewModel::setFloatingHudEnabled,
                            onOpenStore = {
                                showSettings = false
                                showStoreSheet = true
                            },
                            onOpenProfileSheet = {
                                showSettings = false
                                showProfileSheet = true
                            },
                            onProfileSaved = {
                                profileName = prefs.getString(FocusViewModel.KEY_STUDENT_NAME, "Scholar") ?: "Scholar"
                                profileTarget = prefs.getString(FocusViewModel.KEY_STUDENT_TARGET, "Class 11 • JEE 2028") ?: "Class 11 • JEE 2028"
                                focusViewModel.refreshFromPrefs()
                                roomsViewModel.refreshIdentity()
                                aiDoubtViewModel.refreshConfigAndStream()
                                calendarViewModel.refresh()
                            },
                            onOpenSetupGuide = {
                                showSettings = false
                                startActivity(Intent(this@NativeMainActivity, OnboardingActivity::class.java))
                            },
                            onCheckUpdates = checkForUpdatesAction,
                            onInstallAvailableUpdate = installAvailableUpdateAction,
                            onByokSaved = {
                                aiDoubtViewModel.refreshConfigAndStream()
                            },
                            titleRes = settingsSheetTitleRes,
                            onDismiss = { showSettings = false }
                        )
                    }

                    if (showProfileSheet) {
                        val savedStreamId = prefs.getString(
                            AcademicStreams.KEY_ACADEMIC_STREAM,
                            AcademicStreamId.SCIENCE_JEE_NEET.id
                        ) ?: AcademicStreamId.SCIENCE_JEE_NEET.id
                        val savedCustomStreamName = prefs.getString(AcademicStreams.KEY_CUSTOM_STREAM_NAME, "") ?: ""
                        val savedCustomSubjects = prefs.getString(AcademicStreams.KEY_CUSTOM_SUBJECTS, "") ?: ""
                        ProfileSheet(
                            initialName = profileName,
                            initialTarget = profileTarget,
                            initialInitials = uiState.studentInitials,
                            initialStreamId = savedStreamId,
                            initialCustomStreamName = savedCustomStreamName,
                            initialCustomSubjects = savedCustomSubjects,
                            initialClassLevel = app.omkar.lockedin.nativeui.data.ClassLevelFilter.userClassLevel(prefs),
                            initialCoachingBatch = app.omkar.lockedin.nativeui.data.ClassLevelFilter.coachingBatch(prefs),
                            totalFocusMinutes = profileTotalMinutes,
                            streakDays = uiState.streakDays,
                            onSave = { name, target, initials, streamId, customStreamName, customSubjectsRaw, classLevel, coachingBatch ->
                                prefs.edit { putString(FocusViewModel.KEY_STUDENT_NAME, name); putString(FocusViewModel.KEY_STUDENT_TARGET, target); putString(FocusViewModel.KEY_STUDENT_INITIALS, initials) }
                                app.omkar.lockedin.nativeui.data.ClassLevelFilter.saveProfilePrefs(prefs, classLevel, coachingBatch)
                                AcademicStreams.saveSelectedStream(
                                    prefs = prefs,
                                    streamId = streamId,
                                    customStreamName = customStreamName,
                                    customSubjectsRaw = customSubjectsRaw
                                )
                                profileName = name
                                profileTarget = target
                                focusViewModel.refreshFromPrefs()
                                roomsViewModel.refreshIdentity()
                                aiDoubtViewModel.refreshConfigAndStream()
                                calendarViewModel.refresh()
                                showProfileSheet = false
                            },
                            onDismiss = { showProfileSheet = false }
                        )
                    }

                    val playingVideo = activeStudyVideo
                    if (playingVideo != null) {
                        val ytPrefs = remember { getSharedPreferences("youtube_study", Context.MODE_PRIVATE) }
                        // v2.0.7 Theater: in landscape the rail stays beside the
                        // player as a collapsing strip (72 dp -> 44 dp while a
                        // video plays), so the video gains 28 dp of width.
                        // Portrait keeps the full-screen Cinema player.
                        val theaterPlayer: @Composable (Modifier) -> Unit = { playerModifier ->
                            StudyPlayer(
                                video = playingVideo,
                                nextVideos = activeStudyNextVideos,
                                startSeconds = activeStudyVideoSeconds,
                                onProgress = { seconds ->
                                    activeStudyVideoSeconds = seconds
                                    YouTubeStudyLogic.saveLastWatched(ytPrefs, playingVideo)
                                    ytPrefs.edit { putFloat(YouTubeStudyLogic.progressKey(playingVideo.id), seconds) }
                                },
                                onSelectVideo = { next ->
                                    YouTubeStudyLogic.saveLastWatched(ytPrefs, next)
                                    activeStudyVideo = next
                                    activeStudyVideoSeconds = YouTubeStudyLogic.progress(ytPrefs, next.id)
                                },
                                onBack = { activeStudyVideo = null },
                                aiViewModel = aiDoubtViewModel,
                                onOpenByokSettings = {
                                    settingsSheetTitleRes = R.string.settings_byok_title
                                    showSettings = true
                                },
                                selectedSplitTab = workspaceState.activeSplitTab,
                                onSelectSplitTab = workspaceController::setSplitTab,
                                videoPlayPauseToggleToken = workspaceState.videoPlayPauseToggleToken,
                                openTimestampNoteToken = workspaceState.openTimestampNoteToken,
                                onTextInputFocusChanged = workspaceController::setTextInputFocused,
                                modifier = playerModifier
                            )
                        }
                        if (activeWindowSize.useNavRail) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                LockedInLandscapeRail(
                                    initials = uiState.studentInitials,
                                    streakDays = uiState.streakDays,
                                    coins = economyState.coins,
                                    currentRoute = currentRoute,
                                    isSoundscapePlaying = soundscapeState.isPlaying,
                                    isVideoPlaying = true,
                                    onNavigate = navigateTo,
                                    onAvatarClick = openProfileAction,
                                    onCoinsClick = { showStoreSheet = true },
                                    onSoundscapesClick = { showSoundscapesSheet = true },
                                    onSettingsClick = { showSettings = true },
                                    hiddenDestinations = hiddenDestinations
                                )
                                theaterPlayer(Modifier.weight(1f).fillMaxHeight())
                            }
                        } else {
                            theaterPlayer(Modifier.fillMaxSize())
                        }
                    }

                    if (!hideGlobalTopBarForNotebookEditor && activeStudyVideo == null && !copilotState.isOpen &&
                        EntitlementsProvider.current.isEntitled(ProFeature.UNLIMITED_COPILOT_ARTIFACTS)
                    ) {
                        CopilotTriggerChip(
                            availability = copilotState.availability,
                            onClick = { copilotController.open(currentCopilotContext) },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(
                                    end = 16.dp,
                                    bottom = if (isLandscape) 40.dp else 92.dp
                                )
                        )
                    }

                    val copilotMotionScale = if (workspaceState.reducedMotion) 0f else 1f
                    CopilotOverlayHost(
                        state = copilotState,
                        asSidePanel = adaptiveShell.copilotAsSidePanel,
                        motionScale = copilotMotionScale,
                        onDismiss = copilotController::dismiss,
                        onQueryChange = copilotController::updateQuery,
                        onSendPrompt = copilotController::sendPrompt,
                        onSelectArtifact = copilotController::selectArtifact,
                        onOpenByokSettings = {
                            copilotController.dismiss()
                            settingsSheetTitleRes = R.string.settings_byok_title
                            showSettings = true
                        }
                    )
                    activeCrossLinkDetail?.let { detail ->
                        app.omkar.lockedin.nativeui.ui.navigation.CrossLinkDetailSheet(
                            detail = detail,
                            onDismiss = { activeCrossLinkDetail = null }
                        )
                    }
                    app.omkar.lockedin.nativeui.habits.AchievementToastHost()
                    welcomeBackSnapshot?.let { wb ->
                        app.omkar.lockedin.nativeui.ui.habits.WelcomeBackSheet(
                            snapshot = wb,
                            onStartToday = {
                                welcomeBackSnapshot = null
                                showTodayHub = true
                            },
                            onDismiss = { welcomeBackSnapshot = null }
                        )
                    }
                }
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRouteFromIntent = intent.getStringExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION)
            ?: intent.getStringExtra(FocusOverlayActivity.EXTRA_OPEN_DESTINATION)
        intent.getStringExtra(app.omkar.lockedin.nativeui.habits.HabitNotificationPolicy.EXTRA_OPEN_HABIT_DEST)
            ?.takeIf { it.isNotBlank() }
            ?.let { pendingRouteFromIntent = it }
        if (intent.getBooleanExtra(DailyPyqScheduler.EXTRA_OPEN_PYQ_DAILY, false)) {
            pendingRouteFromIntent = LockedInDestination.Study.route
            openPyqDailyTrigger++
        }
        if (intent.getBooleanExtra(DailyPyqScheduler.EXTRA_OPEN_TODAY, false)) {
            pendingRouteFromIntent = LockedInDestination.Focus.route
        }
        if (intent.getBooleanExtra(app.omkar.lockedin.TodaysThreeWidgetProvider.EXTRA_START_25M, false)) {
            pendingRouteFromIntent = LockedInDestination.Focus.route
            val currentMin = (focusViewModel.uiState.value.totalDurationMs / 60_000L).toInt()
            if (currentMin != 25) focusViewModel.adjustDurationMinutes(25 - currentMin)
        }
        app.omkar.lockedin.nativeui.ui.rooms.PodLogic.parsePodDeepLink(intent.dataString)?.let { podCode ->
            roomsViewModel.updateJoinCode(podCode)
            pendingRouteFromIntent = LockedInDestination.Rooms.route
        }
        if (intent.getStringExtra(FocusOverlayActivity.EXTRA_OPEN_DESTINATION) == LockedInDestination.Study.route ||
            intent.getStringExtra(FocusOverlayActivity.EXTRA_OPEN_DESTINATION) == "ai") {
            aiDoubtViewModel.prefillFromFocusCheckIn(
                intent.getStringExtra(FocusOverlayActivity.EXTRA_SUBJECT).orEmpty(),
                intent.getStringExtra(FocusOverlayActivity.EXTRA_OPEN_DOUBT_APP).orEmpty()
            )
        }
        handleDeepLink(intent)
        handleIncomingShare(intent)
    }

    /** v3.3.0.8.1 G0b-4: Handle widget/notification/shortcut deep links on cold start and onNewIntent. */
    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.dataString?.trim().orEmpty()
        if (uri.isEmpty()) return
        when {
            uri.startsWith(app.omkar.lockedin.nativeui.focus.FocusWidgetStateResolver.DEEP_LINK_ACTIVE_SESSION, ignoreCase = true) ||
                (uri.startsWith("lockedin://focus", ignoreCase = true) && uri.contains("action=resume", ignoreCase = true)) -> {
                pendingRouteFromIntent = LockedInDestination.Focus.route
            }
            uri.startsWith(app.omkar.lockedin.nativeui.focus.FocusWidgetStateResolver.DEEP_LINK_QUICK_CAPTURE, ignoreCase = true) -> {
                pendingQuickCaptureTrigger++
            }
            uri.startsWith(app.omkar.lockedin.nativeui.focus.FocusWidgetStateResolver.DEEP_LINK_TODAY, ignoreCase = true) -> {
                pendingRouteFromIntent = LockedInDestination.Focus.route
            }
        }
    }

    /** S2: Route incoming ACTION_SEND / ACTION_SEND_MULTIPLE intents from WhatsApp or any app. */
    private fun handleIncomingShare(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        val target = app.omkar.lockedin.nativeui.data.ShareInRouter.route(
            action = action,
            mimeType = intent.type,
            sharedText = sharedText
        )
        when (target) {
            app.omkar.lockedin.nativeui.data.ShareInTarget.AI_DOUBT_EXPLAIN -> {
                aiDoubtViewModel.prefillSharedText(sharedText.orEmpty())
                pendingRouteFromIntent = LockedInDestination.Study.route
            }
            app.omkar.lockedin.nativeui.data.ShareInTarget.PYQ_IMPORT -> {
                aiDoubtViewModel.prefillSharedText(sharedText.orEmpty())
                pendingRouteFromIntent = LockedInDestination.Study.route
                openPyqDailyTrigger++
            }
            app.omkar.lockedin.nativeui.data.ShareInTarget.PHOTO_QUESTION -> {
                // T4: Route shared image URI directly into PhotoQuestionFlow (OCR → draft dialog).
                pendingRouteFromIntent = LockedInDestination.Study.route
                val sharedUris = extractSharedUris(intent)
                val firstUri = sharedUris.firstOrNull()
                // U4 rec 3: SEND_MULTIPLE only routes the first attachment — tell the user.
                if (action == Intent.ACTION_SEND_MULTIPLE && sharedUris.size > 1) {
                    Toast.makeText(
                        this,
                        "${sharedUris.size} files received — import one at a time",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                if (!firstUri.isNullOrBlank()) {
                    pendingShareImageUri = firstUri
                    pendingPyqSubTabTrigger++
                } else {
                    Toast.makeText(this, "No image attached", Toast.LENGTH_SHORT).show()
                }
            }
            app.omkar.lockedin.nativeui.data.ShareInTarget.DOCUMENT_IMPORT_PDF -> {
                // T4: Route shared PDF URI directly into DocumentImportSheet (skips SOURCE stage).
                pendingRouteFromIntent = LockedInDestination.Study.route
                val sharedUris = extractSharedUris(intent)
                val firstUri = sharedUris.firstOrNull()
                // U4 rec 3: SEND_MULTIPLE only routes the first attachment — tell the user.
                if (action == Intent.ACTION_SEND_MULTIPLE && sharedUris.size > 1) {
                    Toast.makeText(
                        this,
                        "${sharedUris.size} files received — import one at a time",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                if (!firstUri.isNullOrBlank()) {
                    pendingSharePdfUri = firstUri
                    pendingPyqSubTabTrigger++
                } else {
                    Toast.makeText(this, "No PDF attached", Toast.LENGTH_SHORT).show()
                }
            }
            app.omkar.lockedin.nativeui.data.ShareInTarget.IGNORE -> Unit
        }
    }

    private fun extractSharedUris(intent: Intent): List<String> {
        val action = intent.action
        val out = mutableListOf<String>()
        if (action == Intent.ACTION_SEND) {
            val uri: android.net.Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            uri?.let { out.add(it.toString()) }
        } else if (action == Intent.ACTION_SEND_MULTIPLE) {
            val list: ArrayList<android.net.Uri>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
            }
            list?.forEach { out.add(it.toString()) }
        }
        return out
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        configWindowSizeOverride = windowSizeFromConfiguration(newConfig)
        configChangeTick++
        windowInsetsRefreshTick++
    }

    override fun onResume() {
        super.onResume()
        configWindowSizeOverride = windowSizeFromConfiguration(resources.configuration)
        StudyHistoryStore.recordAppOpened(this)
        focusViewModel.setAppForeground(true)
        focusViewModel.onAppForegrounded()
        roomsViewModel.setAppForeground(true)
        focusViewModel.refreshFromPrefs()
        usageViewModel.refresh()
        roomsViewModel.refreshIdentity()
        ProgressSyncCoordinator.retryNow(this)
        aiDoubtViewModel.refreshConfigAndStream()
        calendarViewModel.refresh()
        // Account sync: pull changes from other devices while the app is in the foreground and
        // refresh the dashboard views when a pull changes local state (no manual reload).
        AccountSyncManager.start(this) {
            focusViewModel.refreshFromPrefs()
            usageViewModel.refresh()
            calendarViewModel.refresh()
        }
        // v3.5.44 G3: Throttled background Tombstone GC for confirmed HLC-synced deletions only.
        val gcContext = applicationContext
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                val db = (gcContext as app.omkar.lockedin.Application).container.database
                app.omkar.lockedin.nativeui.sync.TombstoneGarbageCollector.runIfDue(gcContext, db)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        focusViewModel.setAppForeground(false)
        focusViewModel.onAppBackgrounded()
        notebookViewModel.flushPendingNotebookWrites()
        roomsViewModel.setAppForeground(false)
        AccountSyncManager.stop()
    }

    override fun onMultiWindowModeChanged(
        isInMultiWindowMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        isInMultiWindowModeState = isInMultiWindowMode
        configWindowSizeOverride = windowSizeFromConfiguration(newConfig)
        configChangeTick++
        requestHighestRefreshRate()
        windowInsetsRefreshTick++
    }

    override fun onDestroy() {
        app.omkar.lockedin.nativeui.data.AutoSyncTrigger.stop()
        super.onDestroy()
    }

    private fun requestHighestRefreshRate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val display: Display? = display
                val modes = display?.supportedModes
                if (!modes.isNullOrEmpty()) {
                    val best = modes.maxByOrNull { it.refreshRate }
                    if (best != null) {
                        val lp: WindowManager.LayoutParams = window.attributes
                        lp.preferredDisplayModeId = best.modeId
                        window.attributes = lp
                    }
                }
            } catch (_: Exception) {
                // Intentional: best-effort Activity finish cleanup.
            }
        }
    }
}

/** Milestone C2: narrow recomposition scope that collects only ticking timer fields. */
@androidx.compose.runtime.Composable
private fun TimerTickContent(
    timerTick: kotlinx.coroutines.flow.StateFlow<app.omkar.lockedin.nativeui.ui.home.FocusTimerTick>,
    content: @androidx.compose.runtime.Composable (app.omkar.lockedin.nativeui.ui.home.FocusTimerTick) -> Unit
) {
    val tick by timerTick.collectAsStateWithLifecycle()
    content(tick)
}
