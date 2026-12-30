package app.omkar.lockedin.nativeui.ui.tools

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.delay

/**
 * v3.6.1 G1 + v3.6.6 G4: Voice-Over-Ink screen (P3 Advanced Tool).
 * Captures/plays real `AudioRecord` / `AudioTrack` PCM behind runtime `RECORD_AUDIO` permission
 * and aligns audio waveform segments to dry ink stroke timestamps off the main thread.
 * Uses strict GPU-isolated drawing via drawWithCache, graphicsLayer, and offset.
 */
@Composable
fun VoiceOverInkScreen(
    strokes: List<SharedStroke>,
    pcmSamples: ShortArray? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalLockedInPalette.current
    val audioEngine = remember { VoiceOverInkAudioEngine() }
    val isRecording by audioEngine.isRecording.collectAsState()
    val isAudioPlaying by audioEngine.isPlaying.collectAsState()
    val recordedPcm by audioEngine.capturedPcm.collectAsState()
    val audioError by audioEngine.error.collectAsState()

    val effectivePcm = recordedPcm ?: pcmSamples
    var segments by remember(strokes, effectivePcm) { mutableStateOf<List<VoiceInkSegment>>(emptyList()) }
    var progress by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            audioEngine.startRecording(context, scope)
        }
    }

    DisposableEffect(audioEngine) {
        onDispose {
            audioEngine.release()
        }
    }

    // Process waveform buckets strictly on Dispatchers.Default.
    LaunchedEffect(strokes, effectivePcm) {
        segments = VoiceOverInkProcessor.buildSegmentsAsync(strokes = strokes, pcmSamples = effectivePcm)
    }

    LaunchedEffect(isPlaying, isAudioPlaying, segments) {
        if (!isPlaying || segments.isEmpty()) return@LaunchedEffect
        while (isPlaying && progress < 1f) {
            delay(40L)
            progress = (progress + 0.025f).coerceAtMost(1f)
            if (progress >= 1f) {
                isPlaying = false
                audioEngine.stopPlayback()
            }
        }
    }

    val activeIndex = VoiceOverInkProcessor.activeSegmentIndex(segments, progress)
    val activeSegment = segments.getOrNull(activeIndex)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp)
            .semantics { contentDescription = "Voice-Over-Ink Screen" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Voice-Over-Ink",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "${strokes.size} strokes synced · ${segments.size} audio buckets",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Text(
                text = if (isRecording) "ARMED" else "OFFLINE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isRecording) AmberStreak else EmeraldFocus
            )
        }

        val activeBarColor = palette.primary
        val idleBarColor = palette.surface2
        val playheadColor = EmeraldFocus
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface2.copy(alpha = 0.4f))
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                .offset { IntOffset.Zero }
                .graphicsLayer { clip = true }
                .drawWithCache {
                    val count = segments.size.coerceAtLeast(1)
                    val gap = 4f
                    val barW = ((size.width - gap * (count + 1)) / count).coerceAtLeast(2f)
                    val corner = CornerRadius(3f, 3f)
                    onDrawBehind {
                        if (segments.isNotEmpty()) {
                            for (i in segments.indices) {
                                val seg = segments[i]
                                val h = (seg.amplitude.coerceIn(0.08f, 1f) * (size.height - 14f))
                                val x = gap + i * (barW + gap)
                                val y = (size.height - h) / 2f
                                drawRoundRect(
                                    color = if (i <= activeIndex) activeBarColor else idleBarColor,
                                    topLeft = Offset(x, y),
                                    size = Size(barW, h),
                                    cornerRadius = corner
                                )
                            }
                            val headX = (progress.coerceIn(0f, 1f) * size.width)
                            drawLine(
                                color = playheadColor,
                                start = Offset(headX, 0f),
                                end = Offset(headX, size.height),
                                strokeWidth = 2.5f
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (segments.isEmpty()) {
                Text(
                    text = "Draw strokes in Notebook Studio to align narration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        Slider(
            value = progress,
            onValueChange = {
                isPlaying = false
                progress = it
            },
            valueRange = 0f..1f,
            enabled = segments.isNotEmpty()
        )

        activeSegment?.let { seg ->
            Text(
                text = "Window ${seg.startMs / 1000}s–${seg.endMs / 1000}s · ${seg.strokeCount} stroke(s)",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }

        audioError?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.labelSmall,
                color = CrimsonAlert
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    if (isRecording) {
                        audioEngine.stopRecording()
                    } else if (VoiceOverInkAudioEngine.hasRecordPermission(context)) {
                        audioEngine.startRecording(context, scope)
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            ) {
                Text(if (isRecording) "Stop Recording" else "Record PCM")
            }
            Button(
                modifier = Modifier.weight(1f),
                enabled = segments.isNotEmpty(),
                onClick = {
                    if (isPlaying) {
                        isPlaying = false
                        audioEngine.stopPlayback()
                    } else {
                        if (progress >= 1f) progress = 0f
                        isPlaying = true
                        if (effectivePcm != null && effectivePcm.isNotEmpty()) {
                            audioEngine.startPlayback(scope, effectivePcm)
                        }
                    }
                }
            ) {
                Text(if (isPlaying) "Pause" else "Play Sync")
            }
        }
    }
}
