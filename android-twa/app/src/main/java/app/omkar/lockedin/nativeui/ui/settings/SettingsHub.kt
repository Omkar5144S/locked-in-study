package app.omkar.lockedin.nativeui.ui.settings
import app.omkar.lockedin.nativeui.syllabus.SyllabusTreeLoader
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.nativeui.ui.theme.GlassDialogButton

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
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
import app.omkar.lockedin.data.ChapterClassCatalog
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
import app.omkar.lockedin.nativeui.ui.theme.premiumPressScale
import app.omkar.lockedin.nativeui.data.UpdateAvailabilityLogic
import app.omkar.lockedin.nativeui.data.UpdateAvailabilityStore
import androidx.core.content.edit
import kotlinx.coroutines.delay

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
    strictModeEnabled: Boolean = false,
    onToggleStrictMode: (Boolean) -> Unit = {},
    onInstallApk: ((String) -> Unit)? = null,
    updateStatus: String = "",
    updateProgress: Int? = null,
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
    var showSenseiLocalAiDialog by remember { mutableStateOf(false) }
    var showStudyPods by remember { mutableStateOf(false) }
    var showSyllabusGapDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showStudyPlanDialog by remember { mutableStateOf(false) }
    var showAppUpdatesDialog by remember { mutableStateOf(false) }
    var showWhatsNewDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showTermsOfUse by remember { mutableStateOf(false) }
    var showDataDisclosure by remember { mutableStateOf(false) }
    var showMusicShortcuts by remember { mutableStateOf(false) }
    var performanceMode by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.get(context))
    }
    // U1: app-open silent update state (throttled 12h in store).
    val installedVersion = BuildConfig.VERSION_NAME
    var updateState by remember { mutableStateOf(UpdateAvailabilityStore.read(context)) }
    LaunchedEffect(Unit) {
        updateState = UpdateAvailabilityStore.checkAndAwait(context)
    }
    // U2: Focus feedback switches (same prefs the Focus settings screen reads).
    var soundEffectsEnabled by remember { mutableStateOf(app.omkar.lockedin.nativeui.audio.UiSoundPlayer.isSoundSettingEnabled(context)) }
    var hapticsEnabled by remember { mutableStateOf(app.omkar.lockedin.nativeui.audio.UiSoundPlayer.isHapticsSettingEnabled(context)) }
    var keepScreenOn by remember {
        mutableStateOf(
            context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.PREF_KEY, app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.DEFAULT_ENABLED)
        )
    }
    var bodyReminderEnabled by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.data.BodyReminderScheduler.isEnabled(context))
    }
    var bodyReminderHour by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.data.BodyReminderScheduler.getHour(context))
    }
    var bodyReminderMinute by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.data.BodyReminderScheduler.getMinute(context))
    }
    var senseiLang by remember {
        mutableStateOf(
            context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                .getString(app.omkar.lockedin.nativeui.ai.SenseiPrompts.KEY_SENSEI_LANGUAGE, app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_EN)
                ?: app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_EN
        )
    }
    var appLanguage by remember {
        mutableStateOf(
            app.omkar.lockedin.nativeui.data.AppLanguageManager.getLanguage(context).let {
                if (it == app.omkar.lockedin.nativeui.data.AppLanguageManager.LANG_HINDI) "hi" else "en"
            }
        )
    }
    var showLanguageMigrationDialog by remember {
        mutableStateOf(
            app.omkar.lockedin.nativeui.data.AppLanguageManager.shouldPromptLanguageMigration(
                prefs = context.getSharedPreferences(app.omkar.lockedin.nativeui.data.AppLanguageManager.PREFS_NAME, Context.MODE_PRIVATE),
                senseiLangPref = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(app.omkar.lockedin.nativeui.ai.SenseiPrompts.KEY_SENSEI_LANGUAGE, null),
                hasSelectedExam = true
            )
        )
    }
    var calendarSummary by remember { mutableStateOf("Tap to check upcoming classes/exams (read-only)") }
    val senseiLangLabel = if (senseiLang == app.omkar.lockedin.nativeui.ai.SenseiPrompts.LANG_HI || appLanguage == "hi") {
        "हिन्दी"
    } else {
        "English"
    }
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
    var notebookAutoConvertShapes by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadNotebookPreferences(context).autoConvertShapes)
    }
    var showAllClasses by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.data.ClassLevelFilter.showAllClasses(context))
    }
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

            // U1: dismissible newer-version banner (no auto-download, no force update).
            val latestVer = updateState.latestVersion.orEmpty()
            val dismissedBanner = UpdateAvailabilityStore.isDismissed(context, latestVer)
            val snoozedUntil = UpdateAvailabilityStore.snoozedUntilMs(context, latestVer)
            val bannerVersion = UpdateAvailabilityLogic.bannerVersion(
                latestVersion = updateState.latestVersion,
                installedVersion = installedVersion,
                dismissed = dismissedBanner,
                nowMs = System.currentTimeMillis(),
                snoozedUntilMs = snoozedUntil
            )
            if (bannerVersion != null) {
                UpdateAvailableBanner(
                    version = bannerVersion,
                    onDownload = {
                        val apkUrl = updateState.apkUrl?.takeIf { it.isNotBlank() }
                        if (apkUrl != null && onInstallApk != null) {
                            onInstallApk(apkUrl)
                        } else {
                            runCatching {
                                val url = UpdateAvailabilityStore.releasePageUrl(updateState)
                                context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                            }
                        }
                    },
                    onDismiss = {
                        UpdateAvailabilityStore.dismissBanner(context, bannerVersion)
                        updateState = UpdateAvailabilityStore.read(context)
                    }
                )
            }

            // U2: ACCOUNT
            SettingsSectionHeader("Account", palette)
            SettingsGroupCard(palette) {
                SettingsRow("Sign-in status", AccountSummary(), Icons.Rounded.Person, onClick = onOpenAccount)
                SettingsRowDivider(palette)
                SettingsRow("Cloud Sync", driveSyncState.message, Icons.Rounded.Notifications, onClick = { showCloudSyncDialog = true })
                SettingsRowDivider(palette)
                SettingsRow(stringResource(R.string.card_appearance), AppearanceSummary(), Icons.Rounded.Palette, onClick = onOpenAppearance)
                SettingsRowDivider(palette)
                SettingsRow(stringResource(R.string.card_notifications), NotificationsSummary(), Icons.Rounded.Notifications, onClick = onOpenNotifications)
                SettingsRowDivider(palette)
                SettingsRow("Privacy & Legal", "Privacy policy, terms of use & permissions", Icons.Rounded.Shield, onClick = onOpenAbout)
            }

            // U2: STUDY
            SettingsSectionHeader("Study", palette)
            SettingsGroupCard(palette) {
                SettingsRow("Stream & exam target", StudySummary(), Icons.Rounded.Book, onClick = onOpenStudy)
                SettingsRowDivider(palette)
                SettingsRow(
                    "Daily goal",
                    "${FocusGoalLogic.formatHours(goalMinutes)} · adaptive with exam proximity",
                    Icons.Rounded.Timer,
                    onClick = {
                        goalHoursText = (goalMinutes / 60).toString()
                        showGoalDialog = true
                    }
                )
                SettingsRowDivider(palette)
                SettingsRow("Study Plan", "Full-syllabus monthly roadmap & weekly checkpoints", Icons.Rounded.Book, onClick = { showStudyPlanDialog = true })
                SettingsRowDivider(palette)
                SettingsRow(
                    "Sensei Local AI",
                    "LiteRT-LM v0.21.0 · storage path, download & status",
                    Icons.Rounded.Info,
                    onClick = { showSenseiLocalAiDialog = true }
                )
                SettingsRowDivider(palette)
                SettingsRow(
                    "Sensei settings",
                    if (aiKeyConnected) "Proactive plans + AI key connected" else "Weekly plans, patterns & exam nudges",
                    Icons.Rounded.Info,
                    onClick = { showSenseiSettings = true }
                )
                SettingsRowDivider(palette)
                SettingsRow("Calendar Sync", calendarSummary, Icons.Rounded.Notifications, onClick = {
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
                })
                SettingsRowDivider(palette)
                SettingsRow(
                    "Syllabus",
                    if (syllabusImported) "JEE Main syllabus (99 chapters)" else "Import JEE Main syllabus",
                    Icons.Rounded.Book,
                    onClick = { showSyllabusDialog = true }
                )
                SettingsRowDivider(palette)
                SettingsSwitchRow(
                    title = "Show all classes",
                    summary = "Show Class 11 and Class 12 chapters together",
                    checked = showAllClasses,
                    onCheckedChange = { enabled ->
                        showAllClasses = enabled
                        app.omkar.lockedin.nativeui.data.ClassLevelFilter.setShowAllClasses(context, enabled)
                    }
                )
                SettingsRowDivider(palette)
                SettingsRow(
                    "Find gaps in syllabus",
                    "Compare syllabus text/PDF against your tracked chapters",
                    Icons.Rounded.Book,
                    onClick = { showSyllabusGapDialog = true }
                )
                SettingsRowDivider(palette)
                SettingsRow("Study Pods", "Small async check-in groups (3-5 members)", Icons.Rounded.Person, onClick = { showStudyPods = true })
                SettingsRowDivider(palette)
                SettingsSwitchRow(
                    title = stringResource(R.string.body_reminder_title),
                    summary = stringResource(
                        R.string.body_reminder_summary,
                        app.omkar.lockedin.nativeui.data.BodyReminderScheduler.formatTime(bodyReminderHour, bodyReminderMinute)
                    ),
                    checked = bodyReminderEnabled,
                    onCheckedChange = { enabled ->
                        bodyReminderEnabled = enabled
                        app.omkar.lockedin.nativeui.data.BodyReminderScheduler.setEnabled(context, enabled)
                    }
                )
                if (bodyReminderEnabled) {
                    SettingsRowDivider(palette)
                    SettingsRow(
                        title = stringResource(R.string.body_reminder_time_title),
                        summary = app.omkar.lockedin.nativeui.data.BodyReminderScheduler.formatTime(bodyReminderHour, bodyReminderMinute),
                        icon = Icons.Rounded.Timer,
                        onClick = {
                            android.app.TimePickerDialog(
                                context,
                                { _, h, m ->
                                    bodyReminderHour = h
                                    bodyReminderMinute = m
                                    app.omkar.lockedin.nativeui.data.BodyReminderScheduler.setTime(context, h, m)
                                },
                                bodyReminderHour,
                                bodyReminderMinute,
                                true
                            ).show()
                        }
                    )
                }
            }

            // U2: FOCUS
            SettingsSectionHeader("Focus", palette)
            SettingsGroupCard(palette) {
                SettingsRow("Focus Guard permissions", "Usage access, accessibility & floating HUD", Icons.Rounded.Shield, onClick = onOpenFocus)
                SettingsRowDivider(palette)
                SettingsSwitchRow(
                    title = "Strict focus",
                    summary = "Block distracting apps while a session runs",
                    checked = strictModeEnabled,
                    onCheckedChange = onToggleStrictMode
                )
            }
            // U2: grouped feedback card (Sound + Haptics + Keep screen on).
            SettingsGroupCard(palette) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_sound_effects_title),
                    summary = stringResource(R.string.settings_sound_effects_desc),
                    checked = soundEffectsEnabled,
                    onCheckedChange = { enabled ->
                        soundEffectsEnabled = enabled
                        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.setSoundEnabled(context, enabled)
                        if (enabled) {
                            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playToggleOn(context)
                        } else {
                            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playToggleOff(context)
                        }
                    }
                )
                SettingsRowDivider(palette)
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_haptics_title),
                    summary = stringResource(R.string.settings_haptics_desc),
                    checked = hapticsEnabled,
                    onCheckedChange = { enabled ->
                        hapticsEnabled = enabled
                        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.setHapticsEnabled(context, enabled)
                        if (enabled) app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playToggleOn(context) else app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playToggleOff(context)
                    }
                )
                SettingsRowDivider(palette)
                SettingsSwitchRow(
                    title = "Keep screen on during focus",
                    summary = "Prevents screen timeout while timer runs. Releases on pause or exit.",
                    checked = keepScreenOn,
                    onCheckedChange = { enabled ->
                        keepScreenOn = enabled
                        context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
                            .edit { putBoolean(app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.PREF_KEY, enabled) }
                    }
                )
                SettingsRowDivider(palette)
                SettingsRow("Parking lot", "Save distracting thoughts during a session", Icons.Rounded.Timer, onClick = onOpenFocus)
                SettingsRowDivider(palette)
                SettingsRow(
                    "Focus music",
                    "Spotify, YouTube Music, YouTube lo-fi shortcuts",
                    Icons.Rounded.Timer,
                    onClick = { showMusicShortcuts = true }
                )
                SettingsRowDivider(palette)
                SettingsRow(
                    "Performance mode",
                    "${performanceMode.label} — animation & particle density",
                    Icons.Rounded.Timer,
                    onClick = {
                        val next = when (performanceMode) {
                            app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.AUTO ->
                                app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.FULL
                            app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.FULL ->
                                app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.REDUCED
                            app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.REDUCED ->
                                app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.AUTO
                        }
                        performanceMode = next
                        app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.set(context, next)
                    }
                )
            }

            // v3.5.1 G1: NOTEBOOK
            SettingsSectionHeader("Notebook", palette)
            SettingsGroupCard(palette) {
                SettingsSwitchRow(
                    title = stringResource(R.string.nb_auto_convert_shapes),
                    summary = stringResource(R.string.nb_auto_convert_shapes_hint),
                    checked = notebookAutoConvertShapes,
                    onCheckedChange = { enabled ->
                        notebookAutoConvertShapes = enabled
                        val cur = app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadNotebookPreferences(context)
                        app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.saveNotebookPreferences(
                            context,
                            cur.copy(autoConvertShapes = enabled)
                        )
                    }
                )
            }

            // U2: AI
            SettingsSectionHeader("AI", palette)
            SettingsGroupCard(palette) {
                SettingsRow(
                    "AI Key / BYOK",
                    if (aiKeyConnected) "Connected" else "Not connected — add your own key",
                    Icons.Rounded.Info,
                    onClick = { showAiAssistant = true }
                )
                SettingsRowDivider(palette)
                SettingsRow(
                    stringResource(R.string.settings_app_language_label),
                    senseiLangLabel,
                    Icons.Rounded.Info,
                    onClick = {
                        val next = if (appLanguage == "hi") "en" else "hi"
                        appLanguage = next
                        senseiLang = next
                        app.omkar.lockedin.nativeui.data.AppLanguageManager.completeLanguageMigration(
                            context.getSharedPreferences(app.omkar.lockedin.nativeui.data.AppLanguageManager.PREFS_NAME, Context.MODE_PRIVATE),
                            next
                        )
                        context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                            .edit { putString(app.omkar.lockedin.nativeui.ai.SenseiPrompts.KEY_SENSEI_LANGUAGE, next) }
                    }
                )
            }

            // U2: DATA
            SettingsSectionHeader("Data", palette)
            SettingsGroupCard(palette) {
                SettingsRow("Backup & Data", DataSummary(), Icons.Rounded.Info, onClick = onOpenData)
                SettingsRowDivider(palette)
                SettingsRow("Diagnostics", "Version, account, SHA-1, crash log share", Icons.Rounded.BugReport, onClick = { showDiagnosticsDialog = true })
            }

            // v3.6.13 G2: PRIVACY
            SettingsSectionHeader("Privacy", palette)
            SettingsGroupCard(palette) {
                SettingsRow("Data & Storage", "What stays local vs what syncs", Icons.Rounded.Lock, onClick = { showDataDisclosure = true })
                SettingsRowDivider(palette)
                SettingsRow("Privacy Policy", "How your data is stored and used", Icons.Rounded.Shield, onClick = { showPrivacyPolicy = true })
                SettingsRowDivider(palette)
                SettingsRow("Terms of Service", "Rules for using LOCKED-IN Study", Icons.Rounded.Book, onClick = { showTermsOfUse = true })
            }

            // U2: ABOUT
            val updateCheckedAt = if (updateState.lastResultMs > 0L) updateState.lastResultMs else updateState.lastCheckMs
            val latestVersion = updateState.latestVersion
            val updateSummary = when {
                latestVersion == null ->
                    "Not checked yet · ${UpdateAvailabilityLogic.relativeAge(updateCheckedAt, System.currentTimeMillis())}"
                UpdateAvailabilityLogic.isNewer(latestVersion, installedVersion) ->
                    "Latest: ${UpdateAvailabilityLogic.versionLabel(latestVersion)} · Checked ${UpdateAvailabilityLogic.relativeAge(updateCheckedAt, System.currentTimeMillis())}"
                else ->
                    "Up to date · Checked ${UpdateAvailabilityLogic.relativeAge(updateCheckedAt, System.currentTimeMillis())}"
            }
            SettingsSectionHeader("About", palette)
            SettingsGroupCard(palette) {
                SettingsRow("App Updates", updateSummary, Icons.Rounded.Info, onClick = { showAppUpdatesDialog = true })
                SettingsRowDivider(palette)
                SettingsRow("What's new", "Changes in v${BuildConfig.VERSION_NAME}", Icons.Rounded.Info, onClick = { showWhatsNewDialog = true })
                SettingsRowDivider(palette)
                SettingsRow("Privacy Policy", "How your data is stored and used", Icons.Rounded.Shield, onClick = { showPrivacyPolicy = true })
                SettingsRowDivider(palette)
                SettingsRow("Terms of Service", "Terms for using LOCKED-IN Study", Icons.Rounded.Book, onClick = { showTermsOfUse = true })
                SettingsRowDivider(palette)
                SettingsRow("Contact", "omkarpatel082010@gmail.com", Icons.Rounded.Person, onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_SENDTO, "mailto:omkarpatel082010@gmail.com".toUri())
                        )
                    }
                })
                SettingsRowDivider(palette)
                SettingsRow("Version", AboutSummary(), Icons.Rounded.Info, onClick = onOpenAbout)
            }
        }
    }
    if (showCloudSyncDialog) {
        CloudSyncDialog(
            palette = palette,
            onDismiss = { showCloudSyncDialog = false }
        )
    }
    if (showMusicShortcuts) {
        app.omkar.lockedin.nativeui.ui.audio.MusicShortcutsDialog(
            onDismiss = { showMusicShortcuts = false }
        )
    }
    if (showWhatsNewDialog) {
        app.omkar.lockedin.nativeui.data.ChangelogDialog(
            onDismiss = { showWhatsNewDialog = false }
        )
    }
    if (showSenseiLocalAiDialog) {
        SenseiModelSettingsDialog(
            palette = palette,
            onDismiss = { showSenseiLocalAiDialog = false }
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
                GlassDialogButton("Save") {
                    val hours = goalHoursText.toIntOrNull() ?: (FocusGoalLogic.DEFAULT_MINUTES / 60)
                    goalMinutes = FocusGoalLogic.sanitizeTarget(hours * 60)
                    context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit { putInt(FocusGoalLogic.PREFS_KEY_MINUTES, goalMinutes); putString(FocusGoalLogic.PREFS_KEY_MODE, FocusGoalLogic.MODE_ADAPTIVE) }
                }
            },
            dismissButton = {
                GlassDialogButton("Cancel")
            }
        )
    }
    if (showSyllabusDialog) {
        GlassAlertDialog(
            onDismissRequest = { showSyllabusDialog = false },
            title = { Text("Syllabus") },
            text = { Text(if (syllabusImported) "Syllabus: JEE Main (99 chapters)" else "Import the bundled JEE Main syllabus.") },
            confirmButton = {
                GlassDialogButton(if (syllabusImported) "Re-import" else "Import JEE Main syllabus") {
                    scope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                val app = context.applicationContext as LockedInApplication
                                val db = app.getContainer().database
                                val rawSyllabusJson = context.assets.open("syllabus/jee_main.json").bufferedReader().use { it.readText() }
                                val root = JSONObject(rawSyllabusJson)
                                val livingTree = SyllabusTreeLoader.buildFromLegacySyllabusJson(rawSyllabusJson)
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
                                        val classLevel = c.optString("classLevel", "").ifBlank {
                                            ChapterClassCatalog.classLevelForId(cid)
                                        }
                                        chapterRows += SyllabusChapterEntity(cid, sid, c.getString("name"), cid, c.getDouble("weight").toFloat(), ci, classLevel)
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
                                    db.syllabusNodeDao().upsertTree(livingTree.nodeEntities, livingTree.closures)
                                }
                                ChapterNormalizer.replaceAliases(aliasRows)
                                context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE).edit { putBoolean("syllabus_imported_jee_main", true); putString("exam_label", "JEE Main") }
                                // C5 trigger: syllabus import -> refresh cached student context.
                                runCatching { app.getContainer().studentContextRepository.refresh(force = true) }
                            }
                        }
                        if (result.isSuccess) { syllabusImported = true; syllabusMessage = "JEE Main syllabus imported (99 chapters)" }
                        else syllabusMessage = "Could not import syllabus: ${result.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                    }
                }
            },
            dismissButton = { GlassDialogButton("Cancel") }
        )
    }
    syllabusMessage?.let { message -> GlassAlertDialog(onDismissRequest = { syllabusMessage = null }, text = { Text(message) }, confirmButton = { GlassDialogButton("OK") }) }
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
            dismissButton = { GlassDialogButton("Close") }
        )
    }
    if (showAppUpdatesDialog) {
        AppUpdatesDialog(
            state = updateState,
            installedVersion = installedVersion,
            updateStatus = updateStatus,
            updateProgress = updateProgress,
            onStateChanged = { updateState = it },
            onInstallApk = onInstallApk,
            onDismiss = { showAppUpdatesDialog = false }
        )
    }
    if (showDiagnosticsDialog) {
        DiagnosticsDialog(onDismiss = { showDiagnosticsDialog = false })
    }
    if (showLanguageMigrationDialog) {
        GlassAlertDialog(
            onDismissRequest = {
                app.omkar.lockedin.nativeui.data.AppLanguageManager.markMigrationChecked(
                    context.getSharedPreferences(app.omkar.lockedin.nativeui.data.AppLanguageManager.PREFS_NAME, Context.MODE_PRIVATE)
                )
                showLanguageMigrationDialog = false
            },
            containerColor = palette.surface1,
            title = {
                Text(
                    text = stringResource(R.string.lang_migration_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.lang_migration_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                GlassDialogButton(stringResource(R.string.lang_english)) {
                    appLanguage = "en"
                    senseiLang = "en"
                    app.omkar.lockedin.nativeui.data.AppLanguageManager.completeLanguageMigration(
                        context.getSharedPreferences(app.omkar.lockedin.nativeui.data.AppLanguageManager.PREFS_NAME, Context.MODE_PRIVATE),
                        "en"
                    )
                    context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit { putString(app.omkar.lockedin.nativeui.ai.SenseiPrompts.KEY_SENSEI_LANGUAGE, "en") }
                    showLanguageMigrationDialog = false
                }
            },
            dismissButton = {
                GlassDialogButton(stringResource(R.string.lang_hindi)) {
                    appLanguage = "hi"
                    senseiLang = "hi"
                    app.omkar.lockedin.nativeui.data.AppLanguageManager.completeLanguageMigration(
                        context.getSharedPreferences(app.omkar.lockedin.nativeui.data.AppLanguageManager.PREFS_NAME, Context.MODE_PRIVATE),
                        "hi"
                    )
                    context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit { putString(app.omkar.lockedin.nativeui.ai.SenseiPrompts.KEY_SENSEI_LANGUAGE, "hi") }
                    showLanguageMigrationDialog = false
                }
            }
        )
    }
    if (showPrivacyPolicy) {
        PrivacyPolicyScreen(onBack = { showPrivacyPolicy = false })
    }
    if (showTermsOfUse) {
        TermsScreen(onBack = { showTermsOfUse = false })
    }
    if (showDataDisclosure) {
        DataDisclosureScreen(
            onBack = { showDataDisclosure = false },
            onExportAllData = {
                showDataDisclosure = false
                onOpenData()
            }
        )
    }
}

/** U1: Settings -> App Updates dialog with manual "Check now" and Download link. */
@Composable
private fun AppUpdatesDialog(
    state: UpdateAvailabilityStore.State,
    installedVersion: String,
    updateStatus: String = "",
    updateProgress: Int? = null,
    onStateChanged: (UpdateAvailabilityStore.State) -> Unit,
    onInstallApk: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    val checkedAt = if (state.lastResultMs > 0L) state.lastResultMs else state.lastCheckMs
    val available = state.latestVersion?.let { UpdateAvailabilityLogic.isNewer(it, installedVersion) } == true
    val latestLabel = state.latestVersion?.let { UpdateAvailabilityLogic.versionLabel(it) } ?: "—"
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("App Updates") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Latest: $latestLabel · Checked ${UpdateAvailabilityLogic.relativeAge(checkedAt, System.currentTimeMillis())}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Installed: v$installedVersion",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (checking) {
                    Text("Checking for updates…", style = MaterialTheme.typography.labelSmall)
                }
                if (updateStatus.isNotBlank()) {
                    Text(
                        text = updateStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (updateProgress != null) {
                    app.omkar.lockedin.nativeui.ui.components.LinearWavyProgressIndicator(
                        progress = { updateProgress.coerceIn(0, 100) / 100f },
                        color = EmeraldFocus,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !checking,
                onClick = {
                    checking = true
                    scope.launch {
                        val next = UpdateAvailabilityStore.checkAndAwait(context, force = true)
                        onStateChanged(next)
                        checking = false
                    }
                }
            ) { Text("Check now") }
        },
        dismissButton = {
            Row {
                if (available) {
                    val latestVer = state.latestVersion.orEmpty()
                    TextButton(onClick = {
                        val canInstall = app.omkar.lockedin.StreamingApkUpdater.canInstallPackages(context)
                        UpdateAvailabilityStore.recordUnknownSourcesResult(context, canInstall)
                        val action = UpdateAvailabilityLogic.resolveDownloadAction(
                            apkUrl = state.apkUrl,
                            canRequestPackageInstalls = canInstall
                        )
                        val apkUrl = state.apkUrl?.takeIf { it.isNotBlank() }
                        when (action) {
                            UpdateAvailabilityLogic.UpdateDownloadAction.DIRECT_DOWNLOAD,
                            UpdateAvailabilityLogic.UpdateDownloadAction.PERMISSION_GATED -> {
                                if (apkUrl != null && onInstallApk != null) {
                                    onInstallApk(apkUrl)
                                } else {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, UpdateAvailabilityStore.releasePageUrl(state).toUri())
                                        )
                                    }
                                }
                            }
                            UpdateAvailabilityLogic.UpdateDownloadAction.OPEN_RELEASE_PAGE -> {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, UpdateAvailabilityStore.releasePageUrl(state).toUri())
                                    )
                                }
                            }
                        }
                    }) { Text(stringResource(R.string.update_download_install)) }
                    TextButton(onClick = {
                        UpdateAvailabilityStore.snoozeFor24h(context, latestVer)
                        onDismiss()
                    }) { Text(stringResource(R.string.update_later)) }
                }
                GlassDialogButton("Close")
            }
        }
    )
}

/** U2/U1: Settings section overline (11sp uppercase, 1.2sp tracking). */
@Composable
private fun SettingsSectionHeader(title: String, palette: LockedInPalette) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.Medium
        ),
        color = palette.textSecondary,
        modifier = Modifier.padding(start = Dimens.space1, top = Dimens.space2)
    )
}

/** U1: Non-intrusive newer-version banner at the top of Settings. */
@Composable
private fun UpdateAvailableBanner(
    version: String,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.primary.copy(alpha = 0.16f))
            .border(1.dp, palette.primary.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusMd))
            .padding(start = Dimens.space4, end = Dimens.space1, top = Dimens.space1, bottom = Dimens.space1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "v$version available —",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDownload) { Text("Download") }
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss update banner",
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** U2: H-D2 card container: #11161D on dark themes, 1dp 8% white border, 16dp radius, 20h/16v padding. */
@Composable
private fun SettingsGroupCard(
    palette: LockedInPalette,
    content: @Composable ColumnScope.() -> Unit
) {
    val darkHd2 = palette.textPrimary.luminance() > 0.5f
    val container = if (darkHd2) Color(0xFF11161D) else palette.surface1
    val borderColor = if (darkHd2) Color.White.copy(alpha = 0.08f) else palette.textPrimary.copy(alpha = 0.08f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(container)
            .border(1.dp, borderColor, RoundedCornerShape(Dimens.radiusMd))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}

@Composable
private fun SettingsRowDivider(palette: LockedInPalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.textPrimary.copy(alpha = 0.06f))
    )
}

/** U2: interactive settings row with premiumPressScale and optional trailing slot. */
@Composable
private fun SettingsRow(
    title: String,
    summary: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .premiumPressScale(onClick = onClick)
            .padding(vertical = Dimens.space2),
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
                style = MaterialTheme.typography.bodyMedium,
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
        trailing?.invoke()
        if (trailing == null && icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null, // decorative
                tint = palette.primaryBright,
                modifier = Modifier.padding(start = Dimens.space3).size(22.dp)
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingsRow(
        title = title,
        summary = summary,
        icon = null,
        onClick = { onCheckedChange(!checked) },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBg,
                    checkedTrackColor = EmeraldFocus
                )
            )
        }
    )
}

/** U2: extracted diagnostics dialog shared by Settings -> Data and Settings -> About. */
@Composable
private fun DiagnosticsDialog(onDismiss: () -> Unit) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    val appVersion = BuildConfig.VERSION_NAME
    val signingSha1 = remember(context) { SigningSha1Helper.getAppSigningSha1(context) }
    val lastCrashDate = remember(context) { CrashLogger.getLastCrashDateWithinDays(context, 30) }
    // Diagnostics must identify the same Firebase SDK session used by FirestoreSyncManager.
    // PresenceAuth owns a separate REST-token cache which can lag behind account changes.
    val uid = remember {
        runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }
            .getOrNull().orEmpty().ifBlank { "(none)" }
    }
    val email = remember(context) { AccountMigrationManager.getSignedInEmail(context).ifBlank { "(guest)" } }
    val projectId = remember {
        app.omkar.lockedin.nativeui.data.FirebaseRoomsRepositoryProjectId.PROJECT_ID
    }
    val syncDiag = remember(context) { app.omkar.lockedin.nativeui.data.SyncDiagnostics.read(context) }
    val pendingQueue = app.omkar.lockedin.nativeui.data.SyncRepository.uiState.collectAsStateWithLifecycle().value.pendingQueueSize
    val lastSyncTs = remember(syncDiag) { app.omkar.lockedin.nativeui.data.SyncDiagnostics.formatTimestamp(syncDiag.finishedAtMs) }
    val aiTierStatuses = remember { app.omkar.lockedin.nativeui.ai.AiDiagnostics.allStatuses() }
    val lastAiError = remember { app.omkar.lockedin.nativeui.ai.AiDiagnostics.lastTierError }
    var showPermissionHelp by remember { mutableStateOf(false) }
    var isRunningCollectionCheck by remember { mutableStateOf(false) }
    var collectionResults by remember { mutableStateOf<List<app.omkar.lockedin.nativeui.data.CollectionDiagnosticResult>>(emptyList()) }
    var hasLegacyByokKey by remember(context) {
        mutableStateOf(app.omkar.lockedin.nativeui.ai.ByokVault.hasUnencryptedLegacyKey(context))
    }
    val scope = rememberCoroutineScope()
    val summaryText = remember(appVersion, signingSha1, uid, email, projectId, syncDiag, pendingQueue, lastCrashDate, aiTierStatuses, collectionResults) {
        buildString {
            appendLine("App: v$appVersion (${BuildConfig.VERSION_CODE})")
            appendLine("Signing SHA-1: $signingSha1")
            appendLine("Project ID: $projectId")
            appendLine("Firebase uid: $uid")
            appendLine("Account: $email")
            appendLine("Last sync: $lastSyncTs")
            appendLine("Sync attempted/succeeded/failed: ${syncDiag.attempted}/${syncDiag.succeeded}/${syncDiag.failed}")
            if (syncDiag.lastErrorCode.isNotBlank()) {
                val colSuffix = if (syncDiag.lastFailedCollection.isNotBlank()) " [collection=${syncDiag.lastFailedCollection}]" else ""
                appendLine("Last sync error: ${syncDiag.lastErrorCode}$colSuffix — ${syncDiag.lastErrorMessage}")
            }
            if (collectionResults.isNotEmpty()) {
                appendLine("Per-collection sync diagnostic:")
                appendLine(app.omkar.lockedin.nativeui.data.SyncDiagnostics.formatCollectionReport(collectionResults))
            }
            appendLine("Pending offline queue: $pendingQueue")
            if (aiTierStatuses.isNotEmpty()) {
                appendLine("AI Tier Status:")
                aiTierStatuses.forEach { st ->
                    val statusTag = if (st.ok) "OK" else "ERR(${st.httpCode})"
                    appendLine("  ${st.provider.shortName} ${st.tier.name} (${st.model}): $statusTag ${st.shortError}".trimEnd())
                }
            }
            if (lastAiError != null) {
                appendLine("Last AI tier error: ${lastAiError.provider.shortName} ${lastAiError.tier.name} HTTP ${lastAiError.httpCode} — ${lastAiError.shortError}")
            }
            appendLine("Last crash: ${lastCrashDate ?: "None"}")
        }.trim()
    }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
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
                Text(
                    text = "Project: $projectId · UID: $uid",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Text(
                    text = "Last sync: $lastSyncTs · ${syncDiag.attempted}/${syncDiag.succeeded}/${syncDiag.failed} (queue: $pendingQueue)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                if (syncDiag.lastErrorCode.isNotBlank()) {
                    val colText = if (syncDiag.lastFailedCollection.isNotBlank()) " (${syncDiag.lastFailedCollection})" else ""
                    Text(
                        text = "Last error: ${syncDiag.lastErrorCode}$colText — ${app.omkar.lockedin.nativeui.data.SyncDiagnostics.hintForError(syncDiag.lastErrorCode, syncDiag.lastErrorMessage)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.error
                    )
                    if (syncDiag.lastErrorCode.contains("PERMISSION_DENIED", ignoreCase = true)) {
                        TextButton(
                            onClick = { showPermissionHelp = !showPermissionHelp },
                            modifier = Modifier.semantics {
                                stateDescription = if (showPermissionHelp) "Expanded" else "Collapsed"
                            }
                        ) {
                            Text(
                                text = if (showPermissionHelp) stringResource(R.string.diag_show_less) else stringResource(R.string.diag_show_more),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primaryBright
                            )
                        }
                        if (showPermissionHelp) {
                            Text(
                                text = stringResource(R.string.diag_app_check_guidance),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }
                    }
                }
                if (collectionResults.isNotEmpty()) {
                    Text(
                        text = "Per-collection sync:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    collectionResults.forEach { r ->
                        Text(
                            text = "${r.collection}: ${r.status}" + if (r.detail.isNotBlank()) " (${r.detail})" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (r.status == "OK") palette.success else palette.error
                        )
                    }
                }
                if (aiTierStatuses.isNotEmpty()) {
                    Text(
                        text = "AI Status:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    aiTierStatuses.forEach { st ->
                        val color = if (st.ok) palette.success else palette.error
                        val statusText = if (st.ok) "Connected" else "Error ${st.httpCode}"
                        Text(
                            text = "${st.provider.shortName} · ${st.tier.userLabel}: $statusText" +
                                if (!st.ok && st.shortError.isNotBlank()) " — ${st.shortError.take(80)}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = color
                        )
                    }
                }
                if (hasLegacyByokKey) {
                    Text(
                        text = stringResource(R.string.byok_legacy_plaintext_warning),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.error
                    )
                    OutlinedButton(
                        onClick = {
                            val ok = app.omkar.lockedin.nativeui.ai.ByokVault.retryLegacyMigration(context)
                            hasLegacyByokKey = app.omkar.lockedin.nativeui.ai.ByokVault.hasUnencryptedLegacyKey(context)
                            val msgRes = if (ok) R.string.byok_migration_succeeded else R.string.byok_migration_failed
                            Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.byok_retry_migration), maxLines = 1)
                    }
                }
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
                        if (isRunningCollectionCheck) return@OutlinedButton
                        isRunningCollectionCheck = true
                        scope.launch {
                            collectionResults = app.omkar.lockedin.nativeui.data.FirestoreSyncManager.runPerCollectionDiagnostic(context)
                            isRunningCollectionCheck = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isRunningCollectionCheck) stringResource(R.string.diag_checking_collections) else stringResource(R.string.diag_run_per_collection),
                        maxLines = 1
                    )
                }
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
            GlassDialogButton(stringResource(R.string.nb_close))
        }
    )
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
                GlassDialogButton("Approve All") {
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
                    }
                }
            }
        },
        dismissButton = {
            GlassDialogButton("Close")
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
    val darkHd2 = palette.textPrimary.luminance() > 0.5f
    val container = if (darkHd2) Color(0xFF11161D) else palette.surface1
    val borderColor = if (darkHd2) Color.White.copy(alpha = 0.08f) else palette.textPrimary.copy(alpha = 0.08f)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .premiumPressScale(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(Dimens.radiusMd),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
        colors = CardDefaults.cardColors(
            containerColor = container,
            contentColor = palette.textPrimary
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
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
        val statusMsg = syncStatus.message.let { raw ->
            if (signedInEmail.isNotBlank() && raw.contains("Guest mode", ignoreCase = true)) {
                "Waiting to sync"
            } else {
                raw
            }
        }
        "${stringResource(R.string.summary_account, label)} · $statusMsg"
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
    onOpenData: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showTermsOfUse by remember { mutableStateOf(false) }
    var showDataDisclosure by remember { mutableStateOf(false) }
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
                        app.omkar.lockedin.nativeui.ui.components.LinearWavyProgressIndicator(
                            progress = { updateProgress.coerceIn(0, 100) / 100f },
                            color = EmeraldFocus,
                            trackColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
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
                    val updaterAction = app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.resolveDownloadAction(
                        remoteVersion = availableVersionLabel,
                        installedVersion = appVersion,
                        apkUrl = availableApkUrl
                    )
                    when (updaterAction) {
                        app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.DOWNLOAD_APK -> {
                            Button(
                                onClick = onInstallAvailableUpdate,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp),
                                shape = RoundedCornerShape(Dimens.radiusSm),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_install_apk, availableVersionLabel ?: "APK"),
                                    maxLines = 2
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
                                                app.omkar.lockedin.StreamingApkUpdater.RELEASES_WEB_LATEST_URL.toUri()
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp),
                                shape = RoundedCornerShape(Dimens.radiusSm)
                            ) {
                                Text(
                                    text = "Open GitHub release",
                                    maxLines = 2
                                )
                            }
                        }
                        app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction.UP_TO_DATE -> Unit
                    }
                }
            }

            SettingsCard(
                title = "Data & Storage",
                summary = "Local storage vs optional synced data",
                icon = Icons.Rounded.Lock,
                onClick = { showDataDisclosure = true },
                palette = palette
            )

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

    if (showDataDisclosure) {
        DataDisclosureScreen(
            onBack = { showDataDisclosure = false },
            onExportAllData = {
                showDataDisclosure = false
                onOpenData()
            }
        )
    }

    if (showDiagnosticsDialog) {
        DiagnosticsDialog(onDismiss = { showDiagnosticsDialog = false })
    }
}
