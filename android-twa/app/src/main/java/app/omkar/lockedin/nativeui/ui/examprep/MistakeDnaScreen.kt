package app.omkar.lockedin.nativeui.ui.examprep

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.mistake.FailureMode
import app.omkar.lockedin.nativeui.mistake.MistakeDnaTripwire
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlin.math.roundToInt

/**
 * v3.6.1 G1: Full Mistake DNA UI (P4 Exam Prep), backed by v3.5.45 MistakeDnaEwma,
 * FailureModeMask, UUIDv7 events, and 2-clean-solve auto-silence tracking.
 * Strictly zero-recomposition GPU-isolated rendering via drawWithCache, graphicsLayer, offset.
 */
@Composable
fun MistakeDnaScreen(
    state: MistakeDnaUiState,
    onFilterChange: ((FailureMode?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var localFilter by remember { mutableStateOf(state.selectedFilter) }
    val activeFilter = onFilterChange?.let { state.selectedFilter } ?: localFilter
    val displayedEvents = remember(state.recentEvents, activeFilter) {
        if (activeFilter == null) state.recentEvents
        else state.recentEvents.filter { it.mode == activeFilter }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp)
            .semantics { contentDescription = "Mistake DNA Profile Screen" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mistake DNA Profile",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "${state.activeRiskCount} active risks · ${state.silencedCount} silenced · ${state.totalEvents} events",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        // Filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = activeFilter == null,
                onClick = {
                    if (onFilterChange != null) onFilterChange(null) else localFilter = null
                },
                label = { Text("All") }
            )
            FailureMode.entries.forEach { mode ->
                FilterChip(
                    selected = activeFilter == mode,
                    onClick = {
                        val next = if (activeFilter == mode) null else mode
                        if (onFilterChange != null) onFilterChange(next) else localFilter = next
                    },
                    label = { Text(MistakeDnaUiBuilder.formatModeName(mode)) }
                )
            }
        }

        // Per-mode 72h EWMA decay bars
        state.modes.forEach { card ->
            val clamped = card.ewmaScore.coerceIn(0f, 1f)
            val barColor = when {
                card.isSilenced -> EmeraldFocus
                clamped >= 0.6f -> CrimsonAlert
                clamped >= MistakeDnaTripwire.DEFAULT_THRESHOLD -> AmberStreak
                else -> palette.primary
            }
            val trackColor = palette.surface2
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface2.copy(alpha = 0.35f))
                    .clickable {
                        val next = if (activeFilter == card.mode) null else card.mode
                        if (onFilterChange != null) onFilterChange(next) else localFilter = next
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (card.isSilenced) {
                            "Silenced (${card.cleanSolveStreak}/${MistakeDnaTripwire.AUTO_SILENCE_CLEAN_STREAK})"
                        } else {
                            "${(clamped * 100f).roundToInt()}% · ${card.eventCount}x"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (card.isSilenced) EmeraldFocus else palette.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .offset { IntOffset.Zero }
                        .graphicsLayer { clip = true }
                        .drawWithCache {
                            val corner = CornerRadius(size.height / 2f, size.height / 2f)
                            val fillW = size.width * clamped
                            onDrawBehind {
                                drawRoundRect(trackColor, cornerRadius = corner)
                                if (fillW > 0f) {
                                    drawRoundRect(barColor, size = Size(fillW, size.height), cornerRadius = corner)
                                }
                            }
                        }
                )
                Text(
                    text = card.cue,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }

        if (displayedEvents.isNotEmpty()) {
            Text(
                text = "Recent Events (${displayedEvents.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            displayedEvents.take(5).forEach { ev ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${MistakeDnaUiBuilder.formatModeName(ev.mode)} · ${ev.conceptId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = ev.source,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}
