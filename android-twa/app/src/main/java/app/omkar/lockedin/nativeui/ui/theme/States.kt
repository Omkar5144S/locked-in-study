package app.omkar.lockedin.nativeui.ui.theme
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * R4 list states. Every list gets a real empty state (icon + one sentence +
 * one action) and skeletons while loading — never a blank screen, never "No
 * data", never a bare spinner.
 */
@Composable
fun LockedInEmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    headline: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.space6, vertical = Dimens.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null, // decorative
            tint = TextPrimary.copy(alpha = 0.40f),
            modifier = Modifier.size(48.dp)
        )
        if (!headline.isNullOrBlank()) {
            Spacer(Modifier.height(Dimens.space3))
            Text(
                text = headline,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(Dimens.space2))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary.copy(alpha = 0.60f),
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Dimens.space4))
            androidx.compose.material3.OutlinedButton(
                onClick = onAction,
                border = androidx.compose.foundation.BorderStroke(1.dp, app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.7f))
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright)
            }
        }
    }
}

/** Shimmering placeholder rows. One spec, capped at 400 ms, scale-aware. */
@Composable
fun LockedInSkeletonList(
    count: Int,
    modifier: Modifier = Modifier,
    rowHeight: Dp = 64.dp
) {
    val scale = rememberMotionDurationScale()
    if (scale == 0f) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
            repeat(count.coerceIn(1, 12)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(SlateElevated.copy(alpha = 0.6f))
                )
            }
        }
        return
    }
    val transition = rememberInfiniteTransition(label = "locked_in_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = LockedInMotion.duration(320, scale),
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "locked_in_skeleton_alpha"
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
        repeat(count.coerceIn(1, 12)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(SlateElevated.copy(alpha = alpha))
            )
        }
    }
}
