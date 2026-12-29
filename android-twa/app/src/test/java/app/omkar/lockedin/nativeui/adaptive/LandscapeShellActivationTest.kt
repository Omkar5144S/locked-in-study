package app.omkar.lockedin.nativeui.adaptive

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.omkar.lockedin.nativeui.ui.home.FocusUiState
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.home.LandscapeDashboard
import app.omkar.lockedin.nativeui.ui.home.ZenLandscapePolicy
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import app.omkar.lockedin.nativeui.ui.navigation.LockedInLandscapeRail
import app.omkar.lockedin.nativeui.ui.navigation.LockedInNavBar
import app.omkar.lockedin.nativeui.ui.shell.StatusLine
import app.omkar.lockedin.nativeui.ui.shell.WorkspaceLayoutPolicy
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w850dp-h400dp-land-mdpi")
class LandscapeShellActivationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun forcedLandscapeQualifiersActivateLandscapeShellViaRememberWindowSize() {
        var observedWindowSize: WindowSize? = null

        composeRule.setContent {
            LockedInTheme {
                val density = LocalDensity.current.density
                val remembered = rememberWindowSize()
                var rootSizePx by remember { mutableStateOf<IntSize?>(null) }
                val activeWindowSize = resolveAuthoritativeWindowSize(
                    measuredPx = rootSizePx,
                    density = density,
                    configurationWindowSize = remembered
                )
                observedWindowSize = activeWindowSize

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { measured ->
                            if (measured.width > 0 && measured.height > 0) {
                                rootSizePx = measured
                            }
                        }
                ) {
                    CompositionLocalProvider(
                        LocalReducedMotion provides true,
                        LocalWindowSize provides activeWindowSize
                    ) {
                        val palette = LocalLockedInPalette.current
                        val ws = LocalWindowSize.current
                        val isLandscape = ws.useNavRail || ws.isLandscape
                        val tier = WorkspaceLayoutPolicy.tierFor(ws.widthDp)
                        val showPinnedBar = WorkspaceLayoutPolicy.pinnedTopBarVisible(
                            tier = tier,
                            isLandscape = isLandscape,
                            isNotesImmersive = false,
                            hasActiveVideo = false
                        )

                        AdaptiveScaffold(
                            windowSize = ws,
                            containerColor = palette.bg,
                            contentColor = palette.textPrimary,
                            topBar = {
                                if (showPinnedBar) {
                                    Box(Modifier.testTag("landscape_top_bar")) {
                                        StatusLine(isFocusRunning = true, elapsedMs = 60_000L)
                                    }
                                }
                            },
                            bottomBar = {
                                Box(Modifier.testTag("portrait_bottom_bar")) {
                                    LockedInNavBar(
                                        currentRoute = LockedInDestination.Focus.route,
                                        onNavigate = {}
                                    )
                                }
                            },
                            navigationRail = {
                                Box(Modifier.testTag("landscape_rail")) {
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
                            }
                        ) { paneModifier, _ ->
                            if (ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape, ws.widthDp, true)) {
                                Box(paneModifier.testTag("landscape_dashboard")) {
                                    LandscapeDashboard(
                                        uiState = FocusUiState(subjectTag = "Physics", streakDays = 7),
                                        reducedMotion = true,
                                        lastVideoId = null,
                                        lastVideoTitle = null,
                                        onStartOrResume = {},
                                        onPause = {},
                                        onAcceptStreakRecovery = {},
                                        onOpenDailyPyq = {},
                                        onOpenStudyTab = {},
                                        onContinueLecture = {},
                                        onOpenUsage = {}
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val ws = requireNotNull(observedWindowSize)
        assertTrue("Expected landscape WindowSize, got $ws", ws.isLandscape)
        assertTrue("Expected useNavRail=true, got $ws", ws.useNavRail)
        composeRule.onNodeWithTag("landscape_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("landscape_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("landscape_dashboard").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("portrait_bottom_bar").fetchSemanticsNodes().size)
    }

    @Test
    @Config(sdk = [34], application = android.app.Application::class, qualifiers = "w360dp-h800dp-port-mdpi")
    fun runtimeConfigChangeSwitchesPortraitChromeToLandscapeShell() {
        val configOverrideState = mutableStateOf<WindowSize?>(null)
        val configTickState = mutableIntStateOf(0)
        val latestWindowSizeState = mutableStateOf<WindowSize?>(null)

        composeRule.setContent {
            LockedInTheme {
                val density = LocalDensity.current.density
                val remembered = rememberWindowSize()
                val effectiveConfig = configOverrideState.value ?: remembered
                val configTick = configTickState.intValue
                var rootSizePx by remember(configTick) { mutableStateOf<IntSize?>(null) }
                val activeWindowSize = resolveAuthoritativeWindowSize(
                    measuredPx = rootSizePx,
                    density = density,
                    configurationWindowSize = effectiveConfig
                )
                latestWindowSizeState.value = activeWindowSize

                CompositionLocalProvider(
                    LocalReducedMotion provides true,
                    LocalWindowSize provides activeWindowSize
                ) {
                    val palette = LocalLockedInPalette.current
                    val ws = LocalWindowSize.current
                    val isLandscape = ws.useNavRail || ws.isLandscape

                    AdaptiveScaffold(
                        windowSize = ws,
                        containerColor = palette.bg,
                        contentColor = palette.textPrimary,
                        topBar = {
                            if (isLandscape) {
                                Box(Modifier.testTag("landscape_top_bar")) {
                                    StatusLine(isFocusRunning = false, elapsedMs = 0L)
                                }
                            }
                        },
                        bottomBar = {
                            Box(Modifier.testTag("portrait_bottom_bar")) {
                                LockedInNavBar(
                                    currentRoute = LockedInDestination.Focus.route,
                                    onNavigate = {}
                                )
                            }
                        },
                        navigationRail = {
                            Box(Modifier.testTag("landscape_rail")) {
                                LockedInLandscapeRail(
                                    initials = "OS",
                                    streakDays = 3,
                                    coins = 50,
                                    currentRoute = LockedInDestination.Focus.route,
                                    isSoundscapePlaying = false,
                                    onNavigate = {},
                                    onAvatarClick = {},
                                    onCoinsClick = {},
                                    onSoundscapesClick = {},
                                    onSettingsClick = {}
                                )
                            }
                        }
                    ) { _, _ -> }
                }
            }
        }

        composeRule.waitForIdle()
        assertFalse(requireNotNull(latestWindowSizeState.value).isLandscape)
        composeRule.onNodeWithTag("portrait_bottom_bar").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("landscape_rail").fetchSemanticsNodes().size)

        // Simulate runtime configuration change delivered to NativeMainActivity.onConfigurationChanged
        // (avoids RuntimeEnvironment.setQualifiers recreating the bare test ComponentActivity which
        // does not declare android:configChanges).
        val landConfig = Configuration(RuntimeEnvironment.getApplication().resources.configuration).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
            screenWidthDp = 850
            screenHeightDp = 400
        }
        composeRule.runOnIdle {
            Snapshot.withMutableSnapshot {
                configOverrideState.value = windowSizeFromConfiguration(landConfig)
                configTickState.intValue++
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("landscape_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("landscape_top_bar").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("portrait_bottom_bar").fetchSemanticsNodes().size)
        val updated = requireNotNull(latestWindowSizeState.value)
        assertTrue("Expected landscape after config change, got $updated", updated.isLandscape)
        assertTrue("Expected useNavRail=true after config change, got $updated", updated.useNavRail)
        assertEquals(850, updated.widthDp)
        assertEquals(400, updated.heightDp)
    }
}
