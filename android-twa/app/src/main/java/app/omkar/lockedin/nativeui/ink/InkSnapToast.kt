package app.omkar.lockedin.nativeui.ink

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.delay

/**
 * Top toast shown after a stroke snaps to a clean shape.
 * Fades in/out using [Motion.FAST_MS] (or snaps immediately when reduced motion is on),
 * auto-dismisses after 2s, and triggers [Haptics.confirm] on appearance.
 */
@Composable
fun InkSnapToast(
    shape: DetectedShape?,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    messageOverride: String? = null
) {
    val palette = LocalLockedInPalette.current
    val reducedMotion = LocalReducedMotion.current
    val view = LocalView.current

    val activeKey: Any? = messageOverride ?: shape
    LaunchedEffect(activeKey) {
        if (activeKey != null) {
            Haptics.confirm(view)
            delay(2000L)
            onDismiss()
        }
    }

    val messageRes = when (shape) {
        is DetectedShape.Line -> R.string.ink_snapped_to_line
        is DetectedShape.Circle -> R.string.ink_snapped_to_circle
        is DetectedShape.Rectangle -> R.string.ink_snapped_to_rectangle
        is DetectedShape.Arrow -> R.string.ink_snapped_to_arrow
        null -> null
    }
    val resolvedMessage = messageOverride ?: messageRes?.let { stringResource(it) }

    if (reducedMotion) {
        if (resolvedMessage != null) {
            InkSnapToastBody(
                message = resolvedMessage,
                onUndo = onUndo,
                modifier = modifier
            )
        }
    } else {
        AnimatedVisibility(
            visible = resolvedMessage != null,
            enter = fadeIn(tween(Motion.FAST_MS)),
            exit = fadeOut(tween(Motion.FAST_MS)),
            modifier = modifier
        ) {
            if (resolvedMessage != null) {
                InkSnapToastBody(
                    message = resolvedMessage,
                    onUndo = onUndo
                )
            }
        }
    }
}

@Composable
private fun InkSnapToastBody(
    message: String,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary
        )
        Text(
            text = stringResource(R.string.ink_undo_action),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = palette.primaryBright,
            modifier = Modifier.clickable(onClick = onUndo)
        )
    }
}
