package app.omkar.lockedin.nativeui.ui.state

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion

/**
 * Tabular-numeral ticker that animates numeric value changes with [Motion.FAST_MS]
 * (v3.3.0.8.2 G4).
 *
 * Instant swap when [LocalReducedMotion] is true.
 */
@Composable
fun NumberTicker(
    value: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1
) {
    val reducedMotion = LocalReducedMotion.current
    val tabularStyle = style.copy(fontFeatureSettings = "tnum")
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (slideInVertically(animationSpec = tween(Motion.FAST_MS)) { it / 2 } +
                    fadeIn(animationSpec = Motion.fast)) togetherWith
                    (slideOutVertically(animationSpec = tween(Motion.FAST_MS)) { -it / 2 } +
                        fadeOut(animationSpec = Motion.fast))
            }
        },
        label = "number_ticker"
    ) { text ->
        Text(
            text = text,
            style = tabularStyle,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
