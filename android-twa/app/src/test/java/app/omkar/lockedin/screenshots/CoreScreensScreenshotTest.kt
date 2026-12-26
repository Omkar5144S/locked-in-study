package app.omkar.lockedin.screenshots

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.omkar.lockedin.nativeui.adaptive.AdaptiveScaffold
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import app.omkar.lockedin.nativeui.adaptive.windowSizeOf
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.habits.AchievementToastHost
import app.omkar.lockedin.nativeui.ink.InkPointSample
import app.omkar.lockedin.nativeui.ink.InkRenderer
import app.omkar.lockedin.nativeui.ink.InkStrokeData
import app.omkar.lockedin.nativeui.ink.PageTemplate
import app.omkar.lockedin.nativeui.ink.PenStyle as InkEnginePenStyle
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.ai.DoubtHistoryEntry
import app.omkar.lockedin.nativeui.ui.ai.StudyDoubtsHistoryPane
import app.omkar.lockedin.nativeui.ui.analytics.AnalyticsUiState
import app.omkar.lockedin.nativeui.ui.calendar.CalendarUiState
import app.omkar.lockedin.nativeui.ui.habits.TodayHubScreen
import app.omkar.lockedin.nativeui.ui.habits.TodayHubSnapshot
import app.omkar.lockedin.nativeui.ui.habits.WelcomeBackSheet
import app.omkar.lockedin.nativeui.ui.habits.WelcomeBackSnapshot
import app.omkar.lockedin.nativeui.ui.insights.InsightsScreen
import app.omkar.lockedin.nativeui.ui.insights.InsightsSubTab
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import app.omkar.lockedin.nativeui.ui.navigation.LockedInLandscapeRail
import app.omkar.lockedin.nativeui.ui.navigation.LockedInNavBar
import app.omkar.lockedin.nativeui.ui.revision.RevisionScreen
import app.omkar.lockedin.nativeui.ui.settings.SettingsHub
import app.omkar.lockedin.nativeui.ui.state.EmptyState
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import app.omkar.lockedin.nativeui.ui.usage.UsageUiState
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * G2 (v3.4.1.7): Roborazzi screenshot regression suite — 10 core screens x 3 viewport configs.
 * Excluded from default JVM test runs on ARM64; executed on CI x86_64 via `-PincludeScreenshots=true`.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class BaseCoreScreensScreenshotTest(
    private val configLabel: String,
    private val widthDp: Int,
    private val heightDp: Int
) {
    @get:Rule
    val composeRule = createComposeRule()

    private fun renderAndCapture(name: String, content: @Composable () -> Unit) {
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(
                    LocalReducedMotion provides true,
                    LocalWindowSize provides windowSizeOf(widthDp, heightDp)
                ) {
                    val palette = LocalLockedInPalette.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.bg)
                    ) {
                        content()
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/${name}_${configLabel}.png"
        )
    }

    @Test
    fun todayHubEmpty() = renderAndCapture("01_today_hub_empty") {
        TodayHubScreen(
            onStartFocus = {},
            onOpenNotes = {},
            onOpenCheatSheet = {},
            onOpenSensei = {},
            onReviewNow = {},
            onOpenErrorTag = { _, _ -> },
            onOpenChapter = {},
            snapshotOverride = TodayHubSnapshot.empty()
        )
    }

    @Test
    fun focusHomeShell() = renderAndCapture("02_focus_home_shell") {
        val windowSize = LocalWindowSize.current
        val palette = LocalLockedInPalette.current
        AdaptiveScaffold(
            windowSize = windowSize,
            containerColor = palette.bg,
            contentColor = palette.textPrimary,
            bottomBar = {
                LockedInNavBar(currentRoute = LockedInDestination.Focus.route, onNavigate = {})
            },
            navigationRail = {
                LockedInLandscapeRail(
                    initials = "OS",
                    streakDays = 7,
                    coins = 120,
                    currentRoute = LockedInDestination.Focus.route,
                    isSoundscapePlaying = false,
                    onNavigate = {},
                    onAvatarClick = {},
                    onCoinsClick = {},
                    onSoundscapesClick = {},
                    onSettingsClick = {}
                )
            }
        ) { contentMod, _ ->
            Box(modifier = contentMod.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("25:00 Focus", color = palette.textPrimary)
            }
        }
    }

    @Test
    fun studyTabListAndDetail() = renderAndCapture("03_study_tab") {
        StudyDoubtsHistoryPane(
            history = listOf(
                DoubtHistoryEntry(
                    id = "d1",
                    timestampMs = 1_700_000_000_000L,
                    streamName = "JEE",
                    subject = "Physics",
                    mode = TutorMode.STEP_BY_STEP,
                    question = "Derive torque on an electric dipole in a uniform electric field.",
                    answer = "Torque tau = p x E, magnitude p E sin(theta).",
                    providerName = "Gemini",
                    modelName = "gemini-2.5-flash"
                ),
                DoubtHistoryEntry(
                    id = "d2",
                    timestampMs = 1_700_000_100_000L,
                    streamName = "JEE",
                    subject = "Chemistry",
                    mode = TutorMode.STEP_BY_STEP,
                    question = "Why is o-nitrophenol less soluble in water than p-nitrophenol?",
                    answer = "Intramolecular H-bonding reduces H-bonding with water.",
                    providerName = "Gemini",
                    modelName = "gemini-2.5-flash"
                )
            ),
            onOpenEntry = {},
            onSaveToRevision = {},
            onClearHistory = {},
            onAskNewDoubt = {}
        )
    }

    @Test
    fun insightsTab() = renderAndCapture("04_insights_tab") {
        InsightsScreen(
            selectedTab = InsightsSubTab.OVERVIEW,
            onSelectTab = {},
            analyticsState = AnalyticsUiState(isLoading = false),
            onSelectAnalyticsWindow = {},
            onRefreshAnalytics = {},
            calendarState = CalendarUiState(),
            onRefreshCalendar = {},
            onSelectCalendarDate = {},
            onSetCalendarViewMode = {},
            onShiftCalendarMonth = {},
            onLogManualSession = { _, _, _ -> },
            onLaunchTenMinRevision = {},
            usageState = UsageUiState(isLoading = false),
            onRefreshUsage = {},
            onSearchUsageQueryChange = {},
            onToggleAppBlocked = { _, _ -> },
            onSetAppDailyLimit = { _, _ -> },
            onSetAppCategory = { _, _ -> },
            onSetCategoryFilter = {},
            onToggleShowAllApps = {},
            onSelectBestTimeRange = {},
            onExportCsv = {},
            onExportPdf = {}
        )
    }

    @Test
    fun notesListEmpty() = renderAndCapture("05_notes_list") {
        EmptyState(
            title = "Blank desk, ready to start",
            body = "Create your first notebook page for derivations, diagrams, or class notes.",
            actionLabel = "New notebook",
            onAction = {}
        )
    }

    @Test
    fun notebookSinglePageRuled() = renderAndCapture("06_notebook_ruled_page") {
        Canvas(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF8F5))) {
            val step = 36f
            var y = step
            while (y < size.height) {
                drawLine(
                    color = Color(0xFFDCE4F0),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.2f
                )
                y += step
            }
            drawLine(
                color = Color(0xFFE8A6A6),
                start = Offset(72f, 0f),
                end = Offset(72f, size.height),
                strokeWidth = 1.5f
            )
        }
    }

    @Test
    fun revisionScreenWithDueCards() = renderAndCapture("07_revision_due_cards") {
        RevisionScreen(
            initialDeck = RevisionDeck(
                deckId = "deck-sample",
                title = "Electrostatics Recall",
                subject = "Physics",
                cards = listOf(
                    FlashcardItem(
                        id = "c1",
                        deckId = "deck-sample",
                        subject = "Physics",
                        front = "State Gauss's Law in electrostatics.",
                        back = "Total electric flux through a closed surface equals q_enclosed / epsilon_0.",
                        dueAtMs = 0L
                    )
                )
            ),
            onDismiss = {}
        )
    }

    @Test
    fun settingsScreen() = renderAndCapture("08_settings") {
        SettingsHub(
            onOpenAccount = {},
            onOpenStudy = {},
            onOpenFocus = {},
            onOpenAppearance = {},
            onOpenNotifications = {},
            onOpenData = {},
            onOpenAbout = {}
        )
    }

    @Test
    fun achievementToastIdle() = renderAndCapture("09_achievement_toast_idle") {
        AchievementToastHost()
    }

    @Test
    fun welcomeBackSheet() = renderAndCapture("10_welcome_back_sheet") {
        WelcomeBackSheet(
            snapshot = WelcomeBackSnapshot(streakDays = 12, dueCardCount = 9),
            onStartToday = {},
            onDismiss = {}
        )
    }

    @Test
    fun notebookWithInk() = renderAndCapture("11_notebook_with_ink") {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFAF8F5))
        ) {
            val density = LocalDensity.current
            val wPx = with(density) { maxWidth.toPx() }.coerceAtLeast(100f)
            val hPx = with(density) { maxHeight.toPx() }.coerceAtLeast(100f)

            // Pressure-varied fountain pen stroke (5+ samples with varying force).
            val penStroke = InkStrokeData(
                id = "golden-pen-1",
                points = listOf(
                    InkPointSample(wPx * 0.12f, hPx * 0.28f, pressure = 0.20f, timeMs = 0L),
                    InkPointSample(wPx * 0.26f, hPx * 0.22f, pressure = 0.50f, timeMs = 16L),
                    InkPointSample(wPx * 0.44f, hPx * 0.30f, pressure = 0.95f, timeMs = 32L),
                    InkPointSample(wPx * 0.62f, hPx * 0.21f, pressure = 0.65f, timeMs = 48L),
                    InkPointSample(wPx * 0.80f, hPx * 0.27f, pressure = 0.30f, timeMs = 64L),
                    InkPointSample(wPx * 0.88f, hPx * 0.24f, pressure = 0.18f, timeMs = 80L)
                ),
                color = Color(0xFF1E293B),
                baseWidthDp = 4.5f,
                pressureScale = 1f,
                opacity = 1f,
                isFountain = true
            )
            // Uniform-force highlighter stroke.
            val highlighterStroke = InkStrokeData(
                id = "golden-highlighter-1",
                points = listOf(
                    InkPointSample(wPx * 0.12f, hPx * 0.44f, pressure = 0.5f, timeMs = 0L),
                    InkPointSample(wPx * 0.35f, hPx * 0.44f, pressure = 0.5f, timeMs = 16L),
                    InkPointSample(wPx * 0.58f, hPx * 0.43f, pressure = 0.5f, timeMs = 32L),
                    InkPointSample(wPx * 0.82f, hPx * 0.44f, pressure = 0.5f, timeMs = 48L)
                ),
                color = Color(0xFFFACC15),
                baseWidthDp = 14f,
                pressureScale = 0f,
                opacity = 0.35f,
                isHighlighter = true
            )

            InkRenderer(
                strokes = listOf(highlighterStroke, penStroke),
                penStyle = InkEnginePenStyle.ballpoint(Color(0xFF1E293B)),
                onStrokeComplete = {},
                handleInput = false,
                pageTemplate = PageTemplate.RULED,
                templateLineColor = Color(0xFFDCE4F0),
                modifier = Modifier.fillMaxSize()
            )
            // Shape primitives (rectangle + circle) overlaid like NotebookScreen Layer 1c.
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    color = Color(0xFF2563EB),
                    topLeft = Offset(size.width * 0.14f, size.height * 0.58f),
                    size = Size(size.width * 0.30f, size.height * 0.20f),
                    style = Stroke(width = 4f)
                )
                drawOval(
                    color = Color(0xFF16A34A),
                    topLeft = Offset(size.width * 0.56f, size.height * 0.58f),
                    size = Size(size.width * 0.24f, size.width * 0.24f),
                    style = Stroke(width = 4f)
                )
            }
        }
    }
}

@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w360dp-h800dp-xxhdpi")
class CoreScreensPhonePortraitTest : BaseCoreScreensScreenshotTest("phone_360x800", 360, 800)

@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w800dp-h360dp-land-xxhdpi")
class CoreScreensPhoneLandscapeTest : BaseCoreScreensScreenshotTest("land_800x360", 800, 360)

@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w1280dp-h800dp-land-xhdpi")
class CoreScreensTabletLandscapeTest : BaseCoreScreensScreenshotTest("tablet_1280x800", 1280, 800)
