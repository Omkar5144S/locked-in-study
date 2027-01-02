package app.omkar.lockedin.nativeui.ui.components

import androidx.annotation.Keep
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.Dimens

/**
 * Pure cutout geometry helpers for [ThemeAwareSpotlightOverlay].
 */
@Keep
object SpotlightGeometry {
    fun clampCutout(
        targetRect: Rect,
        containerWidth: Float,
        containerHeight: Float,
        paddingPx: Float = 16f
    ): Rect {
        val w = containerWidth.coerceAtLeast(1f)
        val h = containerHeight.coerceAtLeast(1f)
        val left = (targetRect.left - paddingPx).coerceIn(0f, w)
        val top = (targetRect.top - paddingPx).coerceIn(0f, h)
        val right = (targetRect.right + paddingPx).coerceIn(left, w)
        val bottom = (targetRect.bottom + paddingPx).coerceIn(top, h)
        return Rect(left, top, right, bottom)
    }

    /** Places tooltip card below the cutout if space allows, otherwise above. */
    fun placeTooltipBelow(cutout: Rect, containerHeight: Float): Boolean =
        (containerHeight - cutout.bottom) >= cutout.top
}

/**
 * v3.6.10 G4: Theme-aware Spotlight discovery overlay using
 * `CompositingStrategy.Offscreen` + `BlendMode.Clear` cutout so dark mode never suffers
 * black-on-black contrast bugs. Tooltip card strictly uses
 * `MaterialTheme.colorScheme.surfaceContainerHigh` and `MaterialTheme.colorScheme.onSurface`.
 */
@Composable
fun ThemeAwareSpotlightOverlay(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    targetRect: Rect? = null,
    ctaLabel: String = "Got it",
    scrimColor: Color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f),
    highlightColor: Color = MaterialTheme.colorScheme.primary
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardContainer = colorScheme.surfaceContainerHigh
    val cardOnSurface = colorScheme.onSurface
    val cardMuted = colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Spotlight discovery overlay: $title" }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            drawRect(color = scrimColor)
            val rawTarget = targetRect ?: Rect(
                left = size.width * 0.12f,
                top = size.height * 0.14f,
                right = size.width * 0.88f,
                bottom = size.height * 0.30f
            )
            val cutout = SpotlightGeometry.clampCutout(
                targetRect = rawTarget,
                containerWidth = size.width,
                containerHeight = size.height,
                paddingPx = 12.dp.toPx()
            )
            val corner = CornerRadius(16.dp.toPx(), 16.dp.toPx())
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset(cutout.left, cutout.top),
                size = Size(cutout.width, cutout.height),
                cornerRadius = corner,
                blendMode = BlendMode.Clear
            )
            drawRoundRect(
                color = highlightColor,
                topLeft = Offset(cutout.left, cutout.top),
                size = Size(cutout.width, cutout.height),
                cornerRadius = corner,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        val placeAtBottom = targetRect == null || targetRect.bottom < 480f
        Surface(
            modifier = Modifier
                .align(if (placeAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(20.dp)
                .fillMaxWidth()
                .border(1.dp, highlightColor.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusLg))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(Dimens.radiusLg),
            color = cardContainer,
            contentColor = cardOnSurface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .background(cardContainer)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cardOnSurface
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = cardMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss) {
                        Text(ctaLabel)
                    }
                }
            }
        }
    }
}

/**
 * v3.6.16 G4.1: Material 3 `RichTooltip` wrapper for contextual tab discovery (for example
 * AI Studio tab) strictly using `surfaceContainerHigh` + `onSurface` tokens so dark mode
 * never exhibits black-on-black contrast bugs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeAwareRichTooltipBox(
    title: String,
    body: String,
    ctaLabel: String = "Got it",
    tooltipState: TooltipState = rememberTooltipState(isPersistent = true),
    onAction: () -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    TooltipBox(
        positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
        state = tooltipState,
        modifier = modifier,
        tooltip = {
            RichTooltip(
                colors = TooltipDefaults.richTooltipColors(
                    containerColor = cs.surfaceContainerHigh,
                    contentColor = cs.onSurfaceVariant,
                    titleContentColor = cs.onSurface,
                    actionContentColor = cs.primary
                ),
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                },
                action = {
                    TextButton(onClick = {
                        tooltipState.dismiss()
                        onAction()
                    }) {
                        Text(ctaLabel, color = cs.primary)
                    }
                }
            ) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        },
        content = content
    )
}
