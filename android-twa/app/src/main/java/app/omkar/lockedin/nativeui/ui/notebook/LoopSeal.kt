package app.omkar.lockedin.nativeui.ui.notebook

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ink.computeBlockScreenRect
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.TactileTokens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Chapter Binder Loop Seal widget (v3.5.14 G1).
 *
 * Quiet 44dp circular 4-segment ring in collapsed state (NO pulsing, NO breathing, NO infinite
 * transitions). Segments clockwise from top-right: Note -> Card -> Review -> Mastery.
 * Expands on tap into a compact "From this page" summary popover with an explicit "Review"
 * action wired to the existing RevisionScreen launch callback.
 */
@Composable
internal fun LoopSeal(
    state: LoopSealLogic.LoopSealState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onReviewNow: (RevisionDeck) -> Unit,
    modifier: Modifier = Modifier,
    isTargeted: Boolean = false,
    onTargetReached: (Boolean) -> Unit = {}
) {
    LaunchedEffect(isTargeted) {
        onTargetReached(isTargeted)
    }
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val reducedMotion = LocalReducedMotion.current
    val snappySpring = TactileTokens.motion.snappySpring<Float>()
    val snappyIntSizeSpring = TactileTokens.motion.snappySpring<androidx.compose.ui.unit.IntSize>()

    BackHandler(enabled = expanded) {
        onExpandedChange(false)
        haptics.snap()
    }

    val ringColor = palette.primary
    val emptyRingColor = palette.border.copy(alpha = 0.45f)
    val sealDescription = buildString {
        append("Page loop seal: ")
        if (state.createdCount > 0) append("${state.createdCount} cards, ${state.dueCount} due, ${state.masteredCount} mastered")
        else if (state.hasNote) append("notes recorded, no cards yet")
        else append("empty page")
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) {
                fadeIn(tween(1))
            } else {
                expandVertically(animationSpec = snappyIntSizeSpring, expandFrom = Alignment.Bottom) +
                    fadeIn(animationSpec = snappySpring)
            },
            exit = if (reducedMotion) {
                fadeOut(tween(1))
            } else {
                shrinkVertically(animationSpec = snappyIntSizeSpring, shrinkTowards = Alignment.Bottom) +
                    fadeOut(animationSpec = snappySpring)
            }
        ) {
            Column(
                modifier = Modifier
                    .width(216.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface.copy(alpha = 0.97f))
                    .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "From this page",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                val strokeLabel = if (state.strokeCount == 1) "stroke" else "strokes"
                val blockLabel = if (state.blockCount == 1) "block" else "blocks"
                LoopSealRow(
                    label = "Note",
                    value = "${state.strokeCount} $strokeLabel · ${state.blockCount} $blockLabel",
                    filled = state.hasNote
                )
                LoopSealRow(
                    label = "Cards",
                    value = "${state.createdCount} created",
                    filled = state.hasCard
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LoopSealRow(
                        label = "Review",
                        value = "${state.dueCount} due",
                        filled = state.hasReview,
                        modifier = Modifier.weight(1f)
                    )
                    val deck = state.reviewDeck
                    if (deck != null) {
                        TextButton(
                            onClick = {
                                haptics.snap()
                                onExpandedChange(false)
                                onReviewNow(deck)
                            },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 28.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "Review",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                LoopSealRow(
                    label = "Mastery",
                    value = "${state.masteredCount} mastered · ${state.masteryPercent}%",
                    filled = state.hasMastery
                )
            }
        }

        // Minimum 48x48dp tap target around the 44dp visual ring.
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .semantics { contentDescription = sealDescription }
                .clickable(
                    role = Role.Button,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    haptics.snap()
                    onExpandedChange(!expanded)
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.surface.copy(alpha = 0.90f))
                    .border(0.5.dp, palette.border.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(44.dp)) {
                    val strokePx = 3.5.dp.toPx()
                    val inset = strokePx / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)
                    // ~4dp arc gap converted to degrees on the ring circumference.
                    val radius = (arcSize.width / 2f).coerceAtLeast(1f)
                    val gapPx = 4.dp.toPx()
                    val gapDeg = ((gapPx / radius) * (180f / Math.PI.toFloat())).coerceIn(10f, 22f)
                    val sweep = 90f - gapDeg
                    val halfGap = gapDeg / 2f
                    val segments = listOf(
                        state.hasNote,
                        state.hasCard,
                        state.hasReview,
                        state.hasMastery
                    )
                    segments.forEachIndexed { idx, filled ->
                        val startAngle = -90f + idx * 90f + halfGap
                        drawArc(
                            color = if (filled) ringColor else emptyRingColor,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                val centerLabel = state.centerLabel
                if (centerLabel != null) {
                    Text(
                        text = centerLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LoopSealRow(
    label: String,
    value: String,
    filled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (filled) palette.primary else palette.border.copy(alpha = 0.55f))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
            maxLines = 1
        )
    }
}

/**
 * Renders subtle chain-link source stamps beside blocks or stroke groups that became
 * cards, error tags, clozes, or retros (v3.5.14 G2–G3).
 *
 * Placed inside the page sheet Box so stamps scale and pan identically with ink and blocks.
 */
@Composable
internal fun SourceStampOverlay(
    stamps: List<LoopSealLogic.SourceStampTarget>,
    hasFiredSessionPulse: Boolean,
    onSessionPulseFired: () -> Unit,
    zoomScale: Float = 1f,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f,
    forceHighlightStampId: String? = null,
    modifier: Modifier = Modifier
) {
    if (stamps.isEmpty()) return
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current

    var activeHighlightStampId by remember { mutableStateOf(forceHighlightStampId) }
    var highlightToken by remember { mutableStateOf(0) }
    val highlightAlpha = remember { Animatable(if (forceHighlightStampId != null) 0.30f else 0f) }
    val pulseAlpha = remember { Animatable(0f) }

    // G2.5: Tap-to-highlight source pulse (100ms in, 300ms hold, 500ms out).
    LaunchedEffect(activeHighlightStampId, highlightToken) {
        val target = activeHighlightStampId ?: return@LaunchedEffect
        if (forceHighlightStampId == target) {
            highlightAlpha.snapTo(0.30f)
            return@LaunchedEffect
        }
        highlightAlpha.snapTo(0f)
        if (reducedMotion) {
            highlightAlpha.snapTo(0.30f)
            delay(400L)
            highlightAlpha.snapTo(0f)
        } else {
            highlightAlpha.animateTo(0.30f, tween(durationMillis = 100))
            delay(300L)
            highlightAlpha.animateTo(0f, tween(durationMillis = 500))
        }
        activeHighlightStampId = null
    }

    // G3: Next-open single pulse (500ms fade-in + fade-out) + single settle haptic per session.
    // Key only on anyShouldPulse so updating hasFiredSessionPulse in the parent does not cancel
    // the 500ms animation mid-flight.
    val anyShouldPulse = remember(stamps) { stamps.any { it.shouldPulse } }
    LaunchedEffect(anyShouldPulse) {
        if (!anyShouldPulse || hasFiredSessionPulse) return@LaunchedEffect
        onSessionPulseFired()
        haptics.settle()
        if (reducedMotion) {
            pulseAlpha.snapTo(0f)
        } else {
            pulseAlpha.snapTo(0f)
            pulseAlpha.animateTo(1f, tween(durationMillis = 250))
            pulseAlpha.animateTo(0f, tween(durationMillis = 250))
        }
    }

    val safeZoom = zoomScale.coerceAtLeast(0.1f)
    val gapPx = with(density) { 8.dp.toPx() }
    val topOffsetPx = with(density) { 4.dp.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        stamps.forEach { stamp ->
            val rect = computeBlockScreenRect(
                nx = stamp.normLeft,
                ny = stamp.normTop,
                nw = (stamp.normRight - stamp.normLeft).coerceAtLeast(0.02f),
                nh = (stamp.normBottom - stamp.normTop).coerceAtLeast(0.02f),
                viewportW = containerW,
                viewportH = containerH,
                zoomScale = safeZoom,
                panOffsetX = panOffsetX,
                panOffsetY = panOffsetY
            )
            val rightPx = rect.xPx + rect.widthPx
            val bottomPx = rect.yPx + rect.heightPx
            val showBadge = stamp.cardCount >= 2
            val showDelta = stamp.shouldPulse && stamp.masteryDeltaBadge != null
            val estWidthPx = with(density) {
                (22.dp + (if (showBadge) 14.dp else 0.dp) + (if (showDelta) 24.dp else 0.dp)).toPx()
            }
            val estHeightPx = with(density) { 22.dp.toPx() }

            val anchor = LoopSealLogic.computeStampAnchorPx(
                sourceLeftPx = rect.xPx,
                sourceTopPx = rect.yPx,
                sourceRightPx = rightPx,
                sourceBottomPx = bottomPx,
                containerWidthPx = containerW,
                containerHeightPx = containerH,
                gapPx = gapPx,
                topOffsetPx = topOffsetPx,
                stampWidthPx = estWidthPx,
                stampHeightPx = estHeightPx
            )

            // G2.5: Tap-to-highlight rounded accent rect over the linked source bounds.
            if (activeHighlightStampId == stamp.id) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(rect.xPx.roundToInt(), rect.yPx.roundToInt()) }
                        .size(
                            width = with(density) { rect.widthPx.coerceAtLeast(24f).toDp() },
                            height = with(density) { rect.heightPx.coerceAtLeast(24f).toDp() }
                        )
                        .graphicsLayer { alpha = highlightAlpha.value }
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.primary)
                        .zIndex(5f)
                )
            }

            // Stamp pill beside the source right edge (8dp gap, +4dp top offset).
            Row(
                modifier = Modifier
                    .offset { IntOffset(anchor.x.roundToInt(), anchor.y.roundToInt()) }
                    .zIndex(6f)
                    .graphicsLayer {
                        if (stamp.shouldPulse && pulseAlpha.value > 0f) {
                            val boost = 1f + pulseAlpha.value * 0.14f
                            scaleX = boost
                            scaleY = boost
                        }
                    }
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        palette.surface.copy(alpha = 0.78f)
                    )
                    .then(
                        if (stamp.shouldPulse && pulseAlpha.value > 0f) {
                            Modifier.border(
                                1.dp,
                                palette.primary.copy(alpha = 0.75f * pulseAlpha.value),
                                RoundedCornerShape(6.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        role = Role.Button,
                        interactionSource = remember(stamp.id) { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptics.settle()
                        activeHighlightStampId = stamp.id
                        highlightToken++
                    }
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ChainLinkGlyph(
                    color = palette.primary.copy(alpha = 0.70f),
                    contentDescription = if (showBadge) "Linked source (${stamp.cardCount} cards)" else "Linked source",
                    modifier = Modifier.size(16.dp)
                )
                if (showBadge) {
                    Text(
                        text = stamp.cardCount.toString(),
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary,
                        maxLines = 1
                    )
                }
                if (showDelta) {
                    Text(
                        text = stamp.masteryDeltaBadge.orEmpty(),
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary.copy(alpha = 0.85f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Crisp 16dp interlocking double-ring chain-link glyph drawn directly on Canvas so no
 * material-icons-extended dependency is added to the APK.
 */
@Composable
private fun ChainLinkGlyph(
    color: Color,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.semantics { this.contentDescription = contentDescription }
    ) {
        val strokePx = 1.6.dp.toPx()
        val ringW = size.width * 0.56f
        val ringH = size.height * 0.34f
        val corner = CornerRadius(ringH / 2f, ringH / 2f)
        val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round)
        val cx = size.width / 2f
        val cy = size.height / 2f

        rotate(degrees = -45f, pivot = Offset(cx, cy)) {
            // Left interlocking link
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - ringW * 0.88f, cy - ringH / 2f),
                size = Size(ringW, ringH),
                cornerRadius = corner,
                style = strokeStyle
            )
            // Right interlocking link
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - ringW * 0.12f, cy - ringH / 2f),
                size = Size(ringW, ringH),
                cornerRadius = corner,
                style = strokeStyle
            )
        }
    }
}
