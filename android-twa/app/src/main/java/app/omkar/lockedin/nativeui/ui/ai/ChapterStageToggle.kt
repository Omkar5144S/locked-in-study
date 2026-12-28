package app.omkar.lockedin.nativeui.ui.ai

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.ChapterNudgeKind
import app.omkar.lockedin.nativeui.data.ChapterStage
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.launch

@Composable
fun ChapterStageToggle(
    chapterTitle: String,
    stage: ChapterStage,
    onSelectStage: (ChapterStage) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val stampScale = remember { Animatable(1f) }
    val stampRotateZ = remember { Animatable(0f) }
    val stageColor = when (stage) {
        ChapterStage.NOT_STARTED -> palette.textSecondary
        ChapterStage.LECTURES_DONE_PRACTICE_LEFT -> palette.secondary
        ChapterStage.REVISED -> palette.primary
    }
    val nudgeRes = when (stage.recommendedNudgeKind()) {
        ChapterNudgeKind.WATCH_LECTURE_1 -> R.string.chapter_stage_nudge_lecture
        ChapterNudgeKind.PRACTICE_PYQ_ERROR_BANK -> R.string.chapter_stage_nudge_practice
        ChapterNudgeKind.QUICK_REVISION -> R.string.chapter_stage_nudge_revision
    }
    val progressPct = (stage.progressCredit * 100f).toInt()
    val progressCd = stringResource(R.string.chapter_stage_progress_cd, chapterTitle, progressPct)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(Motion.SPACE_12),
        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = chapterTitle,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$progressPct%",
                style = MaterialTheme.typography.labelMedium,
                color = stageColor,
                fontWeight = FontWeight.Bold
            )
        }

        LinearProgressIndicator(
            progress = { stage.progressCredit },
            color = stageColor,
            trackColor = palette.border.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .semantics { contentDescription = progressCd }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChapterStage.entries.forEach { option ->
                val selected = option == stage
                val labelRes = when (option) {
                    ChapterStage.NOT_STARTED -> R.string.chapter_stage_not_started
                    ChapterStage.LECTURES_DONE_PRACTICE_LEFT -> R.string.chapter_stage_lectures_done
                    ChapterStage.REVISED -> R.string.chapter_stage_revised
                }
                val bg = if (selected) stageColor.copy(alpha = 0.16f) else palette.surface0
                val border = if (selected) stageColor else palette.border
                val fg = if (selected) stageColor else palette.textSecondary
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (option == ChapterStage.REVISED) {
                                Modifier.graphicsLayer {
                                    scaleX = stampScale.value
                                    scaleY = stampScale.value
                                    rotationZ = stampRotateZ.value
                                }
                            } else Modifier
                        )
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(Dimens.radiusSm))
                        .clickable {
                            if (option == ChapterStage.REVISED && !selected) {
                                haptics.stamp()
                                if (!reducedMotion) {
                                    scope.launch {
                                        stampScale.snapTo(1.5f)
                                        stampRotateZ.snapTo(-15f)
                                        val stampSpec = spring<Float>(stiffness = 300f, dampingRatio = 0.6f)
                                        launch { stampScale.animateTo(1f, stampSpec) }
                                        launch { stampRotateZ.animateTo(0f, stampSpec) }
                                    }
                                }
                            }
                            onSelectStage(option)
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Text(
            text = stringResource(nudgeRes),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}
