package app.omkar.lockedin.nativeui.ui.body

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.data.db.BodyCheckInEntity
import app.omkar.lockedin.nativeui.data.BodyLogic
import app.omkar.lockedin.nativeui.data.BodyRepository
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInColors
import app.omkar.lockedin.nativeui.ui.theme.LockedInMotion
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * v3.3.0.4 Group 3: Body stats detail bottom sheet with wellness streak,
 * 7-day averages, animated 7-day mini bar charts (sleep / water / exercise),
 * interactive day tooltip, and edit-any-day support.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyDetailSheet(
    onDismiss: () -> Unit,
    onDataChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val motionScale = rememberMotionDurationScale()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val today = remember { LocalDate.now() }
    val todayKey = remember(today) { BodyLogic.formatDate(today) }
    val last7Dates = remember(today) { BodyLogic.recentDates(7, today) }

    var refreshTick by remember { mutableIntStateOf(0) }
    var rowsByDate by remember { mutableStateOf<Map<String, BodyCheckInEntity>>(emptyMap()) }
    var wellnessStreak by remember { mutableIntStateOf(0) }
    var selectedDate by remember { mutableStateOf(today) }
    var editDateKey by remember { mutableStateOf<String?>(null) }
    var barsEntered by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        val recent = BodyRepository.getRecent(context, 7, today)
        rowsByDate = recent.associateBy { it.date }
        wellnessStreak = BodyRepository.computeWellnessStreak(context, today)
        barsEntered = true
    }

    val todayEntry = rowsByDate[todayKey]
    val loggedRows = rowsByDate.values
    val avgSleep = if (loggedRows.isNotEmpty()) loggedRows.map { it.sleepHrs }.average().toFloat() else 0f
    val avgWater = if (loggedRows.isNotEmpty()) loggedRows.map { it.waterGlasses }.average().toFloat() else 0f
    val avgExercise = if (loggedRows.isNotEmpty()) loggedRows.map { it.exerciseMin }.average().toFloat() else 0f

    val selectedKey = BodyLogic.formatDate(selectedDate)
    val selectedEntry = rowsByDate[selectedKey]
    val isSelectedWeekend = selectedDate.dayOfWeek == DayOfWeek.SATURDAY || selectedDate.dayOfWeek == DayOfWeek.SUNDAY
    val streakColor = if (wellnessStreak >= 3) LockedInColors.EmeraldFocus else palette.textSecondary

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.body_detail_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Surface(
                    color = streakColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = streakColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.body_wellness_streak, wellnessStreak),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = streakColor
                        )
                    }
                }
            }

            // Summary card: today's XP + 7-day averages
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = palette.surface1)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.body_avg_7d_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = stringResource(R.string.body_today_xp, todayEntry?.xpAwarded ?: 0),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = LockedInColors.EmeraldFocus
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AvgStatPill(stringResource(R.string.body_sleep_label), "%.1fh".format(avgSleep))
                        AvgStatPill(stringResource(R.string.body_water_label), "%.1f gl".format(avgWater))
                        AvgStatPill(stringResource(R.string.body_exercise_label), "%.0fm".format(avgExercise))
                    }
                }
            }

            // 7-day mini bar charts x 3 rows
            Text(
                text = stringResource(R.string.body_chart_7d_header),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textSecondary
            )

            BodyMiniBarChartRow(
                title = stringResource(R.string.body_sleep_label),
                dates = last7Dates,
                todayKey = todayKey,
                selectedDate = selectedDate,
                values = last7Dates.map { rowsByDate[BodyLogic.formatDate(it)]?.sleepHrs },
                maxValue = 10f,
                barColor = MaterialTheme.colorScheme.primary,
                barsEntered = barsEntered,
                motionScale = motionScale,
                onSelectDate = { selectedDate = it }
            )

            BodyMiniBarChartRow(
                title = stringResource(R.string.body_water_label),
                dates = last7Dates,
                todayKey = todayKey,
                selectedDate = selectedDate,
                values = last7Dates.map { rowsByDate[BodyLogic.formatDate(it)]?.waterGlasses?.toFloat() },
                maxValue = 10f,
                barColor = LockedInColors.EmeraldFocus,
                barsEntered = barsEntered,
                motionScale = motionScale,
                onSelectDate = { selectedDate = it }
            )

            BodyMiniBarChartRow(
                title = stringResource(R.string.body_exercise_label),
                dates = last7Dates,
                todayKey = todayKey,
                selectedDate = selectedDate,
                values = last7Dates.map { rowsByDate[BodyLogic.formatDate(it)]?.exerciseMin?.toFloat() },
                maxValue = 60f,
                barColor = LockedInColors.AmberStreak,
                barsEntered = barsEntered,
                motionScale = motionScale,
                onSelectDate = { selectedDate = it }
            )

            // Selected day tooltip / detail row
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = palette.surface1)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (selectedKey == todayKey) {
                                "${stringResource(R.string.body_today_label)} · $selectedKey"
                            } else {
                                selectedKey
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        if (selectedEntry != null) {
                            Text(
                                text = "${formatSleepHours(selectedEntry.sleepHrs)} · ${stringResource(R.string.body_water_value, selectedEntry.waterGlasses)} · ${stringResource(R.string.body_exercise_value, selectedEntry.exerciseMin)} (+${selectedEntry.xpAwarded} XP)",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        } else {
                            Text(
                                text = if (isSelectedWeekend) {
                                    stringResource(R.string.body_weekend_missed_hint)
                                } else {
                                    stringResource(R.string.body_day_missed_hint)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    OutlinedButton(onClick = { editDateKey = selectedKey }) {
                        Text(
                            if (selectedEntry != null) stringResource(R.string.body_edit_day_cta)
                            else stringResource(R.string.body_log_day_cta)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.body_close))
                }
                Button(
                    onClick = { editDateKey = todayKey },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (todayEntry != null) stringResource(R.string.body_update_cta)
                        else stringResource(R.string.body_checkin_cta)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    editDateKey?.let { dateToEdit ->
        BodyCheckInSheet(
            date = dateToEdit,
            onDismiss = { editDateKey = null },
            onSaved = { _, _ ->
                refreshTick++
                onDataChanged()
            }
        )
    }
}

@Composable
private fun AvgStatPill(label: String, value: String) {
    val palette = LocalLockedInPalette.current
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun BodyMiniBarChartRow(
    title: String,
    dates: List<LocalDate>,
    todayKey: String,
    selectedDate: LocalDate,
    values: List<Float?>,
    maxValue: Float,
    barColor: Color,
    barsEntered: Boolean,
    motionScale: Float,
    onSelectDate: (LocalDate) -> Unit
) {
    val palette = LocalLockedInPalette.current
    val animDuration = if (motionScale <= 0f) 0 else LockedInMotion.duration(LockedInMotion.PROGRESS_BAR_FILL_MS, motionScale)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            dates.forEachIndexed { idx, date ->
                val raw = values[idx]
                val fraction = if (raw == null || maxValue <= 0f) 0f else (raw / maxValue).coerceIn(0f, 1f)
                val animatedFraction by animateFloatAsState(
                    targetValue = if (barsEntered) fraction else 0f,
                    animationSpec = tween(durationMillis = animDuration),
                    label = "body_bar_${title}_$idx"
                )
                val isToday = BodyLogic.formatDate(date) == todayKey
                val isSelected = date == selectedDate
                val dayLetter = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectDate(date) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.surface1)
                            .then(
                                if (isSelected) {
                                    Modifier.border(1.dp, barColor, RoundedCornerShape(4.dp))
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (raw != null && animatedFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((44f * animatedFraction).dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isToday) barColor else barColor.copy(alpha = 0.72f))
                            )
                        }
                    }
                    Text(
                        text = dayLetter,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isToday || isSelected) palette.textPrimary else palette.textSecondary
                    )
                }
            }
        }
    }
}
