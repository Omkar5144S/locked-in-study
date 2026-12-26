package app.omkar.lockedin.nativeui.ui.navigation

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.ui.theme.momentumPress
import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.NavLabelCompactStyle
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import app.omkar.lockedin.nativeui.ui.theme.tabular
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * v2.0.7 Step 1: while a video plays the landscape rail collapses from 72 dp
 * to a 44 dp edge-docked strip, so the video gains 28 dp of width. Pure rules
 * so the unit tests assert real arithmetic, not strings.
 */
object RailCollapseLogic {
    const val EXPANDED_WIDTH_DP = 72f
    const val COLLAPSED_WIDTH_DP = 44f
    const val AUTO_HIDE_MS = 3000L

    fun widthDp(collapsed: Boolean): Float =
        if (collapsed) COLLAPSED_WIDTH_DP else EXPANDED_WIDTH_DP

    /** Extra video width once collapsed: 72 - 44 = 28 dp (Step 1 acceptance). */
    fun widthGainDp(): Float = EXPANDED_WIDTH_DP - COLLAPSED_WIDTH_DP

    fun isCollapsed(isVideoPlaying: Boolean, idleMs: Long, manuallyRevealed: Boolean): Boolean =
        isVideoPlaying && !manuallyRevealed && idleMs >= AUTO_HIDE_MS
}

@Composable
fun LockedInNavBar(
    currentRoute: String?,
    onNavigate: (LockedInDestination) -> Unit,
    onOpenCapture: () -> Unit = {},
    hiddenDestinations: Set<LockedInDestination> = emptySet(),
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    val haptics = rememberLockedInHaptics()
    val density = LocalDensity.current
    val destinations = LockedInDestination.entries.filterNot { it in hiddenDestinations }
    val selectedIndex = destinations.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val latestOnNavigate by rememberUpdatedState(onNavigate)
    val latestCurrentRoute by rememberUpdatedState(currentRoute)

    var dockWidthPx by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var lastScrubIndex by remember { mutableIntStateOf(selectedIndex) }

    val targetPillIndex = if (isScrubbing) scrubFraction else selectedIndex.toFloat()
    val animatedPillState = animateFloatAsState(
        targetValue = targetPillIndex,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "floating_glass_dock_pill"
    )
    val scrubScaleState = animateFloatAsState(
        targetValue = if (isScrubbing) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "floating_glass_dock_scrub_scale"
    )

    val widthTier = windowWidthTier(LocalWindowSize.current.widthDp)
    val compactDock = widthTier == WindowWidthTier.COMPACT_360
    val dockOuterHorizontalPadding = if (compactDock) 6.dp else 12.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = dockOuterHorizontalPadding,
                end = dockOuterHorizontalPadding,
                top = if (compactDock) 22.dp else 10.dp,
                bottom = 10.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        val dockShape = RoundedCornerShape(Dimens.radiusPill)
        val l2Spec = app.omkar.lockedin.nativeui.ui.theme.LocalElevation.current.specFor(
            app.omkar.lockedin.nativeui.ui.theme.ElevationLevel.L2
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .shadow(
                    elevation = l2Spec.shadowDp,
                    shape = dockShape,
                    ambientColor = palette.primary.copy(alpha = 0.35f),
                    spotColor = palette.primary.copy(alpha = 0.35f)
                )
                .clip(dockShape)
                .background(
                    app.omkar.lockedin.nativeui.ui.theme.tintedSurfaceColor(
                        surfaceColor = palette.surface.copy(alpha = 0.92f),
                        tintColor = palette.primary,
                        tintAlpha = l2Spec.tintAlpha
                    )
                )
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.09f),
                            Color.Transparent
                        )
                    )
                )
                .border(l2Spec.borderWidth, Color.White.copy(alpha = 0.14f), dockShape)
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .onSizeChanged { dockWidthPx = it.width }
                .pointerInput(destinations.size) {
                    detectTapGestures { offset ->
                        val width = dockWidthPx.toFloat().coerceAtLeast(1f)
                        val idx = ((offset.x / width) * destinations.size)
                            .toInt()
                            .coerceIn(0, destinations.lastIndex)
                        if (destinations[idx].route != latestCurrentRoute) {
                            haptics.textureTick()
                            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playTabChange(context)
                            latestOnNavigate(destinations[idx])
                        }
                    }
                }
                .pointerInput(destinations.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isScrubbing = true
                            val width = dockWidthPx.toFloat().coerceAtLeast(1f)
                            val slotWidth = width / destinations.size
                            val frac = ((offset.x / slotWidth) - 0.5f).coerceIn(0f, destinations.lastIndex.toFloat())
                            scrubFraction = frac
                            val idx = ((offset.x / width) * destinations.size)
                                .toInt()
                                .coerceIn(0, destinations.lastIndex)
                            lastScrubIndex = idx
                            haptics.confirm()
                            latestOnNavigate(destinations[idx])
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val width = dockWidthPx.toFloat().coerceAtLeast(1f)
                            val slotWidth = width / destinations.size
                            val x = change.position.x.coerceIn(0f, width)
                            scrubFraction = ((x / slotWidth) - 0.5f).coerceIn(0f, destinations.lastIndex.toFloat())
                            val idx = ((x / width) * destinations.size)
                                .toInt()
                                .coerceIn(0, destinations.lastIndex)
                            if (idx != lastScrubIndex) {
                                lastScrubIndex = idx
                                haptics.confirm()
                                latestOnNavigate(destinations[idx])
                            }
                        },
                        onDragEnd = { isScrubbing = false },
                        onDragCancel = { isScrubbing = false }
                    )
                }
        ) {
            if (dockWidthPx > 0) {
                val slotWidthPx = dockWidthPx.toFloat() / destinations.size
                val slotWidthDp = with(density) { slotWidthPx.toDp() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset((animatedPillState.value * slotWidthPx).roundToInt(), 0) }
                        .graphicsLayer {
                            val sx = scrubScaleState.value
                            scaleX = sx
                            scaleY = if (sx > 1.001f) 0.94f else 1f
                        }
                        .width(slotWidthDp)
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(Dimens.radiusLg))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    palette.primary.copy(alpha = 0.42f),
                                    palette.primaryBright.copy(alpha = 0.25f)
                                )
                            )
                        )
                        .border(1.dp, palette.primaryBright.copy(alpha = 0.58f), RoundedCornerShape(Dimens.radiusLg))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEachIndexed { index, destination ->
                    val selected = index == selectedIndex
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 0.94f,
                        animationSpec = spring(
                            dampingRatio = 0.65f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "nav_tab_icon_scale_$index"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val destLabel = stringResource(destination.labelRes)
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = destLabel,
                            tint = if (selected) palette.primaryBright else TextMuted,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = destLabel,
                            style = (if (widthTier == WindowWidthTier.COMPACT_360) NavLabelCompactStyle else MaterialTheme.typography.labelSmall).copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) TextPrimary else TextMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // R2: compact 360dp docks raise + shrink the FAB so it clears the center tab label/icon.
        val captureFabSize = if (compactDock) 42.dp else 48.dp
        val captureFabOffsetY = if (compactDock) (-32).dp else (-20).dp
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = captureFabOffsetY)
                .size(captureFabSize)
                .clip(RoundedCornerShape(Dimens.radiusPill))
                .background(palette.primary)
                .momentumPress()
                .hapticClickable {
                    haptics.confirm()
                    onOpenCapture()
                },
            contentAlignment = Alignment.Center
        ) {
            app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.ADD,
                contentDescription = stringResource(R.string.today_capture),
                tint = palette.textPrimary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockedInLandscapeRail(
    initials: String,
    streakDays: Int,
    coins: Int,
    currentRoute: String?,
    isSoundscapePlaying: Boolean,
    isVideoPlaying: Boolean = false,
    onNavigate: (LockedInDestination) -> Unit,
    onAvatarClick: () -> Unit,
    onCoinsClick: () -> Unit,
    onSoundscapesClick: () -> Unit,
    onSettingsClick: () -> Unit,
    hiddenDestinations: Set<LockedInDestination> = emptySet(),
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    val haptics = rememberLockedInHaptics()
    val density = LocalDensity.current
    val destinations = LockedInDestination.entries.filterNot { it in hiddenDestinations }
    val selectedIndex = destinations.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val latestOnNavigate by rememberUpdatedState(onNavigate)
    val latestCurrentRoute by rememberUpdatedState(currentRoute)

    var railHeightPx by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var lastScrubIndex by remember { mutableIntStateOf(selectedIndex) }

    val targetPillIndex = if (isScrubbing) scrubFraction else selectedIndex.toFloat()
    val animatedPillState = animateFloatAsState(
        targetValue = targetPillIndex,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "landscape_rail_pill"
    )
    val scrubScaleState = animateFloatAsState(
        targetValue = if (isScrubbing) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "landscape_rail_scrub_scale"
    )

    // v2.0.7 Step 1: collapse to a 44 dp strip during playback, auto-hide after
    // 3 s idle, reveal by touching/swiping the strip. Width spring damping
    // 0.8, and snaps instantly when the system animator scale is 0.
    val motionScale = rememberMotionDurationScale()
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var manualReveal by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val pokeRail: () -> Unit = {
        val now = System.currentTimeMillis()
        lastInteractionMs = now
        nowMs = now
        if (isVideoPlaying) manualReveal = true
    }
    LaunchedEffect(isVideoPlaying) {
        lastInteractionMs = System.currentTimeMillis()
        nowMs = lastInteractionMs
        manualReveal = false
        while (isVideoPlaying) {
            delay(250)
            nowMs = System.currentTimeMillis()
            if (manualReveal && nowMs - lastInteractionMs >= RailCollapseLogic.AUTO_HIDE_MS) {
                manualReveal = false
            }
        }
    }
    val railCollapsed = RailCollapseLogic.isCollapsed(
        isVideoPlaying = isVideoPlaying,
        idleMs = nowMs - lastInteractionMs,
        manuallyRevealed = manualReveal
    )
    val railWidth by animateDpAsState(
        targetValue = RailCollapseLogic.widthDp(railCollapsed).dp,
        animationSpec = if (motionScale == 0f) {
            snap()
        } else {
            spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "landscape_rail_collapse_width"
    )

    val railShape = RoundedCornerShape(Dimens.radiusLg)
    val l1Spec = app.omkar.lockedin.nativeui.ui.theme.LocalElevation.current.specFor(
        app.omkar.lockedin.nativeui.ui.theme.ElevationLevel.L1
    )
    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = Dimens.space2, horizontal = 6.dp)
            .shadow(
                elevation = l1Spec.shadowDp,
                shape = railShape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.36f)
            )
            .clipToBounds()
            .clip(railShape)
            .background(
                app.omkar.lockedin.nativeui.ui.theme.tintedSurfaceColor(
                    surfaceColor = MaterialTheme.colorScheme.surfaceContainer,
                    tintColor = palette.primary,
                    tintAlpha = l1Spec.tintAlpha
                )
            )
            .border(l1Spec.borderWidth, Color.White.copy(alpha = 0.12f), railShape)
            .padding(vertical = Dimens.space2, horizontal = 4.dp)
            // Edge swipe on the collapsed strip reveals the full rail again.
            .pointerInput(isVideoPlaying, railCollapsed) {
                detectHorizontalDragGestures(
                    onDragStart = { if (railCollapsed) pokeRail() },
                    onDragEnd = {},
                    onDragCancel = {}
                ) { _, _ -> }
            }
            .pointerInput(isVideoPlaying, railCollapsed) {
                if (isVideoPlaying && railCollapsed) {
                    detectTapGestures { pokeRail() }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top: OM Avatar + Compact Streak/Coins pill
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(palette.primary, palette.primaryBright)))
                    .border(1.dp, palette.border, CircleShape)
                    .clickable(onClick = { pokeRail(); onAvatarClick() }),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials.ifBlank { "OM" }.take(2).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
            }
            if (!railCollapsed) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(AmberDim.copy(alpha = 0.35f))
                    .clickable(onClick = { pokeRail(); onCoinsClick() })
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                    icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.STREAK,
                    contentDescription = stringResource(R.string.cd_streak_coins, streakDays, coins),
                    tint = AmberStreak,
                    size = 11.dp
                )
                app.omkar.lockedin.nativeui.ui.theme.AnimatedCounter(
                    value = streakDays,
                    style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.Bold),
                    color = AmberStreak
                )
            }
            }
        }

        // Middle: Vertical Scrubbable Navigation Icons
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .onSizeChanged { railHeightPx = it.height }
                .pointerInput(destinations.size) {
                    detectTapGestures { offset ->
                        val h = railHeightPx.toFloat().coerceAtLeast(1f)
                        val idx = ((offset.y / h) * destinations.size)
                            .toInt()
                            .coerceIn(0, destinations.lastIndex)
                        pokeRail()
                        if (destinations[idx].route != latestCurrentRoute) {
                            haptics.textureTick()
                            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playTabChange(context)
                            latestOnNavigate(destinations[idx])
                        }
                    }
                }
                .pointerInput(destinations.size) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            pokeRail()
                            isScrubbing = true
                            val h = railHeightPx.toFloat().coerceAtLeast(1f)
                            val slotH = h / destinations.size
                            scrubFraction = ((offset.y / slotH) - 0.5f).coerceIn(0f, destinations.lastIndex.toFloat())
                            val idx = ((offset.y / h) * destinations.size)
                                .toInt()
                                .coerceIn(0, destinations.lastIndex)
                            lastScrubIndex = idx
                            haptics.confirm()
                            latestOnNavigate(destinations[idx])
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val h = railHeightPx.toFloat().coerceAtLeast(1f)
                            val slotH = h / destinations.size
                            val y = change.position.y.coerceIn(0f, h)
                            scrubFraction = ((y / slotH) - 0.5f).coerceIn(0f, destinations.lastIndex.toFloat())
                            val idx = ((y / h) * destinations.size)
                                .toInt()
                                .coerceIn(0, destinations.lastIndex)
                            if (idx != lastScrubIndex) {
                                lastScrubIndex = idx
                                haptics.confirm()
                                latestOnNavigate(destinations[idx])
                            }
                        },
                        onDragEnd = { isScrubbing = false },
                        onDragCancel = { isScrubbing = false }
                    )
                }
        ) {
            if (railHeightPx > 0) {
                val slotHeightPx = railHeightPx.toFloat() / destinations.size
                val slotHeightDp = with(density) { slotHeightPx.toDp() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(0, (animatedPillState.value * slotHeightPx).roundToInt()) }
                        .graphicsLayer {
                            val sy = scrubScaleState.value
                            scaleY = sy
                            scaleX = if (sy > 1.001f) 0.94f else 1f
                        }
                        .fillMaxWidth()
                        .height(slotHeightDp)
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(palette.primary.copy(alpha = 0.28f))
                        .border(1.dp, palette.primary.copy(alpha = 0.60f), RoundedCornerShape(Dimens.radiusMd))
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                destinations.forEachIndexed { index, dest ->
                    val selected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val destLabel = stringResource(dest.labelRes)
                        TooltipBox(
                            tooltip = { PlainTooltip { Text(destLabel) } },
                            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                            state = rememberTooltipState()
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = destLabel,
                                tint = if (selected) palette.primary else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom: Soundscape & Settings
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isSoundscapePlaying) EmeraldFocus.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable(onClick = { pokeRail(); onSoundscapesClick() }),
                contentAlignment = Alignment.Center
            ) {
                TooltipBox(
                    tooltip = { PlainTooltip { Text(stringResource(R.string.cd_soundscapes)) } },
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    state = rememberTooltipState()
                ) {
                    app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                        icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.HEADPHONES,
                        contentDescription = stringResource(R.string.cd_soundscapes),
                        tint = if (isSoundscapePlaying) EmeraldFocus else TextMuted,
                        size = 17.dp
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = { pokeRail(); onSettingsClick() }),
                contentAlignment = Alignment.Center
            ) {
                TooltipBox(
                    tooltip = { PlainTooltip { Text(stringResource(R.string.cd_settings)) } },
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    state = rememberTooltipState()
                ) {
                    app.omkar.lockedin.nativeui.ui.theme.LockedInIcon(
                        icon = app.omkar.lockedin.nativeui.ui.theme.IconKey.SETTINGS,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = TextMuted,
                        size = 17.dp
                    )
                }
            }
        }
    }
}
