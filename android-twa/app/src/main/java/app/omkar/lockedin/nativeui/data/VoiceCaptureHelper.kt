package app.omkar.lockedin.nativeui.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import java.io.File

/**
 * Milestone H3 (E10 UI): 5-second voice capture helper using MediaRecorder + SpeechRecognizer.
 * Saves audio fallback under filesDir/voice_notes/ and persists via VoiceCaptureLogic.
 */
object VoiceCaptureHelper {

    fun hasRecordAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun formatFileName(timestampMs: Long): String = "voice_$timestampMs.m4a"

    fun voiceNotesDir(context: Context): File =
        File(context.filesDir, "voice_notes").apply { if (!exists()) mkdirs() }

    fun createAppSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = "package:${context.packageName}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun persistOutcome(
        context: Context,
        subject: String,
        hasPermission: Boolean,
        transcript: String?,
        audioPath: String?
    ): VoiceCaptureLogic.CaptureOutcome {
        val outcome = VoiceCaptureLogic.resolveCapture(hasPermission, transcript, audioPath)
        if (outcome.saved) {
            val entry = StudyHistoryStore.logNotebookMistake(
                ctx = context,
                subject = subject,
                errorClass = outcome.errorClass,
                note = outcome.note
            )
            if (!outcome.audioPath.isNullOrBlank()) {
                StudyHistoryStore.setMistakeAudio(context, entry, outcome.audioPath)
            }
        }
        return outcome
    }

    /**
     * Starts a 5s SpeechRecognizer capture (with optional MediaRecorder fallback file).
     * Must be called on the main thread when RECORD_AUDIO is granted.
     */
    fun startTimedCapture(
        context: Context,
        onComplete: (transcript: String?, audioPath: String?) -> Unit
    ): ActiveCapture {
        val outFile = File(voiceNotesDir(context), formatFileName(System.currentTimeMillis()))
        var recorder: MediaRecorder? = null
        var audioSavedPath: String? = null
        try {
            recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setMaxDuration(VoiceCaptureLogic.MAX_DURATION_MS.toInt())
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            audioSavedPath = outFile.absolutePath
        } catch (_: Exception) {
            runCatching { recorder?.release() }
            recorder = null
        }

        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        var recognizer: SpeechRecognizer? = null

        fun finish(transcript: String?) {
            if (!finished.compareAndSet(false, true)) return
            runCatching {
                recorder?.stop()
            }
            runCatching { recorder?.release() }
            recorder = null
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
            recognizer = null
            val validAudio = audioSavedPath?.takeIf { File(it).let { f -> f.exists() && f.length() > 0L } }
            onComplete(transcript, validAudio)
        }

        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            runCatching {
                recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {}
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {}
                        override fun onError(error: Int) = finish(null)
                        override fun onResults(results: Bundle?) {
                            val text = results
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                            finish(text)
                        }
                        override fun onPartialResults(partialResults: Bundle?) {}
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                recognizer?.startListening(intent)
            }.onFailure {
                // Keep MediaRecorder running until timeout/stop if SpeechRecognizer fails.
            }
        }

        return ActiveCapture(stop = { finish(null) })
    }

    class ActiveCapture(private val stop: () -> Unit) {
        fun stopNow() = stop()
    }
}
