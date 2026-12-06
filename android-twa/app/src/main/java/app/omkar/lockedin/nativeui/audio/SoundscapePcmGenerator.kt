package app.omkar.lockedin.nativeui.audio

import android.content.Context
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural 16-bit stereo 44.1 kHz PCM WAV generator for 100% offline,
 * zero-network-stall, gapless looping focus soundscapes.
 */
object SoundscapePcmGenerator {

    private const val SAMPLE_RATE = 44100
    private const val CHANNELS = 2
    private const val BITS_PER_SAMPLE = 16
    private const val CROSSFADE_SAMPLES = SAMPLE_RATE / 2 // 0.5s equal-power loop seam
    private const val GENERATOR_VERSION = "v1"

    fun ensureAllTracksCached(context: Context): Map<SoundscapeTrack, File> {
        val dir = soundscapesDir(context)
        return SoundscapeTrack.entries.associateWith { track ->
            ensureTrackFile(dir, track)
        }
    }

    fun ensureTrackFile(context: Context, track: SoundscapeTrack): File =
        ensureTrackFile(soundscapesDir(context), track)

    private fun soundscapesDir(context: Context): File =
        File(context.filesDir, "soundscapes/$GENERATOR_VERSION").apply { mkdirs() }

    private fun ensureTrackFile(dir: File, track: SoundscapeTrack): File {
        val target = File(dir, "${track.id}.wav")
        if (target.exists() && target.length() > 44L) {
            return target
        }
        val tmp = File(dir, "${track.id}.wav.tmp")
        val totalSamples = track.durationSeconds * SAMPLE_RATE
        val (left, right) = when (track) {
            SoundscapeTrack.DEEP_BROWN_NOISE -> generateBrownNoise(totalSamples)
            SoundscapeTrack.PINK_NOISE -> generatePinkNoise(totalSamples)
            SoundscapeTrack.WHITE_NOISE -> generateWhiteNoise(totalSamples)
            SoundscapeTrack.MONSOON_RAIN -> generateMonsoonRain(totalSamples)
            SoundscapeTrack.DISTANT_THUNDER -> generateDistantThunder(totalSamples)
            SoundscapeTrack.CRACKLING_FIREPLACE -> generateFireplace(totalSamples)
            SoundscapeTrack.FOREST_WIND -> generateForestWind(totalSamples)
            SoundscapeTrack.OCEAN_WAVES -> generateOceanWaves(totalSamples)
            SoundscapeTrack.NIGHT_CRICKETS -> generateNightCrickets(totalSamples)
            SoundscapeTrack.LOFI_STUDY_WARMTH -> generateLofiWarmth(totalSamples)
            SoundscapeTrack.DEEP_SPACE_DRONE -> generateDeepSpaceDrone(totalSamples)
            SoundscapeTrack.LIBRARY_AMBIENCE -> generateLibraryAmbience(totalSamples)
            SoundscapeTrack.TIBETAN_SINGING_BOWL -> generateSingingBowl(totalSamples)
            SoundscapeTrack.COFFEE_SHOP_MURMUR -> generateCoffeeShop(totalSamples)
            SoundscapeTrack.GAMMA_40HZ_BINAURAL -> generateGamma40Hz(totalSamples)
        }
        writeStereoWav(tmp, left, right, totalSamples)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        return target
    }

    private fun generateBrownNoise(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rngL = Random(101)
        val rngR = Random(202)
        var brownL = 0.0
        var brownR = 0.0
        var lpL = 0.0
        var lpR = 0.0
        val lpAlpha = 0.06 // ~420 Hz warm low-pass

        for (i in 0 until len) {
            val wL = rngL.nextDouble(-1.0, 1.0)
            val wR = rngR.nextDouble(-1.0, 1.0)
            brownL = (brownL + 0.025 * wL) / 1.025
            brownR = (brownR + 0.025 * wR) / 1.025
            lpL += lpAlpha * (brownL - lpL)
            lpR += lpAlpha * (brownR - lpR)
            // Subtle stereo cohesion + warmth
            left[i] = ((lpL * 0.85 + lpR * 0.15) * 1.9).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = ((lpR * 0.85 + lpL * 0.15) * 1.9).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateMonsoonRain(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(303)

        var b0L = 0.0; var b1L = 0.0; var b2L = 0.0
        var b0R = 0.0; var b1R = 0.0; var b2R = 0.0
        var rumble = 0.0
        var rumbleLp = 0.0
        var dropEnvL = 0.0
        var dropEnvR = 0.0
        var dropFreqL = 1800.0
        var dropFreqR = 2200.0
        var dropPhaseL = 0.0
        var dropPhaseR = 0.0

        for (i in 0 until len) {
            val wL = rng.nextDouble(-1.0, 1.0)
            val wR = rng.nextDouble(-1.0, 1.0)

            // Pink-ish rain bed
            b0L = 0.997 * b0L + wL * 0.029
            b1L = 0.985 * b1L + wL * 0.032
            b2L = 0.950 * b2L + wL * 0.048
            val rainL = (b0L + b1L + b2L + wL * 0.12) * 0.38

            b0R = 0.997 * b0R + wR * 0.029
            b1R = 0.985 * b1R + wR * 0.032
            b2R = 0.950 * b2R + wR * 0.048
            val rainR = (b0R + b1R + b2R + wR * 0.12) * 0.38

            // Soft distant thunder / monsoon rumble
            rumble = (rumble + 0.018 * rng.nextDouble(-1.0, 1.0)) / 1.018
            rumbleLp += 0.012 * (rumble - rumbleLp)
            val mod = 0.75 + 0.25 * sin(2.0 * PI * i / (SAMPLE_RATE * 4.0))
            val lowBed = rumbleLp * 1.45 * mod

            // Occasional raindrop micro-pings
            if (rng.nextDouble() < 0.00055) {
                dropEnvL = rng.nextDouble(0.04, 0.12)
                dropFreqL = rng.nextDouble(1100.0, 2900.0)
            }
            if (rng.nextDouble() < 0.00055) {
                dropEnvR = rng.nextDouble(0.04, 0.12)
                dropFreqR = rng.nextDouble(1100.0, 2900.0)
            }
            dropPhaseL += 2.0 * PI * dropFreqL / SAMPLE_RATE
            dropPhaseR += 2.0 * PI * dropFreqR / SAMPLE_RATE
            val dropL = sin(dropPhaseL) * dropEnvL
            val dropR = sin(dropPhaseR) * dropEnvR
            dropEnvL *= 0.9965
            dropEnvR *= 0.9965

            left[i] = (rainL + lowBed + dropL).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (rainR + lowBed + dropR).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateLofiWarmth(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(404)

        // Warm 4-chord lo-fi progression (Fmaj7 -> Em7 -> Dm7 -> Cmaj7), 2s each
        val chords = arrayOf(
            doubleArrayOf(174.61, 220.00, 261.63, 329.63), // Fmaj7
            doubleArrayOf(164.81, 196.00, 246.94, 293.66), // Em7
            doubleArrayOf(146.83, 174.61, 220.00, 261.63), // Dm7
            doubleArrayOf(130.81, 164.81, 196.00, 246.94)  // Cmaj7
        )
        val chordSamples = SAMPLE_RATE * 2
        var lpL = 0.0
        var lpR = 0.0
        var vinylBrown = 0.0
        var crackleEnv = 0.0

        for (i in 0 until len) {
            val loopSample = i % totalSamples
            val chordIdx = (loopSample / chordSamples) % chords.size
            val posInChord = loopSample % chordSamples
            val tChord = posInChord.toDouble() / chordSamples.toDouble()
            // Soft attack/release envelope per chord
            val env = sin(PI * tChord).let { s -> s * s * 0.6 + 0.4 } *
                (1.0 - exp(-posInChord / (SAMPLE_RATE * 0.08)))

            val chord = chords[chordIdx]
            var sumL = 0.0
            var sumR = 0.0
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            for (n in chord.indices) {
                val freq = chord[n]
                // Warm Rhodes-like fundamental + soft 2nd harmonic + gentle detune
                val detune = 1.0 + (if (n % 2 == 0) 0.0018 else -0.0018)
                val toneL = sin(2.0 * PI * freq * t) + 0.22 * sin(4.0 * PI * freq * t)
                val toneR = sin(2.0 * PI * freq * detune * t) + 0.22 * sin(4.0 * PI * freq * detune * t)
                sumL += toneL
                sumR += toneR
            }
            val padL = (sumL / chord.size) * env * 0.26
            val padR = (sumR / chord.size) * env * 0.26

            // Gentle tape warmth low-pass
            lpL += 0.14 * (padL - lpL)
            lpR += 0.14 * (padR - lpR)

            // Subtle vinyl dust & warm tape floor
            vinylBrown = (vinylBrown + 0.02 * rng.nextDouble(-1.0, 1.0)) / 1.02
            if (rng.nextDouble() < 0.0007) {
                crackleEnv = rng.nextDouble(-0.08, 0.08)
            }
            crackleEnv *= 0.91
            val dust = vinylBrown * 0.09 + crackleEnv

            left[i] = (lpL + dust).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (lpR + dust).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateFireplace(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(505)

        var hearth = 0.0
        var hearthLp = 0.0
        var crackleL = 0.0
        var crackleR = 0.0
        var prevHpL = 0.0
        var prevHpR = 0.0

        for (i in 0 until len) {
            val w = rng.nextDouble(-1.0, 1.0)
            hearth = (hearth + 0.02 * w) / 1.02
            hearthLp += 0.028 * (hearth - hearthLp)
            val flicker = 0.78 + 0.22 * sin(2.0 * PI * i / (SAMPLE_RATE * 1.7))
            val lowHearth = hearthLp * 2.1 * flicker

            if (rng.nextDouble() < 0.0014) {
                crackleL = rng.nextDouble(0.25, 0.75) * (if (rng.nextBoolean()) 1.0 else -1.0)
            }
            if (rng.nextDouble() < 0.0014) {
                crackleR = rng.nextDouble(0.25, 0.75) * (if (rng.nextBoolean()) 1.0 else -1.0)
            }
            crackleL *= 0.94
            crackleR *= 0.94

            // Crisp high-pass pop shaping
            val popL = crackleL - prevHpL * 0.65
            val popR = crackleR - prevHpR * 0.65
            prevHpL = crackleL
            prevHpR = crackleR

            left[i] = (lowHearth + popL * 0.48).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (lowHearth + popR * 0.48).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateGamma40Hz(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val left = FloatArray(totalSamples)
        val right = FloatArray(totalSamples)
        // 200 Hz Left, 240 Hz Right => 40 Hz Gamma Binaural Beat
        // Over 8.0s: 1600 cycles of 200 Hz & 1920 cycles of 240 Hz (exact phase-continuous loop)
        val freqLeft = 200.0
        val freqRight = 240.0
        val subFreq = 100.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val carrierL = sin(2.0 * PI * freqLeft * t) * 0.34
            val carrierR = sin(2.0 * PI * freqRight * t) * 0.34
            val warmSub = sin(2.0 * PI * subFreq * t) * 0.06
            left[i] = (carrierL + warmSub).toFloat()
            right[i] = (carrierR + warmSub).toFloat()
        }
        return left to right
    }

    private fun generatePinkNoise(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(404)
        var b0L = 0.0; var b1L = 0.0; var b2L = 0.0
        var b0R = 0.0; var b1R = 0.0; var b2R = 0.0
        for (i in 0 until len) {
            val wL = rng.nextDouble(-1.0, 1.0)
            val wR = rng.nextDouble(-1.0, 1.0)
            b0L = 0.997 * b0L + wL * 0.029
            b1L = 0.985 * b1L + wL * 0.032
            b2L = 0.950 * b2L + wL * 0.048
            b0R = 0.997 * b0R + wR * 0.029
            b1R = 0.985 * b1R + wR * 0.032
            b2R = 0.950 * b2R + wR * 0.048
            left[i] = ((b0L + b1L + b2L + wL * 0.08) * 0.45).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = ((b0R + b1R + b2R + wR * 0.08) * 0.45).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateWhiteNoise(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(505)
        var lpL = 0.0
        var lpR = 0.0
        for (i in 0 until len) {
            val wL = rng.nextDouble(-1.0, 1.0)
            val wR = rng.nextDouble(-1.0, 1.0)
            lpL += 0.45 * (wL - lpL)
            lpR += 0.45 * (wR - lpR)
            left[i] = (lpL * 0.28).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (lpR * 0.28).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateDistantThunder(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(606)
        var brown = 0.0
        var lp = 0.0
        var rollEnv = 0.25
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val w = rng.nextDouble(-1.0, 1.0)
            brown = (brown + 0.02 * w) / 1.02
            lp += 0.025 * (brown - lp)
            if (i % (SAMPLE_RATE * 3) == 0) rollEnv = 0.9
            rollEnv = (rollEnv * 0.99992).coerceAtLeast(0.22)
            val sub = sin(2.0 * PI * 42.0 * t) * 0.08 * rollEnv
            val sample = (lp * 2.2 * rollEnv + sub).toFloat().coerceIn(-0.95f, 0.95f)
            left[i] = sample
            right[i] = (sample * 0.94f + (lp * 0.1f).toFloat()).coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateForestWind(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(707)
        var lpL = 0.0
        var lpR = 0.0
        var chirpEnv = 0.0
        var chirpPhase = 0.0
        var chirpFreq = 2600.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val swell = 0.45 + 0.35 * sin(2.0 * PI * 0.25 * t)
            lpL += (0.04 + 0.05 * swell) * (rng.nextDouble(-1.0, 1.0) - lpL)
            lpR += (0.04 + 0.05 * swell) * (rng.nextDouble(-1.0, 1.0) - lpR)
            if (rng.nextInt(32000) == 0) {
                chirpEnv = 0.18
                chirpFreq = 2200.0 + rng.nextDouble(0.0, 900.0)
            }
            chirpPhase += 2.0 * PI * chirpFreq / SAMPLE_RATE
            val chirp = sin(chirpPhase) * chirpEnv
            chirpEnv *= 0.9985
            left[i] = (lpL * 0.75 * swell + chirp * 0.4).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (lpR * 0.75 * swell + chirp * 0.6).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateOceanWaves(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(808)
        var lpL = 0.0
        var lpR = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val waveL = 0.35 + 0.65 * (0.5 + 0.5 * sin(2.0 * PI * 0.125 * t))
            val waveR = 0.35 + 0.65 * (0.5 + 0.5 * sin(2.0 * PI * 0.125 * t + 0.35))
            lpL += 0.08 * (rng.nextDouble(-1.0, 1.0) - lpL)
            lpR += 0.08 * (rng.nextDouble(-1.0, 1.0) - lpR)
            left[i] = (lpL * waveL * 0.85).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (lpR * waveR * 0.85).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateNightCrickets(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(909)
        var lp = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            lp += 0.03 * (rng.nextDouble(-1.0, 1.0) - lp)
            val pulseGate = if ((t % 1.0) < 0.36) (0.5 + 0.5 * sin(2.0 * PI * 18.0 * t)) else 0.0
            val cricket = sin(2.0 * PI * 4150.0 * t) * 0.09 * pulseGate
            left[i] = (lp * 0.25 + cricket * 0.8).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (lp * 0.25 + cricket * 1.1).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateDeepSpaceDrone(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val left = FloatArray(totalSamples)
        val right = FloatArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val sweep = 0.6 + 0.4 * sin(2.0 * PI * 0.125 * t)
            val d1 = sin(2.0 * PI * 55.0 * t) * 0.22
            val d2 = sin(2.0 * PI * 82.5 * t) * 0.14 * sweep
            val d3L = sin(2.0 * PI * 110.25 * t) * 0.08
            val d3R = sin(2.0 * PI * 109.75 * t) * 0.08
            left[i] = (d1 + d2 + d3L).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (d1 + d2 + d3R).toFloat().coerceIn(-0.95f, 0.95f)
        }
        return left to right
    }

    private fun generateLibraryAmbience(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(1010)
        var hushL = 0.0
        var hushR = 0.0
        var pageEnv = 0.0
        for (i in 0 until len) {
            hushL += 0.04 * (rng.nextDouble(-1.0, 1.0) - hushL)
            hushR += 0.04 * (rng.nextDouble(-1.0, 1.0) - hushR)
            if (rng.nextInt(95000) == 0) pageEnv = 0.35
            val page = rng.nextDouble(-1.0, 1.0) * pageEnv * 0.35
            pageEnv *= 0.9985
            left[i] = (hushL * 0.32 + page).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (hushR * 0.32 + page * 0.7).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateSingingBowl(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val strikeT = t % 4.0
            val env = exp(-strikeT * 0.65)
            val f1 = sin(2.0 * PI * 220.0 * t) * 0.24
            val f2 = sin(2.0 * PI * 441.5 * t) * 0.12
            val f3 = sin(2.0 * PI * 659.0 * t) * 0.06
            val l = (f1 + f2 + f3) * env
            val r = (f1 + sin(2.0 * PI * 440.0 * t) * 0.12 + f3) * env
            left[i] = l.toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = r.toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun generateCoffeeShop(totalSamples: Int): Pair<FloatArray, FloatArray> {
        val len = totalSamples + CROSSFADE_SAMPLES
        val left = FloatArray(len)
        val right = FloatArray(len)
        val rng = Random(1111)
        var murL = 0.0
        var murR = 0.0
        var clinkEnv = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val mod = 0.7 + 0.3 * sin(2.0 * PI * 0.6 * t)
            murL += 0.09 * (rng.nextDouble(-1.0, 1.0) - murL)
            murR += 0.09 * (rng.nextDouble(-1.0, 1.0) - murR)
            if (rng.nextInt(80000) == 0) clinkEnv = 0.22
            val clink = sin(2.0 * PI * 2850.0 * t) * clinkEnv
            clinkEnv *= 0.996
            left[i] = (murL * 0.55 * mod + clink * 0.6).toFloat().coerceIn(-0.95f, 0.95f)
            right[i] = (murR * 0.55 * mod + clink * 0.9).toFloat().coerceIn(-0.95f, 0.95f)
        }
        applyLoopCrossfade(left, right, totalSamples)
        return left to right
    }

    private fun applyLoopCrossfade(left: FloatArray, right: FloatArray, totalSamples: Int) {
        for (i in 0 until CROSSFADE_SAMPLES) {
            val ratio = i.toDouble() / CROSSFADE_SAMPLES.toDouble()
            val fadeIn = sin(ratio * PI * 0.5).toFloat()
            val fadeOut = cos(ratio * PI * 0.5).toFloat()
            left[i] = left[i] * fadeIn + left[totalSamples + i] * fadeOut
            right[i] = right[i] * fadeIn + right[totalSamples + i] * fadeOut
        }
    }

    private fun writeStereoWav(file: File, left: FloatArray, right: FloatArray, totalSamples: Int) {
        val dataByteCount = totalSamples * CHANNELS * (BITS_PER_SAMPLE / 8)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataByteCount)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1.toShort()) // AudioFormat = PCM
            putShort(CHANNELS.toShort())
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * CHANNELS * (BITS_PER_SAMPLE / 8))
            putShort((CHANNELS * (BITS_PER_SAMPLE / 8)).toShort())
            putShort(BITS_PER_SAMPLE.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataByteCount)
        }

        val chunkSamples = 4096
        val pcmBuffer = ByteBuffer.allocate(chunkSamples * 4).order(ByteOrder.LITTLE_ENDIAN)

        BufferedOutputStream(FileOutputStream(file), 32 * 1024).use { out ->
            out.write(header.array())
            var idx = 0
            while (idx < totalSamples) {
                pcmBuffer.clear()
                val end = minOf(idx + chunkSamples, totalSamples)
                for (s in idx until end) {
                    val lShort = app.omkar.lockedin.nativeui.ui.rooms.RoomSessionLogic.boundedPcmSample(left[s])
                    val rShort = app.omkar.lockedin.nativeui.ui.rooms.RoomSessionLogic.boundedPcmSample(right[s])
                    pcmBuffer.putShort(lShort)
                    pcmBuffer.putShort(rShort)
                }
                out.write(pcmBuffer.array(), 0, pcmBuffer.position())
                idx = end
            }
        }
    }
}
