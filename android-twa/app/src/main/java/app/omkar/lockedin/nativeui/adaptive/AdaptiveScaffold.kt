package app.omkar.lockedin.nativeui.adaptive

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion

/**
 * Adaptive navigation scaffold switching cleanly between:
 * - Compact (<600dp): bottom navigation bar slot.
 * - Medium (600..839dp) / Expanded (>=840dp): left navigation rail slot + full-height content.
 *
 * Uses [Motion] specs for rail/bar transitions and respects [LocalReducedMotion].
 */
@Composable
fun AdaptiveScaffold(
    windowSize: WindowSize,
    containerColor: Color,
    contentColor: Color,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    navigationRail: @Composable () -> Unit = {},
    showNavigationRail: Boolean = true,
    showBottomBar: Boolean = true,
    isImmersive: Boolean = false,
    contentWindowInsets: WindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable (contentModifier: Modifier, innerPadding: PaddingValues) -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val useRail = windowSize.useNavRail

    Scaffold(
        modifier = modifier,
        containerColor = containerColor,
        contentColor = contentColor,
        topBar = topBar,
        snackbarHost = snackbarHost,
        floatingActionButton = floatingActionButton,
        contentWindowInsets = contentWindowInsets,
        bottomBar = {
            AnimatedVisibility(
                visible = !useRail && showBottomBar && !isImmersive,
                enter = if (reducedMotion) fadeIn(Motion.settleSpring()) else fadeIn(Motion.standard),
                exit = if (reducedMotion) fadeOut(Motion.settleSpring()) else fadeOut(Motion.fast)
            ) {
                bottomBar()
            }
        }
    ) { innerPadding ->
        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            ) {
                AnimatedVisibility(
                    visible = showNavigationRail && !isImmersive,
                    enter = if (reducedMotion) fadeIn(Motion.settleSpring())
                    else slideInHorizontally(animationSpec = Motion.intOffsetStandard) { -it } + fadeIn(Motion.standard),
                    exit = if (reducedMotion) fadeOut(Motion.settleSpring())
                    else slideOutHorizontally(animationSpec = Motion.intOffsetStandard) { -it } + fadeOut(Motion.fast)
                ) {
                    navigationRail()
                }
                content(Modifier.weight(1f).fillMaxHeight(), innerPadding)
            }
        } else {
            val paneModifier = if (isImmersive) {
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            } else {
                Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            }
            content(paneModifier, innerPadding)
        }
    }
}

/**
 * Reusable two-pane list+detail layout for Medium/Expanded windows.
 * On Compact widths it shows either [listPane] or [detailPane] based on [showDetailOnCompact].
 */
@Composable
fun AdaptiveTwoPane(
    windowSize: WindowSize,
    dividerColor: Color,
    listWeight: Float = 0.42f,
    detailWeight: Float = 0.58f,
    showDetailOnCompact: Boolean = false,
    modifier: Modifier = Modifier,
    listPane: @Composable (Modifier) -> Unit,
    detailPane: @Composable (Modifier) -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    if (windowSize.supportsTwoPane) {
        Row(modifier = modifier.fillMaxSize()) {
            listPane(Modifier.weight(listWeight).fillMaxHeight())
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(dividerColor)
            )
            detailPane(Modifier.weight(detailWeight).fillMaxHeight())
        }
    } else {
        AnimatedContent(
            targetState = showDetailOnCompact,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(Motion.settleSpring()) togetherWith fadeOut(Motion.settleSpring())
                } else {
                    Motion.sharedAxisX(forward = targetState)
                }
            },
            label = "adaptive_two_pane_compact",
            modifier = modifier.fillMaxSize()
        ) { showingDetail ->
            if (showingDetail) {
                detailPane(Modifier.fillMaxSize())
            } else {
                listPane(Modifier.fillMaxSize())
            }
        }
    }
}
