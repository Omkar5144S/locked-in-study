package app.omkar.lockedin.nativeui.ai

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Milestone I-18: Voice Tutor helper (max 30s speech capture + optional TTS read-back).
 * Gracefully degrades to text input when STT/TTS services are unavailable.
 */
object VoiceTutorHelper {
    const val MAX_SPEECH_MS = 30_000L

    fun isSpeechRecognitionAvailable(context: Context): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    fun buildRecognizerIntent(languageTag: String = "en-IN"): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_000L)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask your doubt (up to 30s)")
        }

    fun speakIfEnabled(
        tts: TextToSpeech?,
        enabled: Boolean,
        text: String
    ) {
        if (!enabled || tts == null || text.isBlank()) return
        val clean = text.take(400)
        runCatching {
            tts.language = Locale.Builder().setLanguage("en").setRegion("IN").build()
            tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "voice_tutor_reply")
        }
    }
}
