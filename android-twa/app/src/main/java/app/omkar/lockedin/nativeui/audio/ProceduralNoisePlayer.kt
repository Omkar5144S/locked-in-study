package app.omkar.lockedin.nativeui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Zero-asset ambience rendered locally; never connected to the WebRTC microphone source. */
class ProceduralNoisePlayer {
    enum class Color(val title: String) {
        BROWN("Brown Noise · Deep Focus"), PINK("Pink Noise · Balanced Study"), WHITE("White Noise · Masking"),
        THETA("Deep Theta 4Hz"), ALPHA("Alpha 10Hz"), BETA("Beta 16Hz"), RAIN("Soft Rain"),
        MONSOON("Heavy Monsoon Rain"), THUNDER("Distant Rolling Thunder"), LIBRARY("Quiet Library Page-Turns"),
        CRICKETS("Night Crickets"), CAFE("Warm Cafe Murmur"), FIREPLACE("Fireplace Crackle"), OCEAN("Ocean Waves")
    }

    private var track: AudioTrack? = null
    @Volatile private var running = false
    @Volatile private var gain = 0.18f
    @Volatile private var color = Color.BROWN
    private var worker: Thread? = null
    private val lock = Any()

    fun setVolume(volume: Float) { gain = volume.coerceIn(0f, 1f) }
    fun setColor(noiseColor: Color) { color = noiseColor }

    fun start() = synchronized(lock) {
        if (running) return
        val rate = 22_050
        val frames = 1024
        val minBytes = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bufferBytes = maxOf(minBytes, frames * 4).coerceAtMost(32 * 1024)
        val audio = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(bufferBytes).setTransferMode(AudioTrack.MODE_STREAM).build()
        track = audio
        audio.setVolume(0f)
        audio.play()
        running = true
        worker = Thread {
            val rng = Random.Default
            val pcm = ShortArray(frames)
            val pinkRows = DoubleArray(7)
            var brown = 0.0
            var index = 0
            var phase = 0.0
            var envelope = 0.0
            var smoothed = 0.0
            var currentGain = 0f
            while (running) {
                val selected = color
                for (i in pcm.indices) {
                    val white = rng.nextDouble(-1.0, 1.0)
                    brown = (brown + white * 0.02) / 1.02
                    pinkRows[Integer.numberOfTrailingZeros(++index).coerceAtMost(6)] = white
                    phase += 2.0 * PI * selected.frequencyHz / rate
                    if (phase > 2.0 * PI) phase -= 2.0 * PI
                    val noise = when (selected) {
                        Color.BROWN -> brown * 2.5
                        Color.PINK -> pinkRows.sum() / 2.4
                        Color.WHITE -> white * 0.35
                        Color.THETA, Color.ALPHA, Color.BETA -> sin(phase) * 0.22 + white * 0.012
                        Color.RAIN, Color.MONSOON -> {
                            val rain = (white * (if (selected == Color.RAIN) 0.22 else 0.38) + brown * 0.5)
                            if (rng.nextDouble() < if (selected == Color.RAIN) 0.0007 else 0.002) rain + rng.nextDouble(-0.7, 0.7) else rain
                        }
                        Color.THUNDER -> {
                            if (rng.nextDouble() < 0.000025) envelope = 1.0
                            envelope *= 0.9997
                            brown * 2.0 + envelope * sin(phase * 0.018) * 0.45
                        }
                        Color.LIBRARY -> {
                            if (rng.nextDouble() < 0.00009) envelope = 0.65
                            envelope *= 0.997
                            brown * 0.24 + envelope * (if (rng.nextBoolean()) 0.12 else -0.12)
                        }
                        Color.CRICKETS -> (sin(phase * 720.0) * 0.08 + sin(phase * 0.7) * 0.05) *
                            if ((phase % (2 * PI)) < 1.3) 1.0 else 0.08
                        Color.CAFE -> (pinkRows.sum() / 7.0) * 0.35 + sin(phase * 0.3) * 0.035
                        Color.FIREPLACE -> {
                            if (rng.nextDouble() < 0.0015) envelope = rng.nextDouble(0.25, 0.8)
                            envelope *= 0.985
                            brown * 0.28 + (if (rng.nextBoolean()) 0.35 else -0.35) * envelope
                        }
                        Color.OCEAN -> {
                            val wave = (sin(phase * 0.08) + 1.0) * 0.5
                            brown * (0.25 + wave * 0.42) + white * wave * 0.10
                        }
                    }
                    smoothed += (noise - smoothed) * 0.12
                    pcm[i] = (smoothed.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
                }
                val target = if (running) gain else 0f
                currentGain += (target - currentGain) * 0.18f
                runCatching { audio.setVolume(currentGain.coerceIn(0f, 1f)) }
                if (audio.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING) < 0) running = false
            }
        }.apply { name = "LockedInProceduralSoundscape"; isDaemon = true; start() }
    }

    fun stop() = synchronized(lock) {
        running = false
        runCatching { worker?.join(400) }
        worker = null
        track?.let { runCatching { it.setVolume(0f); it.pause(); it.flush(); it.stop(); it.release() } }
        track = null
    }

    companion object {
        private val Color.frequencyHz: Double get() = when (this) {
            Color.THETA -> 4.0; Color.ALPHA -> 10.0; Color.BETA -> 16.0; else -> 1.0
        }

        /** Deterministic bounded block generator for offline tests and preview tooling. */
        fun generateBlock(color: Color, frames: Int = 1024, seed: Int = 7): ShortArray {
            require(frames in 1..48_000)
            val rng = Random(seed)
            var state = 0.0
            var phase = 0.0
            return ShortArray(frames) {
                val white = rng.nextDouble(-1.0, 1.0)
                state = (state + white * 0.02) / 1.02
                phase += 2.0 * PI * color.frequencyHz / 22_050.0
                val value = when (color) {
                    Color.BROWN -> state * 2.5; Color.PINK -> (white + state) * 0.25; Color.WHITE -> white * 0.35
                    Color.THETA, Color.ALPHA, Color.BETA -> sin(phase) * 0.22 + white * 0.012
                    else -> white * 0.2 + sin(phase * 7.0) * 0.04
                }
                (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
        }
    }
}
