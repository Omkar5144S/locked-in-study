package app.omkar.lockedin.nativeui.ui.state

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.motion.pressScale
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * Shared three-state UI components (v3.3.0.8.2 G2).
 *
 * - [EmptyState]: big headline + one teaching line + one primary action button with [Haptics.select].
 * - [SkeletonShimmer]: layout-matched shimmer using [Motion.STANDARD_MS]; static when reduced motion is enabled.
 * - [ErrorState]: actionable retry message with [Haptics.warn] on retry press.
 */
@Composable
fun EmptyState(
    illustration: (@Composable () -> Unit)? = null,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val view = LocalView.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (illustration != null) {
            illustration()
            Spacer(Modifier.height(16.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        val actionInteraction = remember { MutableInteractionSource() }
        Button(
            onClick = {
                Haptics.select(view)
                onAction()
            },
            interactionSource = actionInteraction,
            modifier = Modifier.pressScale(actionInteraction),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.textPrimary
            )
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun SkeletonShimmer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp
) {
    val palette = LocalLockedInPalette.current
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(palette.surface2.copy(alpha = 0.55f))
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "skeleton_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.80f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = Motion.STANDARD_MS * 2,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_shimmer_alpha"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(palette.surface2.copy(alpha = alpha))
    )
}

@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(R.string.state_retry)
) {
    val palette = LocalLockedInPalette.current
    val view = LocalView.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        val retryInteraction = remember { MutableInteractionSource() }
        Button(
            onClick = {
                Haptics.warn(view)
                onRetry()
            },
            interactionSource = retryInteraction,
            modifier = Modifier.pressScale(retryInteraction),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.textPrimary
            )
        ) {
            Text(
                text = retryLabel,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}


/**
 * v3.6.13 G3 / v3.6.14 G3: Actionable empty/error card. Always pairs a plain-language explanation
 * with a concrete next action so errors never dead-end the user (for example download paused -> Resume).
 * Uses Material 3 `surfaceContainerHigh` + `tertiary` / `error` dual-accent tokens.
 */
@Composable
fun ActionableEmptyState(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val accent = if (isError) cs.error else cs.tertiary
    val onAccent = if (isError) cs.onError else cs.onTertiary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cs.surfaceContainerHigh)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .semantics {
                liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = cs.onSurface,
            textAlign = TextAlign.Start
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Start
        )
        Spacer(Modifier.height(2.dp))
        val interaction = remember { MutableInteractionSource() }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    Haptics.select(view)
                    onAction()
                },
                interactionSource = interaction,
                modifier = Modifier.pressScale(interaction),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent
                )
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
            if (!secondaryActionLabel.isNullOrBlank() && onSecondaryAction != null) {
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        Haptics.select(view)
                        onSecondaryAction()
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = secondaryActionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurface
                    )
                }
            }
        }
    }
}
