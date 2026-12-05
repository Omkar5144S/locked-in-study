package app.omkar.lockedin.nativeui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.random.Random

/** Local ambience output. It is an AudioTrack playback source, never connected to WebRTC capture. */
class ProceduralNoisePlayer {
    enum class Color { BROWN, PINK }
    private var track: AudioTrack? = null
    @Volatile private var running = false
    @Volatile private var gain = 0.18f
    @Volatile private var color = Color.BROWN
    private var worker: Thread? = null
    private val lock = Any()

    fun setVolume(volume: Float) {
        gain = volume.coerceIn(0f, 1f)
        track?.setVolume(gain)
    }

    fun setColor(noiseColor: Color) { color = noiseColor }

    fun start() = synchronized(lock) {
        if (running) return
        val rate = 22_050
        val frames = 1024
        val bytes = frames * 2
        val minBytes = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bufferBytes = maxOf(minBytes, bytes * 2).coerceAtMost(32 * 1024)
        val audio = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = audio
        audio.setVolume(gain)
        audio.play()
        running = true
        worker = Thread {
            val rng = Random.Default
            val pcm = ShortArray(frames)
            val pinkRows = DoubleArray(7)
            var brown = 0.0
            var index = 0
            while (running) {
                for (i in pcm.indices) {
                    val white = rng.nextDouble(-1.0, 1.0)
                    brown = (brown + white * 0.02) / 1.02
                    pinkRows[Integer.numberOfTrailingZeros(++index).coerceAtMost(6)] = white
                    val pink = pinkRows.sum() / 7.0
                    val sample = if (color == Color.BROWN) brown else pink
                    pcm[i] = ((sample * 0.42).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
                }
                val written = audio.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) running = false
            }
        }.apply { name = "LockedInBrownNoise"; isDaemon = true; start() }
    }

    fun stop() = synchronized(lock) {
        running = false
        runCatching { worker?.join(250) }
        worker = null
        track?.let { runCatching { it.pause(); it.flush(); it.stop(); it.release() } }
        track = null
    }
}
