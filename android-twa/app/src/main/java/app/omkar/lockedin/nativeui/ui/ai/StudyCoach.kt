package app.omkar.lockedin.nativeui.ui.ai

import android.content.Context
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ai.AiOfflinePolicy
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.data.PyqBankLogic
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.chapterAccuracyWithRepoFallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.omkar.lockedin.nativeui.data.PyqChapterAccuracy
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.tabular
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class StudyCoachInput(
    val last14DaysMinutes: Int,
    val subjectMinutes14d: Map<String, Int>,
    val daysSinceSubjectStudied: Map<String, Int>,
    val chapterAccuracies: List<PyqChapterAccuracy>,
    val streakDays: Int,
    val availableSubjects: List<String> = listOf("Physics", "Chemistry", "Maths", "Biology")
)

/** AI result plus an explicit failure message; offline is surfaced instead of a silent fallback. */
data class WeeklyCoachResult(
    val plan: WeeklyCoachPlan,
    val errorMessage: String? = null
)

data class CoachDayPlan(
    val dayLabel: String,
    val subject: String,
    val focusDetail: String,
    val targetMinutes: Int
)

data class WeeklyCoachPlan(
    val days: List<CoachDayPlan>,
    val usedAi: Boolean,
    val note: String = ""
)

object StudyCoachEngine {

    private val WEEK_DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    /**
     * Builds a strictly aggregate-only prompt (no notes, no mistake text, no personal info).
     */
    fun buildAggregatePrompt(input: StudyCoachInput): String {
        val avgDaily = (input.last14DaysMinutes / 14.0).toInt()
        val subjectLines = input.availableSubjects.joinToString("; ") { subj ->
            val mins = input.subjectMinutes14d[subj] ?: 0
            val gap = input.daysSinceSubjectStudied[subj]
            val gapStr = if (gap == null) "no recent sessions" else "$gap days ago"
            "$subj: ${mins}m (last: $gapStr)"
        }
        val pyqLines = input.chapterAccuracies
            .take(6)
            .joinToString("; ") { "${it.subject} - ${it.chapter}: ${it.accuracyPercent}% (${it.attempted} Qs)" }
            .ifBlank { "No PYQ attempts yet" }

        return buildString {
            appendLine("14-day total minutes: ${input.last14DaysMinutes} (avg ${avgDaily}m/day)")
            appendLine("Current streak: ${input.streakDays} days")
            appendLine("Subject split (14d): $subjectLines")
            appendLine("PYQ chapter accuracy: $pyqLines")
        }.trim()
    }

    /**
     * Deterministic rule-based 7-day plan used when no BYOK API key is configured
     * or when the network call fails.
     */
    fun buildRuleBasedPlan(input: StudyCoachInput): WeeklyCoachPlan {
        val weakChapters = input.chapterAccuracies
            .filter { it.attempted >= 2 && it.accuracyPercent < 65 }
            .sortedBy { it.accuracyPercent }
        val strongChapters = input.chapterAccuracies
            .filter { it.attempted >= 3 && it.accuracyPercent >= 80 }
            .sortedByDescending { it.accuracyPercent }
        val neglectedSubjects = input.availableSubjects
            .map { it to (input.daysSinceSubjectStudied[it] ?: 14) }
            .sortedByDescending { it.second }

        val dailyBase = ((input.last14DaysMinutes / 14).coerceIn(45, 120) / 15) * 15
        val candidates = mutableListOf<Triple<String, String, Int>>()

        weakChapters.take(3).forEach { ch ->
            candidates.add(
                Triple(
                    ch.subject,
                    "${ch.chapter} (weak, ${ch.accuracyPercent}% accuracy)",
                    (dailyBase + 15).coerceAtMost(120)
                )
            )
        }
        neglectedSubjects.forEach { (subj, daysAgo) ->
            if (daysAgo >= 5) {
                candidates.add(
                    Triple(
                        subj,
                        "Core revision (not studied in $daysAgo days)",
                        dailyBase
                    )
                )
            }
        }
        strongChapters.take(1).forEach { ch ->
            candidates.add(
                Triple(
                    ch.subject,
                    "${ch.chapter} (strong ${ch.accuracyPercent}%, light maintenance)",
                    45
                )
            )
        }

        // Fill remaining days with balanced subject rotation
        var idx = 0
        val subjects = input.availableSubjects.ifEmpty { listOf("Physics", "Chemistry", "Maths", "Biology") }
        while (candidates.size < 7) {
            val subj = subjects[idx % subjects.size]
            val mins = input.subjectMinutes14d[subj] ?: 0
            val detail = if (mins == 0) "Concept + 15 PYQs (fresh start)" else "Mixed PYQ drill & revision"
            candidates.add(Triple(subj, detail, dailyBase))
            idx++
        }

        val days = WEEK_DAYS.mapIndexed { i, day ->
            val (subj, detail, mins) = candidates[i]
            CoachDayPlan(
                dayLabel = day,
                subject = subj,
                focusDetail = detail,
                targetMinutes = mins
            )
        }
        return WeeklyCoachPlan(
            days = days,
            usedAi = false,
            note = "Rule-based plan from your 14-day study & PYQ stats"
        )
    }

    fun parseAiPlan(rawText: String, fallback: WeeklyCoachPlan): WeeklyCoachPlan {
        val parsed = rawText.lines()
            .mapNotNull { line ->
                val clean = line.trim().trimStart('-', '*', '•').trim()
                if (clean.isBlank()) return@mapNotNull null
                val parts = clean.split("|").map { it.trim() }
                if (parts.size < 4) return@mapNotNull null
                val day = parts[0].take(3).replaceFirstChar { it.uppercase() }
                val subject = parts[1].ifBlank { "Study" }
                val detail = parts[2].ifBlank { "Focused revision" }
                val mins = Regex("""(\d+)""").find(parts[3])?.groupValues?.get(1)?.toIntOrNull() ?: 60
                CoachDayPlan(
                    dayLabel = day,
                    subject = subject,
                    focusDetail = detail,
                    targetMinutes = mins.coerceIn(15, 180)
                )
            }
        return if (parsed.size >= 5) {
            WeeklyCoachPlan(
                days = parsed.take(7),
                usedAi = true,
                note = "Personalized by your BYOK AI coach (aggregate stats only)"
            )
        } else {
            fallback
        }
    }
}

object StudyCoachRepository {

    suspend fun collectInput(context: Context): StudyCoachInput {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dailyMap = StudyHistoryStore.getDailyMinutesMap(context)
        val allSessions = StudyHistoryStore.getAllSessionsByDate(context)
        val cal = Calendar.getInstance()

        var total14d = 0
        val subjectMins = mutableMapOf<String, Int>()
        val lastStudiedDaysAgo = mutableMapOf<String, Int>()

        for (daysAgo in 0 until 14) {
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val key = fmt.format(c.time)
            total14d += dailyMap[key] ?: 0
            val sessions = allSessions[key].orEmpty()
            for (s in sessions) {
                val subj = s.subject.trim().ifBlank { "General" }
                subjectMins[subj] = (subjectMins[subj] ?: 0) + s.minutes
                if (subj !in lastStudiedDaysAgo) {
                    lastStudiedDaysAgo[subj] = daysAgo
                }
            }
        }

        val pyqQuestions = PyqBankStore.loadBundled(context)
        val accuracies = withContext(Dispatchers.IO) { chapterAccuracyWithRepoFallback(context, pyqQuestions) }
        val streak = StudyHistoryStore.computeCurrentStreak(dailyMap)

        return StudyCoachInput(
            last14DaysMinutes = total14d,
            subjectMinutes14d = subjectMins,
            daysSinceSubjectStudied = lastStudiedDaysAgo,
            chapterAccuracies = accuracies,
            streakDays = streak
        )
    }

    suspend fun generatePlanResult(context: Context): WeeklyCoachResult {
        val input = collectInput(context)
        val fallback = StudyCoachEngine.buildRuleBasedPlan(input)
        val config = ByokVault.getConfigAsync(context)
        if (!config.isConfigured) {
            return WeeklyCoachResult(fallback, null)
        }
        val prompt = StudyCoachEngine.buildAggregatePrompt(input)
        val streamed = StringBuilder()
        val streamErr = runCatching {
            AiRestClient.streamFlow(
                config = config,
                systemPrompt = "You are a concise JEE/NEET weekly study planner. Return a clear day-by-day plan.",
                userPrompt = prompt,
                maxOutputTokens = 700
            ).collect { chunk -> streamed.append(chunk) }
        }.exceptionOrNull()
        val response = if (streamErr == null && streamed.isNotBlank()) {
            app.omkar.lockedin.nativeui.ai.AiRestResponse(ok = true, text = streamed.toString().trim(), httpCode = 200)
        } else {
            AiRestClient.generateWeeklyPlan(config, prompt)
        }
        return if (response.ok && response.text.isNotBlank()) {
            WeeklyCoachResult(StudyCoachEngine.parseAiPlan(response.text, fallback), null)
        } else {
            WeeklyCoachResult(
                fallback,
                AiOfflinePolicy.messageFor(response, fallback = "Request failed.")
            )
        }
    }

    suspend fun generatePlan(context: Context): WeeklyCoachPlan = generatePlanResult(context).plan
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyCoachCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val scope = rememberCoroutineScope()
    var plan by remember { mutableStateOf<WeeklyCoachPlan?>(null) }
    var lastSuccessfulPlan by remember { mutableStateOf<WeeklyCoachPlan?>(null) }
    var coachError by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }

    fun generate() {
        if (isLoading) return
        isLoading = true
        coachError = null
        scope.launch {
            try {
                val result = StudyCoachRepository.generatePlanResult(context)
                if (result.errorMessage == null) {
                    lastSuccessfulPlan = result.plan
                    plan = result.plan
                    showSheet = true
                } else {
                    plan = lastSuccessfulPlan ?: result.plan
                    coachError = result.errorMessage
                }
            } catch (_: CancellationException) {
                coachError = null
            } finally {
                isLoading = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.StudyCoachEmerald.copy(alpha = 0.08f))
            .border(
                1.dp,
                app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.StudyCoachEmerald.copy(alpha = 0.40f),
                RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Study Coach",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Turns 14-day focus & PYQ accuracy into a weekly plan",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = { generate() },
                enabled = !isLoading,
                shape = RoundedCornerShape(Dimens.radiusSm),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null, // decorative
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.coach_plan_my_week))
                }
            }
        }
    }

    coachError?.let { message ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.error,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { generate() }, enabled = !isLoading) {
                Text(AiOfflinePolicy.RETRY)
            }
        }
    }

    val activePlan = plan
    if (showSheet && activePlan != null) {
        GlassModalBottomSheet(onDismissRequest = { showSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "This week",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                SenseiMarkdownText(
                    markdown = activePlan.note,
                    textColor = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                activePlan.days.forEach { day ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.surface2)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = day.dayLabel,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = palette.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(34.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            SenseiMarkdownText(
                                markdown = "${day.subject} · ${day.focusDetail}",
                                textColor = palette.textPrimary
                            )
                        }
                        Text(
                            text = "${day.targetMinutes} min",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = palette.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.focus_done))
                }
            }
        }
    }
}
