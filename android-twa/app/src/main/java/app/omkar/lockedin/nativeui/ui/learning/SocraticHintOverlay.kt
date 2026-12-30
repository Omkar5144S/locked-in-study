package app.omkar.lockedin.nativeui.ui.learning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.0 G2: Socratic Hint overlay rendered from Sensei Local AI.
 * Displays explicit thermal-guardrail pauses and unverified/missing model fallbacks cleanly.
 * Uses GPU-isolated [Modifier.drawWithCache], [Modifier.graphicsLayer], and [Modifier.offset].
 */
@Composable
fun SocraticHintOverlay(
    state: SocraticHintState,
    onRequestHint: () -> Unit = {},
    onOpenModelSettings: () -> Unit = {},
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val accent = when (state) {
        is SocraticHintState.ThermalPaused -> AmberStreak
        is SocraticHintState.ModelUnavailable -> AmberStreak
        is SocraticHintState.Error -> CrimsonAlert
        is SocraticHintState.Ready -> EmeraldFocus
        else -> palette.primary
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .drawWithCache {
                val corner = CornerRadius(Dimens.radiusMd.toPx(), Dimens.radiusMd.toPx())
                val fill = palette.surface
                val border = accent.copy(alpha = 0.55f)
                val stroke = Stroke(width = 1.25.dp.toPx())
                onDrawBehind {
                    drawRoundRect(color = fill, cornerRadius = corner)
                    drawRoundRect(color = border, cornerRadius = corner, style = stroke)
                }
            }
            .padding(14.dp)
            .semantics { contentDescription = "Sensei Socratic Hint Overlay" }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sensei · Socratic Hint",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                TextButton(onClick = onDismiss) {
                    Text("Dismiss")
                }
            }

            when (state) {
                SocraticHintState.Idle -> {
                    Text(
                        text = "Need a nudge without spoiling the solution?",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Button(onClick = onRequestHint) {
                        Text("Get Socratic Hint")
                    }
                }

                SocraticHintState.Generating -> {
                    Text(
                        text = "Thinking locally (thermal-gated CPU XNNPACK)…",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                is SocraticHintState.ThermalPaused -> {
                    Text(
                        text = "Paused by ThermalGuardrail",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AmberStreak
                    )
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }

                is SocraticHintState.ModelUnavailable -> {
                    Text(
                        text = state.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                    Button(onClick = onOpenModelSettings) {
                        Text("Manage Sensei Model")
                    }
                }

                is SocraticHintState.Ready -> {
                    if (state.thermalThrottled) {
                        Text(
                            text = "Throttled mode · compact hint",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberStreak
                        )
                    }
                    Text(
                        text = state.hintText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Ask yourself: ${state.guidingQuestion}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldFocus
                    )
                }

                is SocraticHintState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonAlert
                    )
                    Button(onClick = onRequestHint) {
                        Text("Retry Hint")
                    }
                }
            }
        }
    }
}
