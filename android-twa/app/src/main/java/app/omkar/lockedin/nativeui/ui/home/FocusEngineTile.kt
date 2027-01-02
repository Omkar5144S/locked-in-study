package app.omkar.lockedin.nativeui.ui.home
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.audio.UiSoundPlayer
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.GeometricFocusOrb
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInColors
import app.omkar.lockedin.nativeui.ui.theme.LockedInRaised
import app.omkar.lockedin.nativeui.ui.theme.SubjectVectorGlyph
import app.omkar.lockedin.nativeui.ui.theme.focusTileTimerTextStyle
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val MomentumAmber = LockedInColors.AmberStreak
private val MomentumCyan = LockedInColors.Cyan400
private val MomentumViolet = LockedInColors.Purple500
private val MomentumMagenta = LockedInColors.Pink500

fun momentumColorFor(state: MomentumState, palette: app.omkar.lockedin.nativeui.ui.theme.LockedInPalette? = null): Color =
    if (palette != null) {
        when (state) {
            MomentumState.WARMING_UP -> palette.secondary
            MomentumState.LOCKED_IN -> palette.primary
            MomentumState.IN_FLOW -> palette.primaryBright
            MomentumState.OVERDRIVE -> palette.accent
        }
    } else {
        when (state) {
            MomentumState.WARMING_UP -> MomentumAmber
            MomentumState.LOCKED_IN -> MomentumCyan
            MomentumState.IN_FLOW -> MomentumViolet
            MomentumState.OVERDRIVE -> MomentumMagenta
        }
    }

data class AnimatedMomentumState(
    val momentum: MomentumState,
    val color: State<Color>,
    val glowAlpha: State<Float>
)

@Composable
fun rememberAnimatedMomentum(
    uiState: FocusUiState,
    reducedMotion: Boolean
): AnimatedMomentumState {
    val elapsedMinutes = FocusEngineLogic.elapsedFocusMinutes(
        mode = uiState.mode,
        totalDurationMs = uiState.totalDurationMs,
        remainingMs = uiState.remainingMs,
        elapsedMs = uiState.elapsedMs
    )
    val palette = LocalLockedInPalette.current
    val momentum = FocusEngineLogic.momentumForElapsedMinutes(elapsedMinutes)
    val targetColor = momentumColorFor(momentum, palette)
    val targetGlow = if (uiState.isRunning) momentum.glowAlpha else 0.08f
    val animColor = animateColorAsState(
        targetValue = targetColor,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = FocusEngineLogic.MOMENTUM_TRANSITION_MS),
        label = "momentum_color"
    )
    val animGlow = animateFloatAsState(
        targetValue = targetGlow,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = FocusEngineLogic.MOMENTUM_TRANSITION_MS),
        label = "momentum_glow"
    )
    return remember(momentum) {
        AnimatedMomentumState(momentum = momentum, color = animColor, glowAlpha = animGlow)
    }.copy(momentum = momentum)
}

@Composable
fun FocusSubjectPill(
    subjectTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val label = subjectTag.trim().ifBlank { "Tap to set subject" }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(palette.surface2)
            .border(1.dp, palette.border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (subjectTag.isNotBlank()) {
            SubjectVectorGlyph(
                subject = subjectTag,
                tint = palette.accent,
                size = 13.dp
            )
        }
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (subjectTag.isBlank()) palette.textSecondary else palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = null, // decorative
            tint = palette.textSecondary,
            modifier = Modifier.size(12.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusSubjectPickerDialog(
    currentTag: String,
    streamSubjects: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    var draft by remember(currentTag) { mutableStateOf(currentTag) }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface1,
        title = {
            Text(
                text = stringResource(R.string.focus_subject_chapter_title),
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    streamSubjects.forEach { subject ->
                        val selected = draft.equals(subject, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { draft = subject },
                            label = {
                                Text(
                                    text = localizedSubjectLabel(subject),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = TextPrimary
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(48) },
                    label = { Text(stringResource(R.string.focus_subject_chapter_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSelect(draft.trim())
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                Text(stringResource(R.string.settings_save), color = TextPrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel), color = palette.textSecondary)
            }
        }
    )
}

@Composable
private fun localizedSubjectLabel(subject: String): String = when (subject.trim().lowercase()) {
    "physics" -> stringResource(R.string.focus_subject_physics)
    "chemistry" -> stringResource(R.string.focus_subject_chemistry)
    "maths", "math", "mathematics" -> stringResource(R.string.focus_subject_math)
    "biology" -> stringResource(R.string.focus_subject_biology)
    "botany" -> stringResource(R.string.focus_subject_botany)
    "zoology" -> stringResource(R.string.focus_subject_zoology)
    else -> subject
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QuickFocusSubjectSheet(
    currentTag: String,
    streamSubjects: List<String>,
    focusMinutes: Int,
    breakMinutes: Int,
    breaksPerSessionLimit: Int,
    onConfirmStart: (subject: String, focusMins: Int, breakMins: Int, breaksLimit: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val presets = remember(streamSubjects) {
        (streamSubjects + listOf("Physics", "Chemistry", "Maths", "Biology", "Botany", "Zoology"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
    }
    var selectedSubject by remember(currentTag) { mutableStateOf(currentTag) }
    var customSubject by remember(currentTag) { mutableStateOf(if (presets.any { it.equals(currentTag, ignoreCase = true) }) "" else currentTag) }
    var focusMinsDraft by remember(focusMinutes) { mutableStateOf(focusMinutes.coerceAtLeast(1).toString()) }
    var breakMinsDraft by remember(breakMinutes) { mutableStateOf(breakMinutes.coerceAtLeast(1).toString()) }
    var breaksLimitDraft by remember(breaksPerSessionLimit) { mutableStateOf(breaksPerSessionLimit.coerceAtLeast(0).toString()) }

    GlassModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.focus_subject_selector_title),
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { subject ->
                    val selected = customSubject.isBlank() && selectedSubject.equals(subject, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedSubject = subject
                            customSubject = ""
                        },
                        label = {
                            Text(
                                text = localizedSubjectLabel(subject),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primary,
                            selectedLabelColor = TextPrimary
                        )
                    )
                }
            }
            OutlinedTextField(
                value = customSubject,
                onValueChange = {
                    customSubject = it.take(48)
                    if (it.isNotBlank()) selectedSubject = it.trim()
                },
                label = {
                    Text(
                        text = stringResource(R.string.focus_subject_other_custom),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = focusMinsDraft,
                    onValueChange = { v -> focusMinsDraft = v.filter(Char::isDigit).take(4) },
                    label = {
                        Text(
                            text = stringResource(R.string.focus_subject_focus_mins),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = breakMinsDraft,
                    onValueChange = { v -> breakMinsDraft = v.filter(Char::isDigit).take(4) },
                    label = {
                        Text(
                            text = stringResource(R.string.focus_subject_break_mins),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = breaksLimitDraft,
                    onValueChange = { v -> breaksLimitDraft = v.filter(Char::isDigit).take(3) },
                    label = {
                        Text(
                            text = stringResource(R.string.focus_subject_breaks_limit),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.settings_cancel), color = palette.textSecondary)
                }
                Button(
                    onClick = {
                        val finalSubject = customSubject.trim().ifBlank { selectedSubject.trim() }.ifBlank { "General" }
                        val finalFocus = FocusBreakPolicy.normalizeFocusMinutes(focusMinsDraft.toIntOrNull() ?: focusMinutes)
                        val finalBreak = FocusBreakPolicy.normalizeBreakMinutes(breakMinsDraft.toIntOrNull() ?: breakMinutes)
                        val finalLimit = FocusBreakPolicy.normalizeBreaksPerSession(breaksLimitDraft.toIntOrNull() ?: breaksPerSessionLimit)
                        onConfirmStart(finalSubject, finalFocus, finalBreak, finalLimit)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(stringResource(R.string.focus_start_focus), color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun FocusPresetRow(
    uiState: FocusUiState,
    onSelectPreset: (FocusPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    val haptics = rememberLockedInHaptics()
    val active = FocusEngineLogic.activePreset(uiState.mode, uiState.totalDurationMs)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FocusPreset.entries.forEach { preset ->
            val selected = active == preset
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) palette.primary else palette.surface2)
                    .border(
                        width = 1.dp,
                        color = if (selected) palette.primaryBright else palette.border,
                        shape = RoundedCornerShape(50)
                    )
                    .clickable(enabled = !uiState.isRunning) {
                        haptics.textureTick()
                        UiSoundPlayer.playPresetChange(context)
                        onSelectPreset(preset)
                    }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = preset.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) TextPrimary else TextSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun FocusPrimaryActionButton(
    uiState: FocusUiState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val label = when {
        uiState.isRunning -> stringResource(R.string.focus_pause)
        uiState.isPaused -> "RESUME"
        else -> "START FOCUS"
    }
    Button(
        onClick = {
            if (uiState.isRunning) {
                haptics.toggleOff()
                onPause()
            } else {
                haptics.confirm()
                onStartOrResume()
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(Dimens.radiusMd),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (uiState.isRunning) palette.surface2 else palette.primary,
            contentColor = TextPrimary
        )
    ) {
        Icon(
            imageVector = if (uiState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = null, // decorative
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Kinetic Focus Engine tile for the 32% left bento column in landscape.
 * 240° orbital arc gauge with per-second ticks, momentum glow, preset dial, and subject pill.
 */
@Composable
fun FocusEngineTile(
    uiState: FocusUiState,
    reducedMotion: Boolean,
    onSelectPreset: (FocusPreset) -> Unit,
    onUpdateSubjectTag: (String) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var showSubjectPicker by remember { mutableStateOf(false) }

    val animatedProgress by animateFloatAsState(
        targetValue = uiState.progress,
        animationSpec = if (reducedMotion) snap() else tween(
            durationMillis = if (uiState.isRunning) 900 else 300,
            easing = LinearEasing
        ),
        label = "kinetic_orbital_progress"
    )
    val momentumState = rememberAnimatedMomentum(uiState = uiState, reducedMotion = reducedMotion)
    val momentumColor = momentumState.color.value
    val glowAlpha = momentumState.glowAlpha.value

    LockedInRaised(
        modifier = modifier,
        active = uiState.isRunning
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GeometricFocusOrb(
                    size = 24.dp,
                    active = uiState.isRunning,
                    reducedMotion = reducedMotion
                )
                FocusSubjectPill(
                    subjectTag = uiState.subjectTag,
                    onClick = { showSubjectPicker = true }
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val diameter = min(maxWidth.value, maxHeight.value)
                    .coerceAtMost(maxHeight.value)
                    .coerceAtLeast(72f)
                    .dp
                val digitSp = FocusTimerLogic.landscapeTimerFontSizeSp(uiState.formattedTime)
                    .coerceAtMost((diameter.value * 0.22f).coerceAtLeast(20f))

                Box(
                    modifier = Modifier.size(diameter),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 10.dp.toPx()
                        val tickOuterOffset = 4.dp.toPx()
                        val inset = strokeWidth / 2f + tickOuterOffset + 4.dp.toPx()
                        val arcSize = Size(
                            (size.width - inset * 2f).coerceAtLeast(10f),
                            (size.height - inset * 2f).coerceAtLeast(10f)
                        )
                        val topLeft = Offset(inset, inset)
                        val radius = arcSize.width / 2f

                        // Momentum glow behind arc
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(momentumColor.copy(alpha = glowAlpha), Color.Transparent),
                                center = center,
                                radius = size.minDimension * 0.54f
                            ),
                            radius = size.minDimension * 0.54f,
                            center = center
                        )

                        // 240° track
                        drawArc(
                            color = palette.surface2,
                            startAngle = FocusEngineLogic.ORBITAL_START_ANGLE,
                            sweepAngle = FocusEngineLogic.ORBITAL_SWEEP_ANGLE,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        // 240° progress arc: primary -> accent (with momentum tint)
                        val sweep = (animatedProgress * FocusEngineLogic.ORBITAL_SWEEP_ANGLE)
                            .coerceIn(0f, FocusEngineLogic.ORBITAL_SWEEP_ANGLE)
                        if (sweep > 0f) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(palette.primary, momentumColor, palette.accent)
                                ),
                                startAngle = FocusEngineLogic.ORBITAL_START_ANGLE,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }

                        // 1 px tick per second, 1 dp tick per minute (every 5th tick)
                        val tickCount = 60
                        val outerR = radius + strokeWidth / 2f + tickOuterOffset
                        val minuteTickStroke = 1.dp.toPx()
                        for (i in 0..tickCount) {
                            val angleDeg = FocusEngineLogic.ORBITAL_START_ANGLE +
                                (FocusEngineLogic.ORBITAL_SWEEP_ANGLE * i / tickCount.toFloat())
                            val angleRad = angleDeg * (PI / 180.0)
                            val isMinuteTick = i % 5 == 0
                            val tickLen = if (isMinuteTick) 5.dp.toPx() else 2.5.dp.toPx()
                            val innerR = outerR - tickLen
                            val cosA = cos(angleRad).toFloat()
                            val sinA = sin(angleRad).toFloat()
                            drawLine(
                                color = if (isMinuteTick) {
                                    palette.textSecondary.copy(alpha = 0.65f)
                                } else {
                                    palette.textSecondary.copy(alpha = 0.28f)
                                },
                                start = Offset(center.x + innerR * cosA, center.y + innerR * sinA),
                                end = Offset(center.x + outerR * cosA, center.y + outerR * sinA),
                                strokeWidth = if (isMinuteTick) minuteTickStroke else 1f,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = uiState.formattedTime,
                            style = focusTileTimerTextStyle(digitSp),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                uiState.isRunning -> momentumState.momentum.label
                                uiState.isPaused -> "PAUSED"
                                else -> momentumState.momentum.label
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = momentumColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FocusPresetRow(
                    uiState = uiState,
                    onSelectPreset = onSelectPreset
                )
                FocusPrimaryActionButton(
                    uiState = uiState,
                    onStartOrResume = onStartOrResume,
                    onPause = onPause
                )
            }
        }
    }

    if (showSubjectPicker) {
        FocusSubjectPickerDialog(
            currentTag = uiState.subjectTag,
            streamSubjects = uiState.streamSubjects,
            onSelect = onUpdateSubjectTag,
            onDismiss = { showSubjectPicker = false }
        )
    }
}
