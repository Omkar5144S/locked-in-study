package app.omkar.lockedin.screenshots

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.omkar.lockedin.nativeui.adaptive.AdaptiveScaffold
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import app.omkar.lockedin.nativeui.adaptive.windowSizeOf
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.data.ChapterStage
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.ui.theme.paperTexture
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.habits.AchievementToastHost
import app.omkar.lockedin.nativeui.ink.InkPointSample
import app.omkar.lockedin.nativeui.ink.InkRenderer
import app.omkar.lockedin.nativeui.ink.InkStrokeData
import app.omkar.lockedin.nativeui.ink.drawPageTemplate
import app.omkar.lockedin.nativeui.ink.PageTemplate
import app.omkar.lockedin.nativeui.ink.PenStyle as InkEnginePenStyle
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.ai.ChapterStageToggle
import app.omkar.lockedin.nativeui.ui.ai.DoubtHistoryEntry
import app.omkar.lockedin.nativeui.ui.ai.StudyDoubtsHistoryPane
import app.omkar.lockedin.nativeui.ui.analytics.AnalyticsUiState
import app.omkar.lockedin.nativeui.ui.calendar.CalendarUiState
import app.omkar.lockedin.nativeui.ui.habits.NextChapterInfo
import app.omkar.lockedin.nativeui.ui.habits.RecentErrorChip
import app.omkar.lockedin.nativeui.ui.habits.SuggestedFocus
import app.omkar.lockedin.nativeui.ui.habits.SuggestedFocusAction
import app.omkar.lockedin.nativeui.ui.habits.TodayHubScreen
import app.omkar.lockedin.nativeui.ui.habits.TodayHubSnapshot
import app.omkar.lockedin.nativeui.ui.habits.WelcomeBackSheet
import app.omkar.lockedin.nativeui.ui.habits.WelcomeBackSnapshot
import app.omkar.lockedin.nativeui.ui.insights.InsightsScreen
import app.omkar.lockedin.nativeui.ui.insights.InsightsSubTab
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import app.omkar.lockedin.nativeui.ui.navigation.LockedInLandscapeRail
import app.omkar.lockedin.nativeui.ui.navigation.LockedInNavBar
import app.omkar.lockedin.nativeui.ui.notebook.DocumentShelfFoldersContent
import app.omkar.lockedin.nativeui.ui.revision.RevisionScreen
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.SubjectFolderSummary
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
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

    private fun renderAndCapture(
        name: String,
        reducedMotion: Boolean = true,
        content: @Composable () -> Unit
    ) {
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(
                    LocalReducedMotion provides reducedMotion,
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

    @Test
    fun notebookEditorChromeCanvasFirst() = renderAndCapture("12_editor_chrome") {
        val palette = LocalLockedInPalette.current
        Column(modifier = Modifier.fillMaxSize().background(palette.bg).padding(4.dp)) {
            app.omkar.lockedin.nativeui.ui.notebook.CompactEditorTopBar(
                title = "Physics Notes",
                pageNum = 1,
                pageCount = 4,
                isInfiniteBoard = false,
                zoomScale = 1f,
                canUndo = true,
                canRedo = false,
                syncStatusLabel = "Synced",
                palmGuardEnabled = false,
                gridModeLabel = "Dot Grid",
                showTabStrip = false,
                showResetZoom = false,
                isExportingPdf = false,
                applyStatusBarsPadding = false,
                onBack = {}, onRenameClick = {}, onToggleTabs = {}, onOpenPageGrid = {},
                onPrevPage = {}, onNextPage = {}, onAddPage = {}, onResetZoom = {},
                onUndo = {}, onUndoToLastSave = {}, onRedo = {}, onPresent = {},
                onVersionHistory = {}, onAudio = {}, onScan = {}, onMergeCloud = {},
                onTogglePalmGuard = {}, onToggleRoughSheet = {}, onEnterFullscreen = {},
                onOpenSettings = {}, onSearchNotes = {}, onImportPdf = {}, onExportPdf = {},
                onSharePdf = {}, onAddToSheet = {}, onAddToSensei = {}, onOcrExtract = {},
                onPlotFunction = {}, onMindMap = {}, onToggleRecallView = {},
                recallViewEnabled = false, onFlashcards = {}, onAddTextBox = {},
                onAttachPhoto = {}, onSnapShape = {}, onInkToText = {}, onOpenPaperGrid = {},
                onClearPage = {}
            )
            Spacer(modifier = Modifier.padding(top = 4.dp))
            app.omkar.lockedin.nativeui.ui.notebook.UnifiedEditorToolDock(
                activeTool = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool.PEN,
                penStyle = app.omkar.lockedin.nativeui.ui.rooms.PenStyle.FOUNTAIN,
                eraserMode = app.omkar.lockedin.nativeui.ui.rooms.EraserMode.PARTIAL_PIXEL,
                selectedColorArgb = 0xFF38BDF8L,
                paletteColors = listOf(0xFF1E293BL, 0xFF38BDF8L, 0xFFEF4444L, 0xFF10B981L),
                customSwatches = emptyList(),
                strokeThickness = 4f,
                smartInkEnabled = true,
                gridMode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode.DOTS,
                paperBgColor = Color(0xFFFAF8F5),
                activeFlyout = app.omkar.lockedin.nativeui.ui.notebook.EditorFlyout.NONE,
                onSetFlyout = {}, onSelectTool = {}, onSelectColor = {}, onOpenCustomColor = {},
                onSelectPenStyle = {}, onSelectEraserMode = {}, onChangeThickness = {},
                onOpenSizeSlider = {}, onToggleSmartInk = {}, onOpenPaperDialog = {},
                onInsertFormula = {}, onInsertText = {}, onInsertImageOrOcr = {},
                onInsertAudio = {}, onInsertPdf = {}, onInsertScratchpad = {},
                onInsertDiagram = {}, onInsertPlot = {}, onInsertMindMap = {}
            )
            Spacer(modifier = Modifier.padding(top = 4.dp))
            app.omkar.lockedin.nativeui.ui.notebook.CollapsibleFormulaCapsule(
                formulaText = "τ = Iα • L = Iω • KE_rot = ½Iω² • g = 9.8 m/s²",
                expanded = false,
                onToggleExpanded = {},
                onCollapse = {},
                onEdit = {}
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp).background(Color(0xFFFAF8F5))) {
                app.omkar.lockedin.nativeui.ui.notebook.FloatingStudyCapsuleBar(
                    lectureElapsedSec = 125,
                    lectureRunning = false,
                    activeCategory = null,
                    formulaCount = 2,
                    questionCount = 1,
                    keyIdeaCount = 0,
                    onToggleLectureTimer = {},
                    onSelectCategory = {},
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                )
            }
        }
    }

    @Test
    fun notebookDockPenFlyoutOpen() = renderAndCapture("13_dock_pen_flyout") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(palette.bg).padding(8.dp), contentAlignment = Alignment.BottomCenter) {
            app.omkar.lockedin.nativeui.ui.notebook.UnifiedEditorToolDock(
                activeTool = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool.PEN,
                penStyle = app.omkar.lockedin.nativeui.ui.rooms.PenStyle.FOUNTAIN,
                eraserMode = app.omkar.lockedin.nativeui.ui.rooms.EraserMode.PARTIAL_PIXEL,
                selectedColorArgb = 0xFF38BDF8L,
                paletteColors = listOf(0xFF1E293BL, 0xFF38BDF8L, 0xFFEF4444L, 0xFF10B981L, 0xFFF59E0BL),
                customSwatches = emptyList(),
                strokeThickness = 4f,
                smartInkEnabled = true,
                gridMode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode.DOTS,
                paperBgColor = Color(0xFFFAF8F5),
                activeFlyout = app.omkar.lockedin.nativeui.ui.notebook.EditorFlyout.PEN,
                onSetFlyout = {}, onSelectTool = {}, onSelectColor = {}, onOpenCustomColor = {},
                onSelectPenStyle = {}, onSelectEraserMode = {}, onChangeThickness = {},
                onOpenSizeSlider = {}, onToggleSmartInk = {}, onOpenPaperDialog = {},
                onInsertFormula = {}, onInsertText = {}, onInsertImageOrOcr = {},
                onInsertAudio = {}, onInsertPdf = {}, onInsertScratchpad = {},
                onInsertDiagram = {}, onInsertPlot = {}, onInsertMindMap = {}
            )
        }
    }

    @Test
    fun portraitDock5ToolCollapsed() = renderAndCapture("42_portrait_dock_5tool_collapsed") {
        val palette = LocalLockedInPalette.current
        Box(
            modifier = Modifier.fillMaxSize().background(palette.bg).padding(8.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            app.omkar.lockedin.nativeui.ui.notebook.UnifiedEditorToolDock(
                activeTool = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool.PEN,
                penStyle = app.omkar.lockedin.nativeui.ui.rooms.PenStyle.FOUNTAIN,
                eraserMode = app.omkar.lockedin.nativeui.ui.rooms.EraserMode.PARTIAL_PIXEL,
                selectedColorArgb = 0xFF38BDF8L,
                paletteColors = listOf(0xFF1E293BL, 0xFF38BDF8L, 0xFFEF4444L, 0xFF10B981L),
                customSwatches = emptyList(),
                strokeThickness = 4f,
                smartInkEnabled = true,
                gridMode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode.DOTS,
                paperBgColor = Color(0xFFFAF8F5),
                activeFlyout = app.omkar.lockedin.nativeui.ui.notebook.EditorFlyout.NONE,
                onSetFlyout = {}, onSelectTool = {}, onSelectColor = {}, onOpenCustomColor = {},
                onSelectPenStyle = {}, onSelectEraserMode = {}, onChangeThickness = {},
                onOpenSizeSlider = {}, onToggleSmartInk = {}, onOpenPaperDialog = {},
                onInsertFormula = {}, onInsertText = {}, onInsertImageOrOcr = {},
                onInsertAudio = {}, onInsertPdf = {}, onInsertScratchpad = {},
                onInsertDiagram = {}, onInsertPlot = {}, onInsertMindMap = {}
            )
        }
    }

    @Test
    fun portraitInsertFlyoutOpen() = renderAndCapture("43_portrait_insert_flyout_open") {
        val palette = LocalLockedInPalette.current
        Box(
            modifier = Modifier.fillMaxSize().background(palette.bg).padding(8.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            app.omkar.lockedin.nativeui.ui.notebook.UnifiedEditorToolDock(
                activeTool = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool.PEN,
                penStyle = app.omkar.lockedin.nativeui.ui.rooms.PenStyle.FOUNTAIN,
                eraserMode = app.omkar.lockedin.nativeui.ui.rooms.EraserMode.PARTIAL_PIXEL,
                selectedColorArgb = 0xFF38BDF8L,
                paletteColors = listOf(0xFF1E293BL, 0xFF38BDF8L, 0xFFEF4444L, 0xFF10B981L),
                customSwatches = emptyList(),
                strokeThickness = 4f,
                smartInkEnabled = true,
                gridMode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode.DOTS,
                paperBgColor = Color(0xFFFAF8F5),
                activeFlyout = app.omkar.lockedin.nativeui.ui.notebook.EditorFlyout.INSERT,
                onSetFlyout = {}, onSelectTool = {}, onSelectColor = {}, onOpenCustomColor = {},
                onSelectPenStyle = {}, onSelectEraserMode = {}, onChangeThickness = {},
                onOpenSizeSlider = {}, onToggleSmartInk = {}, onOpenPaperDialog = {},
                onInsertFormula = {}, onInsertText = {}, onInsertImageOrOcr = {},
                onInsertAudio = {}, onInsertPdf = {}, onInsertScratchpad = {},
                onInsertDiagram = {}, onInsertPlot = {}, onInsertMindMap = {}
            )
        }
    }

    @Test
    fun blockAuraLinked() = renderAndCapture("45_block_aura_linked") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(palette.bg).padding(24.dp), contentAlignment = Alignment.Center) {
            app.omkar.lockedin.nativeui.ui.notebook.BlockAuraFrame(
                auraState = app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.LINKED,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().background(palette.surface).padding(16.dp)) {
                    Text("Error Tag: Sign flip in Gauss Law", color = palette.textPrimary)
                }
            }
        }
    }

    @Test
    fun blockAuraDuePulse() = renderAndCapture("46_block_aura_due_pulse") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(palette.bg).padding(24.dp), contentAlignment = Alignment.Center) {
            app.omkar.lockedin.nativeui.ui.notebook.BlockAuraFrame(
                auraState = app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.DUE,
                pulseAlphaOverride = 0.85f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().background(palette.surface).padding(16.dp)) {
                    Text("Retro: Rotation torque review due", color = palette.textPrimary)
                }
            }
        }
    }

    @Test
    fun blockAuraMastered() = renderAndCapture("47_block_aura_mastered") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(palette.bg).padding(24.dp), contentAlignment = Alignment.Center) {
            app.omkar.lockedin.nativeui.ui.notebook.BlockAuraFrame(
                auraState = app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.MASTERED,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().background(palette.surface).padding(16.dp)) {
                    Text("PYQ 2024: Mastered card", color = palette.textPrimary)
                }
            }
        }
    }

    @Test
    fun highlighterBloomStart() = renderAndCapture("48_highlighter_bloom_start") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF8F5)).padding(16.dp), contentAlignment = Alignment.Center) {
            app.omkar.lockedin.nativeui.ui.notebook.HighlighterBloomPreview(
                strokeColor = palette.primaryBright,
                baseWidthPx = 28f,
                elapsedMs = 0L
            )
        }
    }

    @Test
    fun highlighterBloomSettled() = renderAndCapture("49_highlighter_bloom_settled") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF8F5)).padding(16.dp), contentAlignment = Alignment.Center) {
            app.omkar.lockedin.nativeui.ui.notebook.HighlighterBloomPreview(
                strokeColor = palette.primaryBright,
                baseWidthPx = 28f,
                elapsedMs = 100L
            )
        }
    }

    @Test
    fun errorTagBlockLinkedAura() = renderAndCapture("50_error_tag_block_linked_aura") {
        val palette = LocalLockedInPalette.current
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.ErrorTagBlock(
            id = "err_linked",
            x = 0.08f, y = 0.42f, width = 0.84f, height = 0.10f,
            label = "Error Tag: Sign flip in Gauss Law",
            errorTagId = "e1"
        )
        Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
            app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                blocks = listOf(block),
                selectedBlockId = null,
                onSelectBlock = {}, onUpdateBlock = { _, _ -> }, onDeleteBlock = {}, onEditFormula = {},
                blockAuraStates = mapOf(block.id to app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.LINKED)
            )
        }
    }

    @Test
    fun errorTagBlockDueAura() = renderAndCapture("51_error_tag_block_due_aura") {
        val palette = LocalLockedInPalette.current
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.ErrorTagBlock(
            id = "err_due",
            x = 0.08f, y = 0.42f, width = 0.84f, height = 0.10f,
            label = "Error Tag: Torque sign convention due",
            errorTagId = "e2"
        )
        Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
            app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                blocks = listOf(block),
                selectedBlockId = null,
                onSelectBlock = {}, onUpdateBlock = { _, _ -> }, onDeleteBlock = {}, onEditFormula = {},
                blockAuraStates = mapOf(block.id to app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.DUE)
            )
        }
    }

    @Test
    fun errorTagBlockMasteredAura() = renderAndCapture("52_error_tag_block_mastered_aura") {
        val palette = LocalLockedInPalette.current
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.ErrorTagBlock(
            id = "err_mastered",
            x = 0.08f, y = 0.42f, width = 0.84f, height = 0.10f,
            label = "Error Tag: Mastered concept",
            errorTagId = "e3"
        )
        Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
            app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                blocks = listOf(block),
                selectedBlockId = null,
                onSelectBlock = {}, onUpdateBlock = { _, _ -> }, onDeleteBlock = {}, onEditFormula = {},
                blockAuraStates = mapOf(block.id to app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.MASTERED)
            )
        }
    }

    @Test
    fun sourceStampMasteredAura() = renderAndCapture("53_source_stamp_mastered_aura") {
        val palette = LocalLockedInPalette.current
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.RetroBlock(
            id = "retro_mastered",
            x = 0.08f, y = 0.42f, width = 0.84f, height = 0.10f,
            label = "Retro: Electrostatics mastered",
            retroId = "r1"
        )
        Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
            app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                blocks = listOf(block),
                selectedBlockId = null,
                onSelectBlock = {}, onUpdateBlock = { _, _ -> }, onDeleteBlock = {}, onEditFormula = {},
                blockAuraStates = mapOf(block.id to app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.MASTERED)
            )
        }
    }

    @Test
    fun pageWithLinkedBlockAura() = renderAndCapture("54_page_with_linked_block_aura") {
        val palette = LocalLockedInPalette.current
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.ErrorTagBlock(
            id = "page_blk_linked",
            x = 0.06f, y = 0.25f, width = 0.88f, height = 0.11f,
            label = "Linked Block: Electrostatics note",
            errorTagId = "e_p1"
        )
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF8F5))) {
            app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                blocks = listOf(block),
                selectedBlockId = null,
                onSelectBlock = {}, onUpdateBlock = { _, _ -> }, onDeleteBlock = {}, onEditFormula = {},
                blockAuraStates = mapOf(block.id to app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.LINKED)
            )
        }
    }

    @Test
    fun pageWithDueBlockAuraPulse() = renderAndCapture("55_page_with_due_block_aura_pulse") {
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.ErrorTagBlock(
            id = "page_blk_due",
            x = 0.06f, y = 0.25f, width = 0.88f, height = 0.11f,
            label = "Due Block: ReviewGaussLaw",
            errorTagId = "e_p2"
        )
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF8F5))) {
            app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                blocks = listOf(block),
                selectedBlockId = null,
                onSelectBlock = {}, onUpdateBlock = { _, _ -> }, onDeleteBlock = {}, onEditFormula = {},
                blockAuraStates = mapOf(block.id to app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.DUE)
            )
        }
    }

    @Test
    fun pageWithMasteredBlockAura() = renderAndCapture("56_page_with_mastered_block_aura") {
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.RetroBlock(
            id = "page_blk_mastered",
            x = 0.06f, y = 0.25f, width = 0.88f, height = 0.11f,
            label = "Mastered Block: Kinematics",
            retroId = "r_p3"
        )
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF8F5))) {
            app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                blocks = listOf(block),
                selectedBlockId = null,
                onSelectBlock = {}, onUpdateBlock = { _, _ -> }, onDeleteBlock = {}, onEditFormula = {},
                blockAuraStates = mapOf(block.id to app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.MASTERED)
            )
        }
    }

    @Test
    fun flashcardLiftMidFlight() = renderAndCapture("57_flashcard_lift_mid_flight") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
            app.omkar.lockedin.nativeui.ui.notebook.FlashcardLiftOverlay(
                visible = true,
                progressOverride = 0.5f,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    @Test
    fun notebookFormulaStripCollapsed() = renderAndCapture("14_formula_collapsed") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(palette.bg).padding(12.dp), contentAlignment = Alignment.TopCenter) {
            app.omkar.lockedin.nativeui.ui.notebook.CollapsibleFormulaCapsule(
                formulaText = "τ = Iα • L = Iω • KE_rot = ½Iω² • g = 9.8 m/s²",
                expanded = false,
                onToggleExpanded = {},
                onCollapse = {},
                onEdit = {}
            )
        }
    }

    @Test
    fun notebookFormulaStripExpanded() = renderAndCapture("15_formula_expanded") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(palette.bg).padding(12.dp), contentAlignment = Alignment.TopCenter) {
            app.omkar.lockedin.nativeui.ui.notebook.CollapsibleFormulaCapsule(
                formulaText = "τ = Iα • L = Iω • KE_rot = ½Iω² • g = 9.8 m/s²",
                expanded = true,
                onToggleExpanded = {},
                onCollapse = {},
                onEdit = {}
            )
        }
    }

    @Test
    fun notebookPageFrameCornellSheet() = renderAndCapture("16_page_frame_sheet") {
        val stageBg = Color(0xFF141821)
        val paperBg = Color(0xFFFDF8EC)
        val lineInk = Color(0xFF1E293B)
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().background(stageBg)
        ) {
            val pageDims = app.omkar.lockedin.nativeui.ui.notebook.PageFrameLogic.computePageSize(
                stageWidth = maxWidth.value,
                stageHeight = maxHeight.value,
                aspectRatio = 595f / 842f,
                margin = 16f
            )
            val sheetShape = RoundedCornerShape(6.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(pageDims.width.dp, pageDims.height.dp)
                    .background(paperBg, sheetShape)
                    .border(1.5.dp, Color.Black.copy(alpha = 0.25f), sheetShape)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawPageTemplate(
                        template = PageTemplate.CORNELL,
                        lineColor = lineInk,
                        density = density
                    )
                }
            }
        }
    }

    @Test
    fun notebookImmersiveDockFixed() = renderAndCapture("17_immersive_dock_fixed") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
            app.omkar.lockedin.nativeui.ui.rooms.ImmersiveFloatingPenPill(
                activeTool = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool.PEN,
                selectedColorArgb = 0xFFFFFFFFL,
                strokeThickness = 4f,
                canUndo = true,
                canRedo = false,
                paletteColors = listOf(0xFFFFFFFFL, 0xFF38BDF8L, 0xFFF59E0BL),
                gridMode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode.RULED,
                showMinimap = false,
                rulerEnabled = false,
                isCanvasDrawing = false,
                onSelectTool = {},
                onSelectColor = {},
                onUndo = {},
                onRedo = {},
                onCycleGrid = {},
                onToggleMinimap = {},
                onToggleRuler = {},
                onExitFullscreen = {}
            )
        }
    }

    @Test
    fun notebookZoomIndicatorVisible() = renderAndCapture("18_zoom_indicator") {
        val palette = LocalLockedInPalette.current
        Box(
            modifier = Modifier.fillMaxSize().background(palette.bg).padding(16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            app.omkar.lockedin.nativeui.ui.notebook.ZoomIndicatorPill(
                visible = true,
                zoomScale = 1.5f
            )
        }
    }

    @Test
    fun offlineSummaryDialogPreview() = renderAndCapture("19_offline_summary_dialog") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(palette.bg).padding(12.dp)) {
            app.omkar.lockedin.nativeui.ui.notebook.OfflineSummaryDialog(
                summaryMarkdown = "## Big picture\nPhotosynthesis converts sunlight into chemical energy inside chloroplasts.\n\n## Key points\n- Chlorophyll absorbs blue and red wavelengths of light.\n\n## Key terms to know\n- **Photosynthesis** — converts sunlight into chemical energy.\n\n> Offline extractive summary. Add a free AI key in ⚙ Settings for structured, exam-focused notes.",
                hasByok = false,
                onCopy = {},
                onInsertAsTextBlock = {},
                onRegenerate = {},
                onOpenAiSettings = {},
                onDismiss = {}
            )
        }
    }

    @Test
    fun askOfflineFallbackPreview() = renderAndCapture("20_ask_offline_fallback") {
        val palette = LocalLockedInPalette.current
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.fillMaxSize().background(palette.bg).padding(12.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            androidx.compose.material3.Text(
                text = "Search all notes (offline) • Zero key needed",
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                color = palette.primaryBright
            )
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    app.omkar.lockedin.nativeui.ui.notebook.OfflineMarkdownBody(
                        "Here's what your notes say about that:\n\n- From **Biology Ch 1**: Photosynthesis converts sunlight into chemical energy inside chloroplasts.\n\n*Offline retrieval answer — quoted from your notes.*"
                    )
                }
            }
        }
    }

    @Test
    fun pageSizePickerPreview() = renderAndCapture("21_page_size_picker") {
        app.omkar.lockedin.nativeui.ui.rooms.PaperAndGridDialog(
            currentGridMode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode.DOTS,
            currentPaperArgb = 0xFFFDF8ECL,
            onSelectGrid = {},
            onSelectPaperArgb = {},
            currentCanvasFormat = app.omkar.lockedin.nativeui.ui.rooms.NotebookCanvasFormat.A4_PORTRAIT,
            onSelectCanvasFormat = {},
            onDismiss = {}
        )
    }

    @Test
    fun notebookEmptyStatePreview() = renderAndCapture("22_notebook_empty_state") {
        val palette = LocalLockedInPalette.current
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0D14))) {
            val pageShape = RoundedCornerShape(6.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.76f)
                    .height(260.dp)
                    .background(Color(0xFFFDF8EC), pageShape)
                    .border(1.5.dp, Color.Black.copy(alpha = 0.25f), pageShape)
            ) {
                androidx.compose.material3.Text(
                    text = "Draw, insert, or type to start",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF1F2937).copy(alpha = 0.42f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }

    @Test
    fun todayHubActiveStreak() = renderAndCapture("23_today_hub_active_streak") {
        TodayHubScreen(
            onStartFocus = {},
            onOpenNotes = {},
            onOpenCheatSheet = {},
            onOpenSensei = {},
            onReviewNow = {},
            onOpenErrorTag = { _, _ -> },
            onOpenChapter = {},
            snapshotOverride = TodayHubSnapshot(
                currentStreak = 12,
                longestStreak = 24,
                dueCardCount = 7,
                totalRevisionCards = 30,
                nextDueInHours = 4,
                recentErrors = listOf(
                    RecentErrorChip("e1", "Sign error", "Electrostatics", "Sign error"),
                    RecentErrorChip("e2", "Unit mismatch", "Kinematics", "Unit mismatch")
                ),
                nextChapter = NextChapterInfo(
                    chapterId = "Electrostatics",
                    statusLabel = "Lectures done · Practice left",
                    isInProgress = true
                ),
                suggestedFocus = SuggestedFocus(
                    action = SuggestedFocusAction.REVIEW_CARDS,
                    label = "Review 7 due cards (~4 min)"
                ),
                hasAnyHistory = true,
                hasNotes = true,
                hasCheatSheetItems = true
            ),
            frozenStreakGlowAlpha = 1.0f
        )
    }

    @Test
    fun documentShelfFolders() = renderAndCapture("24_document_shelf_folders") {
        val windowSize = LocalWindowSize.current
        DocumentShelfFoldersContent(
            isLandscape = windowSize.useNavRail,
            resumeDeck = NoteDeck(
                id = "golden-deck-resume",
                folderName = "Physics",
                title = "Rotational Motion Derivations",
                pages = listOf(NotePage(pageId = "p1"), NotePage(pageId = "p2"), NotePage(pageId = "p3")),
                currentPageIndex = 1,
                updatedAtMs = 0L,
                coverAccentArgb = 0xFF38BDF8L
            ),
            summaries = listOf(
                SubjectFolderSummary("Physics", 4, 1_700_000_000_000L),
                SubjectFolderSummary("Chemistry", 3, 1_699_900_000_000L),
                SubjectFolderSummary("Maths", 5, 1_699_800_000_000L),
                SubjectFolderSummary("Informatics Practices", 1, 0L)
            ),
            paletteColors = WhiteboardModel.darkPaperInkPalette,
            formatTimestamp = { "Edited Nov 14" },
            onNewFolderClick = {},
            onResumeDeck = {},
            onOpenFolder = {}
        )
    }

    @Test
    fun chapterStageToggleRevised() = renderAndCapture("25_chapter_stage_toggle_revised") {
        val palette = LocalLockedInPalette.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            ChapterStageToggle(
                chapterTitle = "Electrostatics & Gauss's Law",
                stage = ChapterStage.REVISED,
                onSelectStage = {}
            )
        }
    }

    @Test
    fun revisionScreenMidMasteryCard() = renderAndCapture("26_revision_mid_mastery_card") {
        RevisionScreen(
            initialDeck = RevisionDeck(
                deckId = "deck-mastery-sample",
                title = "Electrostatics Mastery",
                subject = "Physics",
                cards = listOf(
                    FlashcardItem(
                        id = "c-mastery-1",
                        deckId = "deck-mastery-sample",
                        subject = "Physics",
                        front = "State Gauss's Law in electrostatics.",
                        back = "Total electric flux through a closed surface equals q_enclosed / epsilon_0.",
                        reps = 3,
                        intervalMinutes = 14L * 24L * 60L,
                        easeFactor = 2.55,
                        dueAtMs = 0L
                    )
                )
            ),
            onDismiss = {},
            initialIsFlipped = true
        )
    }
}

@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w360dp-h800dp-xxhdpi")
class CoreScreensPhonePortraitTest : BaseCoreScreensScreenshotTest("phone_360x800", 360, 800)

@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w800dp-h360dp-land-xxhdpi")
class CoreScreensPhoneLandscapeTest : BaseCoreScreensScreenshotTest("land_800x360", 800, 360)

@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w1280dp-h800dp-land-xhdpi")
class CoreScreensTabletLandscapeTest : BaseCoreScreensScreenshotTest("tablet_1280x800", 1280, 800)

/**
 * v3.5.11 G4: Landscape-only Notebook page-frame, ink, ExtraBlock, and zoom/pan goldens
 * (+6 goldens: 3 tests x 2 landscape viewports).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class BaseLandscapeNotebookScreenshotTest(
    private val configLabel: String,
    private val widthDp: Int,
    private val heightDp: Int
) {
    @get:Rule
    val composeRule = createComposeRule()

    private fun renderLandscape(name: String, content: @Composable () -> Unit) {
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(
                    LocalReducedMotion provides true,
                    LocalWindowSize provides windowSizeOf(widthDp, heightDp)
                ) {
                    val palette = LocalLockedInPalette.current
                    Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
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

    @Composable
    private fun LandscapePageFrameStage(
        zoomScale: Float = 1f,
        panOffsetX: Float = 0f,
        panOffsetY: Float = 0f,
        extraBlocks: List<app.omkar.lockedin.nativeui.ink.ExtraBlock> = emptyList()
    ) {
        val stageBg = Color(0xFF141821)
        val paperBg = Color(0xFFFAF8F5)
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(stageBg)) {
            val pageDims = app.omkar.lockedin.nativeui.ui.notebook.PageFrameLogic.computePageSize(
                stageWidth = maxWidth.value,
                stageHeight = maxHeight.value,
                aspectRatio = 595f / 842f,
                margin = 12f
            )
            val sheetShape = RoundedCornerShape(6.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(pageDims.width.dp, pageDims.height.dp)
                    .background(paperBg, sheetShape)
                    .border(1.5.dp, Color.Black.copy(alpha = 0.25f), sheetShape)
            ) {
                val density = LocalDensity.current
                val wPx = with(density) { pageDims.width.dp.toPx() }.coerceAtLeast(100f)
                val hPx = with(density) { pageDims.height.dp.toPx() }.coerceAtLeast(100f)
                val penStroke = InkStrokeData(
                    id = "land-pen-1",
                    points = listOf(
                        InkPointSample(wPx * 0.14f, hPx * 0.24f, pressure = 0.30f, timeMs = 0L),
                        InkPointSample(wPx * 0.36f, hPx * 0.19f, pressure = 0.70f, timeMs = 16L),
                        InkPointSample(wPx * 0.62f, hPx * 0.27f, pressure = 0.90f, timeMs = 32L),
                        InkPointSample(wPx * 0.86f, hPx * 0.21f, pressure = 0.40f, timeMs = 48L)
                    ),
                    color = Color(0xFF1E293B),
                    baseWidthDp = 3.5f,
                    pressureScale = 1f,
                    opacity = 1f,
                    isFountain = true
                )
                val highlighterStroke = InkStrokeData(
                    id = "land-hi-1",
                    points = listOf(
                        InkPointSample(wPx * 0.14f, hPx * 0.42f, pressure = 0.5f, timeMs = 0L),
                        InkPointSample(wPx * 0.50f, hPx * 0.42f, pressure = 0.5f, timeMs = 16L),
                        InkPointSample(wPx * 0.84f, hPx * 0.42f, pressure = 0.5f, timeMs = 32L)
                    ),
                    color = Color(0xFFFACC15),
                    baseWidthDp = 12f,
                    pressureScale = 0f,
                    opacity = 0.35f,
                    isHighlighter = true
                )
                InkRenderer(
                    strokes = listOf(highlighterStroke, penStroke),
                    penStyle = InkEnginePenStyle.ballpoint(Color(0xFF1E293B)),
                    onStrokeComplete = {},
                    handleInput = false,
                    zoomScale = zoomScale,
                    panOffsetX = panOffsetX,
                    panOffsetY = panOffsetY,
                    pageTemplate = PageTemplate.CORNELL,
                    templateLineColor = Color(0xFF1E293B),
                    modifier = Modifier.fillMaxSize()
                )
                if (extraBlocks.isNotEmpty()) {
                    app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                        blocks = extraBlocks,
                        selectedBlockId = null,
                        onSelectBlock = {},
                        onUpdateBlock = { _, _ -> },
                        onDeleteBlock = {},
                        onEditFormula = {},
                        zoomScale = zoomScale,
                        panOffsetX = panOffsetX,
                        panOffsetY = panOffsetY,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    @Test
    fun notebookInkPageFrameLandscape() = renderLandscape("27_nb_ink_page_frame") {
        LandscapePageFrameStage()
    }

    @Test
    fun notebookExtraBlockLandscape() = renderLandscape("28_nb_extra_block") {
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.FormulaBlock(
            id = "land-formula-1",
            x = 0.28f,
            y = 0.54f,
            width = 0.62f,
            height = 0.16f,
            latex = "v^2 = u^2 + 2as",
            subject = "Physics",
            chapter = "Kinematics"
        )
        LandscapePageFrameStage(extraBlocks = listOf(block))
    }

    @Test
    fun notebookZoom2xPanLandscape() = renderLandscape("29_nb_zoom2x_pan") {
        val density = LocalDensity.current
        val portraitPage = app.omkar.lockedin.nativeui.ui.notebook.PageFrameLogic.computePageSize(
            stageWidth = 360f, stageHeight = 800f, aspectRatio = 595f / 842f, margin = 12f
        )
        val landscapePage = app.omkar.lockedin.nativeui.ui.notebook.PageFrameLogic.computePageSize(
            stageWidth = widthDp.toFloat(), stageHeight = heightDp.toFloat(), aspectRatio = 595f / 842f, margin = 12f
        )
        val (remappedPx, remappedPy) = app.omkar.lockedin.nativeui.ui.notebook.PageFrameLogic.remapPanForResize(
            panX = with(density) { 40.dp.toPx() },
            panY = with(density) { -60.dp.toPx() },
            zoom = 2f,
            oldWidth = with(density) { portraitPage.width.dp.toPx() },
            oldHeight = with(density) { portraitPage.height.dp.toPx() },
            newWidth = with(density) { landscapePage.width.dp.toPx() },
            newHeight = with(density) { landscapePage.height.dp.toPx() },
            clampBounded = true
        )
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.FormulaBlock(
            id = "land-formula-zoom",
            x = 0.28f,
            y = 0.54f,
            width = 0.62f,
            height = 0.16f,
            latex = "F = ma"
        )
        LandscapePageFrameStage(
            zoomScale = 2f,
            panOffsetX = remappedPx,
            panOffsetY = remappedPy,
            extraBlocks = listOf(block)
        )
    }
}

@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w800dp-h360dp-land-xxhdpi")
class LandscapeNotebookPhoneTest : BaseLandscapeNotebookScreenshotTest("land_800x360", 800, 360)

@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w1280dp-h800dp-land-xhdpi")
class LandscapeNotebookTabletTest : BaseLandscapeNotebookScreenshotTest("tablet_1280x800", 1280, 800)

/**
 * v3.5.11 G3 Rec 2: Additional single-viewport coverage (+3 goldens, total 78 -> 87).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w360dp-h800dp-xxhdpi")
class CoreScreensBatch4ExtrasTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun renderPhone(
        name: String,
        roborazziOptions: com.github.takahirom.roborazzi.RoborazziOptions =
            com.github.takahirom.roborazzi.RoborazziOptions(),
        content: @Composable () -> Unit
    ) {
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(
                    LocalReducedMotion provides true,
                    LocalWindowSize provides windowSizeOf(360, 800)
                ) {
                    val palette = LocalLockedInPalette.current
                    Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
                        content()
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/${name}_phone_360x800.png",
            roborazziOptions = roborazziOptions
        )
    }

    @Test
    fun chapterStageToggleNotStarted() = renderPhone("30_chapter_stage_not_started") {
        val palette = LocalLockedInPalette.current
        Box(
            modifier = Modifier.fillMaxSize().background(palette.bg).padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            ChapterStageToggle(
                chapterTitle = "Rotational Dynamics",
                stage = ChapterStage.NOT_STARTED,
                onSelectStage = {}
            )
        }
    }

    @Test
    fun chapterStageToggleLecturesDone() = renderPhone("31_chapter_stage_lectures_done") {
        val palette = LocalLockedInPalette.current
        Box(
            modifier = Modifier.fillMaxSize().background(palette.bg).padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            ChapterStageToggle(
                chapterTitle = "Electrostatics & Gauss's Law",
                stage = ChapterStage.LECTURES_DONE_PRACTICE_LEFT,
                onSelectStage = {}
            )
        }
    }

    @Test
    fun documentShelfParallaxTilted() = renderPhone(
        name = "32_shelf_parallax_tilted",
        // Dedicated tolerance strictly for intentional 3D rotationX=4f Skia CPU resampling (measured 211px / 2.59M = 0.0081%).
        roborazziOptions = com.github.takahirom.roborazzi.RoborazziOptions(
            compareOptions = com.github.takahirom.roborazzi.RoborazziOptions.CompareOptions(
                resultValidator = { result -> result.pixelDifferences <= 256 }
            )
        )
    ) {
        DocumentShelfFoldersContent(
            isLandscape = false,
            resumeDeck = null,
            summaries = listOf(
                SubjectFolderSummary("Physics", 4, 1_700_000_000_000L),
                SubjectFolderSummary("Chemistry", 3, 1_699_900_000_000L),
                SubjectFolderSummary("Maths", 5, 1_699_800_000_000L),
                SubjectFolderSummary("Informatics Practices", 1, 0L)
            ),
            paletteColors = WhiteboardModel.darkPaperInkPalette,
            formatTimestamp = { "Edited Nov 14" },
            onNewFolderClick = {},
            onResumeDeck = {},
            onOpenFolder = {},
            forcedParallaxRotationX = 4f
        )
    }

    @Test
    fun loopSealCollapsedPhone() = renderPhone("33_loop_seal_collapsed") {
        LoopSealGoldenStage(expanded = false)
    }

    @Test
    fun loopSealExpandedPhone() = renderPhone("34_loop_seal_expanded") {
        LoopSealGoldenStage(expanded = true)
    }

    @Test
    fun sourceStampOnBlockPhone() = renderPhone("35_source_stamp_on_block") {
        val block = app.omkar.lockedin.nativeui.ink.ExtraBlock.TextBlock(
            id = "stamp-tb-1",
            x = 0.08f,
            y = 0.22f,
            width = 0.62f,
            height = 0.14f,
            content = "Newton's 2nd law: F = dp/dt",
            colorHex = 0xFF1E293BL
        )
        val stamps = listOf(
            app.omkar.lockedin.nativeui.ui.notebook.LoopSealLogic.SourceStampTarget(
                id = "blk_stamp-tb-1",
                sourceBlockId = block.id,
                kind = app.omkar.lockedin.nativeui.ui.notebook.LoopSealLogic.SourceStampKind.CARD,
                cardCount = 2,
                normLeft = block.x,
                normTop = block.y,
                normRight = block.x + block.width,
                normBottom = block.y + block.height,
                shouldPulse = false
            )
        )
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF8F5))) {
            app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                blocks = listOf(block),
                selectedBlockId = null,
                onSelectBlock = {},
                onUpdateBlock = { _, _ -> },
                onDeleteBlock = {},
                onEditFormula = {},
                modifier = Modifier.fillMaxSize()
            )
            app.omkar.lockedin.nativeui.ui.notebook.SourceStampOverlay(
                stamps = stamps,
                hasFiredSessionPulse = true,
                onSessionPulseFired = {},
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun LoopSealGoldenStage(expanded: Boolean) {
    val now = 10_000L
    val sampleCards = listOf(
        app.omkar.lockedin.nativeui.data.FlashcardItem(
            id = "gs-c1", deckId = "notebook_physics", subject = "Physics",
            front = "F = ?", back = "ma", dueAtMs = 9_000L, reps = 1, sourcePageId = "gs-page-1"
        ),
        app.omkar.lockedin.nativeui.data.FlashcardItem(
            id = "gs-c2", deckId = "notebook_physics", subject = "Physics",
            front = "p = ?", back = "mv", dueAtMs = 20_000L, reps = 3, sourcePageId = "gs-page-1"
        ),
        app.omkar.lockedin.nativeui.data.FlashcardItem(
            id = "gs-c3", deckId = "notebook_physics", subject = "Physics",
            front = "KE = ?", back = "½mv²", dueAtMs = 20_000L, reps = 1, sourcePageId = "gs-page-1"
        )
    )
    val state = app.omkar.lockedin.nativeui.ui.notebook.LoopSealLogic.computeLoopSealState(
        allCards = sampleCards,
        pageId = "gs-page-1",
        strokes = List(4) { idx ->
            app.omkar.lockedin.nativeui.ui.rooms.SharedStroke(
                id = "gs-s$idx", colorArgb = 0xFF1E293BL, thickness = 3f, points = emptyList()
            )
        },
        blocks = listOf(
            app.omkar.lockedin.nativeui.ink.ExtraBlock.TextBlock(id = "gs-b1", content = "Laws of motion")
        ),
        notebookId = "gs-deck-1",
        pageIndex = 0,
        nowMs = now
    )
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFAF8F5))) {
        app.omkar.lockedin.nativeui.ui.notebook.LoopSeal(
            state = state,
            expanded = expanded,
            onExpandedChange = {},
            onReviewNow = {},
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        )
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w1280dp-h800dp-xhdpi")
class CoreScreensLoopSealTabletTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loopSealCollapsedTablet() {
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(
                    LocalReducedMotion provides true,
                    LocalWindowSize provides windowSizeOf(1280, 800)
                ) {
                    LoopSealGoldenStage(expanded = false)
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/33_loop_seal_collapsed_tablet_1280x800.png"
        )
    }
}

/**
 * v3.5.16 G4: Landscape OS shell + Notebook auto-immersive fit-width goldens (+5 goldens: 36–40).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w800dp-h360dp-xhdpi")
class CoreScreensLandscapeOsV3516Test {
    @get:Rule
    val composeRule = createComposeRule()

    private fun renderLand(name: String, content: @Composable () -> Unit) {
        val prevTz = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
        try {
            composeRule.setContent {
                LockedInTheme {
                    CompositionLocalProvider(
                        LocalReducedMotion provides true,
                        LocalWindowSize provides windowSizeOf(800, 360)
                    ) {
                        val palette = LocalLockedInPalette.current
                        Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
                            content()
                        }
                    }
                }
            }
            composeRule.waitForIdle()
            // Pin StatusLine singleton clock after LaunchedEffect initial tick so goldens are deterministic.
            app.omkar.lockedin.nativeui.ui.shell.TimeAndBatteryProvider.tickClock(1_700_000_000_000L)
            composeRule.waitForIdle()
            composeRule.onRoot().captureRoboImage(
                filePath = "src/test/screenshots/${name}.png"
            )
        } finally {
            java.util.TimeZone.setDefault(prevTz)
        }
    }

    @Composable
    private fun LandscapeOsShell(
        currentRoute: String,
        content: @Composable (Modifier) -> Unit
    ) {
        val windowSize = LocalWindowSize.current
        val palette = LocalLockedInPalette.current
        AdaptiveScaffold(
            windowSize = windowSize,
            containerColor = palette.bg,
            contentColor = palette.textPrimary,
            topBar = {
                app.omkar.lockedin.nativeui.ui.shell.StatusLine(
                    isFocusRunning = true,
                    elapsedMs = 754_000L
                )
            },
            navigationRail = {
                LockedInLandscapeRail(
                    initials = "OS",
                    streakDays = 14,
                    coins = 240,
                    currentRoute = currentRoute,
                    isSoundscapePlaying = false,
                    onNavigate = {},
                    onAvatarClick = {},
                    onCoinsClick = {},
                    onSoundscapesClick = {},
                    onSettingsClick = {}
                )
            }
        ) { paneModifier, _ ->
            content(paneModifier)
        }
    }

    @Test
    fun landscapeOsRevisionPhoneLand() = renderLand("36_landscape_os_revision_phone_land") {
        LandscapeOsShell(currentRoute = LockedInDestination.Study.route) { paneMod ->
            Box(modifier = paneMod.fillMaxSize()) {
                RevisionScreen(
                    initialDeck = RevisionDeck(
                        deckId = "deck-land",
                        title = "Electrostatics Recall",
                        subject = "Physics",
                        cards = listOf(
                            FlashcardItem(
                                id = "lc1",
                                deckId = "deck-land",
                                subject = "Physics",
                                front = "State Gauss's Law in electrostatics.",
                                back = "Total electric flux equals q_enclosed / epsilon_0.",
                                dueAtMs = 0L
                            )
                        )
                    ),
                    onDismiss = {}
                )
            }
        }
    }

    @Test
    fun landscapeOsPyqPhoneLand() = renderLand("37_landscape_os_pyq_phone_land") {
        val palette = LocalLockedInPalette.current
        LandscapeOsShell(currentRoute = LockedInDestination.Study.route) { paneMod ->
            androidx.compose.foundation.layout.Column(
                modifier = paneMod.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                app.omkar.lockedin.nativeui.ui.ai.StudySegmentedControl(
                    selectedTab = "pyq",
                    onSelectTab = {},
                    primaryColor = palette.primary,
                    surfaceColor = palette.surface,
                    borderColor = palette.border,
                    textPrimary = palette.textPrimary,
                    textSecondary = palette.textSecondary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(palette.surface, RoundedCornerShape(12.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "JEE Main 2024 • Physics • Electrostatics\nA point charge q sits at the center of a cube of edge a. Find flux through one face.",
                        color = palette.textPrimary
                    )
                }
            }
        }
    }

    @Composable
    private fun LandscapeImmersiveFitWidthStage(
        zoomScale: Float,
        includeStamp: Boolean
    ) {
        val paperBg = Color(0xFFFAF8F5)
        val a4Aspect = 595f / 842f
        val now = 10_000L
        val sampleCards = listOf(
            FlashcardItem(
                id = "li-c1", deckId = "notebook_physics", subject = "Physics",
                front = "F = ?", back = "dp/dt", dueAtMs = 9_000L, reps = 2,
                sourcePageId = "li-page-1", sourceBlockId = "li-tb-1"
            ),
            FlashcardItem(
                id = "li-c2", deckId = "notebook_physics", subject = "Physics",
                front = "v² = ?", back = "u² + 2as", dueAtMs = 20_000L, reps = 3,
                sourcePageId = "li-page-1", sourceBlockId = "li-tb-1"
            )
        )
        val linkedBlock = app.omkar.lockedin.nativeui.ink.ExtraBlock.TextBlock(
            id = "li-tb-1",
            x = 0.06f,
            y = 0.14f,
            width = 0.56f,
            height = 0.10f,
            content = "Newton's 2nd law: F = dp/dt",
            colorHex = 0xFF1E293BL
        )
        val sealState = app.omkar.lockedin.nativeui.ui.notebook.LoopSealLogic.computeLoopSealState(
            allCards = sampleCards,
            pageId = "li-page-1",
            strokes = List(3) { idx ->
                app.omkar.lockedin.nativeui.ui.rooms.SharedStroke(
                    id = "li-s$idx", colorArgb = 0xFF1E293BL, thickness = 3f, points = emptyList()
                )
            },
            blocks = if (includeStamp) listOf(linkedBlock) else emptyList(),
            notebookId = "li-deck-1",
            pageIndex = 0,
            nowMs = now
        )
        val stamps = if (includeStamp) {
            listOf(
                app.omkar.lockedin.nativeui.ui.notebook.LoopSealLogic.SourceStampTarget(
                    id = "blk_li-tb-1",
                    sourceBlockId = linkedBlock.id,
                    kind = app.omkar.lockedin.nativeui.ui.notebook.LoopSealLogic.SourceStampKind.CARD,
                    cardCount = 2,
                    normLeft = linkedBlock.x,
                    normTop = linkedBlock.y,
                    normRight = linkedBlock.x + linkedBlock.width,
                    normBottom = linkedBlock.y + linkedBlock.height,
                    shouldPulse = false
                )
            )
        } else emptyList()

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(paperBg)
        ) {
            val pageDims = app.omkar.lockedin.nativeui.ui.notebook.PageFrameLogic.computeFitWidthPageSize(
                stageWidth = maxWidth.value,
                stageHeight = maxHeight.value,
                aspectRatio = a4Aspect
            )
            // Full-bleed paper texture fills entire viewport behind ink canvas.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .paperTexture()
            )
            val density = LocalDensity.current
            val wPx = with(density) { pageDims.width.dp.toPx() }.coerceAtLeast(100f)
            val hPx = with(density) { pageDims.height.dp.toPx() }.coerceAtLeast(100f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(pageDims.width.dp, pageDims.height.dp)
                ) {
                    val penStroke = InkStrokeData(
                        id = "li-pen-1",
                        points = listOf(
                            InkPointSample(wPx * 0.06f, hPx * 0.08f, pressure = 0.3f, timeMs = 0L),
                            InkPointSample(wPx * 0.30f, hPx * 0.06f, pressure = 0.7f, timeMs = 16L),
                            InkPointSample(wPx * 0.58f, hPx * 0.10f, pressure = 0.9f, timeMs = 32L),
                            InkPointSample(wPx * 0.92f, hPx * 0.07f, pressure = 0.4f, timeMs = 48L)
                        ),
                        color = Color(0xFF1E293B),
                        baseWidthDp = 3.5f,
                        pressureScale = 1f,
                        opacity = 1f,
                        isFountain = true
                    )
                    InkRenderer(
                        strokes = listOf(penStroke),
                        penStyle = InkEnginePenStyle.ballpoint(Color(0xFF1E293B)),
                        onStrokeComplete = {},
                        handleInput = false,
                        zoomScale = zoomScale,
                        panOffsetX = 0f,
                        panOffsetY = 0f,
                        pageTemplate = PageTemplate.RULED,
                        templateLineColor = Color(0xFF1E293B),
                        modifier = Modifier.fillMaxSize()
                    )
                    if (includeStamp) {
                        app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay(
                            blocks = listOf(linkedBlock),
                            selectedBlockId = null,
                            onSelectBlock = {},
                            onUpdateBlock = { _, _ -> },
                            onDeleteBlock = {},
                            onEditFormula = {},
                            zoomScale = zoomScale,
                            panOffsetX = 0f,
                            panOffsetY = 0f,
                            modifier = Modifier.fillMaxSize()
                        )
                        app.omkar.lockedin.nativeui.ui.notebook.SourceStampOverlay(
                            stamps = stamps,
                            hasFiredSessionPulse = true,
                            onSessionPulseFired = {},
                            zoomScale = zoomScale,
                            panOffsetX = 0f,
                            panOffsetY = 0f,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            app.omkar.lockedin.nativeui.ui.notebook.ZoomIndicatorPill(
                visible = true,
                zoomScale = zoomScale,
                labelOverride = app.omkar.lockedin.nativeui.ui.notebook.PageFrameLogic.zoomLabel(
                    zoomScale = zoomScale,
                    isLandscapeImmersive = true
                ),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
            )
            app.omkar.lockedin.nativeui.ui.notebook.LoopSeal(
                state = sealState,
                expanded = false,
                onExpandedChange = {},
                onReviewNow = {},
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
            )
        }
    }

    @Test
    fun notebookLandscapeImmersivePhoneLand() = renderLand("38_notebook_landscape_immersive_phone_land") {
        LandscapeImmersiveFitWidthStage(zoomScale = 1.0f, includeStamp = false)
    }

    @Test
    fun notebookLandscapeImmersiveZoomedPhoneLand() = renderLand("39_notebook_landscape_immersive_zoomed_phone_land") {
        LandscapeImmersiveFitWidthStage(zoomScale = 1.6f, includeStamp = false)
    }

    @Test
    fun notebookLandscapeImmersiveStamp() = renderLand("40_notebook_landscape_immersive_stamp") {
        LandscapeImmersiveFitWidthStage(zoomScale = 1.0f, includeStamp = true)
    }

    @Test
    fun focusLandscapeOsShellPhoneLand() = renderLand("41_focus_landscape_os_shell_phone_land") {
        LandscapeOsShell(currentRoute = LockedInDestination.Focus.route) { paneMod ->
            app.omkar.lockedin.nativeui.ui.home.LandscapeDashboard(
                uiState = app.omkar.lockedin.nativeui.ui.home.FocusUiState(
                    subjectTag = "Physics",
                    streakDays = 14,
                    isRunning = true,
                    remainingMs = 1_500_000L,
                    totalDurationMs = 1_800_000L
                ),
                reducedMotion = true,
                microGoal = "Gauss Law PYQs",
                lastVideoId = null,
                lastVideoTitle = null,
                onStartOrResume = {},
                onPause = {},
                onAcceptStreakRecovery = {},
                onOpenDailyPyq = {},
                onOpenStudyTab = {},
                onContinueLecture = {},
                onOpenUsage = {},
                modifier = paneMod.fillMaxSize()
            )
        }
    }

    @Test
    fun landscapeRail5Tool() = renderLand("44_landscape_rail_5tool") {
        val palette = LocalLockedInPalette.current
        Box(
            modifier = Modifier.fillMaxSize().background(palette.bg).padding(8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            app.omkar.lockedin.nativeui.ui.notebook.UnifiedLandscapeToolRail(
                activeTool = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool.PEN,
                selectedColorArgb = 0xFF38BDF8L,
                activeFlyout = app.omkar.lockedin.nativeui.ui.notebook.EditorFlyout.NONE,
                onSetFlyout = {},
                onSelectTool = {}
            )
        }
    }
}
