package app.omkar.lockedin.nativeui.ui.placeholders

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.BuildConfig
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.data.AdminGate
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.ExamCountdownWidgetProvider
import app.omkar.lockedin.FocusAccessibilityService
import app.omkar.lockedin.FocusMonitorService
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ai.AiProvider
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.AppLanguageManager
import app.omkar.lockedin.nativeui.ui.profile.OnboardingAuthSheet
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.DailyPyqScheduler
import app.omkar.lockedin.nativeui.data.RecallBeforeTodayLogic
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import app.omkar.lockedin.nativeui.ui.home.StudyPetPreview
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.tactileSheetEntrance
import kotlinx.coroutines.launch
import androidx.core.content.edit
import androidx.core.net.toUri

private val POMODORO_PRESETS = listOf(15, 25, 45, 50, 60)
private val BREAK_PRESETS = listOf(5, 10, 15)
private val EXPERIMENTAL_GEMINI_MODELS = emptySet<String>()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NativeSettingsSheet(
    appVersion: String,
    updateStatus: String,
    updateProgress: Int?,
    availableApkUrl: String?,
    availableVersionLabel: String?,
    economyState: EconomyState = EconomyState(),
    strictModeEnabled: Boolean = false,
    onToggleStrictMode: (Boolean) -> Unit = {},
    floatingHudEnabled: Boolean = true,
    hasOverlayPermission: Boolean = false,
    onToggleFloatingHud: (Boolean) -> Unit = {},
    onOpenStore: () -> Unit = {},
    onOpenProfileSheet: () -> Unit = {},
    onProfileSaved: () -> Unit = {},
    onOpenSetupGuide: () -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallAvailableUpdate: () -> Unit,
    onByokSaved: () -> Unit = {},
    titleRes: Int = R.string.settings_title,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalLockedInPalette.current
    val prefs = remember { context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE) }

    // 1. Stream & Daily Goal state (Identity & Drive Backup live in ProfileSheet)
    var dailyGoalHours by remember { mutableIntStateOf(prefs.getInt("daily_goal_hours", 4).coerceIn(1, 16)) }
    var selectedStreamId by remember { mutableStateOf(AcademicStreams.getSelectedStream(prefs).id) }

    // 3. Focus & Blocker state
    var defaultPomodoroMins by remember { mutableIntStateOf(prefs.getInt("default_pomodoro_mins", 25)) }
    var defaultBreakMins by remember { mutableIntStateOf(prefs.getInt("default_break_mins", 5)) }
    var soundEffectsEnabled by remember { mutableStateOf(app.omkar.lockedin.nativeui.audio.UiSoundPlayer.isSoundSettingEnabled(context)) }
    var hapticsEnabled by remember { mutableStateOf(app.omkar.lockedin.nativeui.audio.UiSoundPlayer.isHapticsSettingEnabled(context)) }
    val haptics = app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics()
    val hasUsagePerm = remember { FocusMonitorService.hasUsageStatsPermission(context) }
    val hasA11yPerm = remember { FocusAccessibilityService.isServiceEnabled(context) }

    // 4. BYOK Vault state
    val initialConfig = remember { ByokVault.cachedConfig() ?: app.omkar.lockedin.nativeui.ai.ByokConfig() }
    var selectedProvider by remember { mutableStateOf(initialConfig.provider) }
    var apiKeyInput by remember { mutableStateOf(initialConfig.apiKey) }
    var modelInput by remember { mutableStateOf(initialConfig.model) }
    var baseUrlInput by remember { mutableStateOf(initialConfig.baseUrl) }
    var showApiKey by remember { mutableStateOf(false) }
    var showAdvancedModels by remember { mutableStateOf(initialConfig.model.trim() in EXPERIMENTAL_GEMINI_MODELS) }
    LaunchedEffect(context) {
        val loaded = runCatching { ByokVault.getConfigAsync(context) }.getOrNull() ?: return@LaunchedEffect
        if (apiKeyInput.isBlank() && loaded.apiKey.isNotBlank()) {
            selectedProvider = loaded.provider
            apiKeyInput = loaded.apiKey
            modelInput = loaded.model
            baseUrlInput = loaded.baseUrl
            showAdvancedModels = loaded.model.trim() in EXPERIMENTAL_GEMINI_MODELS
        }
    }
    var isTestingKey by remember { mutableStateOf(false) }
    var keyTestStatus by remember { mutableStateOf<String?>(null) }
    var keyTestOk by remember { mutableStateOf<Boolean?>(null) }

    // 5. Backup dialog state
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }

    // 6. Daily notification & weekly report state
    var dailyReminderEnabled by remember { mutableStateOf(PyqBankStore.isDailyReminderEnabled(context)) }
    var reminderHour by remember { mutableIntStateOf(PyqBankStore.getDailyReminderHour(context)) }
    var reminderMinute by remember { mutableIntStateOf(PyqBankStore.getDailyReminderMinute(context)) }
    var weeklyReportNotifEnabled by remember {
        mutableStateOf(StudyHistoryStore.isWeeklyReportNotificationEnabled(context))
    }
    var habitMorningEnabled by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.isMorningEnabled(context))
    }
    var habitMorningTime by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.getMorningTime(context))
    }
    var habitEveningEnabled by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.isEveningEnabled(context))
    }
    var habitEveningTime by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.getEveningTime(context))
    }
    var showHabitMorningPicker by remember { mutableStateOf(false) }
    var showHabitEveningPicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var showAdminPyqEditor by remember { mutableStateOf(false) }
    var showAdminDiagnostics by remember { mutableStateOf(false) }
    var showAdminYouTubeChannels by remember { mutableStateOf(false) }
    var showAdminStudyApps by remember { mutableStateOf(false) }
    val isAdminUser = remember(context) {
        AdminGate.isAdmin(AccountMigrationManager.getSignedInEmail(context), BuildConfig.ADMIN_EMAIL)
    }

    // 7. Exam countdown widget state (loaded off main thread)
    var examDateKey by remember { mutableStateOf("") }
    var examLabel by remember { mutableStateOf("") }
    val latencyPrefs = remember {
        context.getSharedPreferences("lockedin_latency_debug", Context.MODE_PRIVATE)
    }
    var latencyDebugEnabled by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            Triple(
                StudyHistoryStore.getExamDateKey(context),
                StudyHistoryStore.getExamLabel(context),
                latencyPrefs.getBoolean("enabled", false)
            )
        }
        examDateKey = loaded.first
        examLabel = loaded.second
        latencyDebugEnabled = loaded.third
    }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var showHiddenDiagnostics by remember { mutableStateOf(false) }

    val windowSize = LocalWindowSize.current
    val settingsMaxWidth = windowSize.maxContentWidthDp?.let { Modifier.widthIn(max = it.dp) } ?: Modifier
    GlassModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        val spacing = LocalSpacing.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(settingsMaxWidth)
                .tactileSheetEntrance()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.space5, vertical = spacing.s),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            // 0. App Language Switcher
            var selectedLanguage by remember { mutableStateOf(AppLanguageManager.getLanguage(context)) }
            SettingsSectionCard(
                title = stringResource(R.string.settings_language_title),
                subtitle = stringResource(R.string.settings_language_subtitle),
                icon = Icons.Rounded.Settings
            ) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val languageOptions = listOf(
                        AppLanguageManager.LANG_SYSTEM to stringResource(R.string.lang_system),
                        AppLanguageManager.LANG_ENGLISH to stringResource(R.string.lang_english),
                        AppLanguageManager.LANG_HINDI to stringResource(R.string.lang_hindi)
                    )
                    languageOptions.forEach { (code, label) ->
                        FilterPill(
                            label = label,
                            selected = selectedLanguage == code,
                            onClick = {
                                if (selectedLanguage != code) {
                                    selectedLanguage = code
                                    AppLanguageManager.setLanguage(context, code)
                                    (context as? Activity)?.recreate()
                                }
                            }
                        )
                    }
                }
            }

            // 1. Academic Stream & Daily Goal (Identity & Drive Backup live in Profile Sheet)
            SettingsSectionCard(
                title = stringResource(R.string.settings_stream_title),
                subtitle = stringResource(R.string.settings_stream_subtitle),
                icon = Icons.Rounded.Person
            ) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AcademicStreams.getAllStreams(prefs).forEach { stream ->
                        FilterPill(
                            label = stream.shortLabel,
                            selected = stream.id == selectedStreamId,
                            onClick = {
                                selectedStreamId = stream.id
                                prefs.edit { putString(AcademicStreams.KEY_ACADEMIC_STREAM, stream.id) }
                                onProfileSaved()
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_daily_goal, dailyGoalHours),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        OutlinedButton(
                            onClick = {
                                if (dailyGoalHours > 1) {
                                    dailyGoalHours--
                                    prefs.edit { putInt("daily_goal_hours", dailyGoalHours) }
                                    onProfileSaved()
                                }
                            },
                            shape = RoundedCornerShape(Dimens.radiusXs)
                        ) { Text("-") }
                        OutlinedButton(
                            onClick = {
                                if (dailyGoalHours < 16) {
                                    dailyGoalHours++
                                    prefs.edit { putInt("daily_goal_hours", dailyGoalHours) }
                                    onProfileSaved()
                                }
                            },
                            shape = RoundedCornerShape(Dimens.radiusXs)
                        ) { Text("+") }
                    }
                }

                OutlinedButton(
                    onClick = onOpenProfileSheet,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.settings_edit_profile_cta), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // 1b. Daily Reminder & Weekly Report
            val formattedReminderTime = String.format(java.util.Locale.US, "%02d:%02d", reminderHour, reminderMinute)
            SettingsSectionCard(
                title = stringResource(R.string.settings_daily_reminder_title),
                subtitle = stringResource(R.string.settings_daily_reminder_subtitle, formattedReminderTime),
                icon = Icons.Rounded.Notifications
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_daily_reminder_toggle),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = dailyReminderEnabled,
                        onCheckedChange = { enabled ->
                            dailyReminderEnabled = enabled
                            PyqBankStore.setDailyReminderEnabled(context, enabled)
                            if (enabled) {
                                DailyPyqScheduler.scheduleDaily(context, reminderHour, reminderMinute)
                            } else {
                                DailyPyqScheduler.cancelDaily(context)
                            }
                        }
                    )
                }
                var recallBeforeTodayEnabled by remember {
                    mutableStateOf(RecallBeforeTodayLogic.isEnabled(context))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recall before Today",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = recallBeforeTodayEnabled,
                        onCheckedChange = { enabled ->
                            recallBeforeTodayEnabled = enabled
                            RecallBeforeTodayLogic.setEnabled(context, enabled)
                        }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (dailyReminderEnabled) 1f else 0.4f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_daily_reminder_time),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = { showReminderTimePicker = true },
                        enabled = dailyReminderEnabled,
                        shape = RoundedCornerShape(Dimens.radiusXs)
                    ) {
                        Text(formattedReminderTime)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (dailyReminderEnabled) 1f else 0.4f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_weekly_report_toggle),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = weeklyReportNotifEnabled,
                        enabled = dailyReminderEnabled,
                        onCheckedChange = { enabled ->
                            weeklyReportNotifEnabled = enabled
                            StudyHistoryStore.setWeeklyReportNotificationEnabled(context, enabled)
                        }
                    )
                }
                // v3.4.1.6 G3: Habit cadence (morning digest + evening streak nudge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_habit_morning_toggle),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = habitMorningEnabled,
                        onCheckedChange = { enabled ->
                            habitMorningEnabled = enabled
                            app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.setMorningEnabled(context, enabled)
                        }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (habitMorningEnabled) 1f else 0.4f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_habit_morning_time),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = { showHabitMorningPicker = true },
                        enabled = habitMorningEnabled,
                        shape = RoundedCornerShape(Dimens.radiusXs)
                    ) {
                        Text(habitMorningTime)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_habit_evening_toggle),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = habitEveningEnabled,
                        onCheckedChange = { enabled ->
                            habitEveningEnabled = enabled
                            app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.setEveningEnabled(context, enabled)
                        }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (habitEveningEnabled) 1f else 0.4f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_habit_evening_time),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = { showHabitEveningPicker = true },
                        enabled = habitEveningEnabled,
                        shape = RoundedCornerShape(Dimens.radiusXs)
                    ) {
                        Text(habitEveningTime)
                    }
                }
            }

            // 1c. Exam Countdown Widget
            val daysLeft = remember(examDateKey) {
                app.omkar.lockedin.nativeui.data.ExamCountdownLogic.daysUntilExam(
                    examDateKey,
                    StudyHistoryStore.todayKey()
                )
            }
            SettingsSectionCard(
                title = stringResource(R.string.settings_exam_countdown_title),
                subtitle = app.omkar.lockedin.nativeui.data.ExamCountdownLogic.formatCountdownHeadline(daysLeft, examLabel),
                icon = Icons.Rounded.Notifications
            ) {
                OutlinedTextField(
                    value = examLabel,
                    onValueChange = { next ->
                        examLabel = next.take(32)
                        StudyHistoryStore.setExamLabel(context, examLabel)
                        ExamCountdownWidgetProvider.updateAll(context)
                    },
                    label = { Text(stringResource(R.string.settings_exam_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (examDateKey.isBlank()) {
                            stringResource(R.string.settings_exam_date_unset)
                        } else {
                            stringResource(R.string.settings_exam_date_value, examDateKey)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = {
                            val cal = java.util.Calendar.getInstance()
                            if (examDateKey.length == 10) {
                                runCatching {
                                    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                                    fmt.parse(examDateKey)?.let { cal.time = it }
                                }
                            }
                            android.app.DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val formatted = String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                                    examDateKey = formatted
                                    StudyHistoryStore.setExamDateKey(context, formatted)
                                    ExamCountdownWidgetProvider.updateAll(context)
                                },
                                cal.get(java.util.Calendar.YEAR),
                                cal.get(java.util.Calendar.MONTH),
                                cal.get(java.util.Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        shape = RoundedCornerShape(Dimens.radiusXs)
                    ) {
                        Text(stringResource(R.string.settings_exam_pick_date))
                    }
                }
                Button(
                    onClick = {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            val awm = android.appwidget.AppWidgetManager.getInstance(context)
                            val provider = android.content.ComponentName(context, ExamCountdownWidgetProvider::class.java)
                            if (awm.isRequestPinAppWidgetSupported) {
                                awm.requestPinAppWidget(provider, null, null)
                            } else {
                                Toast.makeText(context, context.getString(R.string.settings_exam_widget_fallback), Toast.LENGTH_LONG).show()
                            }
                        } else {
                            Toast.makeText(context, context.getString(R.string.settings_exam_widget_fallback), Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.settings_add_exam_widget), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // 2. Appearance & Companion
            SettingsSectionCard(
                title = stringResource(R.string.settings_appearance_title),
                subtitle = "${economyState.activeTheme.displayName} • ${economyState.effectivePetName}",
                icon = Icons.Rounded.Palette
            ) {
                var petNameInput by remember(economyState.petCustomName, economyState.activePet) {
                    mutableStateOf(economyState.effectivePetName)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudyPetPreview(
                        petId = economyState.activePet,
                        petMood = economyState.petMood,
                        petLevel = economyState.petLevel,
                        modifier = Modifier.size(52.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(economyState.effectivePetName, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(
                                R.string.settings_companion_level,
                                economyState.petLevel,
                                economyState.petEvolutionTier.title,
                                economyState.petEvolutionTier.badgeLabel,
                                economyState.petMood.label
                            ),
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = petNameInput,
                        onValueChange = { if (it.length <= 24) petNameInput = it },
                        label = { Text(stringResource(R.string.settings_companion_name_label)) },
                        placeholder = { Text(economyState.activePet.displayName) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val (_, msg) = EconomyAndPetStore.renamePet(context, petNameInput)
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    ) {
                        Text(stringResource(R.string.settings_save), maxLines = 1)
                    }
                }
                Text(stringResource(R.string.settings_unlocked_themes), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    economyState.unlockedThemes.forEach { themeId ->
                        FilterPill(
                            label = themeId.displayName,
                            selected = themeId == economyState.activeTheme,
                            onClick = { EconomyAndPetStore.purchaseOrSelectTheme(context, themeId) }
                        )
                    }
                }

                Text(stringResource(R.string.settings_unlocked_companions), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    economyState.unlockedPets.forEach { petId ->
                        FilterPill(
                            label = petId.displayName,
                            selected = petId == economyState.activePet,
                            onClick = { EconomyAndPetStore.purchaseOrSelectPet(context, petId) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenStore,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(spacing.l)) // decorative
                    Spacer(modifier = Modifier.width(spacing.s))
                    Text(
                        if (economyState.isAdminUnlimited) {
                            stringResource(R.string.settings_open_store_unlimited)
                        } else {
                            stringResource(R.string.settings_open_store, economyState.coins)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3. Focus & Blocker Preferences
            SettingsSectionCard(
                title = stringResource(R.string.settings_focus_title),
                subtitle = stringResource(R.string.settings_focus_subtitle),
                icon = Icons.Rounded.Shield
            ) {
                Text(stringResource(R.string.settings_default_focus_duration), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    POMODORO_PRESETS.forEach { mins ->
                        FilterPill(
                            label = stringResource(R.string.settings_duration_mins, mins),
                            selected = defaultPomodoroMins == mins,
                            onClick = {
                                defaultPomodoroMins = mins
                                prefs.edit { putInt("default_pomodoro_mins", mins) }
                            }
                        )
                    }
                }

                Text(stringResource(R.string.settings_break_duration), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BREAK_PRESETS.forEach { mins ->
                        FilterPill(
                            label = stringResource(R.string.settings_duration_mins, mins),
                            selected = defaultBreakMins == mins,
                            onClick = {
                                defaultBreakMins = mins
                                prefs.edit { putInt("default_break_mins", mins) }
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_strict_mode_title), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(stringResource(R.string.settings_strict_mode_desc), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Switch(
                        checked = strictModeEnabled,
                        onCheckedChange = onToggleStrictMode,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = EmeraldFocus
                        )
                    )
                }

                // S1: keep screen on during active focus sessions (FLAG_KEEP_SCREEN_ON).
                var keepScreenOnDuringFocus by remember(prefs) {
                    mutableStateOf(
                        prefs.getBoolean(
                            app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.PREF_KEY,
                            app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.DEFAULT_ENABLED
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keep screen on during focus", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Prevents screen timeout while timer runs. Releases on pause or exit.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Switch(
                        checked = keepScreenOnDuringFocus,
                        onCheckedChange = { enabled ->
                            keepScreenOnDuringFocus = enabled
                            prefs.edit { putBoolean(app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.PREF_KEY, enabled) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = EmeraldFocus
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_floating_hud_title), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            if (hasOverlayPermission) stringResource(R.string.settings_floating_hud_granted) else stringResource(R.string.settings_floating_hud_grant),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = floatingHudEnabled && hasOverlayPermission,
                        onCheckedChange = { enabled ->
                            if (!hasOverlayPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            "package:${context.packageName}".toUri()
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            } else {
                                onToggleFloatingHud(enabled)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = EmeraldFocus
                        )
                    )
                }

                PermissionStatusRow(
                    label = stringResource(R.string.settings_perm_usage_access),
                    granted = hasUsagePerm,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                )
                PermissionStatusRow(
                    label = stringResource(R.string.settings_perm_accessibility),
                    granted = hasA11yPerm,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                )
                OutlinedButton(
                    onClick = onOpenSetupGuide,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(spacing.l)) // decorative
                    Spacer(modifier = Modifier.width(spacing.s))
                    Text(stringResource(R.string.settings_focus_guard_guide), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_sound_effects_title), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(stringResource(R.string.settings_sound_effects_desc), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Switch(
                        checked = soundEffectsEnabled,
                        onCheckedChange = { enabled ->
                            soundEffectsEnabled = enabled
                            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.setSoundEnabled(context, enabled)
                            if (enabled) {
                                haptics.toggleOn()
                                app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playToggleOn(context)
                            } else {
                                haptics.toggleOff()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = EmeraldFocus
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_haptics_title), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(stringResource(R.string.settings_haptics_desc), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Switch(
                        checked = hapticsEnabled,
                        onCheckedChange = { enabled ->
                            hapticsEnabled = enabled
                            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.setHapticsEnabled(context, enabled)
                            if (enabled) {
                                haptics.toggleOn()
                                app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playToggleOn(context)
                            } else {
                                app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playToggleOff(context)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = EmeraldFocus
                        )
                    )
                }
            }

            // 4. AI Key / BYOK Encrypted Vault Card (2x2 Grid + Custom Endpoint + Strict Per-Provider Presets)
            SettingsSectionCard(
                title = stringResource(R.string.settings_byok_title),
                subtitle = if (initialConfig.isEncrypted) stringResource(R.string.settings_byok_encrypted) else stringResource(R.string.settings_byok_local),
                icon = Icons.Rounded.Key
            ) {
                val mainProviders = listOf(
                    AiProvider.GEMINI,
                    AiProvider.OPENROUTER,
                    AiProvider.DEEPSEEK,
                    AiProvider.OPENAI
                )
                mainProviders.chunked(2).forEach { rowProviders ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        rowProviders.forEach { provider ->
                            ProviderChip(
                                provider = provider,
                                selected = provider == selectedProvider,
                                onClick = {
                                    selectedProvider = provider
                                    val cfg = ByokVault.getConfigForProvider(context, provider)
                                    apiKeyInput = cfg.apiKey
                                    modelInput = cfg.model
                                    baseUrlInput = cfg.baseUrl
                                    keyTestStatus = null
                                    keyTestOk = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                ProviderChip(
                    provider = AiProvider.CUSTOM,
                    selected = selectedProvider == AiProvider.CUSTOM,
                    onClick = {
                        selectedProvider = AiProvider.CUSTOM
                        val cfg = ByokVault.getConfigForProvider(context, AiProvider.CUSTOM)
                        apiKeyInput = cfg.apiKey
                        modelInput = cfg.model
                        baseUrlInput = cfg.baseUrl
                        keyTestStatus = null
                        keyTestOk = null
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedProvider == AiProvider.CUSTOM) {
                    OutlinedTextField(
                        value = baseUrlInput,
                        onValueChange = {
                            baseUrlInput = it
                            keyTestStatus = null
                            keyTestOk = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.settings_byok_base_url)) },
                        colors = settingsFieldColors(palette.primaryBright, palette.border),
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    )
                }

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = {
                        apiKeyInput = it
                        keyTestStatus = null
                        keyTestOk = null
                        app.omkar.lockedin.nativeui.ai.AiDiagnostics.clearInvalidKey()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.settings_byok_api_key, selectedProvider.shortName)) },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showApiKey) stringResource(R.string.settings_byok_hide_key) else stringResource(R.string.settings_byok_show_key),
                                tint = TextSecondary
                            )
                        }
                    },
                    colors = settingsFieldColors(palette.primaryBright, palette.border),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                )

                // Strict Per-Provider Model Presets ONLY (experimental models tucked behind toggle)
                val defaultModels = if (selectedProvider == AiProvider.GEMINI) {
                    selectedProvider.suggestedModels.filterNot { it in EXPERIMENTAL_GEMINI_MODELS }
                } else {
                    selectedProvider.suggestedModels
                }
                val experimentalModels = if (selectedProvider == AiProvider.GEMINI) {
                    selectedProvider.suggestedModels.filter { it in EXPERIMENTAL_GEMINI_MODELS }
                } else {
                    emptyList()
                }
                if (defaultModels.isNotEmpty()) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        defaultModels.forEach { preset ->
                            val isSelected = modelInput.trim() == preset
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (isSelected) app.omkar.lockedin.core.design.VividTokens.Dark.deepFocus.copy(alpha = 0.14f)
                                        else palette.surface2
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) app.omkar.lockedin.core.design.VividTokens.Dark.deepFocus else palette.border,
                                        shape = RoundedCornerShape(50)
                                    )
                                    .hapticClickable { modelInput = preset }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) app.omkar.lockedin.core.design.VividTokens.Dark.deepFocus else palette.textSecondary,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Text(
                        text = "flash = fast/cheap · pro = smart/slow",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }

                TextButton(
                    onClick = { showAdvancedModels = !showAdvancedModels },
                    contentPadding = PaddingValues(horizontal = spacing.xs, vertical = spacing.xxs)
                ) {
                    Text(
                        text = if (showAdvancedModels) stringResource(R.string.settings_byok_hide_advanced) else stringResource(R.string.settings_byok_show_advanced),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryBright
                    )
                }

                if (showAdvancedModels) {
                    if (experimentalModels.isNotEmpty()) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            experimentalModels.forEach { preset ->
                                FilterPill(
                                    label = preset,
                                    selected = modelInput.trim() == preset,
                                    onClick = { modelInput = preset }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.settings_byok_custom_model)) },
                        colors = settingsFieldColors(palette.primaryBright, palette.border),
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    )
                }

                if (!keyTestStatus.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (keyTestOk == true) EmeraldFocus else CrimsonAlert)
                        )
                        Text(
                            text = keyTestStatus!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (keyTestOk == true) EmeraldFocus else CrimsonAlert
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            try {
                                ByokVault.saveConfig(context, selectedProvider, apiKeyInput, modelInput, baseUrlInput)
                                keyTestOk = true
                                keyTestStatus = context.getString(R.string.settings_byok_saved)
                                onByokSaved()
                            } catch (_: app.omkar.lockedin.nativeui.ai.ByokEncryptionUnavailableException) {
                                keyTestOk = false
                                keyTestStatus = context.getString(R.string.byok_encrypted_storage_unavailable)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(containerColor = app.omkar.lockedin.core.design.VividTokens.Dark.deepFocus, contentColor = ObsidianBg)
                    ) {
                        Text(stringResource(R.string.settings_byok_save_key), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            if (isTestingKey) return@OutlinedButton
                            isTestingKey = true
                            keyTestStatus = context.getString(R.string.settings_byok_testing)
                            keyTestOk = null
                            try {
                                ByokVault.saveConfig(context, selectedProvider, apiKeyInput, modelInput, baseUrlInput)
                                onByokSaved()
                            } catch (_: app.omkar.lockedin.nativeui.ai.ByokEncryptionUnavailableException) {
                                isTestingKey = false
                                keyTestOk = false
                                keyTestStatus = context.getString(R.string.byok_encrypted_storage_unavailable)
                                return@OutlinedButton
                            }
                            scope.launch {
                                val res = AiRestClient.testKey(selectedProvider, apiKeyInput, modelInput, baseUrlInput)
                                isTestingKey = false
                                if (res.ok) {
                                    keyTestOk = true
                                    keyTestStatus = context.getString(R.string.settings_byok_connected)
                                } else {
                                    keyTestOk = false
                                    keyTestStatus = res.errorMessage
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    ) {
                        if (isTestingKey) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = palette.primaryBright
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(stringResource(R.string.settings_byok_test_key), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // 5. Backup & Data
            SettingsSectionCard(
                title = stringResource(R.string.settings_backup_title),
                subtitle = stringResource(R.string.settings_backup_subtitle),
                icon = Icons.Rounded.Backup
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                    Button(
                        onClick = {
                            val json = EconomyAndPetStore.exportBackupJson(context)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Backup JSON", json))
                            Toast.makeText(context, context.getString(R.string.settings_backup_copied), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = app.omkar.lockedin.core.design.VividTokens.Dark.deepFocus, contentColor = ObsidianBg)
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(spacing.l)) // decorative
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(stringResource(R.string.settings_export_json), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(spacing.l)) // decorative
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(stringResource(R.string.settings_import_json), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            // 6. App Updates
            SettingsSectionCard(
                title = stringResource(R.string.settings_updates_title),
                subtitle = stringResource(R.string.settings_updates_subtitle),
                icon = Icons.Rounded.SystemUpdate
            ) {
                if (updateStatus.isNotBlank()) {
                    Text(
                        text = updateStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                if (updateProgress != null) {
                    LinearProgressIndicator(
                        progress = { (updateProgress.coerceIn(0, 100)) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = EmeraldFocus,
                        trackColor = palette.surface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val updaterAction = app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.resolveDownloadAction(
                        remoteVersion = availableVersionLabel,
                        installedVersion = appVersion,
                        apkUrl = availableApkUrl
                    )
                    val hasUpdate = updaterAction != app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.UP_TO_DATE
                    val isUpToDate = !hasUpdate && (
                        updateStatus.contains("up to date", ignoreCase = true) ||
                            updateStatus.contains("latest version", ignoreCase = true)
                        )
                    if (hasUpdate) {
                        Button(
                            onClick = onCheckUpdates,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                        ) {
                            Text(stringResource(R.string.settings_check_updates), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onCheckUpdates,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(
                                if (isUpToDate) "Up to date ✓" else stringResource(R.string.settings_check_updates),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    when (updaterAction) {
                        app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.DOWNLOAD_APK -> {
                            Button(
                                onClick = onInstallAvailableUpdate,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(Dimens.radiusSm),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text(
                                    stringResource(R.string.settings_install_apk, availableVersionLabel ?: "APK"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.OPEN_RELEASE_PAGE -> {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                android.net.Uri.parse(app.omkar.lockedin.StreamingApkUpdater.RELEASES_WEB_LATEST_URL)
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(Dimens.radiusSm)
                            ) {
                                Text("GitHub release", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.UP_TO_DATE -> Unit
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showAdminDiagnostics = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    ) {
                        Text(stringResource(R.string.settings_diagnostics), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Text(
                    text = stringResource(R.string.settings_version_plain, appVersion),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    modifier = Modifier.hapticClickable {
                        versionTapCount++
                        if (versionTapCount >= 7) {
                            versionTapCount = 0
                            if (isAdminUser) {
                                showHiddenDiagnostics = true
                            } else {
                                Toast.makeText(context, "Diagnostics require admin account", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(spacing.l))
        }
    }

    if (showHiddenDiagnostics && isAdminUser) {
        GlassAlertDialog(
            onDismissRequest = { showHiddenDiagnostics = false },
            containerColor = LocalLockedInPalette.current.surface,
            title = {
                Text(
                    text = "Hidden Diagnostics",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ink latency debug", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = latencyDebugEnabled,
                            onCheckedChange = { next ->
                                latencyDebugEnabled = next
                                latencyPrefs.edit { putBoolean("enabled", next) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.admin_unlimited_coins), color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = economyState.isAdminUnlimited,
                            onCheckedChange = { enabled ->
                                EconomyAndPetStore.setAdminUnlimitedEnabled(context, enabled)
                            }
                        )
                    }
                    if (app.omkar.lockedin.BuildConfig.DEBUG) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        val current = ByokVault.getConfigAsync(context)
                                        ByokVault.saveConfig(
                                            context = context,
                                            provider = AiProvider.GEMINI,
                                            apiKey = current.apiKey,
                                            model = "gemini-4-hydrogen",
                                            baseUrl = current.baseUrl
                                        )
                                        onByokSaved()
                                        Toast.makeText(context, "Diagnostic model set: gemini-4-hydrogen", Toast.LENGTH_SHORT).show()
                                    } catch (_: app.omkar.lockedin.nativeui.ai.ByokEncryptionUnavailableException) {
                                        Toast.makeText(context, context.getString(R.string.byok_encrypted_storage_unavailable), Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Use gemini-4-hydrogen (Debug)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.s)) {
                        OutlinedButton(
                            onClick = {
                                EconomyAndPetStore.unlockEverything(context)
                                Toast.makeText(context, context.getString(R.string.admin_unlocked_toast), Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.admin_unlock_everything), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = {
                                EconomyAndPetStore.resetToDefaults(context)
                                Toast.makeText(context, context.getString(R.string.admin_reset_toast), Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.admin_reset_default), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.s)) {
                        Button(
                            onClick = { showAdminPyqEditor = true },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.admin_pyq_editor), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = { showAdminDiagnostics = true },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.settings_diagnostics), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    OutlinedButton(
                        onClick = { showAdminYouTubeChannels = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.admin_yt_channels), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = { showAdminStudyApps = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.admin_study_apps), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHiddenDiagnostics = false }) {
                    Text(stringResource(R.string.settings_cancel))
                }
            }
        )
    }

    if (showAdminPyqEditor) {
        AdminPyqEditorDialog(onDismiss = { showAdminPyqEditor = false })
    }
    if (showAdminDiagnostics) {
        AdminDiagnosticsDialog(onDismiss = { showAdminDiagnostics = false })
    }
    if (showAdminYouTubeChannels) {
        AdminYouTubeChannelsDialog(onDismiss = { showAdminYouTubeChannels = false })
    }
    if (showAdminStudyApps) {
        AdminStudyAppsDialog(onDismiss = { showAdminStudyApps = false })
    }

    if (showHabitMorningPicker) {
        val (initH, initM) = app.omkar.lockedin.nativeui.habits.HabitNotificationPolicy.parseTime(habitMorningTime, 8, 0)
        val tpState = rememberTimePickerState(initialHour = initH, initialMinute = initM, is24Hour = true)
        GlassAlertDialog(
            onDismissRequest = { showHabitMorningPicker = false },
            containerColor = palette.surface,
            title = { Text(stringResource(R.string.settings_habit_morning_time), fontWeight = FontWeight.Bold) },
            text = { TimePicker(state = tpState) },
            confirmButton = {
                Button(
                    onClick = {
                        habitMorningTime = app.omkar.lockedin.nativeui.habits.HabitNotificationPolicy.formatTime(tpState.hour, tpState.minute)
                        app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.setMorningTime(context, tpState.hour, tpState.minute)
                        showHabitMorningPicker = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(stringResource(R.string.settings_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showHabitMorningPicker = false }) {
                    Text(stringResource(R.string.settings_cancel), color = TextSecondary)
                }
            }
        )
    }

    if (showHabitEveningPicker) {
        val (initH, initM) = app.omkar.lockedin.nativeui.habits.HabitNotificationPolicy.parseTime(habitEveningTime, 20, 0)
        val tpState = rememberTimePickerState(initialHour = initH, initialMinute = initM, is24Hour = true)
        GlassAlertDialog(
            onDismissRequest = { showHabitEveningPicker = false },
            containerColor = palette.surface,
            title = { Text(stringResource(R.string.settings_habit_evening_time), fontWeight = FontWeight.Bold) },
            text = { TimePicker(state = tpState) },
            confirmButton = {
                Button(
                    onClick = {
                        habitEveningTime = app.omkar.lockedin.nativeui.habits.HabitNotificationPolicy.formatTime(tpState.hour, tpState.minute)
                        app.omkar.lockedin.nativeui.habits.HabitNotificationScheduler.setEveningTime(context, tpState.hour, tpState.minute)
                        showHabitEveningPicker = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(stringResource(R.string.settings_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showHabitEveningPicker = false }) {
                    Text(stringResource(R.string.settings_cancel), color = TextSecondary)
                }
            }
        )
    }

    if (showReminderTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            is24Hour = true
        )
        GlassAlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            containerColor = palette.surface,
            title = { Text(stringResource(R.string.settings_daily_reminder_picker_title), fontWeight = FontWeight.Bold) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                Button(
                    onClick = {
                        reminderHour = timePickerState.hour
                        reminderMinute = timePickerState.minute
                        PyqBankStore.setDailyReminderTime(context, reminderHour, reminderMinute)
                        if (dailyReminderEnabled) {
                            DailyPyqScheduler.scheduleDaily(context, reminderHour, reminderMinute)
                        }
                        showReminderTimePicker = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(stringResource(R.string.settings_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) {
                    Text(stringResource(R.string.settings_cancel), color = TextSecondary)
                }
            }
        )
    }

    if (showImportDialog) {
        GlassAlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = palette.surface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text(stringResource(R.string.settings_import_dialog_title), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = importJsonInput,
                    onValueChange = { importJsonInput = it },
                    label = { Text(stringResource(R.string.settings_import_dialog_label)) },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val (ok, msg) = EconomyAndPetStore.importBackupJson(context, importJsonInput)
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        if (ok) {
                            onProfileSaved()
                            showImportDialog = false
                            importJsonInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(stringResource(R.string.settings_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(stringResource(R.string.settings_cancel), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.elevated)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null, // decorative
                tint = palette.primaryBright,
                modifier = Modifier.size(20.dp)
            )
        }
        content()
    }
}

@Composable
private fun ProviderChip(
    provider: AiProvider,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(if (selected) palette.primaryDim.copy(alpha = 0.7f) else palette.surface)
            .border(
                1.dp,
                if (selected) palette.primaryBright else palette.border,
                RoundedCornerShape(Dimens.radiusSm)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = provider.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) TextPrimary else TextSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(Dimens.radiusXs))
            .background(if (selected) palette.primary.copy(alpha = 0.25f) else palette.surface)
            .border(
                1.dp,
                if (selected) palette.primaryBright else palette.border,
                RoundedCornerShape(Dimens.radiusXs)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.primaryBright else TextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val spacing = LocalSpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.m, vertical = spacing.s),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
        Text(
            text = if (granted) stringResource(R.string.settings_perm_granted) else stringResource(R.string.settings_perm_needs_setup),
            style = MaterialTheme.typography.labelSmall,
            color = if (granted) EmeraldFocus else AmberStreak,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun settingsFieldColors(
    focusedBorder: androidx.compose.ui.graphics.Color,
    unfocusedBorder: androidx.compose.ui.graphics.Color
) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusedBorder,
    unfocusedBorderColor = unfocusedBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
