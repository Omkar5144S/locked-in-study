package app.omkar.lockedin.nativeui.ui.ai
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.FlaggedMistakeEntry
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.calendar.MistakeLogCard
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import java.io.File

@Composable
fun StudyMistakeLogPane(
    onLaunchTenMinRevision: (subjectFilter: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedMistakeSubject by remember { mutableStateOf("All") }
    var mistakeRefreshTick by remember { mutableIntStateOf(0) }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }
    var pendingMediaEntry by remember { mutableStateOf<FlaggedMistakeEntry?>(null) }
    var pendingCameraTempFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var recordingEntryKey by remember { mutableStateOf<String?>(null) }
    var playingEntryKey by remember { mutableStateOf<String?>(null) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeRecordingFile by remember { mutableStateOf<File?>(null) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecorder?.stop() }
            runCatching { activeRecorder?.release() }
            runCatching { activePlayer?.stop() }
            runCatching { activePlayer?.release() }
        }
    }

    val galleryPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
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
        val target = pendingMediaEntry
        if (granted && target != null) {
            val (tempFile, uri) = StudyHistoryStore.createMistakeCameraTempUri(context)
            pendingCameraTempFile = tempFile
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        } else {
            pendingMediaEntry = null
            if (!granted) {
                Toast.makeText(context, "Camera permission needed to snap solution photo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun startVoiceRecordingFor(entry: FlaggedMistakeEntry) {
        runCatching { activePlayer?.stop() }
        runCatching { activePlayer?.release() }
        activePlayer = null
        playingEntryKey = null

        val outFile = StudyHistoryStore.createMistakeAudioFile(context)
        try {
            @Suppress("DEPRECATION")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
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

    val mistakeLogSummary = remember(selectedMistakeSubject, mistakeRefreshTick) {
        StudyHistoryStore.getAllFlaggedMistakes(
            ctx = context,
            subjectFilter = if (selectedMistakeSubject == "All") null else selectedMistakeSubject
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Dimens.space4, end = Dimens.space4, top = Dimens.space2, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        item(contentType = "study_mistake_log") {
            MistakeLogCard(
                summary = mistakeLogSummary,
                selectedSubject = selectedMistakeSubject,
                onSelectSubject = { selectedMistakeSubject = it },
                onToggleResolve = { entry ->
                    StudyHistoryStore.toggleMistakeResolved(context, entry)
                    mistakeRefreshTick++
                },
                onLaunchTenMinRevision = {
                    onLaunchTenMinRevision(if (selectedMistakeSubject == "All") null else selectedMistakeSubject)
                },
                recordingEntryKey = recordingEntryKey,
                playingEntryKey = playingEntryKey,
                onPickGalleryPhoto = { entry ->
                    pendingMediaEntry = entry
                    galleryPhotoLauncher.launch("image/*")
                },
                onCaptureCameraPhoto = { entry ->
                    pendingMediaEntry = entry
                    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    if (hasCam) {
                        val (tempFile, uri) = StudyHistoryStore.createMistakeCameraTempUri(context)
                        pendingCameraTempFile = tempFile
                        pendingCameraUri = uri
                        cameraCaptureLauncher.launch(uri)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onViewPhoto = { path -> previewPhotoPath = path },
                onToggleRecordVoice = { entry ->
                    if (recordingEntryKey == entry.key) {
                        stopVoiceRecordingFor(entry)
                    } else {
                        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            startVoiceRecordingFor(entry)
                        } else {
                            pendingMediaEntry = entry
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                onTogglePlayVoice = { entry -> togglePlayVoiceNote(entry) }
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
            containerColor = LocalLockedInPalette.current.surface,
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
                    Text(stringResource(R.string.nb_close), color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright)
                }
            }
        )
    }
}
