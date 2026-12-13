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
    TAP,
    SUCCESS,
    ERROR,
    TIMER_COMPLETE,
    COIN_AWARD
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
            UiSoundEvent.TAP to generateTone(freqHz = 880f, durationMs = 40, amplitude = 0.18f, decay = 3.5f),
            UiSoundEvent.SUCCESS to generateTwoNote(freq1 = 660f, freq2 = 990f, durationMs = 120, amplitude = 0.24f),
            UiSoundEvent.ERROR to generateTone(freqHz = 220f, durationMs = 160, amplitude = 0.26f, decay = 2.5f),
            UiSoundEvent.TIMER_COMPLETE to generateRisingThreeNote(
                freqs = floatArrayOf(523.25f, 659.25f, 783.99f),
                durationMs = 240,
                amplitude = 0.26f
            ),
            UiSoundEvent.COIN_AWARD to generateTwoNote(freq1 = 1046.5f, freq2 = 1318.5f, durationMs = 110, amplitude = 0.22f)
        )
    }

    fun isSoundEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_SOUND_EFFECTS_ENABLED, true)) return false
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

    fun playTap(context: Context) = play(context, UiSoundEvent.TAP)
    fun playSuccess(context: Context) = play(context, UiSoundEvent.SUCCESS)
    fun playError(context: Context) = play(context, UiSoundEvent.ERROR)
    fun playTimerComplete(context: Context) = play(context, UiSoundEvent.TIMER_COMPLETE)
    fun playCoinAward(context: Context) = play(context, UiSoundEvent.COIN_AWARD)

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
