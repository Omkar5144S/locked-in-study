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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChangeHistory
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
                BlockAuraState.DUE -> Icons.Rounded.ChangeHistory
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
