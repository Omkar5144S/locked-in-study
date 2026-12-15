package app.omkar.lockedin.nativeui.ui.ai.companion

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.StudyVideo
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

private enum class CompanionSubTab(val label: String) {
    ROADMAP("Roadmap"),
    WHITEBOARD("Whiteboard")
}

private object CompanionRoadmapStore {
    private const val PREFS = "lockedin_ai_companion_prefs"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadCompleted(prefs: SharedPreferences, videoId: String): Set<String> =
        prefs.getStringSet("done_$videoId", emptySet())?.toSet() ?: emptySet()

    fun saveCompleted(prefs: SharedPreferences, videoId: String, ids: Set<String>) {
        prefs.edit().putStringSet("done_$videoId", ids).apply()
    }
}

/**
 * Integrated Split-Study AI Guide drawer combining Pillar 2 (Socratic & Feynman
 * Interactive Whiteboard with 1-attempt Hint/Reveal escape hatch) and Pillar 3
 * (Smart Long-Video Cutter & Study Roadmap with one-tap timestamp seek).
 */
@Composable
fun AiCompanionDrawer(
    video: StudyVideo,
    onSeek: (Float) -> Unit,
    onCompanionSignal: (CompanionZone, CompanionMood, String?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val prefs = remember(context) { CompanionRoadmapStore.prefs(context) }

    var subTab by remember(video.id) { mutableStateOf(CompanionSubTab.ROADMAP) }
    val roadmap = remember(video.id, video.durationSec) {
        VideoRoadmapPlanner.buildRoadmap(
            videoId = video.id,
            title = video.title,
            subject = video.subject,
            durationSec = if (video.durationSec > 0) video.durationSec else 3600
        )
    }
    var completedIds by remember(video.id) {
        mutableStateOf(CompanionRoadmapStore.loadCompleted(prefs, video.id))
    }

    val deck = remember(video.id, video.title, video.subject) {
        SocraticWhiteboardEngine.buildDeck(video.title, video.subject)
    }
    var stepIndex by remember(video.id) { mutableIntStateOf(0) }
    var stepStates by remember(video.id) {
        mutableStateOf(deck.steps.map { SocraticStepState() })
    }
    var draftAnswer by remember(video.id, stepIndex) {
        mutableStateOf(stepStates.getOrNull(stepIndex)?.lastAnswer.orEmpty())
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompanionSubTab.entries.forEach { tab ->
                val selected = subTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Color(0xFF0284C7) else palette.elevated)
                        .clickable {
                            subTab = tab
                            if (tab == CompanionSubTab.WHITEBOARD) {
                                onCompanionSignal(CompanionZone.WHITEBOARD_STEP, CompanionMood.EXPLAINING, null)
                            } else {
                                onCompanionSignal(CompanionZone.ROADMAP_NEXT, CompanionMood.ROADMAP, null)
                            }
                        }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        if (subTab == CompanionSubTab.ROADMAP) {
            val summary = VideoRoadmapPlanner.summarizeProgress(roadmap, completedIds)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.elevated)
                    .padding(Dimens.space2),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chunked Study Roadmap",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${summary.doneCount}/${summary.totalCount} (${summary.percent}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF34D399),
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { summary.percent / 100f },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    color = Color(0xFF34D399),
                    trackColor = palette.border
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(roadmap.blocks, key = { it.id }) { block ->
                    val done = block.id in completedIds
                    val isRecall = block.type == RoadmapBlockType.ACTIVE_RECALL
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (isRecall) Color(0x22FBBF24) else palette.elevated)
                            .border(
                                1.dp,
                                if (done) Color(0xFF34D399) else if (isRecall) Color(0x66FBBF24) else palette.border,
                                RoundedCornerShape(Dimens.radiusSm)
                            )
                            .padding(8.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = done,
                            onCheckedChange = { checked ->
                                val next = if (checked) completedIds + block.id else completedIds - block.id
                                completedIds = next
                                CompanionRoadmapStore.saveCompleted(prefs, video.id, next)
                                if (checked) {
                                    onCompanionSignal(
                                        CompanionZone.ROADMAP_NEXT,
                                        CompanionMood.CELEBRATING,
                                        "Shabash! ${block.rangeLabel} block locked in!"
                                    )
                                }
                            }
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = block.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${block.rangeLabel} · ${block.focusHint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!isRecall) {
                                    OutlinedButton(
                                        onClick = {
                                            onSeek(block.startSec.toFloat())
                                            onCompanionSignal(
                                                CompanionZone.VIDEO_PAUSE,
                                                CompanionMood.EXPLAINING,
                                                "Jumped to ${VideoRoadmapPlanner.formatTimestamp(block.startSec)}!"
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("Jump ${VideoRoadmapPlanner.formatTimestamp(block.startSec)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            subTab = CompanionSubTab.WHITEBOARD
                                            onCompanionSignal(CompanionZone.RECALL_GATE, CompanionMood.THINKING, null)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("Open Feynman Gate", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val step = deck.steps[stepIndex]
            val st = stepStates[stepIndex]
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Text(
                    text = "${step.badge} (${stepIndex + 1}/${deck.steps.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF38BDF8),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )

                // Visual Diagram Canvas (never a wall of text)
                WhiteboardDiagramCanvas(
                    kind = step.diagramKind,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(Color(0xFF090D16))
                        .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                )

                // Formula callout
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(Color(0x1F38BDF8))
                        .border(1.dp, Color(0x4D38BDF8), RoundedCornerShape(Dimens.radiusSm))
                        .padding(8.dp)
                ) {
                    Text(
                        text = step.formula,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = Color(0xFFE0F2FE)
                    )
                }

                Text(
                    text = step.callout,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                // Active-Recall Gate
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(Color(0x1E6366F1))
                        .border(1.dp, Color(0x55818CF8), RoundedCornerShape(Dimens.radiusSm))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Active-Recall Gate",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFC7D2FE)
                    )
                    Text(
                        text = step.gate.prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                    OutlinedTextField(
                        value = draftAnswer,
                        onValueChange = { draftAnswer = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Explain in 1 line...") },
                        maxLines = 2
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                val (updated, result) = SocraticWhiteboardEngine.submitAttempt(st, step.gate, draftAnswer)
                                stepStates = stepStates.toMutableList().apply { set(stepIndex, updated) }
                                if (result.passed) {
                                    onCompanionSignal(CompanionZone.WHITEBOARD_STEP, CompanionMood.CELEBRATING, null)
                                } else {
                                    onCompanionSignal(CompanionZone.RECALL_GATE, CompanionMood.HINT, null)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Check")
                        }
                        if (st.escapeHatchReady) {
                            OutlinedButton(
                                onClick = {
                                    val updated = SocraticWhiteboardEngine.unlockHint(st)
                                    stepStates = stepStates.toMutableList().apply { set(stepIndex, updated) }
                                }
                            ) {
                                Text("Hint")
                            }
                        }
                    }

                    if (st.feedback.isNotBlank()) {
                        Text(
                            text = st.feedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (st.unlocked) Color(0xFF6EE7B7) else Color(0xFFFDE68A)
                        )
                    }
                    if (st.hintShown) {
                        Text(
                            text = "Hint: ${step.gate.hint}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFDE68A)
                        )
                    }
                    if (st.revealed) {
                        Text(
                            text = "Answer: ${step.gate.revealAnswer}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA7F3D0)
                        )
                    }
                    if (st.escapeHatchReady) {
                        OutlinedButton(
                            onClick = {
                                val updated = SocraticWhiteboardEngine.revealAndUnlock(st)
                                stepStates = stepStates.toMutableList().apply { set(stepIndex, updated) }
                                onCompanionSignal(
                                    CompanionZone.WHITEBOARD_STEP,
                                    CompanionMood.EXPLAINING,
                                    "Answer unlocked! Chalo next step pe."
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reveal & Unlock Next")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (stepIndex > 0) stepIndex-- },
                        enabled = stepIndex > 0,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Prev")
                    }
                    Button(
                        onClick = {
                            if (stepIndex < deck.steps.lastIndex) {
                                stepIndex++
                                onCompanionSignal(CompanionZone.WHITEBOARD_STEP, CompanionMood.EXPLAINING, null)
                            } else {
                                subTab = CompanionSubTab.ROADMAP
                                onCompanionSignal(CompanionZone.ROADMAP_NEXT, CompanionMood.CELEBRATING, null)
                            }
                        },
                        enabled = st.unlocked,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (stepIndex < deck.steps.lastIndex) "Next Step" else "Finish")
                    }
                }
            }
        }
    }
}

@Composable
private fun WhiteboardDiagramCanvas(kind: WhiteboardDiagramKind, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        when (kind) {
            WhiteboardDiagramKind.INCLINE -> {
                val ramp = Path().apply {
                    moveTo(w * 0.10f, h * 0.86f)
                    lineTo(w * 0.88f, h * 0.86f)
                    lineTo(w * 0.88f, h * 0.18f)
                    close()
                }
                drawPath(ramp, color = Color(0x2238BDF8))
                drawPath(ramp, color = Color(0xFF38BDF8), style = Stroke(width = 3f))
                drawCircle(color = Color(0x44818CF8), radius = h * 0.18f, center = Offset(w * 0.56f, h * 0.44f))
                drawCircle(color = Color(0xFFA5B4FC), radius = h * 0.18f, center = Offset(w * 0.56f, h * 0.44f), style = Stroke(width = 3f))
                drawLine(Color(0xFFF87171), Offset(w * 0.56f, h * 0.44f), Offset(w * 0.56f, h * 0.84f), strokeWidth = 3f, pathEffect = dash)
                drawLine(Color(0xFF34D399), Offset(w * 0.59f, h * 0.60f), Offset(w * 0.72f, h * 0.49f), strokeWidth = 3.5f)
            }
            WhiteboardDiagramKind.SPHERE -> {
                drawCircle(Color(0x33FBBF24), radius = h * 0.22f, center = Offset(w * 0.5f, h * 0.5f))
                drawCircle(Color(0xFFFBBF24), radius = h * 0.22f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = 3f))
                drawCircle(Color(0xFF38BDF8), radius = h * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = 3f, pathEffect = dash))
                drawLine(Color(0xFF34D399), Offset(w * 0.5f, h * 0.5f), Offset(w * 0.78f, h * 0.5f), strokeWidth = 3f)
                drawLine(Color(0xFF34D399), Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.10f), strokeWidth = 3f)
            }
            WhiteboardDiagramKind.GRAPH -> {
                drawLine(Color.White.copy(alpha = 0.45f), Offset(w * 0.12f, h * 0.84f), Offset(w * 0.90f, h * 0.84f), strokeWidth = 2.5f)
                drawLine(Color.White.copy(alpha = 0.45f), Offset(w * 0.12f, h * 0.14f), Offset(w * 0.12f, h * 0.84f), strokeWidth = 2.5f)
                val curve = Path().apply {
                    moveTo(w * 0.12f, h * 0.84f)
                    lineTo(w * 0.45f, h * 0.26f)
                    quadraticTo(w * 0.64f, h * 0.42f, w * 0.86f, h * 0.74f)
                }
                drawPath(curve, color = Color(0xFF38BDF8), style = Stroke(width = 4f))
                drawCircle(Color(0xFF34D399), radius = 6f, center = Offset(w * 0.45f, h * 0.26f))
            }
            WhiteboardDiagramKind.CAUSE_EFFECT -> {
                val boxY = h * 0.28f
                val boxH = h * 0.44f
                drawRoundRect(Color(0x3338BDF8), Offset(w * 0.08f, boxY), Size(w * 0.22f, boxH), CornerRadius(14f, 14f))
                drawRoundRect(Color(0xFF38BDF8), Offset(w * 0.08f, boxY), Size(w * 0.22f, boxH), CornerRadius(14f, 14f), style = Stroke(2.5f))
                drawLine(Color(0xFF34D399), Offset(w * 0.31f, h * 0.5f), Offset(w * 0.39f, h * 0.5f), strokeWidth = 3.5f)
                drawRoundRect(Color(0x446366F1), Offset(w * 0.40f, h * 0.22f), Size(w * 0.22f, h * 0.56f), CornerRadius(16f, 16f))
                drawRoundRect(Color(0xFF818CF8), Offset(w * 0.40f, h * 0.22f), Size(w * 0.22f, h * 0.56f), CornerRadius(16f, 16f), style = Stroke(2.5f))
                drawLine(Color(0xFF34D399), Offset(w * 0.63f, h * 0.5f), Offset(w * 0.71f, h * 0.5f), strokeWidth = 3.5f)
                drawRoundRect(Color(0x3334D399), Offset(w * 0.72f, boxY), Size(w * 0.20f, boxH), CornerRadius(14f, 14f))
                drawRoundRect(Color(0xFF34D399), Offset(w * 0.72f, boxY), Size(w * 0.20f, boxH), CornerRadius(14f, 14f), style = Stroke(2.5f))
            }
        }
    }
}
