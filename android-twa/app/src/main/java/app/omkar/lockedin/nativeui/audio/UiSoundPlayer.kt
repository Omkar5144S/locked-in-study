package app.omkar.lockedin.nativeui.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class UiSoundEvent {
    TAB_CHANGE,
    TAP,
    TOGGLE_ON,
    TOGGLE_OFF,
    SUCCESS,
    ERROR,
    TIMER_START,
    TIMER_COMPLETE,
    PRESET_CHANGE,
    COIN_AWARD,
    PET_TAP,
    STREAK_MILESTONE,
    NOTE_SAVED
}

internal object SoundThrottle {
    const val MIN_INTERVAL_MS = 200L

    fun shouldPlay(lastPlayedAtMs: Long, nowMs: Long): Boolean =
        lastPlayedAtMs <= 0L || (nowMs - lastPlayedAtMs) >= MIN_INTERVAL_MS
}

object UiSoundPlayer {
    const val PREFS_NAME = "lockedin_focus_prefs"
    const val KEY_SOUND_EFFECTS_ENABLED = "sound_effects_enabled"
    const val KEY_HAPTICS_ENABLED = "haptics_enabled"

    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "UiSoundPlayer").apply { isDaemon = true }
    }

    @Volatile
    private var lastPlayedAtMs: Long = 0L

    @Volatile
    private var sharedTrack: AudioTrack? = null

    private val cachedBuffers: Map<UiSoundEvent, ShortArray> by lazy {
        mapOf(
            UiSoundEvent.TAB_CHANGE to generateTone(freqHz = 720f, durationMs = 28, amplitude = 0.13f, decay = 4.2f),
            UiSoundEvent.TAP to generateTone(freqHz = 880f, durationMs = 40, amplitude = 0.18f, decay = 3.5f),
            UiSoundEvent.TOGGLE_ON to generateTwoNote(freq1 = 587.33f, freq2 = 880f, durationMs = 70, amplitude = 0.18f),
            UiSoundEvent.TOGGLE_OFF to generateTwoNote(freq1 = 783.99f, freq2 = 523.25f, durationMs = 70, amplitude = 0.17f),
            UiSoundEvent.SUCCESS to generateTwoNote(freq1 = 660f, freq2 = 990f, durationMs = 120, amplitude = 0.24f),
            UiSoundEvent.ERROR to generateTone(freqHz = 220f, durationMs = 160, amplitude = 0.26f, decay = 2.5f),
            UiSoundEvent.TIMER_START to generateTwoNote(freq1 = 660f, freq2 = 990f, durationMs = 120, amplitude = 0.22f),
            UiSoundEvent.TIMER_COMPLETE to generateRisingThreeNote(
                freqs = floatArrayOf(660f, 880f, 1320f),
                durationMs = 240,
                amplitude = 0.26f
            ),
            UiSoundEvent.PRESET_CHANGE to generateTone(freqHz = 1200f, durationMs = 30, amplitude = 0.16f, decay = 4.5f),
            UiSoundEvent.COIN_AWARD to generateTwoNote(freq1 = 1046.5f, freq2 = 1318.5f, durationMs = 110, amplitude = 0.22f),
            UiSoundEvent.PET_TAP to generateTwoNote(freq1 = 987.77f, freq2 = 1318.5f, durationMs = 80, amplitude = 0.19f),
            UiSoundEvent.STREAK_MILESTONE to generateRisingThreeNote(
                freqs = floatArrayOf(587.33f, 739.99f, 880f, 1174.66f),
                durationMs = 300,
                amplitude = 0.27f
            ),
            UiSoundEvent.NOTE_SAVED to generateTone(freqHz = 640f, durationMs = 24, amplitude = 0.11f, decay = 4.5f)
        )
    }

    fun isSoundSettingEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SOUND_EFFECTS_ENABLED, true)
    }

    fun isSoundEnabled(context: Context): Boolean {
        if (!isSoundSettingEnabled(context)) return false
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        return true
    }

    fun isHapticsSettingEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
    }

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SOUND_EFFECTS_ENABLED, enabled)
            .apply()
    }

    fun setHapticsEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAPTICS_ENABLED, enabled)
            .apply()
    }

    fun play(context: Context, event: UiSoundEvent) {
        if (!isSoundEnabled(context)) return
        val now = SystemClock.elapsedRealtime()
        synchronized(this) {
            if (!SoundThrottle.shouldPlay(lastPlayedAtMs, now)) return
            lastPlayedAtMs = now
        }
        val samples = cachedBuffers[event] ?: return
        executor.execute {
            runCatching {
                val track = getOrCreateTrack() ?: return@execute
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    track.play()
                }
                track.write(samples, 0, samples.size)
            }
        }
    }

    fun playTabChange(context: Context) = play(context, UiSoundEvent.TAB_CHANGE)
    fun playTap(context: Context) = play(context, UiSoundEvent.TAP)
    fun playToggleOn(context: Context) = play(context, UiSoundEvent.TOGGLE_ON)
    fun playToggleOff(context: Context) = play(context, UiSoundEvent.TOGGLE_OFF)
    fun playSuccess(context: Context) = play(context, UiSoundEvent.SUCCESS)
    fun playError(context: Context) = play(context, UiSoundEvent.ERROR)
    fun playTimerStart(context: Context) = play(context, UiSoundEvent.TIMER_START)
    fun playTimerComplete(context: Context) = play(context, UiSoundEvent.TIMER_COMPLETE)
    fun playPresetChange(context: Context) = play(context, UiSoundEvent.PRESET_CHANGE)
    fun playCoinAward(context: Context) = play(context, UiSoundEvent.COIN_AWARD)
    fun playPetTap(context: Context) = play(context, UiSoundEvent.PET_TAP)
    fun playStreakMilestone(context: Context) = play(context, UiSoundEvent.STREAK_MILESTONE)
    fun playNoteSaved(context: Context) = play(context, UiSoundEvent.NOTE_SAVED)

    private fun getOrCreateTrack(): AudioTrack? {
        sharedTrack?.let {
            if (it.state == AudioTrack.STATE_INITIALIZED) return it
            runCatching { it.release() }
            sharedTrack = null
        }
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(SAMPLE_RATE / 4)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        return if (track.state == AudioTrack.STATE_INITIALIZED) {
            sharedTrack = track
            track
        } else {
            runCatching { track.release() }
            null
        }
    }

    private fun generateTone(freqHz: Float, durationMs: Int, amplitude: Float, decay: Float): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count.toFloat()
            val env = sin(t * PI).toFloat() * exp(-decay * t)
            out[i] = (sin(2.0 * PI * freqHz * i / SAMPLE_RATE) * amplitude * env * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun generateTwoNote(freq1: Float, freq2: Float, durationMs: Int, amplitude: Float): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val half = count / 2
        val out = ShortArray(count)
        for (i in 0 until count) {
            val localT = if (i < half) i.toFloat() / half else (i - half).toFloat() / (count - half)
            val freq = if (i < half) freq1 else freq2
            val env = sin(localT * PI).toFloat()
            out[i] = (sin(2.0 * PI * freq * i / SAMPLE_RATE) * amplitude * env * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun generateRisingThreeNote(freqs: FloatArray, durationMs: Int, amplitude: Float): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val seg = (count / freqs.size).coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val idx = (i / seg).coerceAtMost(freqs.lastIndex)
            val segStart = idx * seg
            val segLen = if (idx == freqs.lastIndex) count - segStart else seg
            val localT = (i - segStart).toFloat() / segLen.toFloat()
            val env = sin(localT * PI).toFloat()
            out[i] = (sin(2.0 * PI * freqs[idx] * i / SAMPLE_RATE) * amplitude * env * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }
}
