package app.omkar.lockedin.nativeui.ui.rooms

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.R
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

internal enum class PillCorner {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
}

internal object ImmersivePenPillLogic {
    val thicknessPresets: List<Float> = listOf(3f, 6f, 10f)

    fun nearestThicknessPreset(
        thickness: Float,
        presets: List<Float> = thicknessPresets
    ): Float {
        if (presets.isEmpty()) return thickness
        return presets.minByOrNull { abs(it - thickness) } ?: presets.first()
    }

    fun quickColorSwatches(paletteColors: List<Long>, selectedColorArgb: Long): List<Long> {
        val base = paletteColors.distinct()
        if (base.isEmpty()) return listOf(selectedColorArgb)
        val firstThree = base.take(3)
        return if (selectedColorArgb in firstThree || firstThree.size < 3) {
            firstThree
        } else {
            listOf(firstThree[0], firstThree[1], selectedColorArgb)
        }
    }

    fun nearestCorner(
        bubbleCenterX: Float,
        bubbleCenterY: Float,
        containerWidth: Float,
        containerHeight: Float
    ): PillCorner {
        val isRight = bubbleCenterX >= containerWidth * 0.5f
        val isBottom = bubbleCenterY >= containerHeight * 0.5f
        return when {
            !isRight && !isBottom -> PillCorner.TOP_LEFT
            isRight && !isBottom -> PillCorner.TOP_RIGHT
            !isRight && isBottom -> PillCorner.BOTTOM_LEFT
            else -> PillCorner.BOTTOM_RIGHT
        }
    }

    fun cornerPosition(
        corner: PillCorner,
        containerWidth: Float,
        containerHeight: Float,
        bubbleWidth: Float,
        bubbleHeight: Float,
        marginPx: Float
    ): Pair<Float, Float> {
        val maxX = (containerWidth - bubbleWidth - marginPx).coerceAtLeast(marginPx)
        val maxY = (containerHeight - bubbleHeight - marginPx).coerceAtLeast(marginPx)
        return when (corner) {
            PillCorner.TOP_LEFT -> marginPx to marginPx
            PillCorner.TOP_RIGHT -> maxX to marginPx
            PillCorner.BOTTOM_LEFT -> marginPx to maxY
            PillCorner.BOTTOM_RIGHT -> maxX to maxY
        }
    }
}

@Composable
internal fun ImmersiveFloatingPenPill(
    activeTool: WhiteboardTool,
    penStyle: PenStyle = PenStyle.FOUNTAIN,
    selectedColorArgb: Long,
    strokeThickness: Float = 4f,
    canUndo: Boolean,
    canRedo: Boolean,
    paletteColors: List<Long>,
    gridMode: WhiteboardGridMode,
    gridSnapEnabled: Boolean = false,
    zoomWindowEnabled: Boolean = false,
    showMinimap: Boolean,
    rulerEnabled: Boolean,
    isCanvasDrawing: Boolean,
    onSelectTool: (WhiteboardTool) -> Unit,
    onCyclePenStyle: () -> Unit = {},
    onSelectColor: (Long) -> Unit,
    onSelectThickness: (Float) -> Unit = {},
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCycleGrid: () -> Unit,
    onSelectGridMode: (WhiteboardGridMode) -> Unit = {},
    onToggleGridSnap: () -> Unit = {},
    onToggleZoomWindow: () -> Unit = {},
    onToggleMinimap: () -> Unit,
    onToggleRuler: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop

    var isCollapsed by rememberSaveable { mutableStateOf(false) }
    var dockedCorner by rememberSaveable { mutableStateOf(PillCorner.BOTTOM_LEFT) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    // Brief pauses while a pen stroke is in progress should not flicker the dock.
    LaunchedEffect(isCanvasDrawing) {
        if (isCanvasDrawing && !isCollapsed) {
            kotlinx.coroutines.delay(250L)
            if (isCanvasDrawing) {
                isCollapsed = true
                moreMenuExpanded = false
            }
        }
    }

    val quickColors = remember(paletteColors, selectedColorArgb) {
        ImmersivePenPillLogic.quickColorSwatches(paletteColors, selectedColorArgb)
    }
    val activeThicknessPreset = remember(strokeThickness) {
        ImmersivePenPillLogic.nearestThicknessPreset(strokeThickness)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val showTabletOnlyTools = maxWidth >= 720.dp
        val isCompactPhone = maxWidth < 460.dp
        var colorThicknessMenuExpanded by remember { mutableStateOf(false) }
        val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val marginPx = with(density) { 10.dp.toPx() }
        var bubbleSize by remember { mutableStateOf(IntSize(136, 108)) }
        var isDragging by remember { mutableStateOf(false) }

        val (targetX, targetY) = ImmersivePenPillLogic.cornerPosition(
            corner = dockedCorner,
            containerWidth = containerWidthPx,
            containerHeight = containerHeightPx,
            bubbleWidth = bubbleSize.width.toFloat().coerceAtLeast(1f),
            bubbleHeight = bubbleSize.height.toFloat().coerceAtLeast(1f),
            marginPx = marginPx
        )

        var dragX by remember { mutableFloatStateOf(targetX) }
        var dragY by remember { mutableFloatStateOf(targetY) }

        val animX by animateFloatAsState(
            targetValue = if (isDragging) dragX else targetX,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
            label = "pill_bubble_x"
        )
        val animY by animateFloatAsState(
            targetValue = if (isDragging) dragY else targetY,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
            label = "pill_bubble_y"
        )

        AnimatedContent(
            targetState = isCollapsed,
            transitionSpec = {
                (fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                    scaleIn(initialScale = 0.86f, animationSpec = spring(dampingRatio = 0.78f)))
                    .togetherWith(
                        fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                            scaleOut(targetScale = 0.88f)
                    )
            },
            label = "immersive_pill_collapse",
            modifier = Modifier.fillMaxSize()
        ) { collapsedState ->
            if (collapsedState) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val renderX = if (isDragging) dragX else animX
                    val renderY = if (isDragging) dragY else animY
                    val isTopCorner = dockedCorner == PillCorner.TOP_LEFT || dockedCorner == PillCorner.TOP_RIGHT

                    Row(
                        modifier = Modifier
                            .offset { IntOffset(renderX.roundToInt(), renderY.roundToInt()) }
                            .onSizeChanged { bubbleSize = it }
                            .shadow(10.dp, RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .background(LockedInColors.TranslucentBlue9008)
                            .border(
                                1.dp,
                                palette.border.copy(alpha = 0.85f),
                                RoundedCornerShape(50)
                            )
                            .pointerInput(containerWidthPx, containerHeightPx, bubbleSize) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val startX = if (isDragging) dragX else targetX
                                    val startY = if (isDragging) dragY else targetY
                                    dragX = startX
                                    dragY = startY
                                    var totalMove = 0f
                                    var draggingNow = false
                                    var completed = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val active = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!active.pressed) {
                                            completed = !active.isConsumed
                                            break
                                        }
                                        val delta = active.position - active.previousPosition
                                        val distFromStart = hypot(
                                            (active.position.x - down.position.x).toDouble(),
                                            (active.position.y - down.position.y).toDouble()
                                        ).toFloat()
                                        totalMove = maxOf(totalMove, distFromStart)
                                        if (!draggingNow && totalMove > touchSlop) {
                                            draggingNow = true
                                            isDragging = true
                                        }
                                        if (draggingNow) {
                                            active.consume()
                                            val maxBubbleX = (containerWidthPx - bubbleSize.width - marginPx).coerceAtLeast(marginPx)
                                            val maxBubbleY = (containerHeightPx - bubbleSize.height - marginPx).coerceAtLeast(marginPx)
                                            dragX = (dragX + delta.x).coerceIn(marginPx, maxBubbleX)
                                            dragY = (dragY + delta.y).coerceIn(marginPx, maxBubbleY)
                                        }
                                    }
                                    if (!completed) {
                                        isDragging = false
                                        dragX = targetX
                                        dragY = targetY
                                        return@awaitEachGesture
                                    }
                                    if (draggingNow) {
                                        dockedCorner = ImmersivePenPillLogic.nearestCorner(
                                            bubbleCenterX = dragX + bubbleSize.width * 0.5f,
                                            bubbleCenterY = dragY + bubbleSize.height * 0.5f,
                                            containerWidth = containerWidthPx,
                                            containerHeight = containerHeightPx
                                        )
                                        isDragging = false
                                    } else {
                                        isCollapsed = false
                                    }
                                }
                            }
                            .padding(start = Dimens.space1, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val dotColor = when (activeTool) {
                            WhiteboardTool.ERASER -> CrimsonAlert
                            WhiteboardTool.LASSO -> palette.primaryBright
                            else -> Color(selectedColorArgb)
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (activeTool == WhiteboardTool.HIGHLIGHTER) dotColor.copy(alpha = 0.62f)
                                    else dotColor
                                )
                                .border(1.6.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            when (activeTool) {
                                WhiteboardTool.ERASER -> Icon(
                                    imageVector = Icons.Rounded.AutoFixOff,
                                    contentDescription = "Eraser active",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                WhiteboardTool.LASSO -> Icon(
                                    imageVector = Icons.Rounded.Gesture,
                                    contentDescription = "Lasso active",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                else -> {
                                    val coreSize = when (activeThicknessPreset) {
                                        3f -> 5.dp
                                        6f -> 7.dp
                                        else -> 10.dp
                                    }
                                    val coreColor = if (dotColor.luminance() > 0.65f) LockedInColors.Slate9002 else Color.White.copy(alpha = 0.85f)
                                    Box(
                                        modifier = Modifier
                                            .size(coreSize)
                                            .clip(CircleShape)
                                            .background(coreColor)
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = if (isTopCorner) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = "Expand pen dock",
                            tint = palette.textPrimary.copy(alpha = 0.82f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = Dimens.space2, vertical = 10.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(14.dp, RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .background(LockedInColors.TranslucentBlue90012)
                            .border(1.dp, palette.border.copy(alpha = 0.9f), RoundedCornerShape(50))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space1)
                    ) {
                        // Collapse to edge bubble
                        IconButton(
                            onClick = {
                                moreMenuExpanded = false
                                isCollapsed = true
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "Minimize pen dock",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Primary single-row Noteshelf tools: Pen (tap again to cycle Fountain/Ballpoint/Brush), Highlighter, Eraser, Lasso
                        val penHighlightTint = if (selectedColorArgb != 0L && Color(selectedColorArgb).luminance() > 0.22f) {
                            Color(selectedColorArgb)
                        } else {
                            palette.primaryBright
                        }
                        NoteshelfDockToolButton(
                            icon = Icons.Rounded.Edit,
                            contentDescription = "Pen (${penStyle.label})",
                            active = activeTool == WhiteboardTool.PEN,
                            activeTint = penHighlightTint,
                            onClick = {
                                if (activeTool == WhiteboardTool.PEN) {
                                    onCyclePenStyle()
                                } else {
                                    onSelectTool(WhiteboardTool.PEN)
                                }
                            }
                        )
                        NoteshelfDockToolButton(
                            icon = Icons.Rounded.BorderColor,
                            contentDescription = "Highlighter",
                            active = activeTool == WhiteboardTool.HIGHLIGHTER,
                            activeTint = penHighlightTint,
                            onClick = { onSelectTool(WhiteboardTool.HIGHLIGHTER) }
                        )
                        NoteshelfDockToolButton(
                            icon = Icons.Rounded.AutoFixOff,
                            contentDescription = "Eraser",
                            active = activeTool == WhiteboardTool.ERASER,
                            activeTint = CrimsonAlert,
                            onClick = { onSelectTool(WhiteboardTool.ERASER) }
                        )
                        NoteshelfDockToolButton(
                            icon = Icons.Rounded.Gesture,
                            contentDescription = "Lasso",
                            active = activeTool == WhiteboardTool.LASSO,
                            activeTint = palette.primaryBright,
                            onClick = { onSelectTool(WhiteboardTool.LASSO) }
                        )

                        DockVerticalDivider(palette.border.copy(alpha = 0.65f))

                        if (isCompactPhone) {
                            // Compact phone (360-412dp): single contextual Color + Thickness chip so Undo/Redo/More stay visible
                            Box {
                                val selectedDotSize = when (activeThicknessPreset) {
                                    3f -> 8.dp
                                    6f -> 11.dp
                                    else -> 14.dp
                                }
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                                        .clip(CircleShape)
                                        .background(if (colorThicknessMenuExpanded) palette.primaryDim else SlateElevated)
                                        .border(1.5.dp, Color(selectedColorArgb).copy(alpha = 0.85f), CircleShape)
                                        .hapticClickable { colorThicknessMenuExpanded = !colorThicknessMenuExpanded },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(selectedDotSize)
                                            .clip(CircleShape)
                                            .background(Color(selectedColorArgb))
                                    )
                                }
                                DropdownMenu(
                                    expanded = colorThicknessMenuExpanded,
                                    onDismissRequest = { colorThicknessMenuExpanded = false },
                                    containerColor = palette.surface,
                                    properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = Dimens.space3, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                                    ) {
                                        Text(stringResource(R.string.pen_ink_color), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                                            quickColors.forEach { argb ->
                                                val sel = selectedColorArgb == argb
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(argb))
                                                        .border(if (sel) 2.2.dp else 1.dp, if (sel) palette.primaryBright else Color.White.copy(alpha = 0.45f), CircleShape)
                                                        .hapticClickable {
                                                            onSelectColor(argb)
                                                            colorThicknessMenuExpanded = false
                                                        }
                                                )
                                            }
                                        }
                                        Text(stringResource(R.string.pen_stroke_width), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalAlignment = Alignment.CenterVertically) {
                                            ImmersivePenPillLogic.thicknessPresets.forEachIndexed { idx, preset ->
                                                val sel = activeThicknessPreset == preset
                                                val lbl = when (idx) { 0 -> "Fine"; 1 -> "Med"; else -> "Bold" }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                                        .background(if (sel) palette.primaryDim else SlateElevated)
                                                        .hapticClickable {
                                                            onSelectThickness(preset)
                                                            colorThicknessMenuExpanded = false
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                                ) {
                                                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (sel) palette.primaryBright else palette.textPrimary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // 3 Favorite Color Swatches (v3.5.5 G3: 20dp swatch dot inside 32dp target — no giant 48dp circles)
                            quickColors.forEach { argb ->
                                val selected = selectedColorArgb == argb &&
                                    activeTool != WhiteboardTool.ERASER &&
                                    activeTool != WhiteboardTool.LASSO
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) palette.primaryDim.copy(alpha = 0.65f) else Color.Transparent)
                                        .hapticClickable { onSelectColor(argb) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(
                                                width = if (selected) 2.2.dp else 1.dp,
                                                color = if (selected) palette.primaryBright else Color.White.copy(alpha = 0.5f),
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }

                            DockVerticalDivider(palette.border.copy(alpha = 0.65f))

                            // 3 Stroke Thickness Dots (Fine 3px, Medium 6px, Bold 10px)
                            ImmersivePenPillLogic.thicknessPresets.forEachIndexed { idx, preset ->
                                val selected = activeThicknessPreset == preset
                                val dotDiameter = when (idx) {
                                    0 -> 5.dp
                                    1 -> 8.dp
                                    else -> 11.dp
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) palette.primaryDim.copy(alpha = 0.85f) else Color.Transparent)
                                        .border(
                                            width = if (selected) 1.2.dp else 0.dp,
                                            color = if (selected) palette.primaryBright else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .hapticClickable { onSelectThickness(preset) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(dotDiameter)
                                            .clip(CircleShape)
                                            .background(if (selected) penHighlightTint else palette.textSecondary)
                                    )
                                }
                            }
                        }

                        DockVerticalDivider(palette.border.copy(alpha = 0.65f))

                        // Undo & Redo
                        IconButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) palette.textPrimary else TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) palette.textPrimary else TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // ••• Secondary Tools Popover (Zoom Box, Ruler, Paper Template, Grid Snap, Minimap)
                        Box {
                            val showZoomBoxTool = showTabletOnlyTools
                            val anySecondaryActive = (showZoomBoxTool && zoomWindowEnabled) ||
                                rulerEnabled ||
                                gridSnapEnabled ||
                                showMinimap ||
                                gridMode != WhiteboardGridMode.NONE
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (moreMenuExpanded || anySecondaryActive) palette.primaryDim else SlateElevated)
                                    .border(
                                        1.dp,
                                        if (moreMenuExpanded || anySecondaryActive) palette.primaryBright.copy(alpha = 0.7f) else palette.border,
                                        CircleShape
                                    )
                                    .hapticClickable { moreMenuExpanded = !moreMenuExpanded },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreHoriz,
                                    contentDescription = "More tools",
                                    tint = if (moreMenuExpanded || anySecondaryActive) palette.primaryBright else palette.textPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = moreMenuExpanded,
                                onDismissRequest = { moreMenuExpanded = false },
                                containerColor = palette.surface,
                                properties = PopupProperties(
                                    focusable = true,
                                    dismissOnBackPress = true,
                                    dismissOnClickOutside = true
                                )
                            ) {
                                if (showZoomBoxTool) DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.ZoomIn,
                                            contentDescription = null, // decorative
                                            tint = if (zoomWindowEnabled) palette.secondary else palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    text = {
                                        SecondaryToggleMenuRow(
                                            label = "Zoom Box",
                                            status = if (zoomWindowEnabled) "ON" else "OFF",
                                            active = zoomWindowEnabled
                                        )
                                    },
                                    onClick = {
                                        onToggleZoomWindow()
                                        moreMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Straighten,
                                            contentDescription = null, // decorative
                                            tint = if (rulerEnabled) palette.primaryBright else palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    text = {
                                        SecondaryToggleMenuRow(
                                            label = "Straightedge Ruler",
                                            status = if (rulerEnabled) "ON" else "OFF",
                                            active = rulerEnabled
                                        )
                                    },
                                    onClick = {
                                        onToggleRuler()
                                        moreMenuExpanded = false
                                    }
                                )
                                HorizontalDivider(color = palette.border.copy(alpha = 0.45f))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Dimens.space3, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Shapes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        listOf(
                                            WhiteboardTool.LINE to "Line",
                                            WhiteboardTool.ARROW to "Arrow",
                                            WhiteboardTool.RECTANGLE to "Rect",
                                            WhiteboardTool.CIRCLE to "Circle",
                                            WhiteboardTool.TRIANGLE to "Tri",
                                            WhiteboardTool.ELLIPSE to "Oval"
                                        ).forEach { (shapeTool, lbl) ->
                                            val sel = activeTool == shapeTool
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                                    .background(if (sel) palette.primaryDim else SlateElevated)
                                                    .hapticClickable {
                                                        onSelectTool(shapeTool)
                                                        moreMenuExpanded = false
                                                    }
                                                    .padding(horizontal = 7.dp, vertical = Dimens.space1)
                                            ) {
                                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (sel) palette.primaryBright else palette.textPrimary)
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = palette.border.copy(alpha = 0.45f))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Dimens.space3, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GridOn,
                                            contentDescription = null, // decorative
                                            tint = if (gridMode != WhiteboardGridMode.NONE) palette.primaryBright else palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Paper Template",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val templateOptions = listOf(
                                            WhiteboardGridMode.RULED to "Ruled",
                                            WhiteboardGridMode.SQUARE to "Grid",
                                            WhiteboardGridMode.DOTS to "Dotted",
                                            WhiteboardGridMode.NONE to "Blank"
                                        )
                                        templateOptions.forEach { (mode, label) ->
                                            val active = gridMode == mode
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                                    .background(if (active) palette.primaryDim else SlateElevated)
                                                    .border(
                                                        1.dp,
                                                        if (active) palette.primaryBright else palette.border.copy(alpha = 0.6f),
                                                        RoundedCornerShape(Dimens.radiusXs)
                                                    )
                                                    .hapticClickable {
                                                        if (mode != gridMode) {
                                                            onSelectGridMode(mode)
                                                        } else {
                                                            onCycleGrid()
                                                        }
                                                    }
                                                    .padding(horizontal = Dimens.space2, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = LockedInTypography.labelSmall,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (active) palette.primaryBright else palette.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = palette.border.copy(alpha = 0.45f))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Dimens.space3, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Shapes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        listOf(
                                            WhiteboardTool.LINE to "Line",
                                            WhiteboardTool.ARROW to "Arrow",
                                            WhiteboardTool.RECTANGLE to "Rect",
                                            WhiteboardTool.CIRCLE to "Circle",
                                            WhiteboardTool.TRIANGLE to "Tri",
                                            WhiteboardTool.ELLIPSE to "Oval"
                                        ).forEach { (shapeTool, lbl) ->
                                            val sel = activeTool == shapeTool
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                                    .background(if (sel) palette.primaryDim else SlateElevated)
                                                    .hapticClickable {
                                                        onSelectTool(shapeTool)
                                                        moreMenuExpanded = false
                                                    }
                                                    .padding(horizontal = 7.dp, vertical = Dimens.space1)
                                            ) {
                                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (sel) palette.primaryBright else palette.textPrimary)
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = palette.border.copy(alpha = 0.45f))
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoFixHigh,
                                            contentDescription = null, // decorative
                                            tint = if (gridSnapEnabled) EmeraldFocus else palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    text = {
                                        SecondaryToggleMenuRow(
                                            label = "Grid Snap",
                                            status = if (gridSnapEnabled) "ON" else "OFF",
                                            active = gridSnapEnabled
                                        )
                                    },
                                    onClick = {
                                        onToggleGridSnap()
                                        moreMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Map,
                                            contentDescription = null, // decorative
                                            tint = if (showMinimap) EmeraldFocus else palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    text = {
                                        SecondaryToggleMenuRow(
                                            label = "Minimap",
                                            status = if (showMinimap) "ON" else "OFF",
                                            active = showMinimap
                                        )
                                    },
                                    onClick = {
                                        onToggleMinimap()
                                        moreMenuExpanded = false
                                    }
                                )
                            }
                        }

                        // Exit Fullscreen
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(50))
                                .background(CrimsonAlert.copy(alpha = 0.22f))
                                .border(1.dp, CrimsonAlert.copy(alpha = 0.65f), RoundedCornerShape(50))
                                .clickable(onClick = onExitFullscreen)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FullscreenExit,
                                contentDescription = "Exit Fullscreen",
                                tint = CrimsonAlert,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteshelfDockToolButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    activeTint: Color,
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (active) activeTint.copy(alpha = 0.20f) else SlateElevated.copy(alpha = 0.72f))
            .border(
                width = if (active) 1.4.dp else 1.dp,
                color = if (active) activeTint else palette.border.copy(alpha = 0.55f),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) activeTint else palette.textPrimary,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun DockVerticalDivider(color: Color) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(16.dp)
            .background(color)
    )
}

@Composable
private fun SecondaryToggleMenuRow(
    label: String,
    status: String,
    active: Boolean
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (active) palette.primaryDim else SlateElevated)
                .border(1.dp, if (active) palette.primaryBright else palette.border, RoundedCornerShape(50))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = status,
                style = LockedInTypography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (active) palette.primaryBright else palette.textSecondary,
                maxLines = 1
            )
        }
    }
}

internal fun DrawScope.drawCanvasRulerOverlay(
    ruler: WhiteboardModel.CanvasRulerState,
    textMeasurer: TextMeasurer,
    primaryBright: Color,
    isLightPaper: Boolean
) {
    if (!ruler.enabled || size.width <= 1f || size.height <= 1f) return
    val cx = ruler.centerX * size.width
    val cy = ruler.centerY * size.height
    val halfLen = WhiteboardModel.rulerHalfLengthPx(size.width, size.height, ruler.halfLengthFrac)
    val halfThick = ruler.halfThicknessPx.coerceAtLeast(18f)
    val mod45 = abs(ruler.angleDeg % 45f)
    val isCardinalSnapped = mod45 < 0.05f || abs(mod45 - 45f) < 0.05f
    val borderColor = if (isCardinalSnapped) primaryBright else LockedInColors.TextSecondary
    val bodyFill = if (isLightPaper) LockedInColors.Slate800 else LockedInColors.Slate900
    val tickColor = LockedInColors.Slate200

    rotate(degrees = ruler.angleDeg, pivot = Offset(cx, cy)) {
        val left = cx - halfLen
        val top = cy - halfThick
        val rulerW = halfLen * 2f
        val rulerH = halfThick * 2f
        val cr = CornerRadius(10.dp.toPx(), 10.dp.toPx())

        drawRoundRect(
            color = LockedInColors.TranslucentSlate9002,
            topLeft = Offset(left + 2f, top + 5f),
            size = Size(rulerW, rulerH),
            cornerRadius = cr
        )
        drawRoundRect(
            color = bodyFill,
            topLeft = Offset(left, top),
            size = Size(rulerW, rulerH),
            cornerRadius = cr
        )
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(left, top),
            size = Size(rulerW, rulerH),
            cornerRadius = cr,
            style = Stroke(width = 1.6.dp.toPx())
        )

        val minorStep = 6.dp.toPx().coerceAtLeast(10f)
        var x = left + 14.dp.toPx()
        var idx = 0
        val endX = left + rulerW - 14.dp.toPx()
        while (x <= endX) {
            val tickLen = when {
                idx % 4 == 0 -> 13.dp.toPx()
                idx % 2 == 0 -> 9.dp.toPx()
                else -> 5.dp.toPx()
            }
            val tickAlpha = if (idx % 4 == 0) 0.92f else 0.55f
            val strokeW = if (idx % 4 == 0) 1.5.dp.toPx() else 1.dp.toPx()
            drawLine(
                color = tickColor.copy(alpha = tickAlpha),
                start = Offset(x, top + 2f),
                end = Offset(x, top + 2f + tickLen),
                strokeWidth = strokeW
            )
            drawLine(
                color = tickColor.copy(alpha = tickAlpha),
                start = Offset(x, top + rulerH - 2f),
                end = Offset(x, top + rulerH - 2f - tickLen),
                strokeWidth = strokeW
            )
            x += minorStep
            idx++
        }

        val angleText = if (isCardinalSnapped) {
            "${ruler.angleDeg.roundToInt()}°"
        } else {
            String.format(Locale.US, "%.1f°", ruler.angleDeg)
        }
        val badgeLayout = textMeasurer.measure(
            text = angleText,
            style = LockedInTypography.labelSmall.copy(fontWeight = FontWeight.Bold)
        )
        val padH = 8.dp.toPx()
        val padV = 3.dp.toPx()
        val bw = badgeLayout.size.width + padH * 2f
        val bh = badgeLayout.size.height + padV * 2f
        drawRoundRect(
            color = LockedInColors.TranslucentBlue9009,
            topLeft = Offset(cx - bw * 0.5f, cy - bh * 0.5f),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(bh * 0.5f, bh * 0.5f)
        )
        drawRoundRect(
            color = borderColor.copy(alpha = 0.85f),
            topLeft = Offset(cx - bw * 0.5f, cy - bh * 0.5f),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(bh * 0.5f, bh * 0.5f),
            style = Stroke(width = 1.dp.toPx())
        )
        drawText(
            textLayoutResult = badgeLayout,
            color = if (isCardinalSnapped) primaryBright else LockedInColors.TextPrimary,
            topLeft = Offset(cx - badgeLayout.size.width * 0.5f, cy - badgeLayout.size.height * 0.5f)
        )

        val knobT = (halfLen - halfThick * 0.85f).coerceAtLeast(0f)
        val knobCenter = Offset(cx + knobT, cy)
        val knobR = (halfThick * 0.42f).coerceIn(10.dp.toPx(), 18.dp.toPx())
        drawCircle(
            color = primaryBright.copy(alpha = 0.22f),
            radius = knobR * 1.15f,
            center = knobCenter
        )
        drawCircle(
            color = LockedInColors.TranslucentBlue90019,
            radius = knobR,
            center = knobCenter
        )
        drawCircle(
            color = primaryBright,
            radius = knobR,
            center = knobCenter,
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawArc(
            color = LockedInColors.TextPrimary,
            startAngle = -55f,
            sweepAngle = 230f,
            useCenter = false,
            topLeft = Offset(knobCenter.x - knobR * 0.52f, knobCenter.y - knobR * 0.52f),
            size = Size(knobR * 1.04f, knobR * 1.04f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
