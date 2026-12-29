package app.omkar.lockedin.nativeui.ui.notebook

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * Batch 5 Aura partial (v3.5.27) — presentation-only visual state for linked study blocks.
 * Never mutates card review scheduler state or InkRenderer internals.
 */
enum class BlockAuraState {
    NONE,
    LINKED,
    DUE,
    MASTERED
}

object BlockAuraLogic {
    val MASTERED_GOLD = Color(0xFFFFD700)
    const val LINKED_ALPHA = 0.4f
    const val DUE_PULSE_MIN_ALPHA = 0.4f
    const val DUE_PULSE_MAX_ALPHA = 1.0f
    const val DUE_PULSE_CYCLE_MS = 2_000

    fun resolveState(
        hasSourceCardId: Boolean,
        isDue: Boolean,
        isMastered: Boolean
    ): BlockAuraState = when {
        !hasSourceCardId -> BlockAuraState.NONE
        isMastered -> BlockAuraState.MASTERED
        isDue -> BlockAuraState.DUE
        else -> BlockAuraState.LINKED
    }

    /**
     * Patch 5e (v3.5.29): Maps each block on the current page to its [BlockAuraState]
     * from the page's linked [FlashcardItem] list.
     * - No linked card (or deleted/orphaned) -> NONE
     * - Any linked card mastered (`reps >= LoopSealLogic.MASTERY_MIN_REPS`) -> MASTERED
     * - Else any linked card due (`dueAtMs <= nowMs`) -> DUE
     * - Else -> LINKED
     */
    fun computeBlockAuraStates(
        blocks: List<app.omkar.lockedin.nativeui.ink.ExtraBlock>,
        matchedCards: List<app.omkar.lockedin.nativeui.data.FlashcardItem>,
        nowMs: Long
    ): Map<String, BlockAuraState> {
        if (blocks.isEmpty() || matchedCards.isEmpty()) return emptyMap()
        val cardsByBlockId = matchedCards
            .filter { !it.sourceBlockId.isNullOrBlank() }
            .groupBy { it.sourceBlockId!!.trim() }
        if (cardsByBlockId.isEmpty()) return emptyMap()
        val out = linkedMapOf<String, BlockAuraState>()
        for (block in blocks) {
            val linked = cardsByBlockId[block.id].orEmpty()
            if (linked.isEmpty()) continue
            val isMastered = linked.any { it.reps >= LoopSealLogic.MASTERY_MIN_REPS }
            val isDue = linked.any { it.dueAtMs <= nowMs }
            out[block.id] = resolveState(
                hasSourceCardId = true,
                isDue = isDue,
                isMastered = isMastered
            )
        }
        return out
    }
}

/**
 * Patch 5e (v3.5.29): Flashcard lift arc math + presentation-only Compose overlay
 * targeting [LoopSeal] when a flashcard is created from a lasso/cloze block.
 */
data class FlashcardLiftSample(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float,
    val shadowElevationDp: Float,
    val alpha: Float
)

object FlashcardLiftLogic {
    const val LIFT_STIFFNESS = 500f
    const val LIFT_DAMPING = 0.6f
    const val TARGET_SCALE = 0.8f
    const val PEAK_SHADOW_DP = 24f
    const val DEFAULT_START_X_FRACTION = 0.30f
    const val DEFAULT_START_Y_FRACTION = 0.45f
    const val TARGET_X_FRACTION = 0.88f
    const val TARGET_Y_FRACTION = 0.90f

    /**
     * Patch 5f (v3.5.30): Triggers lift animation strictly when card count increases
     * after a user-initiated refresh (not on initial page load, review, or delete).
     */
    fun shouldTriggerLift(
        previousCreatedCount: Int?,
        currentCreatedCount: Int,
        refreshTick: Int
    ): Boolean {
        if (refreshTick <= 0 || previousCreatedCount == null) return false
        return currentCreatedCount > previousCreatedCount
    }

    /**
     * Patch 5f (v3.5.30): Resolves normalized center origin `(xFraction, yFraction)`
     * for a tapped/cloze [ExtraBlock], falling back to the default origin when null.
     */
    fun resolveBlockOrigin(
        block: app.omkar.lockedin.nativeui.ink.ExtraBlock?
    ): Pair<Float, Float> {
        if (block == null) return DEFAULT_START_X_FRACTION to DEFAULT_START_Y_FRACTION
        val cx = (block.x + block.width / 2f).coerceIn(0f, 1f)
        val cy = (block.y + block.height / 2f).coerceIn(0f, 1f)
        return cx to cy
    }

    fun sampleArc(
        progress: Float,
        startXFraction: Float = DEFAULT_START_X_FRACTION,
        startYFraction: Float = DEFAULT_START_Y_FRACTION
    ): FlashcardLiftSample {
        val t = progress.coerceIn(0f, 1f)
        val sx = startXFraction.coerceIn(0f, 1f)
        val sy = startYFraction.coerceIn(0f, 1f)
        // Curved arc from block origin (sx, sy) to LoopSeal bottom-right (0.88, 0.90).
        val arcLift = -0.14f * (4f * t * (1f - t))
        return FlashcardLiftSample(
            xFraction = sx + (TARGET_X_FRACTION - sx) * t,
            yFraction = sy + (TARGET_Y_FRACTION - sy) * t + arcLift,
            scale = 1.0f + (TARGET_SCALE - 1.0f) * t,
            shadowElevationDp = PEAK_SHADOW_DP * (4f * t * (1f - t)).coerceAtLeast(0.25f),
            alpha = if (t < 0.9f) 1f else ((1f - t) / 0.1f).coerceIn(0f, 1f)
        )
    }
}

@Composable
internal fun FlashcardLiftOverlay(
    visible: Boolean,
    label: String = "Card added",
    startXFraction: Float = FlashcardLiftLogic.DEFAULT_START_X_FRACTION,
    startYFraction: Float = FlashcardLiftLogic.DEFAULT_START_Y_FRACTION,
    onTargetApproach: () -> Unit = {},
    onArrived: () -> Unit = {},
    @VisibleForTesting progressOverride: Float? = null,
    modifier: Modifier = Modifier
) {
    if (!visible && progressOverride == null) return
    val palette = LocalLockedInPalette.current
    val reducedMotion = app.omkar.lockedin.nativeui.motion.LocalReducedMotion.current
    val progressAnim = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }

    androidx.compose.runtime.LaunchedEffect(visible, progressOverride, reducedMotion) {
        if (progressOverride != null) return@LaunchedEffect
        if (!visible) return@LaunchedEffect
        if (reducedMotion) {
            onTargetApproach()
            onArrived()
            return@LaunchedEffect
        }
        progressAnim.snapTo(0f)
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = FlashcardLiftLogic.LIFT_DAMPING,
                stiffness = FlashcardLiftLogic.LIFT_STIFFNESS
            )
        )
        onTargetApproach()
        onArrived()
    }

    val p = progressOverride ?: progressAnim.value
    val sample = FlashcardLiftLogic.sampleArc(
        progress = p,
        startXFraction = startXFraction,
        startYFraction = startYFraction
    )
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = modifier) {
        val pxW = constraints.maxWidth.toFloat()
        val pxH = constraints.maxHeight.toFloat()
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.surface,
            shadowElevation = sample.shadowElevationDp.dp,
            border = androidx.compose.foundation.BorderStroke(1.5.dp, palette.primaryBright.copy(alpha = 0.85f)),
            modifier = Modifier
                .offset {
                    androidx.compose.ui.unit.IntOffset(
                        x = (sample.xFraction * pxW).toInt(),
                        y = (sample.yFraction * pxH).toInt()
                    )
                }
                .graphicsLayer {
                    scaleX = sample.scale
                    scaleY = sample.scale
                    alpha = sample.alpha
                }
                .size(width = 88.dp, height = 52.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Style,
                    contentDescription = label,
                    tint = palette.primaryBright,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Wraps any block (ErrorTagBlock, RetroBlock, SourceStamps, future paper-slip blocks)
 * with a 2dp aura gradient border and top-right 16dp state icon.
 */
@Composable
internal fun BlockAuraFrame(
    auraState: BlockAuraState,
    modifier: Modifier = Modifier,
    @VisibleForTesting pulseAlphaOverride: Float? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalLockedInPalette.current
    val shape = RoundedCornerShape(10.dp)

    val dueAlpha = if (auraState == BlockAuraState.DUE && pulseAlphaOverride == null) {
        val transition = rememberInfiniteTransition(label = "block_aura_due_pulse")
        val animated by transition.animateFloat(
            initialValue = BlockAuraLogic.DUE_PULSE_MIN_ALPHA,
            targetValue = BlockAuraLogic.DUE_PULSE_MAX_ALPHA,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BlockAuraLogic.DUE_PULSE_CYCLE_MS / 2, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "block_aura_alpha"
        )
        animated
    } else {
        pulseAlphaOverride ?: BlockAuraLogic.DUE_PULSE_MAX_ALPHA
    }

    val borderBrush = when (auraState) {
        BlockAuraState.NONE -> Brush.linearGradient(
            listOf(palette.border.copy(alpha = 0.45f), palette.border.copy(alpha = 0.45f))
        )
        BlockAuraState.LINKED -> Brush.linearGradient(
            listOf(
                palette.primaryBright.copy(alpha = BlockAuraLogic.LINKED_ALPHA),
                palette.primary.copy(alpha = BlockAuraLogic.LINKED_ALPHA)
            )
        )
        BlockAuraState.DUE -> Brush.linearGradient(
            listOf(
                palette.primaryBright.copy(alpha = dueAlpha),
                Color(0xFFF59E0B).copy(alpha = dueAlpha)
            )
        )
        BlockAuraState.MASTERED -> Brush.linearGradient(
            listOf(BlockAuraLogic.MASTERED_GOLD, BlockAuraLogic.MASTERED_GOLD)
        )
    }

    val borderWidth = if (auraState == BlockAuraState.NONE) 1.dp else 2.dp

    Box(
        modifier = modifier
            .clip(shape)
            .border(width = borderWidth, brush = borderBrush, shape = shape)
    ) {
        content()
        if (auraState != BlockAuraState.NONE) {
            val badgeBg = when (auraState) {
                BlockAuraState.LINKED -> palette.primary.copy(alpha = 0.85f)
                BlockAuraState.DUE -> Color(0xFFF59E0B).copy(alpha = dueAlpha)
                BlockAuraState.MASTERED -> BlockAuraLogic.MASTERED_GOLD
                BlockAuraState.NONE -> Color.Transparent
            }
            val badgeIcon = when (auraState) {
                BlockAuraState.LINKED -> Icons.Rounded.Style
                BlockAuraState.DUE -> Icons.Rounded.Warning
                BlockAuraState.MASTERED -> Icons.Rounded.Check
                BlockAuraState.NONE -> Icons.Rounded.Style
            }
            val badgeTint = if (auraState == BlockAuraState.MASTERED) Color(0xFF1E293B) else Color.White
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = auraState.name,
                    tint = badgeTint,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

/**
 * Presentation-only highlighter bloom calculation (zero InkRenderer.kt / OIIX touch).
 * First 100ms of a new highlighter stroke: width 120% & alpha 0.5 → settled normal.
 */
data class BloomSample(
    val widthPx: Float,
    val alpha: Float
)

object HighlighterBloomLogic {
    const val BLOOM_DURATION_MS = 100L
    const val BLOOM_INITIAL_WIDTH_FACTOR = 1.2f
    const val BLOOM_INITIAL_ALPHA = 0.5f

    fun computeBloom(
        elapsedMs: Long,
        baseWidthPx: Float,
        baseAlpha: Float = 1.0f
    ): BloomSample {
        val t = (elapsedMs.coerceIn(0L, BLOOM_DURATION_MS)).toFloat() / BLOOM_DURATION_MS.toFloat()
        val widthFactor = BLOOM_INITIAL_WIDTH_FACTOR + (1.0f - BLOOM_INITIAL_WIDTH_FACTOR) * t
        val alpha = BLOOM_INITIAL_ALPHA + (baseAlpha - BLOOM_INITIAL_ALPHA) * t
        return BloomSample(
            widthPx = baseWidthPx * widthFactor,
            alpha = alpha.coerceIn(0f, 1f)
        )
    }
}

/** Presentation-only highlighter bloom sample stroke (used for visual verification/goldens). */
@Composable
internal fun HighlighterBloomPreview(
    strokeColor: Color,
    baseWidthPx: Float = 24f,
    @VisibleForTesting elapsedMs: Long,
    modifier: Modifier = Modifier
) {
    val sample = HighlighterBloomLogic.computeBloom(elapsedMs = elapsedMs, baseWidthPx = baseWidthPx, baseAlpha = 0.85f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 24.dp)
    ) {
        drawLine(
            color = strokeColor.copy(alpha = sample.alpha),
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = sample.widthPx,
            cap = StrokeCap.Round
        )
    }
}
