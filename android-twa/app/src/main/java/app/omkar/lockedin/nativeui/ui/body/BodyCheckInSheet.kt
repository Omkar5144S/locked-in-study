package app.omkar.lockedin.nativeui.ui.body

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.data.db.BodyCheckInEntity
import app.omkar.lockedin.nativeui.data.BodyLogic
import app.omkar.lockedin.nativeui.data.BodyRepository
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInColors
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * v3.3.0.4 Group 2: Daily body check-in sheet (Sleep, Water, Exercise + live XP preview).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BodyCheckInSheet(
    date: String = BodyLogic.todayDateKey(),
    onDismiss: () -> Unit,
    onSaved: (BodyCheckInEntity, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val scope = rememberCoroutineScope()
    val motionScale = rememberMotionDurationScale()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var sleepHrs by remember(date) { mutableFloatStateOf(7f) }
    var waterGlasses by remember(date) { mutableIntStateOf(6) }
    var exerciseMin by remember(date) { mutableIntStateOf(30) }

    var selectedSleepChip by remember(date) { mutableStateOf<Float?>(7f) }
    var selectedWaterChip by remember(date) { mutableStateOf<Int?>(6) }
    var selectedExerciseChip by remember(date) { mutableStateOf<Int?>(30) }
    var isEditingExisting by remember(date) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(date) {
        val existing = BodyRepository.getByDate(context, date)
        if (existing != null) {
            isEditingExisting = true
            sleepHrs = existing.sleepHrs
            waterGlasses = existing.waterGlasses
            exerciseMin = existing.exerciseMin
            selectedSleepChip = BodyLogic.SLEEP_CHIPS.firstOrNull { it == existing.sleepHrs }
            selectedWaterChip = BodyLogic.WATER_CHIPS.firstOrNull { it == existing.waterGlasses }
            selectedExerciseChip = BodyLogic.EXERCISE_CHIPS.firstOrNull { it == existing.exerciseMin }
        }
    }

    val previewXp = remember(sleepHrs, waterGlasses, exerciseMin) {
        BodyLogic.bodyXpFor(sleepHrs, waterGlasses, exerciseMin)
    }
    val isToday = date == BodyLogic.todayDateKey()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface0
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.body_checkin_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (isToday) stringResource(R.string.body_today_label) else date,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Surface(
                    color = LockedInColors.EmeraldFocus.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(
                        text = if (isToday) {
                            stringResource(R.string.body_xp_preview_today, previewXp)
                        } else {
                            stringResource(R.string.body_xp_preview_date, previewXp)
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LockedInColors.EmeraldFocus
                    )
                }
            }

            // Sleep row (0-12h, 0.5 step)
            val sleepLabel = formatSleepHours(sleepHrs)
            val sleepDesc = stringResource(R.string.body_sleep_slider_desc, sleepLabel)
            BodySliderSection(
                title = stringResource(R.string.body_sleep_label),
                valueText = sleepLabel,
                value = sleepHrs,
                valueRange = BodyLogic.MIN_SLEEP_HRS..BodyLogic.MAX_SLEEP_HRS,
                steps = 23, // (12 / 0.5) - 1
                sliderContentDesc = sleepDesc,
                onValueChange = { raw ->
                    sleepHrs = (raw * 2f).roundToInt() / 2f
                    selectedSleepChip = null
                },
                chips = BodyLogic.SLEEP_CHIPS.map { chipVal ->
                    BodyChipItem(
                        label = stringResource(R.string.body_chip_hours, chipVal.toInt()),
                        selected = selectedSleepChip == chipVal,
                        onClick = {
                            sleepHrs = chipVal
                            selectedSleepChip = chipVal
                        }
                    )
                },
                motionScale = motionScale
            )

            // Water row (0-12 glasses, 1 step)
            val waterLabel = stringResource(R.string.body_water_value, waterGlasses)
            val waterDesc = stringResource(R.string.body_water_slider_desc, waterGlasses)
            BodySliderSection(
                title = stringResource(R.string.body_water_label),
                valueText = waterLabel,
                value = waterGlasses.toFloat(),
                valueRange = BodyLogic.MIN_WATER_GLASSES.toFloat()..BodyLogic.MAX_WATER_GLASSES.toFloat(),
                steps = 11,
                sliderContentDesc = waterDesc,
                onValueChange = { raw ->
                    waterGlasses = raw.roundToInt()
                    selectedWaterChip = null
                },
                chips = BodyLogic.WATER_CHIPS.map { chipVal ->
                    BodyChipItem(
                        label = chipVal.toString(),
                        selected = selectedWaterChip == chipVal,
                        onClick = {
                            waterGlasses = chipVal
                            selectedWaterChip = chipVal
                        }
                    )
                },
                motionScale = motionScale
            )

            // Exercise row (0-120 min, 5 step)
            val exerciseLabel = stringResource(R.string.body_exercise_value, exerciseMin)
            val exerciseDesc = stringResource(R.string.body_exercise_slider_desc, exerciseMin)
            BodySliderSection(
                title = stringResource(R.string.body_exercise_label),
                valueText = exerciseLabel,
                value = exerciseMin.toFloat(),
                valueRange = BodyLogic.MIN_EXERCISE_MIN.toFloat()..BodyLogic.MAX_EXERCISE_MIN.toFloat(),
                steps = 23, // (120 / 5) - 1
                sliderContentDesc = exerciseDesc,
                onValueChange = { raw ->
                    exerciseMin = ((raw / 5f).roundToInt() * 5).coerceIn(
                        BodyLogic.MIN_EXERCISE_MIN,
                        BodyLogic.MAX_EXERCISE_MIN
                    )
                    selectedExerciseChip = null
                },
                chips = BodyLogic.EXERCISE_CHIPS.map { chipVal ->
                    BodyChipItem(
                        label = stringResource(R.string.body_chip_min, chipVal),
                        selected = selectedExerciseChip == chipVal,
                        onClick = {
                            exerciseMin = chipVal
                            selectedExerciseChip = chipVal
                        }
                    )
                },
                motionScale = motionScale
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
                Button(
                    onClick = {
                        if (isSaving) return@Button
                        isSaving = true
                        scope.launch {
                            try {
                                val (entity, delta) = BodyRepository.upsertCheckIn(
                                    context = context,
                                    date = date,
                                    sleepHrs = sleepHrs,
                                    waterGlasses = waterGlasses,
                                    exerciseMin = exerciseMin
                                )
                                val toastMsg = if (isEditingExisting) {
                                    context.getString(R.string.body_updated_toast, entity.xpAwarded)
                                } else {
                                    context.getString(R.string.body_saved_toast, entity.xpAwarded)
                                }
                                Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                                onSaved(entity, delta)
                                onDismiss()
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (isEditingExisting) stringResource(R.string.body_update_cta)
                        else stringResource(R.string.body_save_cta)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private data class BodyChipItem(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BodySliderSection(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    sliderContentDesc: String,
    onValueChange: (Float) -> Unit,
    chips: List<BodyChipItem>,
    motionScale: Float
) {
    val palette = LocalLockedInPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = sliderContentDesc }
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            chips.forEach { chip ->
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed && motionScale > 0f) 0.94f else 1f,
                    animationSpec = tween(durationMillis = if (motionScale <= 0f) 0 else 90),
                    label = "body_chip_scale"
                )
                FilterChip(
                    selected = chip.selected,
                    onClick = chip.onClick,
                    label = { Text(chip.label) },
                    interactionSource = interactionSource,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                )
            }
        }
    }
}

internal fun formatSleepHours(hours: Float): String =
    if (hours % 1f == 0f) "${hours.toInt()}h" else "${hours}h"
