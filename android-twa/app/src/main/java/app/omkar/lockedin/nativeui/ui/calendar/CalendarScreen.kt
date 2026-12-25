package app.omkar.lockedin.nativeui.ui.calendar
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.state.EmptyState
import app.omkar.lockedin.nativeui.ui.state.NumberTicker
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.LockedInEmptyState
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.provider.CalendarContract
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.omkar.lockedin.nativeui.data.DayStudySummary
import app.omkar.lockedin.nativeui.data.FlaggedMistakeEntry
import app.omkar.lockedin.nativeui.data.MistakeLogSummary
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.StudySessionRecord
import app.omkar.lockedin.nativeui.data.TimelineBucket
import app.omkar.lockedin.nativeui.data.TimelineBucketKind
import app.omkar.lockedin.nativeui.ui.navigation.PermissionRationaleDialog
import app.omkar.lockedin.nativeui.ui.navigation.openAppDetailsSettings
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.SubjectVectorGlyph
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun CalendarScreen(
    uiState: CalendarUiState,
    onRefresh: () -> Unit,
    onSelectDate: (String) -> Unit,
    onSetViewMode: (CalendarViewMode) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onLogManualSession: (dateKey: String, minutes: Int, subject: String) -> Unit,
    onLaunchTenMinRevision: (subjectFilter: String?) -> Unit = {},
    applyLandscapeStatusBarPadding: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showQuickLogDialog by remember { mutableStateOf(false) }
    var showCalendarExportDialog by remember { mutableStateOf(false) }
    var selectedExportStartMs by remember {
        val initial = Calendar.getInstance().apply {
            add(Calendar.MINUTE, 15)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.MINUTE, (get(Calendar.MINUTE) / 15) * 15)
        }
        mutableLongStateOf(initial.timeInMillis)
    }
    var selectedExportDuration by remember { mutableIntStateOf(25) }
    var hasCalendarPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        )
    }
    var calendarPermissionDenied by remember { mutableStateOf(false) }
    var showCalendarRationale by remember { mutableStateOf(false) }
    var deviceEvents by remember { mutableStateOf<List<DeviceCalendarEvent>>(emptyList()) }
    val calendarPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCalendarPermission = granted
        calendarPermissionDenied = !granted
    }
    var selectedMistakeSubject by remember { mutableStateOf("All") }
    var mistakeRefreshTick by remember { mutableIntStateOf(0) }
    var pendingMediaEntry by remember { mutableStateOf<FlaggedMistakeEntry?>(null) }
    var pendingCameraTempFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }
    var recordingEntryKey by remember { mutableStateOf<String?>(null) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeRecordingFile by remember { mutableStateOf<File?>(null) }
    var playingEntryKey by remember { mutableStateOf<String?>(null) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecorder?.stop() }
            runCatching { activeRecorder?.release() }
            runCatching { activePlayer?.stop() }
            runCatching { activePlayer?.release() }
        }
    }

    val galleryPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val target = pendingMediaEntry
        if (uri != null && target != null) {
            val savedPath = StudyHistoryStore.saveCompressedMistakePhoto(context, uri)
            if (savedPath != null) {
                StudyHistoryStore.setMistakePhoto(context, target, savedPath)
                mistakeRefreshTick++
            } else {
                Toast.makeText(context, "Could not compress photo", Toast.LENGTH_SHORT).show()
            }
        }
        pendingMediaEntry = null
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val target = pendingMediaEntry
        val camUri = pendingCameraUri
        if (success && target != null && camUri != null) {
            val savedPath = StudyHistoryStore.saveCompressedMistakePhoto(context, camUri)
            if (savedPath != null) {
                StudyHistoryStore.setMistakePhoto(context, target, savedPath)
                mistakeRefreshTick++
            }
        }
        pendingCameraTempFile?.delete()
        pendingCameraTempFile = null
        pendingCameraUri = null
        pendingMediaEntry = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (tempFile, uri) = StudyHistoryStore.createMistakeCameraTempUri(context)
            pendingCameraTempFile = tempFile
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        } else {
            pendingMediaEntry = null
            Toast.makeText(context, "Camera permission needed to capture mistake photo", Toast.LENGTH_SHORT).show()
        }
    }

    fun startVoiceRecordingFor(entry: FlaggedMistakeEntry) {
        runCatching { activeRecorder?.stop() }
        runCatching { activeRecorder?.release() }
        val outFile = StudyHistoryStore.createMistakeAudioFile(context)
        try {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(22050)
                setAudioEncodingBitRate(64000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            activeRecorder = recorder
            activeRecordingFile = outFile
            recordingEntryKey = entry.key
        } catch (_: Exception) {
            outFile.delete()
            activeRecorder = null
            activeRecordingFile = null
            recordingEntryKey = null
            Toast.makeText(context, "Unable to start voice recording", Toast.LENGTH_SHORT).show()
        }
    }

    fun stopVoiceRecordingFor(entry: FlaggedMistakeEntry) {
        val file = activeRecordingFile
        val ok = runCatching {
            activeRecorder?.stop()
            activeRecorder?.release()
            true
        }.getOrDefault(false)
        activeRecorder = null
        activeRecordingFile = null
        recordingEntryKey = null
        if (ok && file != null && file.exists() && file.length() > 0L) {
            StudyHistoryStore.setMistakeAudio(context, entry, file.absolutePath)
            mistakeRefreshTick++
        } else {
            file?.delete()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val target = pendingMediaEntry
        pendingMediaEntry = null
        if (granted && target != null) {
            startVoiceRecordingFor(target)
        } else if (!granted) {
            Toast.makeText(context, "Microphone permission needed for voice notes", Toast.LENGTH_SHORT).show()
        }
    }

    fun togglePlayVoiceNote(entry: FlaggedMistakeEntry) {
        val path = entry.audioPath ?: return
        if (playingEntryKey == entry.key) {
            runCatching { activePlayer?.stop() }
            runCatching { activePlayer?.release() }
            activePlayer = null
            playingEntryKey = null
            return
        }
        runCatching { activePlayer?.stop() }
        runCatching { activePlayer?.release() }
        try {
            val player = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener {
                    runCatching { release() }
                    activePlayer = null
                    playingEntryKey = null
                }
                prepare()
                start()
            }
            activePlayer = player
            playingEntryKey = entry.key
        } catch (_: Exception) {
            activePlayer = null
            playingEntryKey = null
            Toast.makeText(context, "Unable to play voice note", Toast.LENGTH_SHORT).show()
        }
    }
    val latestUiState by rememberUpdatedState(uiState)
    val isHeatmapMode by remember {
        derivedStateOf { latestUiState.viewMode == CalendarViewMode.Heatmap12Weeks }
    }
    val mistakeLogSummary = remember(uiState, selectedMistakeSubject, mistakeRefreshTick) {
        StudyHistoryStore.getAllFlaggedMistakes(
            ctx = context,
            subjectFilter = if (selectedMistakeSubject == "All") null else selectedMistakeSubject
        )
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasCalendarPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        onRefresh()
    }

    LaunchedEffect(hasCalendarPermission) {
        deviceEvents = if (!hasCalendarPermission) emptyList() else withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val end = now + 7L * 24L * 60L * 60L * 1000L
                val instancesUri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                    .appendPath(now.toString())
                    .appendPath(end.toString())
                    .build()
                val projection = arrayOf(
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END
                )
                context.contentResolver.query(
                    instancesUri,
                    projection,
                    "${CalendarContract.Instances.VISIBLE}=1",
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC"
                )?.use { cursor ->
                    val titleIndex = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                    val startIndex = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                    val endIndex = cursor.getColumnIndex(CalendarContract.Instances.END)
                    val raw = buildList {
                        while (cursor.moveToNext()) {
                            val start = cursor.getLong(startIndex)
                            add(
                                DeviceCalendarEvent(
                                    title = if (titleIndex >= 0) cursor.getString(titleIndex).orEmpty().ifBlank { "Calendar event" } else "Calendar event",
                                    startMs = start,
                                    endMs = if (endIndex >= 0) cursor.getLong(endIndex) else start
                                )
                            )
                        }
                    }
                    app.omkar.lockedin.nativeui.data.CalendarSyncLogic.dedupeByTitleAndStart(
                        events = raw,
                        titleSelector = { it.title },
                        startSelector = { it.startMs }
                    ).take(8)
                }.orEmpty()
            }.getOrDefault(emptyList())
        }
    }

    // In landscape the app hides LockedInTopBar, so the system status bar sits directly on top
    // of this pane. Inset the title row / Quick Log button so they never slip under it.
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE ||
        windowWidthTier(config.screenWidthDp) == WindowWidthTier.STUDY_DECK_720
    val isLandscapeDeck = applyLandscapeStatusBarPadding && isLandscape

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .then(if (isLandscape) Modifier.displayCutoutPadding() else Modifier)
            .then(if (isLandscapeDeck) Modifier.statusBarsPadding() else Modifier),
        contentPadding = PaddingValues(
            start = if (isLandscape) 24.dp else 16.dp,
            end = if (isLandscape) 24.dp else 16.dp,
            top = if (isLandscape) 8.dp else 12.dp,
            bottom = 148.dp
        ),
        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_12)
    ) {
        item(contentType = "calendar_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = Dimens.space2)
                ) {
                    Text(
                        text = "Study Calendar & Streak",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "12-week consistency & session logs",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                val palette = LocalLockedInPalette.current
                Button(
                    onClick = { showQuickLogDialog = true },
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.textPrimary)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Quick Log",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        item(contentType = "streak_stats") {
            StreakStatsRow(
                currentStreak = uiState.currentStreak,
                longestStreak = uiState.longestStreak,
                total12WeekMinutes = uiState.total12WeekMinutes,
                activeDays = uiState.activeDays12Weeks
            )
        }

        item(contentType = "calendar_export") {
            val palette = LocalLockedInPalette.current
            Button(
                onClick = { showCalendarExportDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusSm),
                colors = ButtonDefaults.buttonColors(containerColor = palette.surface2, contentColor = palette.primary)
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(17.dp)) // decorative
                Spacer(modifier = Modifier.width(7.dp))
                Text(stringResource(R.string.cal_add_to_device), fontWeight = FontWeight.SemiBold)
            }
        }

        item(contentType = "device_calendar_events") {
            DeviceCalendarEventsCard(
                hasPermission = hasCalendarPermission,
                permissionDenied = calendarPermissionDenied,
                events = deviceEvents,
                onRequestPermission = {
                    if (calendarPermissionDenied) {
                        openAppDetailsSettings(context)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        showCalendarRationale = true
                    }
                }
            )
            if (showCalendarRationale) {
                PermissionRationaleDialog(
                    title = "Optional Device Calendar Access",
                    explanation = "Your local Study Calendar always works offline. Granting Calendar permission lets LOCKED-IN display your upcoming 7-day device events locally—nothing is synced or uploaded.",
                    confirmLabel = "Continue",
                    onConfirm = {
                        showCalendarRationale = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                        }
                    },
                    onDismiss = { showCalendarRationale = false }
                )
            }
        }

        item(contentType = "view_mode_toggle") {
            ViewModeToggle(
                selectedMode = uiState.viewMode,
                onSelectMode = onSetViewMode
            )
        }

        item(contentType = "calendar_grid") {
            if (isHeatmapMode) {
                TwelveWeekHeatmapCard(
                    dailyMinutes = uiState.dailyMinutes,
                    selectedDateKey = uiState.selectedDateKey,
                    onSelectDate = onSelectDate
                )
            } else {
                MonthlyCalendarCard(
                    year = uiState.displayedYear,
                    month = uiState.displayedMonth,
                    dailyMinutes = uiState.dailyMinutes,
                    selectedDateKey = uiState.selectedDateKey,
                    onShiftMonth = onShiftMonth,
                    onSelectDate = onSelectDate
                )
            }
        }

        item(contentType = "timeline_24h") {
            val timelineBuckets = remember(uiState.selectedDateKey, uiState.selectedDaySummary) {
                StudyHistoryStore.build24HourTimeline(context, uiState.selectedDateKey)
            }
            Timeline24HourCard(
                dateKey = uiState.selectedDateKey,
                buckets = timelineBuckets,
                totalStudyMinutes = uiState.selectedDaySummary.totalMinutes
            )
        }

        item(contentType = "selected_day_detail") {
            SelectedDayDetailCard(
                summary = uiState.selectedDaySummary,
                onOpenQuickLog = { showQuickLogDialog = true }
            )
        }
    }

    if (previewPhotoPath != null) {
        val bmp = remember(previewPhotoPath) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(previewPhotoPath, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(previewPhotoPath, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
        GlassAlertDialog(
            onDismissRequest = { previewPhotoPath = null },
            containerColor = LocalLockedInPalette.current.surface1,
            title = { Text(stringResource(R.string.cal_mistake_photo), color = TextPrimary) },
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Mistake photo preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(Dimens.radiusSm)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(stringResource(R.string.cal_photo_unavailable), color = TextSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = { previewPhotoPath = null }) {
                    Text(stringResource(R.string.nb_close), color = LocalLockedInPalette.current.primaryBright)
                }
            }
        )
    }

    if (showQuickLogDialog) {
        QuickLogSessionDialog(
            dateKey = uiState.selectedDateKey,
            streamSubjects = uiState.streamSubjects,
            onConfirm = { mins, subject ->
                onLogManualSession(uiState.selectedDateKey, mins, subject)
                showQuickLogDialog = false
            },
            onDismiss = { showQuickLogDialog = false }
        )
    }

    if (showCalendarExportDialog) {
        val startCalendar = Calendar.getInstance().apply { timeInMillis = selectedExportStartMs }
        GlassAlertDialog(
            onDismissRequest = { showCalendarExportDialog = false },
            title = { Text(stringResource(R.string.cal_plan_session)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space3)) {
                    Text(stringResource(R.string.cal_plan_session_desc), color = TextSecondary)
                    Button(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    selectedExportStartMs = Calendar.getInstance().apply {
                                        set(Calendar.HOUR_OF_DAY, hour)
                                        set(Calendar.MINUTE, minute)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                        if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                                    }.timeInMillis
                                },
                                startCalendar.get(Calendar.HOUR_OF_DAY),
                                startCalendar.get(Calendar.MINUTE),
                                false
                            ).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SlateElevated, contentColor = LocalLockedInPalette.current.primaryBright)
                    ) {
                        Text(stringResource(R.string.cal_start_time, SimpleDateFormat("EEE, h:mm a", Locale.getDefault()).format(startCalendar.time)))
                    }
                    Text(stringResource(R.string.cal_duration), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        listOf(15, 25, 45, 60, 90).forEach { minutes ->
                            TextButton(
                                onClick = { selectedExportDuration = minutes },
                                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                                    contentColor = if (selectedExportDuration == minutes) LocalLockedInPalette.current.primaryBright else TextSecondary
                                )
                            ) { Text(stringResource(R.string.cal_minutes_short, minutes)) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val start = Calendar.getInstance().apply { timeInMillis = selectedExportStartMs }
                    if (start.timeInMillis <= System.currentTimeMillis()) start.add(Calendar.DAY_OF_YEAR, 1)
                    val end = start.timeInMillis + selectedExportDuration * 60_000L
                    val intent = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).apply {
                        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start.timeInMillis)
                        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
                        putExtra(CalendarContract.Events.TITLE, "LOCKED-IN Study Session")
                        putExtra(CalendarContract.Events.DESCRIPTION, "Planned study session from LOCKED-IN Study.")
                    }
                    runCatching { context.startActivity(intent) }
                        .onFailure { Toast.makeText(context, "No calendar app is available.", Toast.LENGTH_SHORT).show() }
                    showCalendarExportDialog = false
                }) { Text(stringResource(R.string.cal_open_calendar)) }
            },
            dismissButton = { TextButton(onClick = { showCalendarExportDialog = false }) { Text(stringResource(R.string.nb_cancel)) } }
        )
    }
}

private data class DeviceCalendarEvent(val title: String, val startMs: Long, val endMs: Long)

@Composable
private fun DeviceCalendarEventsCard(
    hasPermission: Boolean,
    permissionDenied: Boolean,
    events: List<DeviceCalendarEvent>,
    onRequestPermission: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface).border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd)).padding(Motion.SPACE_12),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        Text(stringResource(R.string.cal_device_optional), style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        when {
            !hasPermission -> {
                Text(
                    text = if (permissionDenied) {
                        "Calendar access was denied. Your local Study Calendar still works offline. You can enable it in App Settings anytime."
                    } else {
                        "Your local Study Calendar works offline by default. Optionally allow Calendar access to preview upcoming 7-day device events."
                    },
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = onRequestPermission) {
                    Text(if (permissionDenied) "Open App Settings" else "Allow calendar access")
                }
            }
            events.isEmpty() -> EmptyState(
                illustration = {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null, // decorative
                        tint = LocalLockedInPalette.current.textSecondary,
                        modifier = Modifier.size(40.dp)
                    )
                },
                title = stringResource(R.string.cal_events_empty_title),
                body = stringResource(R.string.cal_events_empty_body),
                actionLabel = stringResource(if (!hasPermission) R.string.cal_events_allow_cta else R.string.cal_events_add_cta),
                onAction = onRequestPermission
            )
            else -> events.forEach { event ->
                val start = SimpleDateFormat("EEE, h:mm a", Locale.getDefault()).format(java.util.Date(event.startMs))
                Text("$start  •  ${event.title}", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StreakStatsRow(
    currentStreak: Int,
    longestStreak: Int,
    total12WeekMinutes: Int,
    activeDays: Int
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        StatTile(
            modifier = Modifier.weight(1f),
            label = "Streak",
            value = "${currentStreak}d",
            accent = palette.secondary,
            showFlame = currentStreak > 0
        )
        StatTile(
            modifier = Modifier.weight(1f),
            label = "Best",
            value = "${longestStreak}d",
            accent = palette.primary
        )
        StatTile(
            modifier = Modifier.weight(1f),
            label = "12W Focus",
            value = formatCompactDuration(total12WeekMinutes),
            accent = palette.primary
        )
        StatTile(
            modifier = Modifier.weight(1f),
            label = "Active",
            value = "${activeDays}d",
            accent = palette.textSecondary
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    showFlame: Boolean = false
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_8),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showFlame) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null, // decorative
                    tint = palette.secondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            NumberTicker(
                value = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun ViewModeToggle(
    selectedMode: CalendarViewMode,
    onSelectMode: (CalendarViewMode) -> Unit
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
            .padding(Dimens.space1),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space1)
    ) {
        CalendarViewMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val label = if (mode == CalendarViewMode.Heatmap12Weeks) "12-Week Heatmap" else "Monthly Grid"
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(if (selected) palette.primary else Color.Transparent)
                    .clickable { onSelectMode(mode) }
                    .padding(vertical = Dimens.space2),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) palette.textPrimary else palette.textSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun TwelveWeekHeatmapCard(
    dailyMinutes: Map<String, Int>,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit
) {
    val palette = LocalLockedInPalette.current
    val weeks = remember { build12WeekColumns() }
    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
    val today = remember { StudyHistoryStore.todayKey() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusLg))
            .padding(Dimens.space4)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "12-Week Study Heatmap",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Tap any day",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                dayLabels.forEach { d ->
                    Box(
                        modifier = Modifier.size(width = 16.dp, height = 20.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }

            weeks.forEach { column ->
                Column(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                    column.forEach { cell ->
                        if (cell == null) {
                            Spacer(modifier = Modifier.size(20.dp))
                        } else {
                            val mins = dailyMinutes[cell] ?: 0
                            val isSelected = cell == selectedDateKey
                            val isToday = cell == today
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(heatmapColorForMinutes(mins, palette))
                                    .border(
                                        width = if (isSelected) 1.8.dp else if (isToday) 1.dp else 0.5.dp,
                                        color = when {
                                            isSelected -> palette.textPrimary
                                            isToday -> palette.primary
                                            else -> palette.border
                                        },
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .clickable { onSelectDate(cell) }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.cal_less), style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(modifier = Modifier.width(6.dp))
            listOf(0, 15, 45, 90, 150).forEach { sampleMins ->
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(heatmapColorForMinutes(sampleMins, palette))
                        .border(0.5.dp, palette.border, RoundedCornerShape(4.dp))
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(stringResource(R.string.cal_more), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
    }
}

@Composable
private fun MonthlyCalendarCard(
    year: Int,
    month: Int,
    dailyMinutes: Map<String, Int>,
    selectedDateKey: String,
    onShiftMonth: (Int) -> Unit,
    onSelectDate: (String) -> Unit
) {
    val monthTitle = remember(year, month) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
    }
    val cells = remember(year, month) { buildMonthGridCells(year, month) }
    val today = remember { StudyHistoryStore.todayKey() }
    val headers = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusLg))
            .padding(Motion.SPACE_12)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onShiftMonth(-1) }) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = TextPrimary)
            }
            Text(
                text = monthTitle,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = { onShiftMonth(1) }) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = TextPrimary)
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            headers.forEach { h ->
                Text(
                    text = h,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        cells.chunked(7).forEach { weekRow ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
            ) {
                weekRow.forEach { cell ->
                    if (cell == null) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val (dayNum, dateKey) = cell
                        val mins = dailyMinutes[dateKey] ?: 0
                        val isSelected = dateKey == selectedDateKey
                        val isToday = dateKey == today
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(heatmapColorForMinutes(mins, palette))
                                .border(
                                    width = if (isSelected) 1.8.dp else if (isToday) 1.dp else 0.5.dp,
                                    color = when {
                                        isSelected -> palette.textPrimary
                                        isToday -> palette.primary
                                        else -> palette.border
                                    },
                                    shape = RoundedCornerShape(Dimens.radiusSm)
                                )
                                .clickable { onSelectDate(dateKey) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayNum.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (mins > 0 || isSelected) TextPrimary else TextSecondary,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedDayDetailCard(
    summary: DayStudySummary,
    onOpenQuickLog: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusLg))
            .padding(Dimens.space4)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = formatReadableDate(summary.dateKey),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${summary.totalMinutes} min studied · ${summary.sessions.size} session${if (summary.sessions.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        if (summary.subjectMinutes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                summary.subjectMinutes.forEach { (subject, mins) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.primaryDim.copy(alpha = 0.45f))
                            .border(1.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                            .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                    ) {
                        Text(
                            text = "$subject · ${mins}m",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (summary.sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(LocalLockedInPalette.current.surface2)
                    .padding(Motion.SPACE_12),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (summary.totalMinutes > 0) {
                        "${summary.totalMinutes} minutes logged on this day."
                    } else {
                        "No study sessions logged on this day yet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                summary.sessions.forEach { session ->
                    SessionRow(session = session)
                }
            }
        }
    }
}

@Composable
private fun SessionRow(session: StudySessionRecord) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface2)
            .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(EmeraldFocus)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = session.subject,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    val subtitle = if (session.questionsSolved > 0) {
                        "${session.mode} • ${session.questionsSolved} Qs"
                    } else {
                        session.mode
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null, // decorative
                    tint = palette.primaryBright,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${session.minutes}m",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.primaryBright,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (session.mistakeNotes.isNotEmpty()) {
            session.mistakeNotes.forEach { note ->
                Row(
                    modifier = Modifier.padding(start = Motion.SPACE_16),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null, // decorative
                        tint = AmberStreak,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak
                    )
                }
            }
        }
    }
}

private const val COLLAPSED_MISTAKE_LIMIT = 3

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MistakeLogCard(
    summary: MistakeLogSummary,
    selectedSubject: String,
    onSelectSubject: (String) -> Unit,
    onToggleResolve: (FlaggedMistakeEntry) -> Unit,
    onLaunchTenMinRevision: () -> Unit = {},
    recordingEntryKey: String? = null,
    playingEntryKey: String? = null,
    onPickGalleryPhoto: (FlaggedMistakeEntry) -> Unit = {},
    onCaptureCameraPhoto: (FlaggedMistakeEntry) -> Unit = {},
    onViewPhoto: (String) -> Unit = {},
    onToggleRecordVoice: (FlaggedMistakeEntry) -> Unit = {},
    onTogglePlayVoice: (FlaggedMistakeEntry) -> Unit = {}
) {
    val subjects = remember { listOf("All", "Physics", "Chemistry", "Maths", "Biology") }
    var showAllMistakes by remember(selectedSubject) { mutableStateOf(false) }
    val resolvedCount = remember(summary.mistakes) { summary.mistakes.count { it.isResolved } }
    val unresolvedCount = remember(summary.mistakes, resolvedCount) { summary.mistakes.size - resolvedCount }
    val visibleMistakes = remember(summary.mistakes, showAllMistakes) {
        if (showAllMistakes || summary.mistakes.size <= COLLAPSED_MISTAKE_LIMIT) {
            summary.mistakes
        } else {
            summary.mistakes.take(COLLAPSED_MISTAKE_LIMIT)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
            .padding(Dimens.space4)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mistake Log",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${summary.mistakes.size} flagged note${if (summary.mistakes.size == 1) "" else "s"}" +
                        if (resolvedCount > 0) " · $resolvedCount resolved" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            val avgSeconds = summary.avgSecondsPerQuestion
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (unresolvedCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(EmeraldFocus.copy(alpha = 0.16f))
                            .border(1.dp, EmeraldFocus.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                            .clickable(onClick = onLaunchTenMinRevision)
                            .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                    ) {
                        Text(
                            text = "10-Min Revision ($unresolvedCount)",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = EmeraldFocus,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                if (avgSeconds != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(LocalLockedInPalette.current.primaryDim.copy(alpha = 0.45f))
                            .border(
                                1.dp,
                                LocalLockedInPalette.current.primary.copy(alpha = 0.45f),
                                RoundedCornerShape(Dimens.radiusSm)
                            )
                            .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                    ) {
                        Text(
                            text = "Avg ${formatAvgSecondsPerQuestion(avgSeconds)}/Q",
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalLockedInPalette.current.primaryBright,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
            verticalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            subjects.forEach { subject ->
                val active = selectedSubject == subject
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(if (active) LocalLockedInPalette.current.primary else SlateElevated)
                        .border(1.dp, if (active) LocalLockedInPalette.current.primaryBright else SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                        .clickable { onSelectSubject(subject) }
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_4)
                ) {
                    Text(
                        text = subject,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) TextPrimary else TextSecondary,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (summary.mistakes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(LocalLockedInPalette.current.surface2)
                    .padding(Motion.SPACE_12),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedSubject == "All") {
                        "No flagged mistakes logged yet."
                    } else {
                        "No flagged mistakes for $selectedSubject yet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                visibleMistakes.forEach { entry ->
                    key(entry.key) {
                        MistakeNoteRow(
                            entry = entry,
                            isRecording = recordingEntryKey == entry.key,
                            isPlaying = playingEntryKey == entry.key,
                            onToggleResolve = { onToggleResolve(entry) },
                            onPickGalleryPhoto = { onPickGalleryPhoto(entry) },
                            onCaptureCameraPhoto = { onCaptureCameraPhoto(entry) },
                            onViewPhoto = { entry.photoPath?.let(onViewPhoto) },
                            onToggleRecordVoice = { onToggleRecordVoice(entry) },
                            onTogglePlayVoice = { onTogglePlayVoice(entry) }
                        )
                    }
                }
                if (summary.mistakes.size > COLLAPSED_MISTAKE_LIMIT) {
                    TextButton(
                        onClick = { showAllMistakes = !showAllMistakes },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            text = if (showAllMistakes) {
                                "Show less"
                            } else {
                                "Show all (${summary.mistakes.size})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalLockedInPalette.current.primaryBright
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MistakeNoteRow(
    entry: FlaggedMistakeEntry,
    isRecording: Boolean = false,
    isPlaying: Boolean = false,
    onToggleResolve: () -> Unit,
    onPickGalleryPhoto: () -> Unit = {},
    onCaptureCameraPhoto: () -> Unit = {},
    onViewPhoto: () -> Unit = {},
    onToggleRecordVoice: () -> Unit = {},
    onTogglePlayVoice: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(if (entry.isResolved) SlateElevated.copy(alpha = 0.55f) else SlateElevated)
            .clickable(onClick = onToggleResolve)
            .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
        horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (entry.isResolved) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (entry.isResolved) "Resolved" else "Mark resolved",
            tint = if (entry.isResolved) EmeraldFocus else TextMuted,
            modifier = Modifier.padding(top = 2.dp).size(18.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val token = StudyHistoryStore.subjectVisualToken(entry.subject)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                    ) {
                        SubjectVectorGlyph(
                            subject = entry.subject,
                            tint = if (entry.isResolved) TextMuted else Color(token.colorHex),
                            size = 13.dp
                        )
                        Text(
                            text = entry.subject,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (entry.isResolved) TextMuted else Color(token.colorHex),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusXs))
                            .background(AmberStreak.copy(alpha = 0.16f))
                            .padding(horizontal = Motion.SPACE_4, vertical = 2.dp)
                    ) {
                        Text(
                            text = entry.errorClass.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberStreak,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = formatReadableDate(entry.dateKey),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = null, // decorative
                    tint = if (entry.isResolved) TextMuted else AmberStreak,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodySmall.copy(
                        textDecoration = if (entry.isResolved) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (entry.isResolved) TextMuted else AmberStreak
                )
            }
            // Mistake Media Row: Compressed Photo Thumbnail + Camera/Gallery + .m4a Voice Note
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val thumbBmp: ImageBitmap? = remember(entry.photoPath) {
                    entry.photoPath?.let { path ->
                        runCatching {
                            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                            BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
                        }.getOrNull()
                    }
                }
                if (thumbBmp != null) {
                    Image(
                        bitmap = thumbBmp,
                        contentDescription = "Attached mistake photo",
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(Dimens.radiusXs))
                            .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.6f), RoundedCornerShape(Dimens.radiusXs))
                            .clickable(onClick = onViewPhoto),
                        contentScale = ContentScale.Crop
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(Dimens.radiusXs))
                        .background(LocalLockedInPalette.current.surface1)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusXs))
                        .clickable(onClick = onCaptureCameraPhoto)
                        .padding(horizontal = Motion.SPACE_8, vertical = Dimens.space1)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Camera", tint = LocalLockedInPalette.current.primaryBright, modifier = Modifier.size(13.dp))
                        Text(stringResource(R.string.cal_cam), style = LockedInTypography.labelSmall, color = TextSecondary, fontWeight = FontWeight.Medium)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(Dimens.radiusXs))
                        .background(LocalLockedInPalette.current.surface1)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusXs))
                        .clickable(onClick = onPickGalleryPhoto)
                        .padding(horizontal = Motion.SPACE_8, vertical = Dimens.space1)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Gallery", tint = LocalLockedInPalette.current.primaryBright, modifier = Modifier.size(13.dp))
                        Text(stringResource(R.string.cal_photo), style = LockedInTypography.labelSmall, color = TextSecondary, fontWeight = FontWeight.Medium)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(Dimens.radiusXs))
                        .background(if (isRecording) CrimsonAlert.copy(alpha = 0.2f) else LocalLockedInPalette.current.surface)
                        .border(1.dp, if (isRecording) CrimsonAlert else SlateBorder, RoundedCornerShape(Dimens.radiusXs))
                        .clickable(onClick = onToggleRecordVoice)
                        .padding(horizontal = Motion.SPACE_8, vertical = Dimens.space1)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(
                            imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isRecording) "Stop recording" else "Record voice note",
                            tint = if (isRecording) CrimsonAlert else EmeraldFocus,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isRecording) "Stop" else "Voice",
                            style = LockedInTypography.labelSmall,
                            color = if (isRecording) CrimsonAlert else TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (entry.audioPath != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusXs))
                            .background(if (isPlaying) EmeraldFocus.copy(alpha = 0.2f) else LocalLockedInPalette.current.primaryDim.copy(alpha = 0.55f))
                            .border(1.dp, if (isPlaying) EmeraldFocus else LocalLockedInPalette.current.primary.copy(alpha = 0.6f), RoundedCornerShape(Dimens.radiusXs))
                            .clickable(onClick = onTogglePlayVoice)
                            .padding(horizontal = Motion.SPACE_8, vertical = Dimens.space1)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Stop playback" else "Play voice note",
                                tint = if (isPlaying) EmeraldFocus else LocalLockedInPalette.current.primaryBright,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isPlaying) "Playing" else "Play .m4a",
                                style = LockedInTypography.labelSmall,
                                color = if (isPlaying) EmeraldFocus else LocalLockedInPalette.current.primaryBright,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatAvgSecondsPerQuestion(seconds: Int): String {
    if (seconds < 60) return "${seconds}s"
    val mins = seconds / 60
    val rem = seconds % 60
    return if (rem == 0) "${mins}m" else "${mins}m ${rem}s"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLogSessionDialog(
    dateKey: String,
    streamSubjects: List<String>,
    onConfirm: (minutes: Int, subject: String) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(15, 25, 45, 60, 90)
    val subjectPresets = streamSubjects.ifEmpty { listOf("Physics", "Chemistry", "Maths", "Biology", "Revision") }
    var selectedMinutes by remember { mutableIntStateOf(25) }
    var customMinutesText by remember { mutableStateOf("25") }
    var subjectText by remember { mutableStateOf(subjectPresets.firstOrNull() ?: "General") }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLockedInPalette.current.surface,
        titleContentColor = TextPrimary,
        textContentColor = TextPrimary,
        title = { Text(stringResource(R.string.cal_quick_log_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space3)) {
                Text(
                    text = "Logging for ${formatReadableDate(dateKey)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Text(
                    text = "Duration (minutes)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    presets.forEach { mins ->
                        val active = selectedMinutes == mins && customMinutesText == mins.toString()
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (active) LocalLockedInPalette.current.primary else SlateElevated)
                                .border(1.dp, if (active) LocalLockedInPalette.current.primaryBright else SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                                .clickable {
                                    selectedMinutes = mins
                                    customMinutesText = mins.toString()
                                }
                                .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_4)
                        ) {
                            Text(
                                text = "${mins}m",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) TextPrimary else TextSecondary
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }.take(3)
                        customMinutesText = digits
                        selectedMinutes = digits.toIntOrNull()?.coerceIn(1, 360) ?: 0
                    },
                    label = { Text(stringResource(R.string.cal_custom_minutes)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg,
                        focusedBorderColor = LocalLockedInPalette.current.primary,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Text(
                    text = "Subject Tag",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    subjectPresets.forEach { tag ->
                        val active = subjectText.equals(tag, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (active) LocalLockedInPalette.current.primary else SlateElevated)
                                .border(1.dp, if (active) LocalLockedInPalette.current.primaryBright else SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                                .clickable { subjectText = tag }
                                .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) TextPrimary else TextSecondary
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = subjectText,
                    onValueChange = { subjectText = it.take(48) },
                    label = { Text(stringResource(R.string.cal_subject)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg,
                        focusedBorderColor = LocalLockedInPalette.current.primary,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = customMinutesText.toIntOrNull()?.coerceIn(1, 360) ?: selectedMinutes
                    if (mins > 0) {
                        onConfirm(mins, subjectText.ifBlank { "General" })
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary, contentColor = TextPrimary)
            ) {
                Text(stringResource(R.string.cal_save_session))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.nb_cancel)) }
        }
    )
}

private fun heatmapColorForMinutes(minutes: Int, palette: app.omkar.lockedin.nativeui.ui.theme.LockedInPalette): Color {
    val empty = palette.surface2
    val p = palette.primary
    val pBright = palette.primaryBright
    return when {
        minutes <= 0 -> empty
        minutes < 25 -> p.copy(alpha = 0.28f)
        minutes < 60 -> p.copy(alpha = 0.52f)
        minutes < 120 -> p.copy(alpha = 0.80f)
        else -> pBright
    }
}

private fun build12WeekColumns(): List<List<String?>> {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    // Find Monday of 11 weeks ago (total 12 weeks including current week)
    val start = (today.clone() as Calendar).apply {
        firstDayOfWeek = Calendar.MONDAY
        val dow = get(Calendar.DAY_OF_WEEK)
        val offsetToMonday = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
        add(Calendar.DAY_OF_YEAR, -offsetToMonday)
        add(Calendar.WEEK_OF_YEAR, -11)
    }

    val columns = mutableListOf<List<String?>>()
    val cursor = start.clone() as Calendar
    for (week in 0 until 12) {
        val col = mutableListOf<String?>()
        for (day in 0 until 7) {
            if (cursor.after(today)) {
                col.add(null)
            } else {
                col.add(fmt.format(cursor.time))
            }
            cursor.add(Calendar.DAY_OF_YEAR, 1)
        }
        columns.add(col)
    }
    return columns
}

private fun buildMonthGridCells(year: Int, month: Int): List<Pair<Int, String>?> {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    val leadingBlanks = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    val list = mutableListOf<Pair<Int, String>?>()
    repeat(leadingBlanks) { list.add(null) }
    for (d in 1..daysInMonth) {
        cal.set(Calendar.DAY_OF_MONTH, d)
        list.add(d to fmt.format(cal.time))
    }
    while (list.size % 7 != 0) {
        list.add(null)
    }
    return list
}

private fun formatReadableDate(dateKey: String): String {
    if (dateKey == StudyHistoryStore.todayKey()) return "Today · $dateKey"
    if (dateKey == StudyHistoryStore.yesterdayKey()) return "Yesterday · $dateKey"
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
        if (parsed != null) {
            SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(parsed)
        } else {
            dateKey
        }
    } catch (_: Exception) {
        dateKey
    }
}

private fun formatCompactDuration(minutes: Int): String {
    if (minutes <= 0) return "0m"
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

@Composable
private fun Timeline24HourCard(
    dateKey: String,
    buckets: List<TimelineBucket>,
    totalStudyMinutes: Int,
    onStartFocus: (() -> Unit)? = null
) {
    var inspectedBucket by remember(dateKey) { mutableStateOf<TimelineBucket?>(null) }
    val breakBucketsCount = remember(buckets) { buckets.count { it.kind == TimelineBucketKind.POWER_BREAK } }

    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusLg))
            .padding(Dimens.space4),
        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "24-Hour 10m Timeline",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${totalStudyMinutes}m study · ${breakBucketsCount * 10}m power break",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            if (totalStudyMinutes > 0 || breakBucketsCount > 0) {
                Text(
                    text = "Tap slot",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalLockedInPalette.current.primaryBright
                )
            }
        }

        if (totalStudyMinutes <= 0 && breakBucketsCount == 0) {
            Text(
                text = "No sessions today. Start one to see your timeline.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            if (onStartFocus != null) {
                OutlinedButton(
                    onClick = onStartFocus,
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text("Start")
                }
            }
            return@Column
        }

        // 144-slot bar (6 rows x 24 buckets = 144 x 10-min slots, or 4-hour blocks)
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
            for (blockIdx in 0 until 6) {
                val startSlot = blockIdx * 24
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format(Locale.US, "%02d", blockIdx * 4),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        modifier = Modifier.width(20.dp)
                    )
                    for (offset in 0 until 24) {
                        val bucket = buckets.getOrNull(startSlot + offset)
                        val bgColor = when (bucket?.kind) {
                            TimelineBucketKind.STUDY -> Color(StudyHistoryStore.subjectVisualToken(bucket.subject).colorHex)
                            TimelineBucketKind.POWER_BREAK -> palette.secondary.copy(alpha = 0.72f)
                            else -> palette.surface2
                        }
                        val isSelected = inspectedBucket?.slotIndex == bucket?.slotIndex && bucket != null
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(Dimens.radiusXs))
                                .background(bgColor)
                                .then(
                                    if (isSelected) Modifier.border(1.5.dp, TextPrimary, RoundedCornerShape(Dimens.radiusXs))
                                    else Modifier
                                )
                                .clickable(enabled = bucket != null) {
                                    inspectedBucket = bucket
                                }
                        )
                    }
                }
            }
        }

        inspectedBucket?.let { slot ->
            val token = StudyHistoryStore.subjectVisualToken(slot.subject)
            val label = when (slot.kind) {
                TimelineBucketKind.STUDY -> "${token.symbol} ${slot.subject} (${slot.mode}) • ${slot.minutes}m"
                TimelineBucketKind.POWER_BREAK -> "◎ 10-Min Power Break (${slot.subject})"
                TimelineBucketKind.EMPTY -> "Idle"
            }
            Text(
                text = "${slot.timeRangeLabel} — $label",
                style = MaterialTheme.typography.labelMedium,
                color = if (slot.kind == TimelineBucketKind.EMPTY) TextMuted else TextPrimary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
