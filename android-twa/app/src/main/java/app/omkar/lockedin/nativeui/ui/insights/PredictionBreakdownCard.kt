package app.omkar.lockedin.nativeui.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application as LockedInApplication
import app.omkar.lockedin.nativeui.data.PyqBankLogic
import app.omkar.lockedin.nativeui.data.ClassLevelFilter
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.ReadinessPredictor
import app.omkar.lockedin.nativeui.data.ReadinessReport
import app.omkar.lockedin.nativeui.data.ReadinessTier
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun readinessColor(tier: ReadinessTier): Color = when (tier) {
    ReadinessTier.LOW -> CrimsonAlert
    ReadinessTier.MEDIUM -> AmberStreak
    ReadinessTier.GOOD -> EmeraldFocus
    ReadinessTier.EXCELLENT -> Color(0xFF10B981)
}

/**
 * Insights readiness breakdown card (Milestone B2).
 */
@Composable
fun PredictionBreakdownSection(
    onStartMock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var report by remember { mutableStateOf<ReadinessReport?>(null) }

    LaunchedEffect(Unit) {
        val imported = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getBoolean("syllabus_imported_jee_main", false)
        if (!imported) {
            report = null
            return@LaunchedEffect
        }
        val app = context.applicationContext as? LockedInApplication ?: return@LaunchedEffect
        report = withContext(Dispatchers.IO) {
            runCatching {
                val container = app.getContainer()
                val classConfig = ClassLevelFilter.readConfig(context)
                val subjects = container.syllabusRepository.getSubjects()
                val chapters = subjects.flatMap { container.syllabusRepository.getChapters(it.id) }
                    .filter { ClassLevelFilter.isVisible(it.classLevel, classConfig) }
                val aliases = container.syllabusRepository.getAliases()
                val questions = ClassLevelFilter.filterQuestions(
                    PyqBankStore.loadBundled(context), classConfig
                )
                val repoAcc = PyqBankLogic.chapterAccuracyFromRepo(container.pyqAttemptRepository, questions)
                val acc = repoAcc.ifEmpty { PyqBankLogic.chapterAccuracy(questions, PyqBankStore.getStats(context)) }
                ReadinessPredictor.compute(subjects, chapters, aliases, acc)
            }.getOrNull()
        }
    }

    val current = report ?: return
    val color = readinessColor(current.tier)
    val shape = RoundedCornerShape(Dimens.radiusMd)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SlateElevated)
            .border(1.dp, SlateBorder.copy(alpha = 0.5f), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Readiness",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = current.hint ?: "Weighted mastery from practised chapters",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Text(
                text = "${current.readinessPct}%",
                style = MaterialTheme.typography.headlineSmall,
                color = color,
                fontWeight = FontWeight.Bold
            )
        }

        current.perSubject.forEach { subj ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(subj.subjectName, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    "${subj.readinessPct}% (${subj.attemptedChapters}/${subj.totalChapters} ch)",
                    style = MaterialTheme.typography.labelMedium,
                    color = readinessColor(ReadinessPredictor.tierFor(subj.readinessPct))
                )
            }
        }

        if (current.strongest.isNotEmpty()) {
            Text("Strongest", style = MaterialTheme.typography.labelMedium, color = EmeraldFocus)
            current.strongest.forEach { ch ->
                Text(
                    "• ${ch.chapterName} (${ch.accuracyPct}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (current.weakest.isNotEmpty()) {
            Text("Weakest", style = MaterialTheme.typography.labelMedium, color = CrimsonAlert)
            current.weakest.forEach { ch ->
                Text(
                    "• ${ch.chapterName} (${ch.accuracyPct}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        TextButton(onClick = onStartMock) {
            Text("Do a mock to update")
        }
    }
}
