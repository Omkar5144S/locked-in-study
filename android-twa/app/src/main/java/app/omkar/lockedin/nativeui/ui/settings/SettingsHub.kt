package app.omkar.lockedin.nativeui.ui.settings
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.omkar.lockedin.BuildConfig
import app.omkar.lockedin.CrashLogger
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.AccountSyncManager
import app.omkar.lockedin.nativeui.data.AccountSyncState
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.FocusGoalLogic
import app.omkar.lockedin.nativeui.data.SigningSha1Helper
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.data.db.SyllabusSubjectEntity
import app.omkar.lockedin.data.db.SyllabusChapterEntity
import app.omkar.lockedin.data.db.SyllabusTopicEntity
import app.omkar.lockedin.data.db.ChapterAliasEntity
import app.omkar.lockedin.Application as LockedInApplication
import app.omkar.lockedin.nativeui.data.ChapterNormalizer
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import org.json.JSONObject
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.LockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.tactileSheetEntrance
import androidx.core.content.edit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHub(
    onOpenAccount: () -> Unit,
    onOpenStudy: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenData: () -> Unit,
    onOpenAbout: () -> Unit,
    onAiAssistantChanged: () -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showCloudSyncDialog by remember { mutableStateOf(false) }
    var showSyllabusDialog by remember { mutableStateOf(false) }
    val driveSyncState by app.omkar.lockedin.nativeui.data.SyncRepository.uiState.collectAsStateWithLifecycle()
    var showAiAssistant by remember { mutableStateOf(false) }
    var showSenseiSettings by remember { mutableStateOf(false) }
    var showStudyPods by remember { mutableStateOf(false) }
    var showSyllabusGapDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showStudyPlanDialog by remember { mutableStateOf(false) }
    var senseiLang by remember {
        mutableStateOf(
            context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                .getString(app.omkar.lockedin.nativeui.ai.SenseiPrompts.KEY_SENSEI_LANGUAGE, app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_AUTO)
                ?: app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_AUTO
        )
    }
    var calendarSummary by remember { mutableStateOf("Tap to check upcoming classes/exams (read-only)") }
    val calendarPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                val suggestion = withContext(Dispatchers.IO) {
                    val events = app.omkar.lockedin.nativeui.data.CalendarSyncLogic.readUpcomingEvents(context, daysAhead = 7)
                    app.omkar.lockedin.nativeui.data.CalendarSyncLogic.suggestSlotBefore(events)
                }
                calendarSummary = suggestion?.headline ?: "No upcoming study events in the next 7 days"
            }
        } else {
            calendarSummary = "Calendar permission denied"
        }
    }
    var goalMinutes by remember { mutableIntStateOf(FocusGoalLogic.DEFAULT_MINUTES) }
    LaunchedEffect(context) {
        goalMinutes = withContext(Dispatchers.IO) {
            context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(FocusGoalLogic.PREFS_KEY_MINUTES, FocusGoalLogic.DEFAULT_MINUTES)
        }
    }
    var goalHoursText by remember { mutableStateOf((goalMinutes / 60).toString()) }
    val aiKeyConnected = remember(context) {
        app.omkar.lockedin.nativeui.ai.AiKeyStore(context).activeProvider() != null
    }
    var syllabusImported by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        syllabusImported = withContext(Dispatchers.IO) {
            context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("syllabus_imported_jee_main", false)
        }
    }
    var syllabusMessage by remember { mutableStateOf<String?>(null) }
    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileSheetEntrance()
                .verticalScroll(rememberScrollState())
                .padding(start = Dimens.space5, end = Dimens.space5, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.padding(bottom = Dimens.space4)
            )

            SettingsCard(stringResource(R.string.card_account), AccountSummary(), Icons.Rounded.Person, onOpenAccount, palette)
            SettingsCard(
                "Cloud Sync",
                driveSyncState.message,
                Icons.Rounded.Notifications,
                { showCloudSyncDialog = true },
                palette
            )
            SettingsCard(stringResource(R.string.card_study), StudySummary(), Icons.Rounded.Book, onOpenStudy, palette)
            SettingsCard("Syllabus", if (syllabusImported) "JEE Main syllabus (48 chapters)" else "Import JEE Main syllabus", Icons.Rounded.Book, { showSyllabusDialog = true }, palette)
            // Milestone H7: Syllabus Gap Finder (F7) entry.
            SettingsCard(
                "Find gaps in syllabus",
                "Compare syllabus text/PDF against your tracked chapters",
                Icons.Rounded.Book,
                { showSyllabusGapDialog = true },
                palette
            )
            SettingsCard(stringResource(R.string.card_focus), FocusSummary(), Icons.Rounded.Timer, onOpenFocus, palette)
            // Milestone D12: weekly goal target (5-40h, adaptive with exam proximity).
            SettingsCard(
                "Weekly focus goal",
                "${FocusGoalLogic.formatHours(goalMinutes)} · adaptive with exam proximity",
                Icons.Rounded.Timer,
                {
                    goalHoursText = (goalMinutes / 60).toString()
                    showGoalDialog = true
                },
                palette
            )
            // Milestone L14: Sensei card (replaces "AI Assistant" title, keeps BYOK config inside).
            SettingsCard(
                "Sensei",
                if (aiKeyConnected) "Proactive plans + AI key connected" else "Weekly plans, patterns & exam nudges",
                Icons.Rounded.Info,
                { showSenseiSettings = true },
                palette
            )
            val senseiLangLabel = when (senseiLang) {
                app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_EN -> "English"
                app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_HI -> "हिंदी"
                else -> "Auto (NEET→हिंदी, JEE→EN)"
            }
            SettingsCard(
                "Sensei language",
                senseiLangLabel,
                Icons.Rounded.Info,
                {
                    val next = when (senseiLang) {
                        app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_AUTO -> app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_EN
                        app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_EN -> app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_HI
                        else -> app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_AUTO
                    }
                    senseiLang = next
                    context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit { putString(app.omkar.lockedin.nativeui.ai.SenseiPrompts.KEY_SENSEI_LANGUAGE, next) }
                },
                palette
            )
            SettingsCard(
                "Study Plan",
                "Full-syllabus monthly roadmap & weekly checkpoints",
                Icons.Rounded.Book,
                { showStudyPlanDialog = true },
                palette
            )
            // Milestone H1: Study Pods (F1) entry.
            SettingsCard(
                "Study Pods",
                "Small async check-in groups (3-5 members)",
                Icons.Rounded.Person,
                { showStudyPods = true },
                palette
            )
            // Milestone K5: Calendar Sync (read-only study event detector).
            SettingsCard(
                "Calendar Sync",
                calendarSummary,
                Icons.Rounded.Notifications,
                {
                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.READ_CALENDAR
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        scope.launch {
                            val suggestion = withContext(Dispatchers.IO) {
                                val events = app.omkar.lockedin.nativeui.data.CalendarSyncLogic.readUpcomingEvents(context, daysAhead = 7)
                                app.omkar.lockedin.nativeui.data.CalendarSyncLogic.suggestSlotBefore(events)
                            }
                            calendarSummary = suggestion?.headline ?: "No upcoming study events in the next 7 days"
                        }
                    } else {
                        calendarPermissionLauncher.launch(android.Manifest.permission.READ_CALENDAR)
                    }
                },
                palette
            )
            SettingsCard(stringResource(R.string.card_appearance), AppearanceSummary(), Icons.Rounded.Palette, onOpenAppearance, palette)
            SettingsCard(stringResource(R.string.card_notifications), NotificationsSummary(), Icons.Rounded.Notifications, onOpenNotifications, palette)
            SettingsCard(stringResource(R.string.card_data), DataSummary(), Icons.Rounded.Info, onOpenData, palette)
            SettingsCard(stringResource(R.string.card_about), AboutSummary(), Icons.Rounded.Info, onOpenAbout, palette)
        }
    }
    if (showCloudSyncDialog) {
        CloudSyncDialog(
            palette = palette,
            onDismiss = { showCloudSyncDialog = false }
        )
    }
    if (showSenseiSettings) {
        SenseiSettingsDialog(
            palette = palette,
            aiKeyConnected = aiKeyConnected,
            onOpenAiKeyConfig = {
                showSenseiSettings = false
                showAiAssistant = true
            },
            onDismiss = { showSenseiSettings = false }
        )
    }
    if (showAiAssistant) {
        ByokOnboardingDialog(
            onDismiss = { showAiAssistant = false },
            onChanged = onAiAssistantChanged
        )
    }
    if (showStudyPods) {
        GlassModalBottomSheet(onDismissRequest = { showStudyPods = false }) {
            app.omkar.lockedin.nativeui.ui.pods.StudyPodsDialogContent(
                onDismiss = { showStudyPods = false }
            )
        }
    }
    if (showSyllabusGapDialog) {
        SyllabusGapDialog(onDismiss = { showSyllabusGapDialog = false })
    }
    // Milestone D12: weekly goal editor.
    if (showGoalDialog) {
        GlassAlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Weekly focus goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Target hours per week (5-40). Auto-scales with exam proximity.")
                    OutlinedTextField(
                        value = goalHoursText,
                        onValueChange = { goalHoursText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Hours") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val hours = goalHoursText.toIntOrNull() ?: (FocusGoalLogic.DEFAULT_MINUTES / 60)
                    goalMinutes = FocusGoalLogic.sanitizeTarget(hours * 60)
                    context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit { putInt(FocusGoalLogic.PREFS_KEY_MINUTES, goalMinutes); putString(FocusGoalLogic.PREFS_KEY_MODE, FocusGoalLogic.MODE_ADAPTIVE) }
                    showGoalDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") }
            }
        )
    }
    if (showSyllabusDialog) {
        GlassAlertDialog(
            onDismissRequest = { showSyllabusDialog = false },
            title = { Text("Syllabus") },
            text = { Text(if (syllabusImported) "Syllabus: JEE Main (48 chapters)" else "Import the bundled JEE Main syllabus.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                val app = context.applicationContext as LockedInApplication
                                val db = app.getContainer().database
                                val root = JSONObject(context.assets.open("syllabus/jee_main.json").bufferedReader().use { it.readText() })
                                val subjectRows = mutableListOf<SyllabusSubjectEntity>()
                                val chapterRows = mutableListOf<SyllabusChapterEntity>()
                                val topicRows = mutableListOf<SyllabusTopicEntity>()
                                val aliasRows = mutableListOf<ChapterAliasEntity>()
                                val subjects = root.getJSONArray("subjects")
                                for (si in 0 until subjects.length()) {
                                    val s = subjects.getJSONObject(si); val sid = s.getString("id")
                                    subjectRows += SyllabusSubjectEntity(sid, root.getString("examId"), s.getString("name"), si)
                                    val chapters = s.getJSONArray("chapters")
                                    for (ci in 0 until chapters.length()) {
                                        val c = chapters.getJSONObject(ci); val cid = c.getString("id")
                                        chapterRows += SyllabusChapterEntity(cid, sid, c.getString("name"), cid, c.getDouble("weight").toFloat(), ci)
                                        val topics = c.getJSONArray("topics")
                                        for (ti in 0 until topics.length()) topicRows += SyllabusTopicEntity("${cid}_$ti", cid, topics.getString(ti), ti)
                                        val aliases = c.getJSONArray("aliases")
                                        for (ai in 0 until aliases.length()) aliasRows += ChapterAliasEntity(s.getString("name"), aliases.getString(ai), cid)
                                    }
                                }
                                db.withTransaction {
                                    db.syllabusTopicDao().deleteAll(); db.syllabusChapterDao().deleteAll()
                                    db.syllabusSubjectDao().deleteAll(); db.chapterAliasDao().deleteAll()
                                    db.syllabusSubjectDao().insertAll(subjectRows)
                                    db.syllabusChapterDao().insertAll(chapterRows)
                                    db.syllabusTopicDao().insertAll(topicRows)
                                    db.chapterAliasDao().upsertAll(aliasRows)
                                }
                                ChapterNormalizer.replaceAliases(aliasRows)
                                context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE).edit { putBoolean("syllabus_imported_jee_main", true); putString("exam_label", "JEE Main") }
                                // C5 trigger: syllabus import -> refresh cached student context.
                                runCatching { app.getContainer().studentContextRepository.refresh(force = true) }
                            }
                        }
                        if (result.isSuccess) { syllabusImported = true; syllabusMessage = "JEE Main syllabus imported (48 chapters)"; showSyllabusDialog = false }
                        else syllabusMessage = "Could not import syllabus: ${result.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                    }
                }) { Text(if (syllabusImported) "Re-import" else "Import JEE Main syllabus") }
            },
            dismissButton = { TextButton(onClick = { showSyllabusDialog = false }) { Text("Cancel") } }
        )
    }
    syllabusMessage?.let { message -> GlassAlertDialog(onDismissRequest = { syllabusMessage = null }, text = { Text(message) }, confirmButton = { TextButton(onClick = { syllabusMessage = null }) { Text("OK") } }) }
    if (showStudyPlanDialog) {
        val prefs = remember { context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE) }
        var dailyHours by remember { mutableStateOf("4") }
        var targetScore by remember { mutableStateOf("85") }
        var generated by remember { mutableStateOf(app.omkar.lockedin.nativeui.data.StudyPlanEngine.load(prefs)) }
        GlassAlertDialog(
            onDismissRequest = { showStudyPlanDialog = false },
            title = { Text("Full-Syllabus Study Plan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dailyHours,
                        onValueChange = { dailyHours = it.filter(Char::isDigit).take(1) },
                        label = { Text("Daily study hours (1-8)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = targetScore,
                        onValueChange = { targetScore = it.filter(Char::isDigit).take(3) },
                        label = { Text("Target score (%)") },
                        singleLine = true
                    )
                    generated?.months?.take(4)?.forEach { m ->
                        Text(
                            "${m.title}: ${m.chapters.take(3).joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val examLabel = prefs.getString("exam_label", "JEE Main") ?: "JEE Main"
                    val examDate = prefs.getString("exam_date_key", "") ?: ""
                    val hrs = (dailyHours.toIntOrNull() ?: 4).coerceIn(1, 8)
                    val score = (targetScore.toIntOrNull() ?: 85).coerceIn(30, 100)
                    val chapters = listOf("Kinematics", "Laws of Motion", "Thermodynamics", "Electrostatics", "Organic GOC", "Chemical Bonding", "Cell Biology", "Genetics")
                    val plan = app.omkar.lockedin.nativeui.data.StudyPlanEngine.generateLocalPlan(
                        examLabel = examLabel,
                        examDateKey = examDate,
                        dailyMinutes = hrs * 60,
                        targetScorePct = score,
                        chapters = chapters,
                        weeksAvailable = 16
                    )
                    app.omkar.lockedin.nativeui.data.StudyPlanEngine.save(prefs, plan)
                    generated = plan
                }) { Text("Generate Plan") }
            },
            dismissButton = { TextButton(onClick = { showStudyPlanDialog = false }) { Text("Close") } }
        )
    }
}

/** Milestone H7: Syllabus Gap Finder dialog (F7). */
@Composable
private fun SyllabusGapDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var gaps by remember { mutableStateOf<List<app.omkar.lockedin.nativeui.data.SyllabusGapLogic.GapItem>>(emptyList()) }
    var statusText by remember { mutableStateOf<String?>(null) }

    val filePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    }.getOrDefault("")
                }
                if (text.isNotBlank()) inputText = text.take(6000)
                else statusText = "Could not extract text from file. Paste text below instead."
            }
        }
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Syllabus Gap Finder") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("text/*", "application/pdf")) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Pick syllabus file (.txt / .pdf)") }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Or paste syllabus text") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = inputText.isNotBlank() && !isLoading,
                    onClick = {
                        isLoading = true
                        statusText = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                val lockedInApp = context.applicationContext as LockedInApplication
                                val chapters = lockedInApp.getContainer().database.syllabusChapterDao().getAll().map { it.name }
                                val client = app.omkar.lockedin.nativeui.ai.ByokClient(
                                    app.omkar.lockedin.nativeui.ai.AiKeyStore(context)
                                )
                                val aiRes = client.callSyllabusGap(inputText, chapters)
                                aiRes.getOrElse {
                                    app.omkar.lockedin.nativeui.data.SyllabusGapLogic.keywordFallback(inputText, chapters)
                                }
                            }
                            gaps = result
                            statusText = if (result.isEmpty()) "No missing topics detected." else "Found ${result.size} suggested topics."
                            isLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (isLoading) "Analyzing..." else "Find gaps") }
                statusText?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                gaps.forEach { gap ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(gap.topic, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("${gap.subject} · ${gap.chapter}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (gaps.isNotEmpty()) {
                TextButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val prefs = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                            val existing = prefs.getString("approved_syllabus_gaps", "").orEmpty()
                            val combined = (existing.lines() + gaps.map { "${it.subject}: ${it.topic}" })
                                .filter { it.isNotBlank() }
                                .distinct()
                                .joinToString("\n")
                            prefs.edit { putString("approved_syllabus_gaps", combined) }
                        }
                        Toast.makeText(context, "Saved ${gaps.size} approved topics", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                }) { Text("Approve All") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun SettingsCard(
    title: String,
    summary: String,
    icon: ImageVector,
    onClick: () -> Unit,
    palette: LockedInPalette
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(Dimens.radiusMd),
        colors = CardDefaults.cardColors(
            containerColor = palette.surface1,
            contentColor = palette.textPrimary
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 2
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 2
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null, // decorative
                tint = palette.primaryBright,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun AccountSummary(): String {
    val context = LocalContext.current
    val syncStatus by AccountSyncManager.status.collectAsStateWithLifecycle()
    val signedInEmail = remember(context, syncStatus) {
        AccountMigrationManager.getSignedInEmail(context).trim()
    }
    val isGuest = remember(context, syncStatus) {
        AccountMigrationManager.isGuestMode(context) && signedInEmail.isBlank()
    }
    return if (!isGuest || signedInEmail.isNotBlank() || syncStatus.state != AccountSyncState.GUEST) {
        val label = signedInEmail.ifBlank { "Account" }
        "${stringResource(R.string.summary_account, label)} · ${syncStatus.message}"
    } else {
        stringResource(R.string.summary_guest)
    }
}

@Composable
private fun StudySummary(): String {
    val context = LocalContext.current
    val streamCount by produceState(initialValue = 1, key1 = context) {
        value = withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences("academic_streams_prefs", Context.MODE_PRIVATE)
            AcademicStreams.getAllStreams(prefs).size
        }
    }
    return stringResource(R.string.summary_study, streamCount)
}

@Composable
private fun FocusSummary(): String {
    val context = LocalContext.current
    val mins by produceState(initialValue = 25, key1 = context) {
        value = withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences("focus_prefs", Context.MODE_PRIVATE)
            prefs.getInt("default_pomodoro_mins", 25)
        }
    }
    return stringResource(R.string.summary_focus, mins)
}

@Composable
private fun AppearanceSummary(): String {
    val state by EconomyAndPetStore.state.collectAsStateWithLifecycle()
    return stringResource(R.string.summary_theme, state.activeTheme.displayName, state.petCustomName)
}

@Composable
private fun NotificationsSummary(): String = stringResource(R.string.summary_notifications)

@Composable
private fun DataSummary(): String {
    val context = LocalContext.current
    val count by produceState(initialValue = 0, key1 = context) {
        value = withContext(Dispatchers.IO) {
            val sessions = StudyHistoryStore.getAllSessionsByDate(context).values.sumOf { it.size }
            val decks = NotesStorage.countSavedNotebooks(context)
            val checkpoints = StudyHistoryStore.getAllLectureCheckpointsByDate(context).values.sumOf { it.size }
            val dailyDays = StudyHistoryStore.getDailyMinutesMap(context).count { it.value > 0 }
            val base = sessions + decks + checkpoints
            if (base > 0) base else dailyDays
        }
    }
    return stringResource(R.string.summary_data, count)
}

@Composable
private fun AboutSummary(): String = stringResource(R.string.summary_about, BuildConfig.VERSION_NAME)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
    appVersion: String,
    updateStatus: String,
    updateProgress: Int?,
    availableApkUrl: String?,
    availableVersionLabel: String?,
    onCheckUpdates: () -> Unit,
    onInstallAvailableUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showTermsOfUse by remember { mutableStateOf(false) }
    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileSheetEntrance()
                .verticalScroll(rememberScrollState())
                .padding(start = Dimens.space5, end = Dimens.space5, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.card_about),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = CardDefaults.cardColors(
                    containerColor = palette.surface1,
                    contentColor = palette.textPrimary
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${stringResource(R.string.settings_updates_title)} (v$appVersion)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 2
                    )
                    Text(
                        text = stringResource(R.string.settings_updates_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2
                    )
                    if (updateStatus.isNotBlank()) {
                        Text(
                            text = updateStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    if (updateProgress != null) {
                        LinearProgressIndicator(
                            progress = { updateProgress.coerceIn(0, 100) / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = EmeraldFocus,
                            trackColor = palette.surface
                        )
                    }
                    Button(
                        onClick = onCheckUpdates,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_check_updates),
                            maxLines = 2
                        )
                    }
                    if (!availableApkUrl.isNullOrBlank()) {
                        Button(
                            onClick = onInstallAvailableUpdate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_install_apk, availableVersionLabel ?: "APK"),
                                color = ObsidianBg,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            SettingsCard(
                title = stringResource(R.string.privacy_title),
                summary = stringResource(R.string.settings_privacy_subtitle),
                icon = Icons.Rounded.Shield,
                onClick = { showPrivacyPolicy = true },
                palette = palette
            )

            SettingsCard(
                title = stringResource(R.string.terms_title),
                summary = stringResource(R.string.settings_terms_subtitle),
                icon = Icons.Rounded.Book,
                onClick = { showTermsOfUse = true },
                palette = palette
            )

            SettingsCard(
                title = stringResource(R.string.settings_diagnostics),
                summary = stringResource(R.string.about_diagnostics_desc),
                icon = Icons.Rounded.BugReport,
                onClick = { showDiagnosticsDialog = true },
                palette = palette
            )
        }
    }

    if (showPrivacyPolicy) {
        PrivacyPolicyScreen(onBack = { showPrivacyPolicy = false })
    }

    if (showTermsOfUse) {
        TermsScreen(onBack = { showTermsOfUse = false })
    }

    if (showDiagnosticsDialog) {
        val signingSha1 = remember(context) { SigningSha1Helper.getAppSigningSha1(context) }
        val lastCrashDate = remember(context) { CrashLogger.getLastCrashDateWithinDays(context, 30) }
        val uid = remember(context) { PresenceAuth.getUid(context).ifBlank { "(none)" } }
        val email = remember(context) { AccountMigrationManager.getSignedInEmail(context).ifBlank { "(guest)" } }
        val summaryText = remember(appVersion, signingSha1, uid, email, lastCrashDate) {
            buildString {
                appendLine("App: v$appVersion (${BuildConfig.VERSION_CODE})")
                appendLine("Signing SHA-1: $signingSha1")
                appendLine("Firebase uid: $uid")
                appendLine("Account: $email")
                appendLine("Last crash: ${lastCrashDate ?: "None"}")
            }.trim()
        }
        GlassAlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            containerColor = palette.surface1,
            title = {
                Text(
                    text = stringResource(R.string.settings_diagnostics),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Version: v$appVersion (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Account: $email",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "SHA-1: $signingSha1",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    if (lastCrashDate != null) {
                        Text(
                            text = stringResource(R.string.profile_last_crash, lastCrashDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.profile_no_crash_logs),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Diagnostics", summaryText))
                            Toast.makeText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.admin_copy_diagnostics), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val latest = CrashLogger.getLatestCrashFile(context)
                            if (latest == null) {
                                Toast.makeText(context, context.getString(R.string.profile_no_crash_logs), Toast.LENGTH_SHORT).show()
                            } else {
                                runCatching {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        latest
                                    )
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.profile_crash_subject))
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, context.getString(R.string.profile_share_crash_log)))
                                }.onFailure {
                                    Toast.makeText(context, context.getString(R.string.profile_crash_share_failed), Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.profile_share_crash_log), maxLines = 1)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDiagnosticsDialog = false }) {
                    Text(stringResource(R.string.nb_close))
                }
            }
        )
    }
}
