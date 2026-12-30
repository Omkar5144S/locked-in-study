package app.omkar.lockedin.nativeui.ui.examprep

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * v3.6.1 G1: Ghost Examiner simulated CBT test screen (P4 Exam Prep).
 * Compares live student pacing against a constant-rate ghost examiner bar, highlights
 * FailureMode traps, and scores off the main thread on Dispatchers.Default.
 * Strictly zero-recomposition GPU-isolated rendering via drawWithCache, graphicsLayer, offset.
 */
@Composable
fun GhostExaminerScreen(
    questions: List<GhostQuestion> = GhostExaminerEngine.DEFAULT_QUESTIONS,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val scope = rememberCoroutineScope()
    var state by remember(questions) { mutableStateOf(GhostExaminerEngine.createInitialState(questions)) }

    LaunchedEffect(state.isRunning, state.isSubmitted) {
        if (!state.isRunning || state.isSubmitted) return@LaunchedEffect
        while (state.isRunning && !state.isSubmitted && state.elapsedSeconds < state.totalDurationSeconds) {
            delay(1_000L)
            state = state.copy(elapsedSeconds = (state.elapsedSeconds + 1).coerceAtMost(state.totalDurationSeconds))
        }
        if (state.elapsedSeconds >= state.totalDurationSeconds && !state.isSubmitted) {
            val summary = GhostExaminerEngine.evaluateAsync(state)
            state = state.copy(isRunning = false, isSubmitted = true, summary = summary)
        }
    }

    val currentQ = state.currentQuestion
    val remainingMin = state.remainingSeconds / 60
    val remainingSec = state.remainingSeconds % 60
    val timerLabel = "%02d:%02d".format(remainingMin, remainingSec)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp)
            .semantics { contentDescription = "Ghost Examiner Screen" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ghost Examiner",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "Simulated CBT · ${state.answers.size}/${state.questions.size} answered · $timerLabel left",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            FilterChip(
                selected = state.isRunning,
                onClick = {
                    if (!state.isSubmitted) {
                        state = state.copy(isRunning = !state.isRunning)
                    }
                },
                label = { Text(if (state.isRunning) "Pause" else "Start") }
            )
        }

        // Student vs Ghost pacing bar (GPU drawWithCache + graphicsLayer + offset)
        val studentPace = state.studentProgressFraction
        val ghostPace = state.ghostProgressFraction
        val trackColor = palette.surface2
        val studentColor = EmeraldFocus
        val ghostColor = AmberStreak
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .offset { IntOffset.Zero }
                .graphicsLayer { clip = true }
                .drawWithCache {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    onDrawBehind {
                        drawRoundRect(trackColor, cornerRadius = corner)
                        if (ghostPace > 0f) {
                            drawRoundRect(
                                ghostColor.copy(alpha = 0.55f),
                                size = Size(size.width * ghostPace, size.height),
                                cornerRadius = corner
                            )
                        }
                        if (studentPace > 0f) {
                            drawRoundRect(
                                studentColor,
                                size = Size(size.width * studentPace, size.height * 0.65f),
                                cornerRadius = corner
                            )
                        }
                    }
                }
        )

        // Question palette chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.questions.forEachIndexed { idx, q ->
                val isMarked = q.id in state.markedForReview
                val isAnswered = q.id in state.answers
                FilterChip(
                    selected = idx == state.currentIndex,
                    onClick = { state = state.copy(currentIndex = idx) },
                    label = {
                        Text(
                            text = "${idx + 1}${if (isMarked) "*" else if (isAnswered) "✓" else ""}"
                        )
                    }
                )
            }
        }

        if (state.isSubmitted && state.summary != null) {
            val summary = state.summary!!
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface2.copy(alpha = 0.45f))
                    .border(1.dp, EmeraldFocus.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Score: ${summary.scoreMarks} / ${summary.maxMarks} (${(summary.accuracyFraction * 100f).roundToInt()}% acc)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldFocus
                )
                Text(
                    text = "${summary.correctCount} right · ${summary.wrongCount} wrong · ${summary.skippedCount} skipped",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
                if (summary.trippedModes.isNotEmpty()) {
                    Text(
                        text = "Traps tripped: ${summary.trippedModes.joinToString(", ") { MistakeDnaUiBuilder.formatModeName(it) }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonAlert
                    )
                }
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { state = GhostExaminerEngine.createInitialState(questions) }
            ) {
                Text("Retake Simulation")
            }
        } else if (currentQ != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface2.copy(alpha = 0.35f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Q${state.currentIndex + 1} · ${currentQ.subject}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                    currentQ.trapMode?.let { mode ->
                        Text(
                            text = mode.tripwireCue,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberStreak
                        )
                    }
                }
                Text(
                    text = currentQ.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
                currentQ.options.forEachIndexed { optIdx, optText ->
                    val selected = state.answers[currentQ.id] == optIdx
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (selected) palette.primary.copy(alpha = 0.16f) else palette.surface)
                            .border(
                                1.dp,
                                if (selected) palette.primary else palette.border,
                                RoundedCornerShape(Dimens.radiusSm)
                            )
                            .clickable {
                                state = GhostExaminerEngine.selectAnswer(state, currentQ.id, optIdx)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${'A' + optIdx}. $optText",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) palette.primary else palette.textPrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = { state = GhostExaminerEngine.toggleMarkForReview(state, currentQ.id) }
                ) {
                    Text(if (currentQ.id in state.markedForReview) "Unmark" else "Mark")
                }
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            val summary = GhostExaminerEngine.evaluateAsync(state)
                            state = state.copy(isRunning = false, isSubmitted = true, summary = summary)
                        }
                    }
                ) {
                    Text("Submit")
                }
            }
        }
    }
}
