package app.omkar.lockedin.nativeui.ui.audio

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.audio.SoundscapeCategory
import app.omkar.lockedin.nativeui.audio.SoundscapeMixLogic
import app.omkar.lockedin.nativeui.audio.SoundscapeState
import app.omkar.lockedin.nativeui.audio.SoundscapeTrack
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundscapesSheet(
    state: SoundscapeState,
    onSelectTrack: (SoundscapeTrack) -> Unit,
    onTogglePlayPause: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleAutoStopWithTimer: (Boolean) -> Unit,
    onPrimaryVolumeChange: (Float) -> Unit = {},
    onToggleSecondaryEnabled: (Boolean) -> Unit = {},
    onSelectSecondaryTrack: (SoundscapeTrack) -> Unit = {},
    onSecondaryVolumeChange: (Float) -> Unit = {},
    onLayerBalanceChange: (Float) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember { mutableStateOf<SoundscapeCategory?>(null) }

    GlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.space5)
                .padding(bottom = Dimens.space6)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(Dimens.radiusMd))
                            .background(
                                Brush.linearGradient(
                                    listOf(LocalLockedInPalette.current.primary.copy(alpha = 0.28f), LocalLockedInPalette.current.primaryDim.copy(alpha = 0.5f))
                                )
                            )
                            .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusMd)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = "Soundscapes",
                            tint = LocalLockedInPalette.current.primaryBright,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Focus Soundscapes",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = if (state.isPlaying) {
                                "Playing • ${state.activeTrack.title}"
                            } else {
                                "${SoundscapeTrack.entries.size} offline gapless loops • Ready"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.isPlaying) EmeraldFocus else TextSecondary
                        )
                    }
                }

                // Quick Play / Pause button
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.isPlaying) EmeraldFocus else LocalLockedInPalette.current.primary
                        )
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause soundscape" else "Play soundscape",
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Category Filter Chips (Noise, Nature, Ambient, Binaural)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                val allSelected = selectedCategory == null
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (allSelected) LocalLockedInPalette.current.primary else SlateElevated)
                        .border(1.dp, if (allSelected) LocalLockedInPalette.current.primaryBright else SlateBorder, RoundedCornerShape(50))
                        .hapticClickable { selectedCategory = null }
                        .padding(horizontal = Dimens.space3, vertical = 6.dp)
                ) {
                    Text(
                        text = "All (${SoundscapeTrack.entries.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allSelected) TextPrimary else TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                SoundscapeCategory.entries.forEach { cat ->
                    val active = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) LocalLockedInPalette.current.primary else SlateElevated)
                            .border(1.dp, if (active) LocalLockedInPalette.current.primaryBright else SlateBorder, RoundedCornerShape(50))
                            .hapticClickable { selectedCategory = cat }
                            .padding(horizontal = Dimens.space3, vertical = 6.dp)
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) TextPrimary else TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Grouped Track Cards
            val visibleCategories = selectedCategory?.let { listOf(it) } ?: SoundscapeCategory.entries
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space3)) {
                visibleCategories.forEach { category ->
                    val tracksInCat = SoundscapeTrack.entries.filter { it.category == category }
                    if (tracksInCat.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                            Text(
                                text = category.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextMuted
                            )
                            tracksInCat.forEach { track ->
                                val isSelected = state.activeTrack == track
                                val isTrackPlaying = isSelected && state.isPlaying
                                SoundscapeTrackCard(
                                    track = track,
                                    isSelected = isSelected,
                                    isPlaying = isTrackPlaying,
                                    onClick = {
                                        if (isTrackPlaying) {
                                            onTogglePlayPause()
                                        } else {
                                            onSelectTrack(track)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Dual-Layer Mixer Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(SlateElevated)
                    .border(
                        1.dp,
                        if (state.secondaryEnabled) LocalLockedInPalette.current.primaryBright.copy(alpha = 0.5f) else SlateBorder,
                        RoundedCornerShape(Dimens.radiusLg)
                    )
                    .padding(horizontal = Dimens.space4, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dual-Layer Mixer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = if (state.secondaryEnabled) {
                                "Blending ${state.activeTrack.title} + ${state.secondaryTrack.title}"
                            } else {
                                "Layer a second ambient sound under your primary track"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.secondaryEnabled,
                        onCheckedChange = onToggleSecondaryEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TextPrimary,
                            checkedTrackColor = LocalLockedInPalette.current.primary,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = LocalLockedInPalette.current.surface1,
                            uncheckedBorderColor = SlateBorder
                        )
                    )
                }

                // Primary layer level
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.audio_primary_track, state.activeTrack.title), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("${(state.primaryVolume * 100f).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = LocalLockedInPalette.current.primaryBright)
                }
                Slider(
                    value = state.primaryVolume,
                    onValueChange = onPrimaryVolumeChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = LocalLockedInPalette.current.primaryBright,
                        activeTrackColor = LocalLockedInPalette.current.primary,
                        inactiveTrackColor = SlateBorder
                    )
                )

                if (state.secondaryEnabled) {
                    Text(
                        text = "Secondary Layer",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SoundscapeTrack.entries.filter { it != state.activeTrack }.forEach { candidate ->
                            val active = state.secondaryTrack == candidate
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) EmeraldDim.copy(alpha = 0.6f) else LocalLockedInPalette.current.surface1)
                                    .border(1.dp, if (active) EmeraldFocus else SlateBorder, RoundedCornerShape(50))
                                    .hapticClickable { onSelectSecondaryTrack(candidate) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = candidate.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) TextPrimary else TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.audio_layer_track, state.secondaryTrack.title), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text("${(state.secondaryVolume * 100f).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = EmeraldFocus)
                    }
                    Slider(
                        value = state.secondaryVolume,
                        onValueChange = onSecondaryVolumeChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = EmeraldFocus,
                            activeTrackColor = EmeraldFocus,
                            inactiveTrackColor = SlateBorder
                        )
                    )
                    val balance = SoundscapeMixLogic.balanceFromState(state)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Layer Balance", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(
                            text = "${((1f - balance) * 100f).roundToInt()} / ${(balance * 100f).roundToInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLockedInPalette.current.primaryBright
                        )
                    }
                    Slider(
                        value = balance,
                        onValueChange = onLayerBalanceChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = LocalLockedInPalette.current.primaryBright,
                            activeTrackColor = LocalLockedInPalette.current.primary,
                            inactiveTrackColor = EmeraldFocus.copy(alpha = 0.4f)
                        )
                    )
                }
            }

            // Master Volume Slider (0% - 100%)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(SlateElevated)
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                    .padding(horizontal = Dimens.space4, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        Icon(
                            imageVector = if (state.volume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Master Volume",
                            tint = LocalLockedInPalette.current.primaryBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Master Volume",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "${(state.volume * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = LocalLockedInPalette.current.primaryBright
                    )
                }
                Slider(
                    value = state.volume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = LocalLockedInPalette.current.primaryBright,
                        activeTrackColor = LocalLockedInPalette.current.primary,
                        inactiveTrackColor = SlateBorder
                    )
                )
            }

            // Sync with Focus Timer toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(SlateElevated)
                    .border(
                        1.dp,
                        if (state.autoStopWithTimer) EmeraldFocus.copy(alpha = 0.45f) else SlateBorder,
                        RoundedCornerShape(Dimens.radiusLg)
                    )
                    .hapticClickable { onToggleAutoStopWithTimer(!state.autoStopWithTimer) }
                    .padding(horizontal = Dimens.space4, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(
                                if (state.autoStopWithTimer) EmeraldDim.copy(alpha = 0.6f)
                                else LocalLockedInPalette.current.primaryDim.copy(alpha = 0.35f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null, // decorative
                            tint = if (state.autoStopWithTimer) EmeraldFocus else LocalLockedInPalette.current.primaryBright,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Sync with Focus Timer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Auto-play on Focus start, auto-pause when Focus completes or pauses",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = state.autoStopWithTimer,
                    onCheckedChange = onToggleAutoStopWithTimer,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = TextPrimary,
                        checkedTrackColor = EmeraldFocus,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = LocalLockedInPalette.current.surface1,
                        uncheckedBorderColor = SlateBorder
                    )
                )
            }
        }
    }
}

@Composable
private fun SoundscapeTrackCard(
    track: SoundscapeTrack,
    isSelected: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val accent = trackAccentColor(track, LocalLockedInPalette.current.primaryBright)
    val borderColor = when {
        isPlaying -> EmeraldFocus.copy(alpha = 0.7f)
        isSelected -> LocalLockedInPalette.current.primaryBright.copy(alpha = 0.6f)
        else -> SlateBorder
    }
    val bgColor = when {
        isPlaying -> EmeraldDim.copy(alpha = 0.25f)
        isSelected -> LocalLockedInPalette.current.primaryDim.copy(alpha = 0.32f)
        else -> SlateElevated
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(Dimens.radiusMd))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = Dimens.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusSm)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = trackIcon(track),
                    contentDescription = null, // decorative
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = track.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        if (isPlaying) {
            EqualizerPulse(
                color = EmeraldFocus,
                barWidth = 3.dp,
                maxHeight = 16.dp
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play ${track.title}",
                tint = if (isSelected) LocalLockedInPalette.current.primaryBright else TextMuted,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun EqualizerPulse(
    color: Color = EmeraldFocus,
    barWidth: Dp = 2.5.dp,
    maxHeight: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val motionScale = app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var isResumed by androidx.compose.runtime.remember(lifecycleOwner) {
        androidx.compose.runtime.mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
        )
    }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> true
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE, androidx.lifecycle.Lifecycle.Event.ON_STOP -> false
                else -> isResumed
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val animate = motionScale != 0f && isResumed
    val bar1: Float
    val bar2: Float
    val bar3: Float
    if (animate) {
        val transition = rememberInfiniteTransition(label = "eqPulse")
        bar1 = transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(app.omkar.lockedin.nativeui.ui.theme.LockedInMotion.duration(360, motionScale), easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar1"
        ).value
        bar2 = transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(app.omkar.lockedin.nativeui.ui.theme.LockedInMotion.duration(400, motionScale), easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar2"
        ).value
        bar3 = transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(app.omkar.lockedin.nativeui.ui.theme.LockedInMotion.duration(320, motionScale), easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar3"
        ).value
    } else {
        bar1 = 0.7f
        bar2 = 0.5f
        bar3 = 0.8f
    }

    Row(
        modifier = modifier.height(maxHeight),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(bar1, bar2, bar3).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * fraction)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

private fun trackIcon(track: SoundscapeTrack): ImageVector = when (track) {
    SoundscapeTrack.DEEP_BROWN_NOISE,
    SoundscapeTrack.PINK_NOISE,
    SoundscapeTrack.WHITE_NOISE -> Icons.Rounded.GraphicEq
    SoundscapeTrack.MONSOON_RAIN,
    SoundscapeTrack.DISTANT_THUNDER,
    SoundscapeTrack.FOREST_WIND,
    SoundscapeTrack.OCEAN_WAVES,
    SoundscapeTrack.NIGHT_CRICKETS -> Icons.Rounded.WaterDrop
    SoundscapeTrack.CRACKLING_FIREPLACE -> Icons.Rounded.LocalFireDepartment
    SoundscapeTrack.LOFI_STUDY_WARMTH,
    SoundscapeTrack.DEEP_SPACE_DRONE,
    SoundscapeTrack.LIBRARY_AMBIENCE,
    SoundscapeTrack.TIBETAN_SINGING_BOWL,
    SoundscapeTrack.COFFEE_SHOP_MURMUR -> Icons.Rounded.MusicNote
    SoundscapeTrack.GAMMA_40HZ_BINAURAL -> Icons.Rounded.Psychology
}

private fun trackAccentColor(track: SoundscapeTrack, noiseColor: Color): Color = when (track.category) {
    SoundscapeCategory.NOISE -> noiseColor
    SoundscapeCategory.NATURE -> if (track == SoundscapeTrack.CRACKLING_FIREPLACE) AmberStreak else LockedInColors.Sky400
    SoundscapeCategory.AMBIENT -> LockedInColors.Violet400
    SoundscapeCategory.BINAURAL -> EmeraldFocus
}
