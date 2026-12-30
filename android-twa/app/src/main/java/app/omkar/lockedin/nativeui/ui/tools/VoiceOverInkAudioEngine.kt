package app.omkar.lockedin.nativeui.ui.tools

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/**
 * v3.6.6 G4: Non-blocking `AudioRecord` PCM16 capture + `AudioTrack` playback engine for
 * Voice-Over-Ink. Safe across iQOO 15, Vivo Y33s, and Realme 15X.
 * All audio I/O runs strictly off the main thread and releases cleanly on stop/dispose.
 */
class VoiceOverInkAudioEngine(
    private val sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _capturedPcm = MutableStateFlow<ShortArray?>(null)
    val capturedPcm: StateFlow<ShortArray?> = _capturedPcm.asStateFlow()

    private val _liveLevel = MutableStateFlow(0f)
    val liveLevel: StateFlow<Float> = _liveLevel.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    @Volatile
    private var captureJob: Job? = null

    @Volatile
    private var playbackJob: Job? = null

    @Volatile
    private var audioRecord: AudioRecord? = null

    @Volatile
    private var audioTrack: AudioTrack? = null

    @SuppressLint("MissingPermission")
    fun startRecording(
        context: Context,
        scope: CoroutineScope,
        maxDurationSeconds: Int = DEFAULT_MAX_SECONDS
    ): Boolean {
        if (!hasRecordPermission(context)) {
            _error.value = "RECORD_AUDIO permission required."
            return false
        }
        if (_isRecording.value) return true
        stopPlayback()
        _error.value = null

        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(DEFAULT_CHUNK_SAMPLES * 2)

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufBytes * 2
            )
        }.getOrElse { err ->
            _error.value = err.message ?: "Unable to open microphone."
            return false
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            _error.value = "AudioRecord failed to initialize."
            return false
        }

        audioRecord = record
        _isRecording.value = true
        val maxSamples = (sampleRateHz * maxDurationSeconds.coerceIn(1, 120))

        captureJob = scope.launch(ioDispatcher) {
            val buffer = ShortArray(DEFAULT_CHUNK_SAMPLES)
            val collected = ArrayList<Short>(min(maxSamples, sampleRateHz * 10))
            try {
                record.startRecording()
                while (isActive && _isRecording.value && collected.size < maxSamples) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        val remain = maxSamples - collected.size
                        val take = min(read, remain)
                        var sumAbs = 0.0
                        for (i in 0 until take) {
                            val s = buffer[i]
                            collected.add(s)
                            sumAbs += abs(s.toInt())
                        }
                        _liveLevel.value = ((sumAbs / take.coerceAtLeast(1)) / Short.MAX_VALUE.toDouble())
                            .toFloat()
                            .coerceIn(0f, 1f)
                    } else if (read < 0) {
                        break
                    }
                }
            } catch (err: Exception) {
                _error.value = err.message ?: "Audio capture interrupted."
            } finally {
                runCatching { record.stop() }
                runCatching { record.release() }
                audioRecord = null
                _liveLevel.value = 0f
                _isRecording.value = false
                if (collected.isNotEmpty()) {
                    _capturedPcm.value = collected.toShortArray()
                }
            }
        }
        return true
    }

    fun stopRecording() {
        _isRecording.value = false
        captureJob?.cancel()
        captureJob = null
    }

    fun startPlayback(
        scope: CoroutineScope,
        samples: ShortArray? = _capturedPcm.value,
        onComplete: () -> Unit = {}
    ): Boolean {
        val data = samples?.takeIf { it.isNotEmpty() } ?: return false
        stopRecording()
        stopPlayback()
        _error.value = null

        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(DEFAULT_CHUNK_SAMPLES * 2)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRateHz)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrElse { err ->
            _error.value = err.message ?: "Unable to initialize AudioTrack."
            return false
        }

        audioTrack = track
        _isPlaying.value = true
        playbackJob = scope.launch(ioDispatcher) {
            try {
                track.play()
                var offset = 0
                while (isActive && _isPlaying.value && offset < data.size) {
                    val count = min(DEFAULT_CHUNK_SAMPLES, data.size - offset)
                    val written = track.write(data, offset, count)
                    if (written <= 0) break
                    offset += written
                }
            } catch (err: Exception) {
                _error.value = err.message ?: "Audio playback failed."
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                audioTrack = null
                _isPlaying.value = false
                onComplete()
            }
        }
        return true
    }

    fun stopPlayback() {
        _isPlaying.value = false
        playbackJob?.cancel()
        playbackJob = null
    }

    fun release() {
        stopRecording()
        stopPlayback()
        runCatching { audioRecord?.release() }
        audioRecord = null
        runCatching { audioTrack?.release() }
        audioTrack = null
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE_HZ = 16_000
        const val DEFAULT_CHUNK_SAMPLES = 1_024
        const val DEFAULT_MAX_SECONDS = 60

        fun hasRecordPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED

        fun computePeakNormalized(buffer: ShortArray, count: Int = buffer.size): Float {
            if (buffer.isEmpty() || count <= 0) return 0f
            val limit = min(count, buffer.size)
            var peak = 0
            for (i in 0 until limit) {
                val v = abs(buffer[i].toInt())
                if (v > peak) peak = v
            }
            return (peak.toFloat() / Short.MAX_VALUE.toFloat()).coerceIn(0f, 1f)
        }
    }
}
