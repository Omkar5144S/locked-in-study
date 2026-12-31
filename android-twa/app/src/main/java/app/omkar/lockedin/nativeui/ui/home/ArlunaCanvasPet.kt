package app.omkar.lockedin.nativeui.ui.home
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import android.content.Context
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.PowerManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.omkar.lockedin.nativeui.data.PetAccessory
import app.omkar.lockedin.nativeui.data.PetAccessoryCategory
import app.omkar.lockedin.nativeui.data.PetEvolutionTier
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.StudyPetId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.content.edit

private data class EmberParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var alpha: Float,
    var radius: Float
)

private data class HeartParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var alpha: Float,
    var size: Float
)

/**
 * Converts a 0..1 sawtooth cycle into a 0..1 eye-closure amount (the idle scheduler already
 * produces closure directly, so this only bridges the preview's repeating animation).
 */
private fun sawtoothBlinkAmount(cycle: Float): Float =
    if (cycle > 0.94f) {
        sin(((cycle - 0.94f) / 0.06f) * PI.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

private data class DustParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var alpha: Float,
    var radius: Float
)

private data class SparkleParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var alpha: Float,
    var size: Float
)

/**
 * True only when a UI sound is welcome: the ringer is on and the user has not muted touch sounds.
 * The chirp is procedural (no audio asset) and must never fire on a silent phone.
 */
private fun isPetSoundAllowed(context: Context): Boolean {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    if (audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
    val touchSoundsEnabled = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 1)
    }.getOrDefault(1) == 1
    return touchSoundsEnabled
}

private suspend fun playPetChirp(context: Context) = withContext(Dispatchers.Default) {
    if (!isPetSoundAllowed(context)) return@withContext
    runCatching {
        val sampleRate = 22050
        val durationMs = 110
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count.toFloat()
            val freq = 660f + 440f * t
            val env = sin(t * PI).toFloat()
            samples[i] = (sin(2.0 * PI * freq * i / sampleRate) * 0.28 * env * Short.MAX_VALUE).toInt().toShort()
        }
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
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        kotlinx.coroutines.delay(durationMs.toLong() + 20L)
        track.stop()
        track.release()
    }
}

private const val MAX_VELOCITY = 2400f
private const val GRAVITY_PX_S2 = 1650f
private const val RESTITUTION = 0.70f
private const val AIR_DRAG = 0.992f
private const val FREE_ROAM_FRICTION = 0.96f

/**
 * v3.6.11 G2: Pure-JVM physics engine for Luna free-roam drag, momentum decay,
 * 4-edge elastic bounce (coefficient of restitution ~0.70), and sinusoidal idle float.
 */
data class LunaPhysicsState(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val bouncedBottom: Boolean = false,
    val bouncedEdge: Boolean = false
)

object LunaPhysicsEngine {
    const val DEFAULT_RESTITUTION = RESTITUTION
    const val DEFAULT_AIR_DRAG = AIR_DRAG
    const val DEFAULT_FREE_ROAM_FRICTION = FREE_ROAM_FRICTION
    const val DEFAULT_MAX_VELOCITY = MAX_VELOCITY
    const val STOP_VELOCITY_EPS = 8f

    fun step(
        state: LunaPhysicsState,
        dtSec: Float,
        maxX: Float,
        maxY: Float,
        gravityPxS2: Float = 0f,
        friction: Float = DEFAULT_FREE_ROAM_FRICTION,
        restitution: Float = DEFAULT_RESTITUTION,
        maxVelocity: Float = DEFAULT_MAX_VELOCITY
    ): LunaPhysicsState {
        val safeMaxX = maxX.coerceAtLeast(0f)
        val safeMaxY = maxY.coerceAtLeast(0f)
        val dt = dtSec.coerceIn(0.0005f, 0.033f)
        val drag = friction.coerceIn(0.5f, 1f)
        val e = restitution.coerceIn(0f, 1f)

        var nextVx = (state.vx * drag).coerceIn(-maxVelocity, maxVelocity)
        var nextVy = ((state.vy + gravityPxS2 * dt) * drag).coerceIn(-maxVelocity, maxVelocity)

        var nextX = state.x + nextVx * dt
        var nextY = state.y + nextVy * dt
        var bouncedEdge = false
        var bouncedBottom = false

        if (nextX <= 0f) {
            nextX = 0f
            if (nextVx < 0f) {
                nextVx = abs(nextVx) * e
                bouncedEdge = true
            }
        } else if (nextX >= safeMaxX) {
            nextX = safeMaxX
            if (nextVx > 0f) {
                nextVx = -abs(nextVx) * e
                bouncedEdge = true
            }
        }

        if (nextY <= 0f) {
            nextY = 0f
            if (nextVy < 0f) {
                nextVy = abs(nextVy) * e
                bouncedEdge = true
            }
        } else if (nextY >= safeMaxY) {
            nextY = safeMaxY
            if (nextVy > 0f) {
                bouncedBottom = abs(nextVy) > 90f
                nextVy = if (gravityPxS2 > 0f && abs(nextVy) <= 90f) 0f else -abs(nextVy) * e
                if (gravityPxS2 > 0f) nextVx *= 0.90f
                bouncedEdge = true
            }
        }

        if (abs(nextVx) < STOP_VELOCITY_EPS) nextVx = 0f
        if (abs(nextVy) < STOP_VELOCITY_EPS) nextVy = 0f

        return LunaPhysicsState(
            x = if (nextX.isFinite()) nextX.coerceIn(0f, safeMaxX) else 0f,
            y = if (nextY.isFinite()) nextY.coerceIn(0f, safeMaxY) else safeMaxY,
            vx = if (nextVx.isFinite()) nextVx.coerceIn(-maxVelocity, maxVelocity) else 0f,
            vy = if (nextVy.isFinite()) nextVy.coerceIn(-maxVelocity, maxVelocity) else 0f,
            bouncedBottom = bouncedBottom,
            bouncedEdge = bouncedEdge
        )
    }

    /** Pure sinusoidal idle breathing/float offset — zero per-frame procedural noise. */
    fun idleFloatOffsetPx(phaseRad: Float, amplitudePx: Float = 4f): Float =
        sin(phaseRad.toDouble()).toFloat() * amplitudePx
}

/** Squash spring: stiffness 180 with damping 16 ≈ damping ratio 0.6 (one soft overshoot). */
private const val SQUASH_STIFFNESS = 180f
private const val SQUASH_DAMPING = 16f

/** Pure animation gating helper used by both UI and unit tests. */
internal object CompanionAnimationPolicy {
    /** System "Remove animations" accessibility setting reports 0. */
    fun isReduceMotion(animatorDurationScale: Float): Boolean =
        !animatorDurationScale.isFinite() || animatorDurationScale <= 0f

    fun isAnimationActive(
        isResumed: Boolean,
        isInteractive: Boolean,
        isStandby: Boolean,
        isLocked: Boolean,
        petMood: PetMood,
        reduceMotion: Boolean = false
    ): Boolean = !reduceMotion && isResumed && isInteractive && !isStandby && !isLocked && petMood != PetMood.SLEEPING

    /**
     * Companion footprint. Phones keep the historic 76.dp; small phones shrink slightly so the orb
     * never covers a focus control, tablets grow, and landscape shrinks so it clears the nav dock.
     */
    fun petSizeDp(screenWidthDp: Int, isLandscape: Boolean): Dp {
        val base = when {
            screenWidthDp < 360 -> 66
            screenWidthDp >= 840 -> 96
            screenWidthDp >= 600 -> 84
            else -> 76
        }
        return (if (isLandscape) (base * 0.88f).roundToInt() else base).dp
    }

    /** Compression applied on landing: 0.16 at a soft touch, 0.50 at terminal velocity. */
    fun impactSquash(intensity: Float): Float =
        (0.16f + 0.34f * intensity.coerceIn(0f, 1f)).coerceIn(0.16f, 0.5f)

    /** Horizontal/vertical scale for a squash value (positive = compressed, negative = stretched). */
    fun squashScale(squash: Float): Pair<Float, Float> {
        val clamped = squash.coerceIn(-0.35f, 0.5f)
        return (1f + clamped * 0.55f).coerceIn(0.7f, 1.35f) to
            (1f - clamped * 0.45f).coerceIn(0.7f, 1.35f)
    }

    data class PetBounds(
        val petSizePx: Float,
        val maxOffsetX: Float,
        val maxOffsetY: Float
    )

    /**
     * Fits the mascot sprite inside whatever slot the caller actually gives it.
     * Compact slots (e.g. the 44dp Study Pods card pet) clamp the sprite to the slot and
     * collapse the roam range to zero instead of assuming the 120dp floating dock.
     */
    fun petBounds(
        containerWidthPx: Float,
        containerHeightPx: Float,
        preferredPetSizePx: Float
    ): PetBounds {
        if (!containerWidthPx.isFinite() || !containerHeightPx.isFinite() || !preferredPetSizePx.isFinite()) {
            return PetBounds(0f, 0f, 0f)
        }
        val w = containerWidthPx.coerceAtLeast(0f)
        val h = containerHeightPx.coerceAtLeast(0f)
        val preferred = preferredPetSizePx.coerceAtLeast(0f)
        val pet = minOf(preferred, w, h).coerceAtLeast(0f)
        return PetBounds(
            petSizePx = pet,
            maxOffsetX = (w - pet).coerceAtLeast(0f),
            maxOffsetY = (h - pet).coerceAtLeast(0f)
        )
    }

    fun speciesAccentColor(petId: StudyPetId): Color = when (petId) {
        StudyPetId.EMBER_FOX -> LockedInColors.TranslucentAmber5002
        StudyPetId.ASTRO_AXOLOTL -> LockedInColors.Pink400
        StudyPetId.ZEN_OWL -> LockedInColors.Emerald400
        StudyPetId.MECHA_CUBE -> LockedInColors.Cyan400
        StudyPetId.SPROUT_DRAGON -> LockedInColors.Green400
        StudyPetId.CYBER_CAT -> LockedInColors.Purple500
    }

    fun speciesGlowColors(petId: StudyPetId): Pair<Color, Color> = when (petId) {
        StudyPetId.EMBER_FOX -> LockedInColors.TranslucentAmber500 to LockedInColors.TranslucentRose500
        StudyPetId.ASTRO_AXOLOTL -> LockedInColors.Pink400 to LockedInColors.Indigo300
        StudyPetId.ZEN_OWL -> LockedInColors.Emerald400 to LockedInColors.Sky500
        StudyPetId.MECHA_CUBE -> LockedInColors.Cyan400 to LockedInColors.Sky400
        StudyPetId.SPROUT_DRAGON -> LockedInColors.Green400 to LockedInColors.Emerald600
        StudyPetId.CYBER_CAT -> LockedInColors.Cyan400 to LockedInColors.Purple500
    }
}

@Composable
private fun rememberCompanionAnimationActive(
    isStandby: Boolean,
    petMood: PetMood,
    isLocked: Boolean = false
): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reduceMotion = LocalReducedMotion.current
    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var isInteractive by remember {
        mutableStateOf(
            runCatching {
                (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive ?: true
            }.getOrDefault(true)
        )
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    isInteractive = runCatching {
                        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive ?: true
                    }.getOrDefault(true)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isResumed = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return CompanionAnimationPolicy.isAnimationActive(
        isResumed = isResumed,
        isInteractive = isInteractive,
        isStandby = isStandby,
        isLocked = isLocked,
        petMood = petMood,
        reduceMotion = reduceMotion
    )
}

@Composable
fun StudyPetPreview(
    petId: StudyPetId,
    petMood: PetMood,
    petLevel: Int = 1,
    isStandby: Boolean = false,
    isLocked: Boolean = false,
    equippedAccessories: Set<PetAccessory> = emptySet(),
    modifier: Modifier = Modifier
) {
    val shouldAnimate = rememberCompanionAnimationActive(
        isStandby = isStandby,
        petMood = petMood,
        isLocked = isLocked
    )
    val flicker: Float
    val glow: Float
    val breathPhase: Float
    val blinkCycle: Float
    if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "study_pet_preview")
        flicker = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
            label = "preview_flicker"
        ).value
        glow = transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
            label = "preview_glow"
        ).value
        breathPhase = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
            label = "preview_breath"
        ).value
        blinkCycle = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
            label = "preview_blink"
        ).value
    } else {
        flicker = 0f
        glow = 1f
        breathPhase = 0f
        blinkCycle = 0f
    }
    Canvas(modifier = modifier) {
        drawStudyCompanion3D(
            flickerPhase = flicker,
            glowPulse = glow,
            breathPhase = breathPhase,
            blinkCycle = sawtoothBlinkAmount(blinkCycle),
            isFocusing = petMood == PetMood.STUDYING,
            isLocked = isLocked,
            petId = petId,
            petMood = petMood,
            petLevel = petLevel,
            velX = 0f,
            velY = 0f,
            equippedAccessories = equippedAccessories
        )
    }
}

@Composable
fun ArlunaCanvasPet(
    isFocusing: Boolean,
    petId: StudyPetId = StudyPetId.EMBER_FOX,
    petMood: PetMood = PetMood.IDLE,
    petLevel: Int = 1,
    petDisplayName: String = petId.displayName,
    isStandby: Boolean = false,
    isLocked: Boolean = false,
    equippedAccessories: Set<PetAccessory> = emptySet(),
    modifier: Modifier = Modifier,
    /** Increment to play the once-per-tier evolution ceremony (0 = none). */
    ceremonyTrigger: Int = 0,
    /** Increment to emit a small XP-gain sparkle burst (0 = none). */
    sparkleTrigger: Int = 0,
    /** False for inline slots (e.g. Study Pods card pet): hides the collapse pill/button. */
    collapsible: Boolean = true,
    /** Optional slot-aware size override so callers never wrap the mascot in Modifier.size/clip/border. */
    slotSizeDp: Dp? = null,
    /** v3.6.11 G2: When true, removes the 120dp corner boundary so Luna drags freely across the full screen. */
    freeRoam: Boolean = false,
    /** Optional initial inset from bottom-end when [freeRoam] is enabled. */
    initialEndPaddingDp: Dp = 8.dp,
    initialBottomPaddingDp: Dp = 0.dp,
    isPaused: Boolean = false,
    onDoubleTap: () -> Unit = {}
) {
    val mascotView = LocalView.current
    val localReducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val windowSize = LocalWindowSize.current
    val preferredPetSizeDp = slotSizeDp ?: CompanionAnimationPolicy.petSizeDp(
        screenWidthDp = windowSize.widthDp,
        isLandscape = windowSize.widthDp > windowSize.heightDp
    )
    val preferredPetSizePx = with(density) { preferredPetSizeDp.toPx() }
    val shouldAnimate = rememberCompanionAnimationActive(
        isStandby = isStandby,
        petMood = petMood,
        isLocked = isLocked
    ) && !localReducedMotion
    val reducedMotion = localReducedMotion
    val accentColor = CompanionAnimationPolicy.speciesAccentColor(petId)
    val moodEnergy by animateFloatAsState(
        targetValue = when (petMood) {
            PetMood.EXCITED -> 1f
            PetMood.PROUD -> 0.8f
            PetMood.CELEBRATING -> 0.7f
            PetMood.THINKING -> 0.35f
            PetMood.SAD, PetMood.SLEEPING -> -0.5f
            PetMood.IDLE, PetMood.STUDYING -> 0f
        },
        animationSpec = tween(durationMillis = 200),
        label = "pet_mood_transition"
    )

    val flickerPhase: Float
    val glowPulse: Float
    val breathPhase: Float
    val bobPhase: Float
    if (shouldAnimate) {
        val infiniteTransition = rememberInfiniteTransition(label = "arluna_flame")
        flickerPhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "flicker"
        ).value
        glowPulse = infiniteTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glow"
        ).value
        breathPhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = Motion.BREATH_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "breath"
        ).value
        bobPhase = if (petMood == PetMood.IDLE) {
            infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = (2f * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = Motion.SWAY_MS,
                        easing = LinearEasing
                    ),
                    repeatMode = RepeatMode.Restart
                ),
                label = "idle_bob"
            ).value
        } else {
            0f
        }
    } else {
        flickerPhase = 0f
        glowPulse = 1f
        breathPhase = 0f
        bobPhase = 0f
    }

    val context = LocalContext.current
    val companionPrefs = remember(context) {
        context.getSharedPreferences("lockedin_companion_prefs", Context.MODE_PRIVATE)
    }
    var isCollapsed by remember {
        mutableStateOf(collapsible && companionPrefs.getBoolean("mascot_collapsed", false))
    }
    fun setCollapsed(collapsed: Boolean) {
        isCollapsed = collapsed
        companionPrefs.edit { putBoolean("mascot_collapsed", collapsed) }
    }

    if (collapsible && isCollapsed) {
        Row(
            modifier = modifier
                .height(40.dp)
                .zIndex(1f)
                .clip(RoundedCornerShape(topStart = Dimens.radiusPill, bottomStart = Dimens.radiusPill))
                .background(LockedInColors.TranslucentBlue9007)
                .border(
                    1.dp,
                    accentColor.copy(alpha = 0.6f),
                    RoundedCornerShape(topStart = Dimens.radiusPill, bottomStart = Dimens.radiusPill)
                )
                .clickable { setCollapsed(false) }
                .padding(start = 10.dp, end = Dimens.space2, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isFocusing) LockedInColors.EmeraldFocus else accentColor)
            )
            Text(
                text = "‹ ${petDisplayName.substringBefore(' ')}",
                color = LockedInColors.TextPrimary,
                style = LockedInTypography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = if (freeRoam) {
            modifier.fillMaxSize().zIndex(10f)
        } else {
            modifier.size(120.dp).zIndex(1f)
        }
    ) {
        val bounds = CompanionAnimationPolicy.petBounds(
            containerWidthPx = with(density) { maxWidth.toPx() },
            containerHeightPx = with(density) { maxHeight.toPx() },
            preferredPetSizePx = preferredPetSizePx
        )
        val petSizePx = bounds.petSizePx
        val mascotSizeDp = with(density) { petSizePx.toDp() }
        val maxX = bounds.maxOffsetX
        val maxY = bounds.maxOffsetY

        val initialEndPx = with(density) { initialEndPaddingDp.toPx() }
        val initialBottomPx = with(density) { initialBottomPaddingDp.toPx() }
        var posX by remember { mutableFloatStateOf((maxX - initialEndPx).coerceIn(0f, maxX)) }
        var posY by remember { mutableFloatStateOf((maxY - initialBottomPx).coerceIn(0f, maxY)) }
        var velX by remember { mutableFloatStateOf(0f) }
        var velY by remember { mutableFloatStateOf(0f) }
        var isDragging by remember { mutableStateOf(false) }
        var lastMoveNanos by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
        val dragReleaseScale = remember { Animatable(1f) }

        // Squash/stretch: >0 compressed (wide + short) on impact, negative stretch on recoil.
        var squash by remember { mutableFloatStateOf(0f) }
        var squashVelocity by remember { mutableFloatStateOf(0f) }

        val embers = remember { mutableStateListOf<EmberParticle>() }
        val hearts = remember { mutableStateListOf<HeartParticle>() }
        val dust = remember { mutableStateListOf<DustParticle>() }
        val sparkles = remember { mutableStateListOf<SparkleParticle>() }
        val affectionScale = remember { Animatable(1f) }
        val ceremonyProgress = remember { Animatable(1f) }
        val tierReveal = remember { Animatable(1f) }
        var idleState by remember { mutableStateOf(PetIdleLogic.State()) }
        var idleVisuals by remember { mutableStateOf(PetIdleLogic.Visuals()) }
        var idleSinceNanos by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
        var wasSleeping by remember { mutableStateOf(false) }
        var happyUntilMs by remember { mutableLongStateOf(0L) }
        var happyNowMs by remember { mutableLongStateOf(0L) }
        var happyPulse by remember { mutableFloatStateOf(0f) }
        val coroutineScope = rememberCoroutineScope()
        val view = LocalView.current

        // Ticker keeps time-based visual state out of composition; only state reads trigger redraw.
        LaunchedEffect(happyUntilMs) {
            if (happyUntilMs <= 0L) return@LaunchedEffect
            happyNowMs = System.currentTimeMillis()
            while (happyNowMs < happyUntilMs) {
                kotlinx.coroutines.delay(80L)
                happyNowMs = System.currentTimeMillis()
            }
        }

        fun triggerAffection() {
            view.performHapticFeedback(
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
            )
            happyUntilMs = System.currentTimeMillis() + 1_400L
            happyPulse = 1f
            coroutineScope.launch {
                affectionScale.snapTo(1f)
                affectionScale.animateTo(1.22f, animationSpec = tween(durationMillis = 100))
                affectionScale.animateTo(
                    1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playPetTap(context)
            repeat(5) { idx ->
                hearts.add(
                    HeartParticle(
                        x = posX + petSizePx * 0.5f + (idx - 2) * 10f + (Random.nextFloat() - 0.5f) * 8f,
                        y = posY + petSizePx * 0.25f,
                        vx = (Random.nextFloat() - 0.5f) * 45f,
                        vy = -85f - Random.nextFloat() * 55f,
                        alpha = 1f,
                        size = 8f + Random.nextFloat() * 4f
                    )
                )
            }
        }

        fun spawnDust(intensity: Float) {
            val count = (4 + (intensity * 8f).toInt()).coerceAtMost(10)
            val footY = posY + petSizePx * 0.96f
            repeat(count) { idx ->
                val dir = if (idx % 2 == 0) 1f else -1f
                dust.add(
                    DustParticle(
                        x = posX + petSizePx * 0.5f + (Random.nextFloat() - 0.5f) * petSizePx * 0.5f,
                        y = footY,
                        vx = dir * (35f + Random.nextFloat() * 70f) * intensity,
                        vy = -12f - Random.nextFloat() * 30f,
                        alpha = 0.55f * intensity.coerceIn(0.4f, 1f),
                        radius = (1.6f + Random.nextFloat() * 2.4f) * (0.8f + intensity * 0.5f)
                    )
                )
            }
        }

        LaunchedEffect(ceremonyTrigger) {
            if (ceremonyTrigger <= 0) return@LaunchedEffect
            ceremonyProgress.snapTo(0f)
            tierReveal.snapTo(0.45f)
            coroutineScope.launch {
                ceremonyProgress.animateTo(1f, animationSpec = tween(durationMillis = 900))
            }
            launch {
                tierReveal.animateTo(
                    1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
        }

        LaunchedEffect(sparkleTrigger) {
            if (sparkleTrigger <= 0 || reducedMotion || !shouldAnimate) return@LaunchedEffect
            val count = if (reducedMotion) 0 else MascotReactionLogic.SPARKLE_PARTICLES
            sparkles.clear()
            repeat(count) { idx ->
                val angle = (idx / count.toFloat()) * 2f * PI.toFloat() + Random.nextFloat() * 0.6f
                val dist = petSizePx * (0.30f + Random.nextFloat() * 0.22f)
                sparkles.add(
                    SparkleParticle(
                        x = posX + petSizePx * 0.5f + cos(angle) * dist,
                        y = posY + petSizePx * 0.42f + sin(angle) * dist * 0.8f,
                        vx = cos(angle) * 22f,
                        vy = sin(angle) * 16f - 14f,
                        alpha = 1f,
                        size = 2.2f + Random.nextFloat() * 2.2f
                    )
                )
            }
        }

        // Keep mascot inside bounds on orientation/size changes
        LaunchedEffect(maxX, maxY) {
            if (!posX.isFinite()) posX = 0f else posX = posX.coerceIn(0f, maxX)
            if (!posY.isFinite()) posY = maxY else posY = posY.coerceIn(0f, maxY)
        }

        // 120Hz physics + species trail loop (pauses completely when locked or in standby)
        LaunchedEffect(shouldAnimate) {
            if (!shouldAnimate) {
                embers.clear()
                dust.clear()
                sparkles.clear()
                idleVisuals = PetIdleLogic.Visuals()
                squash = 0f
                squashVelocity = 0f
                return@LaunchedEffect
            }
            var prevNanos = withFrameNanos { it }
            var emberAccumulator = 0f
            var lastImpactMs = 0L
            while (true) {
                val nowNanos = withFrameNanos { it }
                val nowMs = nowNanos / 1_000_000L
                val dt = ((nowNanos - prevNanos) / 1_000_000_000f).coerceIn(0.0005f, 0.033f)
                prevNanos = nowNanos

                if (!isDragging) {
                    val stepped = LunaPhysicsEngine.step(
                        state = LunaPhysicsState(posX, posY, velX, velY),
                        dtSec = dt,
                        maxX = maxX,
                        maxY = maxY,
                        gravityPxS2 = if (freeRoam) 0f else GRAVITY_PX_S2,
                        friction = if (freeRoam) FREE_ROAM_FRICTION else AIR_DRAG,
                        restitution = RESTITUTION,
                        maxVelocity = MAX_VELOCITY
                    )
                    posX = stepped.x
                    posY = stepped.y
                    velX = stepped.vx
                    velY = stepped.vy

                    // Landing/edge impact -> squash energy + dust puff (rate-limited to one puff per 120 ms)
                    if ((stepped.bouncedBottom || (freeRoam && stepped.bouncedEdge)) &&
                        (abs(stepped.vy) > 120f || abs(stepped.vx) > 120f)
                    ) {
                        val speed = kotlin.math.hypot(stepped.vx, stepped.vy)
                        val intensity = (speed / MAX_VELOCITY).coerceIn(0f, 1f)
                        squash = (squash + CompanionAnimationPolicy.impactSquash(intensity)).coerceIn(-0.35f, 0.5f)
                        if (nowMs - lastImpactMs > 120L) {
                            lastImpactMs = nowMs
                            if (intensity > 0.18f) spawnDust(intensity)
                        }
                    }
                }

                // Spring back to rest: stiffness 180, damping ratio ~0.6 (a soft bounce, never broken)
                val squashAccel = -SQUASH_STIFFNESS * squash - SQUASH_DAMPING * squashVelocity
                squashVelocity = (squashVelocity + squashAccel * dt).coerceIn(-8f, 8f)
                squash = (squash + squashVelocity * dt).coerceIn(-0.35f, 0.5f)
                if (abs(squash) < 0.0008f && abs(squashVelocity) < 0.004f) {
                    squash = 0f
                    squashVelocity = 0f
                }

                // Idle state machine: one action at a time, randomised schedule
                val sleeping = petMood == PetMood.SLEEPING
                if (idleSinceNanos == 0L) idleSinceNanos = nowNanos
                val idleSeconds = ((nowNanos - idleSinceNanos) / 1_000_000_000L).coerceAtLeast(0L)
                val nextIdle = PetIdleLogic.update(
                    nowMs = nowMs,
                    state = idleState,
                    idleSeconds = idleSeconds,
                    wasSleeping = wasSleeping
                )
                if (nextIdle != idleState) idleState = nextIdle
                val nextVisuals = if (sleeping) PetIdleLogic.Visuals() else PetIdleLogic.visuals(idleState, nowMs)
                if (nextVisuals != idleVisuals) idleVisuals = nextVisuals
                wasSleeping = sleeping
                happyPulse = ((happyUntilMs - System.currentTimeMillis()) / 1_400f).coerceIn(0f, 1f)

                // Spawn glowing species trail particles
                emberAccumulator += dt
                val spawnInterval = if (isDragging || abs(velX) > 120f || abs(velY) > 120f) 0.03f else 0.12f
                if (emberAccumulator >= spawnInterval && embers.size < 22) {
                    emberAccumulator = 0f
                    embers.add(
                        EmberParticle(
                            x = posX + petSizePx * 0.5f + (Random.nextFloat() - 0.5f) * 18f,
                            y = posY + petSizePx * 0.48f + (Random.nextFloat() - 0.5f) * 10f,
                            vx = (-velX * 0.08f + (Random.nextFloat() - 0.5f) * 45f).coerceIn(-200f, 200f),
                            vy = (-55f - Random.nextFloat() * 70f).coerceIn(-200f, 50f),
                            alpha = 0.82f,
                            radius = 2.0f + Random.nextFloat() * 2.8f
                        )
                    )
                }

                val iterator = embers.listIterator()
                while (iterator.hasNext()) {
                    val p = iterator.next()
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.alpha -= dt * 1.35f
                    p.radius *= (1f - dt * 0.45f)
                    if (p.alpha <= 0.03f || !p.x.isFinite() || !p.y.isFinite()) {
                        iterator.remove()
                    }
                }

                val dustIterator = dust.listIterator()
                while (dustIterator.hasNext()) {
                    val d = dustIterator.next()
                    d.x += d.vx * dt
                    d.y += d.vy * dt
                    d.vy += 60f * dt
                    d.vx *= (1f - dt * 2.4f)
                    d.alpha -= dt * 1.6f
                    d.radius += dt * 5.5f
                    if (d.alpha <= 0.03f || !d.x.isFinite() || !d.y.isFinite()) {
                        dustIterator.remove()
                    }
                }

                val heartIterator = hearts.listIterator()
                while (heartIterator.hasNext()) {
                    val h = heartIterator.next()
                    h.x += h.vx * dt
                    h.y += h.vy * dt
                    h.alpha -= dt * 1.1f
                    if (h.alpha <= 0.03f || !h.x.isFinite() || !h.y.isFinite()) {
                        heartIterator.remove()
                    }
                }

                // Sparkles live exactly SPARKLE_DURATION_MS then fade out.
                val sparkleFadePerSec = 1000f / MascotReactionLogic.SPARKLE_DURATION_MS.toFloat()
                val sparkleIterator = sparkles.listIterator()
                while (sparkleIterator.hasNext()) {
                    val s = sparkleIterator.next()
                    s.x += s.vx * dt
                    s.y += s.vy * dt
                    s.alpha -= dt * sparkleFadePerSec
                    if (s.alpha <= 0.03f || !s.x.isFinite() || !s.y.isFinite()) {
                        sparkleIterator.remove()
                    }
                }
            }
        }

        // Species-themed trail layer
        Canvas(modifier = Modifier.fillMaxSize()) {
            embers.forEach { p ->
                if (p.x.isFinite() && p.y.isFinite() && p.alpha > 0f) {
                    val alpha = p.alpha.coerceIn(0f, 1f)
                    val radius = p.radius.coerceAtLeast(0.5f)
                    if (petId == StudyPetId.ASTRO_AXOLOTL) {
                        drawCircle(
                            color = LockedInColors.Sky200.copy(alpha = alpha * 0.85f),
                            radius = radius,
                            center = Offset(p.x, p.y),
                            style = Stroke(width = 1.2f)
                        )
                    } else {
                        drawCircle(
                            color = accentColor.copy(alpha = alpha),
                            radius = radius,
                            center = Offset(p.x, p.y)
                        )
                    }
                }
            }
            hearts.forEach { h ->
                if (h.x.isFinite() && h.y.isFinite() && h.alpha > 0f) {
                    val a = h.alpha.coerceIn(0f, 1f)
                    val s = h.size
                    val heartColor = LockedInColors.Rose400.copy(alpha = a)
                    drawCircle(color = heartColor, radius = s * 0.34f, center = Offset(h.x - s * 0.25f, h.y - s * 0.15f))
                    drawCircle(color = heartColor, radius = s * 0.34f, center = Offset(h.x + s * 0.25f, h.y - s * 0.15f))
                    val tri = Path().apply {
                        moveTo(h.x - s * 0.56f, h.y - s * 0.05f)
                        lineTo(h.x + s * 0.56f, h.y - s * 0.05f)
                        lineTo(h.x, h.y + s * 0.58f)
                        close()
                    }
                    drawPath(tri, color = heartColor)
                }
            }
            dust.forEach { d ->
                if (d.x.isFinite() && d.y.isFinite() && d.alpha > 0f) {
                    drawCircle(
                        color = LockedInColors.Slate200.copy(alpha = d.alpha.coerceIn(0f, 1f)),
                        radius = d.radius.coerceAtLeast(0.5f),
                        center = Offset(d.x, d.y)
                    )
                }
            }
            sparkles.forEach { s ->
                if (s.x.isFinite() && s.y.isFinite() && s.alpha > 0f) {
                    val a = s.alpha.coerceIn(0f, 1f)
                    val sparkleColor = LockedInColors.Yellow200.copy(alpha = a)
                    val len = s.size.coerceAtLeast(1f)
                    drawLine(
                        color = sparkleColor,
                        start = Offset(s.x - len, s.y),
                        end = Offset(s.x + len, s.y),
                        strokeWidth = 1.2f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = sparkleColor,
                        start = Offset(s.x, s.y - len),
                        end = Offset(s.x, s.y + len),
                        strokeWidth = 1.2f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = LockedInColors.Yellow300.copy(alpha = a),
                        radius = (len * 0.32f).coerceAtLeast(0.6f),
                        center = Offset(s.x, s.y)
                    )
                }
            }
        }

        // Companion 3D Canvas Sprite
        val safeOffsetX = if (posX.isFinite()) posX.roundToInt() else 0
        val safeOffsetY = if (posY.isFinite()) posY.roundToInt() else 0
        val (squashScaleX, squashScaleY) = CompanionAnimationPolicy.squashScale(squash)
        val happy = happyUntilMs > 0L && happyNowMs < happyUntilMs

        // Dedicated collapse control: tap = affection, double-tap = store, so the pill needs its
        // own affordance instead of stealing the pet's tap. Inline slot pets (Pods) have no pill.
        if (collapsible) {
            val controlSize = 18.dp
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (safeOffsetX + petSizePx - with(density) { controlSize.toPx() }).roundToInt().coerceAtLeast(0),
                            (safeOffsetY - with(density) { 6.dp.toPx() }).roundToInt().coerceAtLeast(0)
                        )
                    }
                    .size(controlSize)
                    .clip(CircleShape)
                    .background(LockedInColors.TranslucentBlue9007)
                    .border(1.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                    .clickable { setCollapsed(true) },
                contentAlignment = Alignment.Center
            ) {
                Text(text = "–", color = LockedInColors.TextPrimary, style = LockedInTypography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        val focusTiltDeg by animateFloatAsState(
            targetValue = when {
                reducedMotion -> 0f
                isFocusing -> 2f
                isPaused -> -2f
                else -> 0f
            },
            animationSpec = Motion.springGentle,
            label = "mascot_focus_tilt"
        )
        val tapPressScale = remember { Animatable(1f) }
        val celebrateHopScale = remember { Animatable(1f) }
        LaunchedEffect(petMood) {
            if (petMood == PetMood.CELEBRATING) {
                Haptics.celebrate(mascotView)
                if (!reducedMotion) {
                    celebrateHopScale.animateTo(1.06f, animationSpec = Motion.springBouncy)
                    celebrateHopScale.animateTo(1f, animationSpec = Motion.springBouncy)
                }
            }
        }
        var lastTapPulse by remember { mutableStateOf(0) }
        LaunchedEffect(lastTapPulse) {
            if (lastTapPulse > 0 && !reducedMotion) {
                tapPressScale.animateTo(Motion.pressScale, animationSpec = Motion.springSnappy)
                tapPressScale.animateTo(1f, animationSpec = Motion.springSnappy)
            }
        }

        Canvas(
            modifier = Modifier
                .offset { IntOffset(safeOffsetX, safeOffsetY) }
                .size(mascotSizeDp)
                .graphicsLayer {
                    val bobWave = if (petMood == PetMood.IDLE && shouldAnimate && !isDragging) sin(bobPhase) else 0f
                    val breathScale = if (shouldAnimate) 1.01f + 0.01f * sin(breathPhase) else 1f
                    translationX = bobWave * 2.5f
                    translationY = LunaPhysicsEngine.idleFloatOffsetPx(
                        phaseRad = bobPhase,
                        amplitudePx = if (petMood == PetMood.IDLE && shouldAnimate && !isDragging) 2.dp.toPx() else 0f
                    )
                    rotationZ = focusTiltDeg
                    val totalScaleX = affectionScale.value * squashScaleX * breathScale * tapPressScale.value * celebrateHopScale.value * dragReleaseScale.value
                    val totalScaleY = affectionScale.value * squashScaleY * breathScale * tapPressScale.value * celebrateHopScale.value * dragReleaseScale.value
                    scaleX = totalScaleX
                    scaleY = totalScaleY
                    transformOrigin = TransformOrigin(0.5f, 0.92f)
                }
                .pointerInput(onDoubleTap) {
                    detectTapGestures(
                        onTap = {
                            Haptics.select(mascotView)
                            lastTapPulse += 1
                            triggerAffection()
                        },
                        onDoubleTap = { onDoubleTap() }
                    )
                }
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            velX = 0f
                            velY = 0f
                            lastMoveNanos = System.nanoTime()
                            if (!reducedMotion) {
                                coroutineScope.launch {
                                    dragReleaseScale.animateTo(
                                        1.08f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            if (!reducedMotion) {
                                coroutineScope.launch {
                                    dragReleaseScale.animateTo(
                                        1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            velX = 0f
                            velY = 0f
                            if (!reducedMotion) {
                                coroutineScope.launch {
                                    dragReleaseScale.snapTo(1f)
                                }
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val now = System.nanoTime()
                            val dtSec = ((now - lastMoveNanos) / 1_000_000_000f).coerceAtLeast(0.008f)
                            lastMoveNanos = now

                            val dx = if (dragAmount.x.isFinite()) dragAmount.x else 0f
                            val dy = if (dragAmount.y.isFinite()) dragAmount.y else 0f

                            val nextX = (posX + dx).coerceIn(0f, maxX)
                            val nextY = (posY + dy).coerceIn(0f, maxY)
                            if (nextX.isFinite()) posX = nextX
                            if (nextY.isFinite()) posY = nextY

                            val instVx = (dx / dtSec).coerceIn(-MAX_VELOCITY, MAX_VELOCITY)
                            val instVy = (dy / dtSec).coerceIn(-MAX_VELOCITY, MAX_VELOCITY)
                            if (instVx.isFinite() && instVy.isFinite()) {
                                velX = (velX * 0.45f + instVx * 0.55f).coerceIn(-MAX_VELOCITY, MAX_VELOCITY)
                                velY = (velY * 0.45f + instVy * 0.55f).coerceIn(-MAX_VELOCITY, MAX_VELOCITY)
                            }
                        }
                    )
                }
        ) {
            drawStudyCompanion3D(
                flickerPhase = flickerPhase,
                glowPulse = glowPulse * (1f + moodEnergy * 0.16f),
                breathPhase = breathPhase,
                blinkCycle = idleVisuals.blinkProgress,
                isFocusing = isFocusing || petMood == PetMood.STUDYING,
                isLocked = isLocked,
                petId = petId,
                petMood = if (happy) PetMood.CELEBRATING else petMood,
                petLevel = petLevel,
                velX = velX,
                velY = velY,
                idle = idleVisuals,
                equippedAccessories = equippedAccessories,
                ceremonyProgress = ceremonyProgress.value,
                tierReveal = tierReveal.value
            )
        }
    }
}

private fun DrawScope.drawStudyCompanion3D(
    flickerPhase: Float,
    glowPulse: Float,
    breathPhase: Float,
    blinkCycle: Float,
    isFocusing: Boolean,
    isLocked: Boolean,
    petId: StudyPetId,
    petMood: PetMood,
    petLevel: Int,
    velX: Float,
    velY: Float,
    idle: PetIdleLogic.Visuals = PetIdleLogic.Visuals(),
    equippedAccessories: Set<PetAccessory> = emptySet(),
    ceremonyProgress: Float = 1f,
    tierReveal: Float = 1f
) {
    val tier = PetEvolutionTier.forLevel(petLevel)
    val w = size.width
    val h = size.height
    val weightShiftX = idle.weightShiftX
    val weightShiftY = idle.weightShiftY
    val stretch = idle.stretchScale.coerceIn(0.9f, 1.12f)
    val cx = w * 0.5f + weightShiftX
    val breathOsc = sin(breathPhase)
    // A wake stretch is a slight rise onto the toes, not a size change.
    val cy = h * 0.55f - breathOsc * (h * 0.015f) + weightShiftY - (stretch - 1f) * h * 0.10f
    val r = w * 0.255f * (1f + breathOsc * 0.028f) * (1f + (stretch - 1f) * 0.6f)

    val sweepX = (-velX / MAX_VELOCITY * 8f).coerceIn(-9f, 9f)
    val lookOffsetX = ((velX / MAX_VELOCITY * 2.2f).coerceIn(-2.5f, 2.5f) + idle.headTurnX).coerceIn(-9f, 9f)
    val moodLookY = if (petMood == PetMood.THINKING) -r * 0.05f else 0f
    val lookOffsetY = (((velY / MAX_VELOCITY * 1.4f).coerceIn(-2f, 2f) + idle.headTurnY).coerceIn(-6f, 6f) + moodLookY)

    val (glowPrimary, glowSecondary) = CompanionAnimationPolicy.speciesGlowColors(petId)
    val baseGlowAlpha = when {
        isLocked -> 0.14f
        tier == PetEvolutionTier.CELESTIAL -> 0.54f
        petMood == PetMood.CELEBRATING || petMood == PetMood.EXCITED || petMood == PetMood.PROUD -> 0.50f
        petMood == PetMood.THINKING -> 0.26f
        isFocusing -> 0.42f
        petMood == PetMood.SLEEPING -> 0.16f
        petMood == PetMood.SAD -> 0.16f
        else -> 0.28f
    }

    // 1. Soft 3D ground drop shadow beneath companion
    val shadowWidth = r * (2.2f - breathOsc * 0.08f)
    val shadowHeight = r * 0.48f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(LockedInColors.TranslucentSlate9003, LockedInColors.TranslucentSlate900, Color.Transparent),
            center = Offset(cx, cy + r * 1.24f),
            radius = shadowWidth * 0.68f
        ),
        topLeft = Offset(cx - shadowWidth * 0.5f, cy + r * 1.00f),
        size = Size(shadowWidth, shadowHeight)
    )

    // 2. Ambient aura + Tier III/IV orbital constellation ring behind the silhouette
    val tierGlowMult = when (tier) {
        PetEvolutionTier.SPARK -> 1.88f
        PetEvolutionTier.FLAME -> 2.02f
        PetEvolutionTier.NOVA -> 2.18f
        PetEvolutionTier.CELESTIAL -> 2.36f
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                glowPrimary.copy(alpha = baseGlowAlpha),
                glowSecondary.copy(alpha = if (isLocked) 0.06f else 0.16f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = r * tierGlowMult * glowPulse
        ),
        radius = r * tierGlowMult * glowPulse,
        center = Offset(cx, cy)
    )

    if (tier.minLevel >= PetEvolutionTier.NOVA.minLevel) {
        val ringColor = if (tier == PetEvolutionTier.CELESTIAL) LockedInColors.MidnightGoldAccent2 else glowPrimary
        rotate(degrees = -14f, pivot = Offset(cx, cy)) {
            drawOval(
                color = ringColor.copy(alpha = if (isLocked) 0.2f else 0.44f),
                topLeft = Offset(cx - r * 1.54f, cy - r * 0.36f),
                size = Size(r * 3.08f, r * 0.72f),
                style = Stroke(width = (r * 0.075f).coerceAtLeast(1.4f))
            )
        }
    }

    // 3. Species-specific procedural 3D geometry & idle animation
    // SAD reuses the resting/droopy pose (closed eyes, no happy arc, no idle drift).
    val speciesMood = if (petMood == PetMood.SAD) PetMood.SLEEPING else petMood
    val crownTopY = when (petId) {
        StudyPetId.EMBER_FOX -> {
            drawEmberFox3D(cx, cy, r, flickerPhase, breathPhase, blinkCycle, sweepX, lookOffsetX, lookOffsetY, speciesMood, isLocked, idle.earFlickDeg)
            cy - r * 1.52f
        }
        StudyPetId.ASTRO_AXOLOTL -> {
            drawAxolotl3D(cx, cy, r, flickerPhase, breathPhase, blinkCycle, sweepX, lookOffsetX, lookOffsetY, speciesMood, isLocked)
            cy - r * 1.24f
        }
        StudyPetId.ZEN_OWL -> {
            drawAstroOwl3D(cx, cy, r, flickerPhase, breathPhase, blinkCycle, lookOffsetX, lookOffsetY, speciesMood, isLocked)
            cy - r * 1.46f
        }
        StudyPetId.MECHA_CUBE -> {
            drawMechaCube3D(cx, cy, r, flickerPhase, breathPhase, blinkCycle, glowPulse, speciesMood, isLocked)
            cy - r * 1.66f
        }
        StudyPetId.SPROUT_DRAGON -> {
            drawSproutDragon3D(cx, cy, r, flickerPhase, breathPhase, blinkCycle, lookOffsetX, lookOffsetY, speciesMood, isLocked)
            cy - r * 1.56f
        }
        StudyPetId.CYBER_CAT -> {
            drawCyberCat3D(cx, cy, r, flickerPhase, breathPhase, blinkCycle, sweepX, lookOffsetX, lookOffsetY, speciesMood, isLocked)
            cy - r * 1.50f
        }
    }

    // 3b. Yawn: a small open mouth under the muzzle while the idle scheduler holds a yawn.
    if (idle.mouthOpen > 0.02f && petId != StudyPetId.MECHA_CUBE) {
        val mouthH = (r * 0.20f * idle.mouthOpen).coerceAtLeast(0.6f)
        drawOval(
            color = LockedInColors.Red900.copy(alpha = 0.85f),
            topLeft = Offset(cx + lookOffsetX * 0.4f - r * 0.11f, cy + r * 0.58f),
            size = Size(r * 0.22f, mouthH)
        )
    }

    // 4. Evolution Tier II/IV Orbiting Wisps & Celestial Crown (preserving species silhouette)
    //    The whole tier set is revealed with a spring on a tier-up ceremony.
    scale(scaleX = tierReveal, scaleY = tierReveal, pivot = Offset(cx, cy - r * 0.8f)) {
        if (tier.minLevel >= PetEvolutionTier.FLAME.minLevel) {
            val wispCount = if (tier == PetEvolutionTier.CELESTIAL) 3 else 2
            val wispColor = if (tier == PetEvolutionTier.CELESTIAL) LockedInColors.Yellow300 else CompanionAnimationPolicy.speciesAccentColor(petId)
            for (idx in 0 until wispCount) {
                val angle = flickerPhase + (idx * (2f * PI.toFloat() / wispCount))
                val wx = cx + cos(angle) * r * 1.44f
                val wy = cy - r * 0.08f + sin(angle) * r * 0.44f
                drawCircle(
                    color = wispColor.copy(alpha = if (isLocked) 0.35f else 0.88f),
                    radius = (r * 0.11f).coerceAtLeast(1.5f),
                    center = Offset(wx, wy)
                )
            }
        }

    if (tier == PetEvolutionTier.CELESTIAL) {
        val crown = Path().apply {
            moveTo(cx - r * 0.34f, crownTopY + r * 0.18f)
            lineTo(cx - r * 0.22f, crownTopY - r * 0.12f)
            lineTo(cx - r * 0.07f, crownTopY + r * 0.05f)
            lineTo(cx, crownTopY - r * 0.22f)
            lineTo(cx + r * 0.07f, crownTopY + r * 0.05f)
            lineTo(cx + r * 0.22f, crownTopY - r * 0.12f)
            lineTo(cx + r * 0.34f, crownTopY + r * 0.18f)
            close()
        }
        drawPath(
            path = crown,
            brush = Brush.linearGradient(
                colors = listOf(LockedInColors.Yellow200, LockedInColors.MidnightGoldAccent2, LockedInColors.AmberStreak),
                start = Offset(cx - r * 0.3f, crownTopY - r * 0.2f),
                end = Offset(cx + r * 0.3f, crownTopY + r * 0.2f)
            )
        )
    }
    }

    // 5. Wardrobe accessories, drawn last so they sit on the silhouette.
    drawPetAccessories(cx, cy, r, crownTopY, lookOffsetX, lookOffsetY, equippedAccessories)

    // 6. Evolution ceremony burst (one-shot; progress 1 = finished, nothing drawn).
    if (ceremonyProgress < 1f) {
        val p = ceremonyProgress.coerceIn(0f, 1f)
        val burstAlpha = (1f - p).coerceIn(0f, 1f)
        for (idx in 0 until 14) {
            val angle = idx * (2f * PI.toFloat() / 14f) + flickerPhase * 0.2f
            val dist = r * (0.6f + 2.1f * p)
            drawCircle(
                color = LockedInColors.Yellow300.copy(alpha = burstAlpha * 0.9f),
                radius = (r * 0.09f * (1f - p * 0.6f)).coerceAtLeast(0.8f),
                center = Offset(cx + cos(angle) * dist, cy - r * 0.35f + sin(angle) * dist * 0.8f)
            )
        }
    }
}

/**
 * Procedural wardrobe. Each [PetAccessoryCategory] has one anchor on the silhouette so the six
 * catalogue items never collide and never need sprites.
 */
private fun DrawScope.drawPetAccessories(
    cx: Float,
    cy: Float,
    r: Float,
    crownTopY: Float,
    lookX: Float,
    lookY: Float,
    equipped: Set<PetAccessory>
) {
    if (equipped.isEmpty()) return
    equipped.forEach { accessory ->
        val accent = Color(accessory.accent)
        when (accessory) {
            // Glasses: cat-eye lenses over the eyes.
            PetAccessory.CAT_EYES -> {
                val eyeY = cy + r * 0.02f + lookY * 0.4f
                for (side in listOf(-1f, 1f)) {
                    drawOval(
                        color = accent.copy(alpha = 0.9f),
                        topLeft = Offset(cx + side * r * 0.38f - r * 0.26f + lookX * 0.4f, eyeY - r * 0.17f),
                        size = Size(r * 0.52f, r * 0.34f),
                        style = Stroke(width = (r * 0.075f).coerceAtLeast(1.2f))
                    )
                }
                drawLine(
                    color = accent.copy(alpha = 0.9f),
                    start = Offset(cx - r * 0.14f + lookX * 0.4f, eyeY),
                    end = Offset(cx + r * 0.14f + lookX * 0.4f, eyeY),
                    strokeWidth = (r * 0.06f).coerceAtLeast(1f)
                )
            }

            // Beret: tilted disc plus a stub, above the crown.
            PetAccessory.BERET -> {
                rotate(degrees = -12f, pivot = Offset(cx, crownTopY)) {
                    drawOval(
                        color = accent.copy(alpha = 0.95f),
                        topLeft = Offset(cx - r * 0.60f, crownTopY + r * 0.02f),
                        size = Size(r * 1.2f, r * 0.42f)
                    )
                    drawCircle(
                        color = accent.copy(alpha = 0.95f),
                        radius = (r * 0.10f).coerceAtLeast(1.4f),
                        center = Offset(cx, crownTopY)
                    )
                }
            }

            // Bow tie: two triangles under the muzzle.
            PetAccessory.BOWTIE -> {
                val bowY = cy + r * 0.82f
                for (side in listOf(-1f, 1f)) {
                    val wing = Path().apply {
                        moveTo(cx + side * r * 0.08f, bowY)
                        lineTo(cx + side * r * 0.44f, bowY - r * 0.16f)
                        lineTo(cx + side * r * 0.44f, bowY + r * 0.16f)
                        close()
                    }
                    drawPath(wing, accent.copy(alpha = 0.95f))
                }
                drawCircle(color = accent, radius = (r * 0.10f).coerceAtLeast(1.4f), center = Offset(cx, bowY))
            }

            // Scarf: band across the shoulders with a hanging tail.
            PetAccessory.SCARF -> {
                val scarfY = cy + r * 0.94f
                drawRoundRect(
                    color = accent.copy(alpha = 0.94f),
                    topLeft = Offset(cx - r * 0.78f, scarfY),
                    size = Size(r * 1.56f, r * 0.26f),
                    cornerRadius = CornerRadius(r * 0.13f)
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.85f),
                    topLeft = Offset(cx + r * 0.40f, scarfY + r * 0.16f),
                    size = Size(r * 0.26f, r * 0.52f),
                    cornerRadius = CornerRadius(r * 0.10f)
                )
            }

            // Petite crown: three-point tiara under the celestial crown tier.
            PetAccessory.CROWN -> {
                val crown = Path().apply {
                    moveTo(cx - r * 0.42f, crownTopY + r * 0.16f)
                    lineTo(cx - r * 0.26f, crownTopY - r * 0.06f)
                    lineTo(cx - r * 0.10f, crownTopY + r * 0.10f)
                    lineTo(cx, crownTopY - r * 0.14f)
                    lineTo(cx + r * 0.10f, crownTopY + r * 0.10f)
                    lineTo(cx + r * 0.26f, crownTopY - r * 0.06f)
                    lineTo(cx + r * 0.42f, crownTopY + r * 0.16f)
                    close()
                }
                drawPath(path = crown, color = accent.copy(alpha = 0.96f))
                drawCircle(
                    color = LockedInColors.Amber50.copy(alpha = 0.9f),
                    radius = (r * 0.055f).coerceAtLeast(0.9f),
                    center = Offset(cx, crownTopY + r * 0.02f)
                )
            }

            // Headphones: band over the head + ear cups on both sides.
            PetAccessory.HEADPHONES -> {
                drawArc(
                    color = accent.copy(alpha = 0.95f),
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.86f, crownTopY + r * 0.08f),
                    size = Size(r * 1.72f, r * 1.6f),
                    style = Stroke(width = (r * 0.11f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
                )
                for (side in listOf(-1f, 1f)) {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.95f),
                        topLeft = Offset(cx + side * r * 0.92f - r * 0.15f, cy - r * 0.02f),
                        size = Size(r * 0.30f, r * 0.48f),
                        cornerRadius = CornerRadius(r * 0.14f)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawEmberFox3D(
    cx: Float,
    cy: Float,
    r: Float,
    flickerPhase: Float,
    breathPhase: Float,
    blinkCycle: Float,
    sweepX: Float,
    lookX: Float,
    lookY: Float,
    petMood: PetMood,
    isLocked: Boolean,
    earFlickDeg: Float = 0f
) {
    val tailWave = sin(flickerPhase) * r * 0.14f
    val tailWave2 = cos(flickerPhase * 1.3f) * r * 0.10f
    val earTwitch = sin(breathPhase * 2f) * 2.2f + earFlickDeg

    // 1. Layered 3D Flame Tail sweeping behind right shoulder
    val outerTail = Path().apply {
        moveTo(cx + r * 0.42f, cy + r * 0.65f)
        cubicTo(
            cx + r * 1.52f + sweepX * 0.6f, cy + r * 0.62f,
            cx + r * 1.68f + tailWave + sweepX, cy - r * 0.55f,
            cx + r * 0.96f + tailWave2 + sweepX, cy - r * 1.05f
        )
        quadraticTo(
            cx + r * 0.84f + sweepX * 0.5f, cy - r * 0.32f,
            cx + r * 0.35f, cy + r * 0.24f
        )
        close()
    }
    drawPath(
        path = outerTail,
        brush = Brush.radialGradient(
            colors = listOf(LockedInColors.TranslucentAmber5003, LockedInColors.TranslucentOrange500, LockedInColors.Red900),
            center = Offset(cx + r * 1.05f, cy - r * 0.25f),
            radius = r * 1.35f
        )
    )
    val midTailFlame = Path().apply {
        moveTo(cx + r * 0.48f, cy + r * 0.50f)
        cubicTo(
            cx + r * 1.30f + sweepX * 0.5f, cy + r * 0.40f,
            cx + r * 1.36f + tailWave * 0.8f + sweepX * 0.8f, cy - r * 0.45f,
            cx + r * 0.95f + tailWave2 * 0.8f + sweepX * 0.8f, cy - r * 0.84f
        )
        quadraticTo(cx + r * 0.78f, cy - r * 0.18f, cx + r * 0.42f, cy + r * 0.28f)
        close()
    }
    drawPath(
        path = midTailFlame,
        brush = Brush.linearGradient(
            colors = listOf(LockedInColors.Yellow200, LockedInColors.TranslucentAmber5002, LockedInColors.Orange600),
            start = Offset(cx + r * 0.95f, cy - r * 0.85f),
            end = Offset(cx + r * 0.6f, cy + r * 0.5f)
        )
    )

    // 2. Pointed Triangular Fox Ears
    for (side in listOf(-1f, 1f)) {
        rotate(degrees = side * (6f + earTwitch), pivot = Offset(cx + side * r * 0.48f, cy - r * 0.55f)) {
            val outerEar = Path().apply {
                moveTo(cx + side * r * 0.22f, cy - r * 0.52f)
                lineTo(cx + side * r * 0.72f, cy - r * 1.38f)
                lineTo(cx + side * r * 0.92f, cy - r * 0.36f)
                close()
            }
            drawPath(
                path = outerEar,
                brush = Brush.linearGradient(
                    colors = listOf(LockedInColors.TranslucentAmber400, LockedInColors.Orange600, LockedInColors.Orange900),
                    start = Offset(cx + side * r * 0.4f, cy - r * 1.3f),
                    end = Offset(cx + side * r * 0.8f, cy - r * 0.35f)
                )
            )
            val innerEar = Path().apply {
                moveTo(cx + side * r * 0.34f, cy - r * 0.55f)
                lineTo(cx + side * r * 0.67f, cy - r * 1.15f)
                lineTo(cx + side * r * 0.78f, cy - r * 0.44f)
                close()
            }
            drawPath(
                path = innerEar,
                brush = Brush.linearGradient(
                    colors = listOf(LockedInColors.Amber100, LockedInColors.Amber400, LockedInColors.Orange600),
                    start = Offset(cx + side * r * 0.6f, cy - r * 1.15f),
                    end = Offset(cx + side * r * 0.6f, cy - r * 0.44f)
                )
            )
        }
    }

    // 3. Sculpted 3D Fox Head with Cheek Fluff
    val headPath = Path().apply {
        moveTo(cx, cy - r * 0.86f)
        cubicTo(cx + r * 0.78f, cy - r * 0.84f, cx + r * 1.14f, cy - r * 0.16f, cx + r * 1.02f, cy + r * 0.34f)
        cubicTo(cx + r * 0.84f, cy + r * 0.84f, cx + r * 0.35f, cy + r * 0.98f, cx, cy + r * 0.98f)
        cubicTo(cx - r * 0.35f, cy + r * 0.98f, cx - r * 0.84f, cy + r * 0.84f, cx - r * 1.02f, cy + r * 0.34f)
        cubicTo(cx - r * 1.14f, cy - r * 0.16f, cx - r * 0.78f, cy - r * 0.84f, cx, cy - r * 0.86f)
        close()
    }
    drawPath(
        path = headPath,
        brush = Brush.radialGradient(
            colors = listOf(LockedInColors.Orange300, LockedInColors.Orange600, LockedInColors.Orange900),
            center = Offset(cx - r * 0.34f, cy - r * 0.36f),
            radius = r * 1.85f
        )
    )

    // Warm cream fox cheek/muzzle fur
    val muzzle = Path().apply {
        moveTo(cx - r * 0.92f, cy + r * 0.28f)
        quadraticTo(cx - r * 0.42f, cy + r * 0.14f, cx, cy + r * 0.42f)
        quadraticTo(cx + r * 0.42f, cy + r * 0.14f, cx + r * 0.92f, cy + r * 0.28f)
        cubicTo(cx + r * 0.72f, cy + r * 0.84f, cx + r * 0.28f, cy + r * 0.98f, cx, cy + r * 0.98f)
        cubicTo(cx - r * 0.28f, cy + r * 0.98f, cx - r * 0.72f, cy + r * 0.84f, cx - r * 0.92f, cy + r * 0.28f)
        close()
    }
    drawPath(
        path = muzzle,
        brush = Brush.radialGradient(
            colors = listOf(LockedInColors.Amber50, LockedInColors.Orange200Alt),
            center = Offset(cx - r * 0.15f, cy + r * 0.45f),
            radius = r * 1.1f
        )
    )

    // Amber Specular Rim Light on upper-left crown & cheek
    drawArc(
        brush = Brush.linearGradient(
            colors = listOf(LockedInColors.Orange50.copy(alpha = 0.92f), LockedInColors.TranslucentAmber5002.copy(alpha = 0.75f), Color.Transparent),
            start = Offset(cx - r * 0.98f, cy - r * 0.3f),
            end = Offset(cx + r * 0.45f, cy - r * 0.88f)
        ),
        startAngle = 190f,
        sweepAngle = 115f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.98f, cy - r * 0.84f),
        size = Size(r * 1.96f, r * 1.64f),
        style = Stroke(width = (r * 0.10f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
    )

    // Tiny obsidian fox nose + glint
    val nose = Path().apply {
        moveTo(cx - r * 0.14f + lookX * 0.4f, cy + r * 0.42f + lookY * 0.4f)
        lineTo(cx + r * 0.14f + lookX * 0.4f, cy + r * 0.42f + lookY * 0.4f)
        lineTo(cx + lookX * 0.4f, cy + r * 0.56f + lookY * 0.4f)
        close()
    }
    drawPath(nose, LockedInColors.TranslucentOrange9002)

    // Expressive eyes
    drawStandardSparkleEyes(
        cx = cx + lookX,
        eyeY = cy + r * 0.02f + lookY,
        eyeSpacing = r * 0.38f,
        eyeRadius = r * 0.145f,
        eyeColor = LockedInColors.TranslucentOrange900,
        irisColor = LockedInColors.AmberStreak,
        isBlinking = petMood == PetMood.SLEEPING || blinkCycle > 0.55f,
        isHappyArc = (petMood == PetMood.CELEBRATING || petMood == PetMood.EXCITED || petMood == PetMood.PROUD)
    )
}

private fun DrawScope.drawAxolotl3D(
    cx: Float,
    cy: Float,
    r: Float,
    flickerPhase: Float,
    breathPhase: Float,
    blinkCycle: Float,
    sweepX: Float,
    lookX: Float,
    lookY: Float,
    petMood: PetMood,
    isLocked: Boolean
) {
    val swimBobY = sin(breathPhase) * r * 0.12f
    val swimTilt = sin(breathPhase) * 4.2f
    val gillSwing = sin(flickerPhase) * r * 0.08f
    val acy = cy + swimBobY

    // Floating bubbles around axolotl (static/paused when locked or standby)
    val bubbleSpecs = listOf(
        Triple(-r * 1.25f, -r * 0.85f, r * 0.11f),
        Triple(r * 1.18f, -r * 1.02f, r * 0.085f),
        Triple(-r * 0.88f, -r * 1.16f, r * 0.07f)
    )
    bubbleSpecs.forEachIndexed { idx, (bx, by, br) ->
        val drift = if (isLocked || petMood == PetMood.SLEEPING) 0f else ((flickerPhase / (2f * PI.toFloat()) + idx * 0.33f) % 1f) * r * 0.38f
        val bubbleCenter = Offset(cx + bx, acy + by - drift)
        drawCircle(
            color = LockedInColors.Sky200.copy(alpha = if (isLocked) 0.35f else 0.78f),
            radius = br,
            center = bubbleCenter,
            style = Stroke(width = (br * 0.34f).coerceAtLeast(1.1f))
        )
        drawCircle(
            color = Color.White.copy(alpha = if (isLocked) 0.4f else 0.85f),
            radius = (br * 0.28f).coerceAtLeast(0.8f),
            center = Offset(bubbleCenter.x - br * 0.32f, bubbleCenter.y - br * 0.32f)
        )
    }

    rotate(degrees = swimTilt, pivot = Offset(cx, acy)) {
        // 1. Stubby Tail Fin curving behind right flank
        val tailWave = sin(flickerPhase * 1.2f) * r * 0.12f
        val tailFin = Path().apply {
            moveTo(cx + r * 0.66f, acy + r * 0.22f)
            cubicTo(
                cx + r * 1.48f + sweepX * 0.4f, acy + r * 0.14f + tailWave,
                cx + r * 1.56f + sweepX * 0.5f, acy + r * 0.72f + tailWave,
                cx + r * 0.82f, acy + r * 0.76f
            )
            quadraticTo(cx + r * 0.56f, acy + r * 0.60f, cx + r * 0.66f, acy + r * 0.22f)
            close()
        }
        drawPath(
            path = tailFin,
            brush = Brush.linearGradient(
                colors = listOf(LockedInColors.Pink200, LockedInColors.Pink400, LockedInColors.Indigo300),
                start = Offset(cx + r * 0.7f, acy + r * 0.15f),
                end = Offset(cx + r * 1.5f, acy + r * 0.78f)
            )
        )

        // 2. Three Pairs of Feathery External Gill Fronds (Left & Right)
        val gillBaseColor = LockedInColors.Rose400
        val gillTipColor = LockedInColors.Pink200
        for (side in listOf(-1f, 1f)) {
            val baseAngles = listOf(-32f, -6f, 22f)
            baseAngles.forEachIndexed { idx, deg ->
                val flex = if (idx == 1) -gillSwing else gillSwing
                val startX = cx + side * r * 0.88f
                val startY = acy - r * 0.14f + idx * r * 0.19f
                val rad = Math.toRadians((deg).toDouble())
                val len = r * (0.62f - idx * 0.04f)
                val tipX = startX + side * (cos(rad) * len).toFloat()
                val tipY = startY + (sin(rad) * len).toFloat() + flex
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(gillBaseColor, LockedInColors.Pink400, gillTipColor),
                        start = Offset(startX, startY),
                        end = Offset(tipX, tipY)
                    ),
                    start = Offset(startX, startY),
                    end = Offset(tipX, tipY),
                    strokeWidth = (r * 0.13f).coerceAtLeast(2.2f),
                    cap = StrokeCap.Round
                )
                // Feathery gill barbs along each frond
                for (b in 1..2) {
                    val t = b * 0.36f
                    val bx = startX + (tipX - startX) * t
                    val by = startY + (tipY - startY) * t
                    drawLine(
                        color = gillTipColor.copy(alpha = 0.92f),
                        start = Offset(bx, by),
                        end = Offset(bx + side * r * 0.12f, by - r * 0.14f),
                        strokeWidth = (r * 0.075f).coerceAtLeast(1.3f),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = gillTipColor.copy(alpha = 0.85f),
                        start = Offset(bx, by),
                        end = Offset(bx + side * r * 0.10f, by + r * 0.14f),
                        strokeWidth = (r * 0.075f).coerceAtLeast(1.3f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 3. Wide Pastel Head (1.32x width-to-height ratio, 3D pearlescent dome)
        val headW = r * 2.18f
        val headH = r * 1.56f
        val headLeft = cx - headW * 0.5f
        val headTop = acy - headH * 0.5f
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(LockedInColors.Pink50, LockedInColors.Pink300, LockedInColors.Purple600),
                center = Offset(cx - r * 0.38f, acy - r * 0.34f),
                radius = r * 1.85f
            ),
            topLeft = Offset(headLeft, headTop),
            size = Size(headW, headH),
            cornerRadius = CornerRadius(headH * 0.48f, headH * 0.48f)
        )

        // Soft 3D specular crown highlight
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.65f), Color.Transparent),
                center = Offset(cx - r * 0.36f, acy - r * 0.42f),
                radius = r * 0.52f
            ),
            topLeft = Offset(cx - r * 0.72f, acy - r * 0.66f),
            size = Size(r * 0.76f, r * 0.42f)
        )

        // Rosy cheeks + happy axolotl smile
        drawCircle(color = LockedInColors.Rose400.copy(alpha = 0.42f), radius = r * 0.16f, center = Offset(cx - r * 0.62f, acy + r * 0.22f))
        drawCircle(color = LockedInColors.Rose400.copy(alpha = 0.42f), radius = r * 0.16f, center = Offset(cx + r * 0.62f, acy + r * 0.22f))
        drawArc(
            color = LockedInColors.Pink900,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.24f + lookX * 0.4f, acy + r * 0.14f + lookY * 0.4f),
            size = Size(r * 0.48f, r * 0.24f),
            style = Stroke(width = (r * 0.065f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
        )

        // Wide-set glossy eyes
        drawStandardSparkleEyes(
            cx = cx + lookX,
            eyeY = acy - r * 0.04f + lookY,
            eyeSpacing = r * 0.48f,
            eyeRadius = r * 0.135f,
            eyeColor = LockedInColors.Indigo950,
            irisColor = null,
            isBlinking = petMood == PetMood.SLEEPING || blinkCycle > 0.55f,
            isHappyArc = (petMood == PetMood.CELEBRATING || petMood == PetMood.EXCITED || petMood == PetMood.PROUD)
        )
    }
}

private fun DrawScope.drawAstroOwl3D(
    cx: Float,
    cy: Float,
    r: Float,
    flickerPhase: Float,
    breathPhase: Float,
    blinkCycle: Float,
    lookX: Float,
    lookY: Float,
    petMood: PetMood,
    isLocked: Boolean
) {
    // Slow contemplative head-tilt + smooth rhythmic blink
    val headTilt = if (isLocked || petMood == PetMood.SLEEPING) 0f else sin(breathPhase * 0.5f) * 5.2f
    val wingFlutter = if (isLocked) 0f else sin(flickerPhase) * r * 0.045f

    rotate(degrees = headTilt, pivot = Offset(cx, cy + r * 0.15f)) {
        // 1. Layered Geometric Wings on Left and Right Flanks
        for (side in listOf(-1f, 1f)) {
            val outerWing = Path().apply {
                moveTo(cx + side * r * 0.62f, cy - r * 0.14f)
                lineTo(cx + side * r * 1.32f, cy + r * 0.16f - wingFlutter)
                lineTo(cx + side * r * 1.12f, cy + r * 0.88f - wingFlutter * 0.5f)
                lineTo(cx + side * r * 0.54f, cy + r * 0.72f)
                close()
            }
            drawPath(
                path = outerWing,
                brush = Brush.linearGradient(
                    colors = listOf(LockedInColors.Sky500, LockedInColors.TranslucentTeal8002, LockedInColors.Indigo950),
                    start = Offset(cx + side * r * 0.7f, cy - r * 0.1f),
                    end = Offset(cx + side * r * 1.2f, cy + r * 0.9f)
                )
            )
            val innerFeather = Path().apply {
                moveTo(cx + side * r * 0.66f, cy + r * 0.04f)
                lineTo(cx + side * r * 1.14f, cy + r * 0.24f - wingFlutter)
                lineTo(cx + side * r * 0.96f, cy + r * 0.68f)
                lineTo(cx + side * r * 0.60f, cy + r * 0.54f)
                close()
            }
            drawPath(
                path = innerFeather,
                brush = Brush.linearGradient(
                    colors = listOf(LockedInColors.Emerald200, LockedInColors.EmeraldFocus),
                    start = Offset(cx + side * r * 0.65f, cy),
                    end = Offset(cx + side * r * 1.1f, cy + r * 0.7f)
                )
            )
        }

        // 2. Plump 3D Owl Body / Head
        val body = Path().apply {
            moveTo(cx, cy - r * 0.94f)
            cubicTo(cx + r * 0.82f, cy - r * 0.92f, cx + r * 0.96f, cy - r * 0.15f, cx + r * 0.86f, cy + r * 0.45f)
            cubicTo(cx + r * 0.74f, cy + r * 0.95f, cx + r * 0.30f, cy + r * 1.02f, cx, cy + r * 1.02f)
            cubicTo(cx - r * 0.30f, cy + r * 1.02f, cx - r * 0.74f, cy + r * 0.95f, cx - r * 0.86f, cy + r * 0.45f)
            cubicTo(cx - r * 0.96f, cy - r * 0.15f, cx - r * 0.82f, cy - r * 0.92f, cx, cy - r * 0.94f)
            close()
        }
        drawPath(
            path = body,
            brush = Brush.radialGradient(
                colors = listOf(LockedInColors.TranslucentTeal400, LockedInColors.Teal600, LockedInColors.TranslucentTeal8003),
                center = Offset(cx - r * 0.34f, cy - r * 0.44f),
                radius = r * 1.95f
            )
        )

        // Soft astro-silver chest patch
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(LockedInColors.Emerald50, LockedInColors.Teal200.copy(alpha = 0.65f)),
                center = Offset(cx, cy + r * 0.56f),
                radius = r * 0.56f
            ),
            topLeft = Offset(cx - r * 0.46f, cy + r * 0.28f),
            size = Size(r * 0.92f, r * 0.64f)
        )

        // 3. Crescent Brow Tufts sweeping above eyes
        for (side in listOf(-1f, 1f)) {
            val browTuft = Path().apply {
                moveTo(cx + side * r * 0.14f, cy - r * 0.44f)
                quadraticTo(cx + side * r * 0.56f, cy - r * 1.48f, cx + side * r * 1.12f, cy - r * 0.78f)
                quadraticTo(cx + side * r * 0.68f, cy - r * 0.88f, cx + side * r * 0.34f, cy - r * 0.34f)
                close()
            }
            drawPath(
                path = browTuft,
                brush = Brush.linearGradient(
                    colors = listOf(LockedInColors.Emerald200, LockedInColors.Emerald400, LockedInColors.Sky600),
                    start = Offset(cx + side * r * 0.2f, cy - r * 0.4f),
                    end = Offset(cx + side * r * 1.1f, cy - r * 1.1f)
                )
            )
        }

        // 4. Large Golden Eyes with Slow Head-Tilt Blink
        val eyeY = cy - r * 0.08f + lookY
        val eyeSpacing = r * 0.38f
        val eyeR = r * 0.28f
        val blinkFrac = when {
            petMood == PetMood.SLEEPING -> 1f
            !isLocked -> blinkCycle.coerceIn(0f, 1f)
            else -> 0f
        }

        for (side in listOf(-1f, 1f)) {
            val ex = cx + side * eyeSpacing + lookX * 0.6f
            // Cosmic outer socket rim
            drawCircle(color = LockedInColors.EmeraldDim, radius = eyeR * 1.12f, center = Offset(ex, eyeY))
            if (blinkFrac >= 0.82f) {
                drawArc(
                    color = LockedInColors.MidnightGoldAccent2,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(ex - eyeR * 0.78f, eyeY - eyeR * 0.35f),
                    size = Size(eyeR * 1.56f, eyeR * 0.72f),
                    style = Stroke(width = (r * 0.08f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
                )
            } else {
                // Large glowing golden iris
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(LockedInColors.Yellow200, LockedInColors.MidnightGoldAccent2, LockedInColors.Amber600),
                        center = Offset(ex - eyeR * 0.2f, eyeY - eyeR * 0.2f),
                        radius = eyeR
                    ),
                    radius = eyeR,
                    center = Offset(ex, eyeY)
                )
                // Deep pupil
                drawCircle(
                    color = LockedInColors.Slate9002,
                    radius = eyeR * 0.48f,
                    center = Offset(ex + lookX * 0.4f, eyeY + lookY * 0.4f)
                )
                // Crisp catchlights
                drawCircle(
                    color = Color.White,
                    radius = eyeR * 0.20f,
                    center = Offset(ex - eyeR * 0.22f, eyeY - eyeR * 0.24f)
                )
                if (blinkFrac > 0.05f) {
                    drawArc(
                        color = LockedInColors.Teal600,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(ex - eyeR, eyeY - eyeR),
                        size = Size(eyeR * 2f, eyeR * 2f * blinkFrac)
                    )
                }
            }
        }

        // 5. Faceted 3D Golden-Amber Beak Diamond
        val leftBeak = Path().apply {
            moveTo(cx, cy + r * 0.08f)
            lineTo(cx - r * 0.16f, cy + r * 0.26f)
            lineTo(cx, cy + r * 0.50f)
            close()
        }
        val rightBeak = Path().apply {
            moveTo(cx, cy + r * 0.08f)
            lineTo(cx + r * 0.16f, cy + r * 0.26f)
            lineTo(cx, cy + r * 0.50f)
            close()
        }
        drawPath(leftBeak, LockedInColors.Yellow300)
        drawPath(rightBeak, LockedInColors.Amber600)
    }
}

private fun DrawScope.drawMechaCube3D(
    cx: Float,
    cy: Float,
    r: Float,
    flickerPhase: Float,
    breathPhase: Float,
    blinkCycle: Float,
    glowPulse: Float,
    petMood: PetMood,
    isLocked: Boolean
) {
    val hoverY = sin(breathPhase) * r * 0.10f
    val ringHover = sin(flickerPhase) * r * 0.07f
    val mcy = cy + hoverY

    // 1. Floating Antenna Ring & Mast above cube
    val ringCenterY = mcy - r * 1.18f + ringHover
    drawLine(
        color = LockedInColors.TextSecondary2,
        start = Offset(cx, mcy - r * 0.78f),
        end = Offset(cx, ringCenterY),
        strokeWidth = (r * 0.08f).coerceAtLeast(1.6f),
        cap = StrokeCap.Round
    )
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(LockedInColors.Cyan200, LockedInColors.Cyan400, LockedInColors.Sky600),
            start = Offset(cx - r * 0.52f, ringCenterY),
            end = Offset(cx + r * 0.52f, ringCenterY)
        ),
        topLeft = Offset(cx - r * 0.54f, ringCenterY - r * 0.16f),
        size = Size(r * 1.08f, r * 0.32f),
        style = Stroke(width = (r * 0.085f).coerceAtLeast(1.8f))
    )
    drawCircle(
        color = LockedInColors.Cyan400.copy(alpha = if (isLocked) 0.4f else 0.95f),
        radius = (r * 0.12f).coerceAtLeast(2.2f),
        center = Offset(cx, ringCenterY)
    )

    // 2. Beveled 3D Metallic Cube Chassis (Isometric 3/4 view with chamfered bevel edges)
    val cTop = Offset(cx - r * 0.04f, mcy - r * 0.96f)
    val cTopRight = Offset(cx + r * 0.92f, mcy - r * 0.54f)
    val cTopLeft = Offset(cx - r * 0.94f, mcy - r * 0.44f)
    val cCenter = Offset(cx + r * 0.08f, mcy - r * 0.04f)
    val cBotCenter = Offset(cx + r * 0.08f, mcy + r * 0.98f)
    val cBotLeft = Offset(cx - r * 0.90f, mcy + r * 0.52f)
    val cBotRight = Offset(cx + r * 0.90f, mcy + r * 0.44f)

    // Top brushed titanium face
    val topFace = Path().apply {
        moveTo(cTop.x, cTop.y)
        lineTo(cTopRight.x, cTopRight.y)
        lineTo(cCenter.x, cCenter.y)
        lineTo(cTopLeft.x, cTopLeft.y)
        close()
    }
    drawPath(
        path = topFace,
        brush = Brush.linearGradient(
            colors = listOf(LockedInColors.TextPrimary, LockedInColors.Slate300, LockedInColors.TextSecondary2),
            start = cTopLeft,
            end = cTopRight
        )
    )

    // Front-left primary steel visor face
    val leftFace = Path().apply {
        moveTo(cTopLeft.x, cTopLeft.y)
        lineTo(cCenter.x, cCenter.y)
        lineTo(cBotCenter.x, cBotCenter.y)
        lineTo(cBotLeft.x, cBotLeft.y)
        close()
    }
    drawPath(
        path = leftFace,
        brush = Brush.linearGradient(
            colors = listOf(LockedInColors.TextMuted, LockedInColors.Slate700, LockedInColors.Slate8002),
            start = cTopLeft,
            end = cBotCenter
        )
    )

    // Right shadowed alloy flank + cooling vents
    val rightFace = Path().apply {
        moveTo(cCenter.x, cCenter.y)
        lineTo(cTopRight.x, cTopRight.y)
        lineTo(cBotRight.x, cBotRight.y)
        lineTo(cBotCenter.x, cBotCenter.y)
        close()
    }
    drawPath(
        path = rightFace,
        brush = Brush.linearGradient(
            colors = listOf(LockedInColors.Slate8002, LockedInColors.Slate9002),
            start = cCenter,
            end = cBotRight
        )
    )

    // Crisp beveled edge highlights
    val bevelW = (r * 0.065f).coerceAtLeast(1.4f)
    drawLine(LockedInColors.TextPrimary.copy(alpha = 0.85f), cTopLeft, cCenter, strokeWidth = bevelW, cap = StrokeCap.Round)
    drawLine(LockedInColors.Slate200.copy(alpha = 0.70f), cCenter, cBotCenter, strokeWidth = bevelW, cap = StrokeCap.Round)
    drawLine(LockedInColors.Sky400.copy(alpha = 0.50f), cCenter, cTopRight, strokeWidth = bevelW * 0.8f, cap = StrokeCap.Round)

    // Side cooling vent slits on shadowed face
    for (v in 0..2) {
        val vy = 0.30f + v * 0.18f
        val sx = cCenter.x + (cTopRight.x - cCenter.x) * 0.25f
        val sy = cCenter.y + (cBotCenter.y - cCenter.y) * vy
        val ex = cCenter.x + (cTopRight.x - cCenter.x) * 0.78f
        val ey = cTopRight.y + (cBotRight.y - cTopRight.y) * vy - r * 0.05f
        drawLine(LockedInColors.Sky400.copy(alpha = 0.45f), Offset(sx, sy), Offset(ex, ey), strokeWidth = (r * 0.05f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
    }

    // 3. Recessed OLED Bezel + Glowing Cyan Visor Eye on front-left face
    val faceMidX = (cTopLeft.x + cCenter.x + cBotCenter.x + cBotLeft.x) * 0.25f
    val faceMidY = (cTopLeft.y + cCenter.y + cBotCenter.y + cBotLeft.y) * 0.25f
    val bezel = Path().apply {
        moveTo(faceMidX - r * 0.36f, faceMidY - r * 0.30f)
        lineTo(faceMidX + r * 0.34f, faceMidY - r * 0.08f)
        lineTo(faceMidX + r * 0.34f, faceMidY + r * 0.34f)
        lineTo(faceMidX - r * 0.36f, faceMidY + r * 0.12f)
        close()
    }
    drawPath(bezel, LockedInColors.TranslucentBlue90013)
    drawPath(bezel, LockedInColors.Cyan400.copy(alpha = 0.45f), style = Stroke(width = 1.3f, join = StrokeJoin.Round))

    // Glowing cyan visor eye
    val visorBloomAlpha = if (isLocked) 0.25f else (0.55f * glowPulse).coerceIn(0.25f, 0.85f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(LockedInColors.Cyan400.copy(alpha = visorBloomAlpha), Color.Transparent),
            center = Offset(faceMidX, faceMidY + r * 0.02f),
            radius = r * 0.42f
        ),
        radius = r * 0.42f,
        center = Offset(faceMidX, faceMidY + r * 0.02f)
    )
    val isBlinking = petMood == PetMood.SLEEPING || (!isLocked && blinkCycle > 0.55f)
    if (isBlinking) {
        drawLine(
            color = LockedInColors.Cyan300,
            start = Offset(faceMidX - r * 0.20f, faceMidY - r * 0.04f),
            end = Offset(faceMidX + r * 0.20f, faceMidY + r * 0.08f),
            strokeWidth = (r * 0.08f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round
        )
    } else if ((petMood == PetMood.CELEBRATING || petMood == PetMood.EXCITED || petMood == PetMood.PROUD)) {
        drawArc(
            color = LockedInColors.Cyan200,
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(faceMidX - r * 0.20f, faceMidY - r * 0.06f),
            size = Size(r * 0.40f, r * 0.22f),
            style = Stroke(width = (r * 0.09f).coerceAtLeast(2.0f), cap = StrokeCap.Round)
        )
    } else {
        drawLine(
            color = LockedInColors.TranslucentCyan600,
            start = Offset(faceMidX - r * 0.19f, faceMidY - r * 0.05f),
            end = Offset(faceMidX + r * 0.19f, faceMidY + r * 0.07f),
            strokeWidth = (r * 0.17f).coerceAtLeast(3.2f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = LockedInColors.Cyan50,
            start = Offset(faceMidX - r * 0.14f, faceMidY - r * 0.04f),
            end = Offset(faceMidX + r * 0.12f, faceMidY + r * 0.04f),
            strokeWidth = (r * 0.075f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSproutDragon3D(
    cx: Float,
    cy: Float,
    r: Float,
    flickerPhase: Float,
    breathPhase: Float,
    blinkCycle: Float,
    lookX: Float,
    lookY: Float,
    petMood: PetMood,
    isLocked: Boolean
) {
    val tailSway = if (isLocked) 0f else sin(breathPhase) * r * 0.11f
    val wingFlutter = if (isLocked) 0f else cos(flickerPhase) * r * 0.045f

    // Floating emerald pollen motes
    val pollenSpecs = listOf(
        Triple(-r * 1.24f, -r * 0.72f, r * 0.085f),
        Triple(r * 1.30f, -r * 0.88f, r * 0.075f),
        Triple(r * 1.10f, r * 0.68f, r * 0.065f),
        Triple(-r * 1.12f, r * 0.54f, r * 0.07f)
    )
    pollenSpecs.forEachIndexed { idx, (px, py, pr) ->
        val driftY = if (isLocked || petMood == PetMood.SLEEPING) 0f else sin(flickerPhase + idx * 1.4f) * r * 0.14f
        val driftX = if (isLocked || petMood == PetMood.SLEEPING) 0f else cos(breathPhase + idx * 1.1f) * r * 0.08f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(LockedInColors.Lime100, LockedInColors.Green400, Color.Transparent),
                center = Offset(cx + px + driftX, cy + py + driftY),
                radius = pr * 2.1f
            ),
            radius = pr * 2.1f,
            center = Offset(cx + px + driftX, cy + py + driftY)
        )
    }

    // 1. Leaf-Crest Tail curving out to right
    val tailStem = Path().apply {
        moveTo(cx + r * 0.56f, cy + r * 0.56f)
        quadraticTo(cx + r * 1.22f, cy + r * 0.74f + tailSway * 0.5f, cx + r * 1.38f, cy + r * 0.24f + tailSway)
        quadraticTo(cx + r * 1.10f, cy + r * 0.44f + tailSway * 0.5f, cx + r * 0.58f, cy + r * 0.36f)
        close()
    }
    drawPath(tailStem, LockedInColors.Emerald600)
    val leafCrest = Path().apply {
        moveTo(cx + r * 1.32f, cy + r * 0.28f + tailSway)
        quadraticTo(cx + r * 1.24f, cy - r * 0.22f + tailSway, cx + r * 1.68f, cy - r * 0.24f + tailSway)
        quadraticTo(cx + r * 1.66f, cy + r * 0.24f + tailSway, cx + r * 1.32f, cy + r * 0.28f + tailSway)
        close()
    }
    drawPath(
        path = leafCrest,
        brush = Brush.linearGradient(
            colors = listOf(LockedInColors.Lime300, LockedInColors.TranslucentGreen600, LockedInColors.TranslucentTeal800),
            start = Offset(cx + r * 1.65f, cy - r * 0.2f + tailSway),
            end = Offset(cx + r * 1.32f, cy + r * 0.28f + tailSway)
        )
    )
    drawLine(
        color = LockedInColors.Lime100.copy(alpha = 0.85f),
        start = Offset(cx + r * 1.34f, cy + r * 0.24f + tailSway),
        end = Offset(cx + r * 1.58f, cy - r * 0.14f + tailSway),
        strokeWidth = (r * 0.045f).coerceAtLeast(1.0f),
        cap = StrokeCap.Round
    )

    // 2. Folded Mini-Wings on left & right shoulders
    for (side in listOf(-1f, 1f)) {
        val wing = Path().apply {
            moveTo(cx + side * r * 0.68f, cy - r * 0.08f)
            cubicTo(
                cx + side * r * 1.30f, cy - r * 0.50f + wingFlutter,
                cx + side * r * 1.26f, cy + r * 0.22f + wingFlutter,
                cx + side * r * 0.78f, cy + r * 0.44f
            )
            quadraticTo(cx + side * r * 0.84f, cy + r * 0.18f, cx + side * r * 0.68f, cy - r * 0.08f)
            close()
        }
        drawPath(
            path = wing,
            brush = Brush.linearGradient(
                colors = listOf(LockedInColors.Green300, LockedInColors.Emerald600, LockedInColors.EmeraldDim),
                start = Offset(cx + side * r * 1.2f, cy - r * 0.45f),
                end = Offset(cx + side * r * 0.75f, cy + r * 0.4f)
            )
        )
    }

    // 3. Curved Horns + Top Twin-Leaf Crown Sprout
    for (side in listOf(-1f, 1f)) {
        val horn = Path().apply {
            moveTo(cx + side * r * 0.24f, cy - r * 0.70f)
            quadraticTo(cx + side * r * 0.56f, cy - r * 1.34f, cx + side * r * 0.88f, cy - r * 1.26f)
            quadraticTo(cx + side * r * 0.60f, cy - r * 0.92f, cx + side * r * 0.50f, cy - r * 0.58f)
            close()
        }
        drawPath(
            path = horn,
            brush = Brush.linearGradient(
                colors = listOf(LockedInColors.Amber100, LockedInColors.AmberStreak, LockedInColors.Amber800),
                start = Offset(cx + side * r * 0.8f, cy - r * 1.26f),
                end = Offset(cx + side * r * 0.4f, cy - r * 0.6f)
            )
        )
    }
    // Tiny sprout stem & twin leaves between horns
    drawLine(
        color = LockedInColors.TranslucentGreen700,
        start = Offset(cx, cy - r * 0.78f),
        end = Offset(cx, cy - r * 1.10f),
        strokeWidth = (r * 0.075f).coerceAtLeast(1.4f),
        cap = StrokeCap.Round
    )
    for (side in listOf(-1f, 1f)) {
        val leaf = Path().apply {
            moveTo(cx, cy - r * 1.06f)
            quadraticTo(cx + side * r * 0.26f, cy - r * 1.34f, cx + side * r * 0.36f, cy - r * 1.08f)
            quadraticTo(cx + side * r * 0.16f, cy - r * 0.96f, cx, cy - r * 1.06f)
            close()
        }
        drawPath(leaf, LockedInColors.TranslucentGreen6002)
    }

    // 4. Sculpted 3D Dragon Head & Cream-Lime Belly Scale Patch
    val dragonHead = Path().apply {
        moveTo(cx, cy - r * 0.84f)
        cubicTo(cx + r * 0.76f, cy - r * 0.84f, cx + r * 0.94f, cy - r * 0.12f, cx + r * 0.92f, cy + r * 0.38f)
        cubicTo(cx + r * 0.82f, cy + r * 0.90f, cx + r * 0.32f, cy + r * 0.98f, cx, cy + r * 0.98f)
        cubicTo(cx - r * 0.32f, cy + r * 0.98f, cx - r * 0.82f, cy + r * 0.90f, cx - r * 0.92f, cy + r * 0.38f)
        cubicTo(cx - r * 0.94f, cy - r * 0.12f, cx - r * 0.76f, cy - r * 0.84f, cx, cy - r * 0.84f)
        close()
    }
    drawPath(
        path = dragonHead,
        brush = Brush.radialGradient(
            colors = listOf(LockedInColors.Lime300, LockedInColors.EmeraldFocus, LockedInColors.EmeraldDim),
            center = Offset(cx - r * 0.34f, cy - r * 0.36f),
            radius = r * 1.85f
        )
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(LockedInColors.Lime100, LockedInColors.Lime400.copy(alpha = 0.85f)),
            center = Offset(cx, cy + r * 0.56f),
            radius = r * 0.65f
        ),
        topLeft = Offset(cx - r * 0.58f, cy + r * 0.24f),
        size = Size(r * 1.16f, r * 0.68f)
    )

    // 5. Golden-amber dragon eyes & nostrils
    drawStandardSparkleEyes(
        cx = cx + lookX,
        eyeY = cy - r * 0.04f + lookY,
        eyeSpacing = r * 0.38f,
        eyeRadius = r * 0.15f,
        eyeColor = LockedInColors.EmeraldDim,
        irisColor = LockedInColors.MidnightGoldAccent2,
        isBlinking = petMood == PetMood.SLEEPING || blinkCycle > 0.94f,
        isHappyArc = (petMood == PetMood.CELEBRATING || petMood == PetMood.EXCITED || petMood == PetMood.PROUD)
    )
    drawCircle(LockedInColors.EmeraldDim, radius = (r * 0.04f).coerceAtLeast(1f), center = Offset(cx - r * 0.10f, cy + r * 0.34f))
    drawCircle(LockedInColors.EmeraldDim, radius = (r * 0.04f).coerceAtLeast(1f), center = Offset(cx + r * 0.10f, cy + r * 0.34f))
}

private fun DrawScope.drawCyberCat3D(
    cx: Float,
    cy: Float,
    r: Float,
    flickerPhase: Float,
    breathPhase: Float,
    blinkCycle: Float,
    sweepX: Float,
    lookX: Float,
    lookY: Float,
    petMood: PetMood,
    isLocked: Boolean
) {
    val tailWave = if (isLocked) 0f else sin(flickerPhase) * r * 0.12f

    // Sleek neon-tipped cyber tail
    val tail = Path().apply {
        moveTo(cx + r * 0.52f, cy + r * 0.62f)
        cubicTo(cx + r * 1.38f + sweepX * 0.5f, cy + r * 0.64f, cx + r * 1.46f + sweepX, cy - r * 0.12f + tailWave, cx + r * 1.14f + sweepX, cy - r * 0.56f + tailWave)
    }
    drawPath(tail, color = LockedInColors.TranslucentViolet700, style = Stroke(width = (r * 0.18f).coerceAtLeast(3f), cap = StrokeCap.Round))
    drawCircle(color = LockedInColors.Cyan400, radius = (r * 0.11f).coerceAtLeast(2f), center = Offset(cx + r * 1.14f + sweepX, cy - r * 0.56f + tailWave))

    // Holographic pointed cyber cat ears
    for (side in listOf(-1f, 1f)) {
        val ear = Path().apply {
            moveTo(cx + side * r * 0.28f, cy - r * 0.58f)
            lineTo(cx + side * r * 0.68f, cy - r * 1.40f)
            lineTo(cx + side * r * 0.94f, cy - r * 0.40f)
            close()
        }
        drawPath(
            path = ear,
            brush = Brush.linearGradient(
                colors = listOf(LockedInColors.Purple500, LockedInColors.TranslucentViolet800),
                start = Offset(cx + side * r * 0.6f, cy - r * 1.4f),
                end = Offset(cx + side * r * 0.6f, cy - r * 0.4f)
            )
        )
        val innerCircuit = Path().apply {
            moveTo(cx + side * r * 0.40f, cy - r * 0.58f)
            lineTo(cx + side * r * 0.65f, cy - r * 1.14f)
            lineTo(cx + side * r * 0.80f, cy - r * 0.48f)
            close()
        }
        drawPath(innerCircuit, LockedInColors.Cyan400.copy(alpha = 0.78f))
    }

    // Obsidian-violet 3D feline head
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(LockedInColors.Violet300, LockedInColors.TranslucentViolet500, LockedInColors.Indigo950),
            center = Offset(cx - r * 0.34f, cy - r * 0.38f),
            radius = r * 1.85f
        ),
        topLeft = Offset(cx - r * 0.98f, cy - r * 0.82f),
        size = Size(r * 1.96f, r * 1.72f)
    )

    // Neon whisker filaments
    for (side in listOf(-1f, 1f)) {
        val wy = cy + r * 0.24f
        drawLine(LockedInColors.Cyan300, Offset(cx + side * r * 0.62f, wy), Offset(cx + side * r * 1.24f, wy - r * 0.14f), strokeWidth = (r * 0.055f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
        drawLine(LockedInColors.Cyan300, Offset(cx + side * r * 0.62f, wy + r * 0.12f), Offset(cx + side * r * 1.26f, wy + r * 0.14f), strokeWidth = (r * 0.055f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
    }

    // Glowing cyan cyber eyes
    drawStandardSparkleEyes(
        cx = cx + lookX,
        eyeY = cy - r * 0.02f + lookY,
        eyeSpacing = r * 0.36f,
        eyeRadius = r * 0.145f,
        eyeColor = LockedInColors.TranslucentBlue90016,
        irisColor = LockedInColors.Cyan400,
        isBlinking = petMood == PetMood.SLEEPING || blinkCycle > 0.94f,
        isHappyArc = (petMood == PetMood.CELEBRATING || petMood == PetMood.EXCITED || petMood == PetMood.PROUD)
    )
}

private fun DrawScope.drawStandardSparkleEyes(
    cx: Float,
    eyeY: Float,
    eyeSpacing: Float,
    eyeRadius: Float,
    eyeColor: Color,
    irisColor: Color?,
    isBlinking: Boolean,
    isHappyArc: Boolean
) {
    val lineColor = irisColor ?: eyeColor
    for (side in listOf(-1f, 1f)) {
        val ex = cx + side * eyeSpacing
        if (isBlinking) {
            drawLine(
                color = lineColor,
                start = Offset(ex - eyeRadius, eyeY),
                end = Offset(ex + eyeRadius, eyeY),
                strokeWidth = (eyeRadius * 0.45f).coerceAtLeast(1.6f),
                cap = StrokeCap.Round
            )
        } else if (isHappyArc) {
            drawArc(
                color = lineColor,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(ex - eyeRadius, eyeY - eyeRadius * 0.6f),
                size = Size(eyeRadius * 2f, eyeRadius * 1.4f),
                style = Stroke(width = (eyeRadius * 0.45f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
            )
        } else {
            if (irisColor != null) {
                drawCircle(color = irisColor, radius = eyeRadius * 1.06f, center = Offset(ex, eyeY))
                drawCircle(color = eyeColor, radius = eyeRadius * 0.62f, center = Offset(ex, eyeY))
            } else {
                drawCircle(color = eyeColor, radius = eyeRadius, center = Offset(ex, eyeY))
            }
            drawCircle(
                color = Color.White,
                radius = (eyeRadius * 0.34f).coerceAtLeast(1f),
                center = Offset(ex - eyeRadius * 0.30f, eyeY - eyeRadius * 0.32f)
            )
        }
    }
}
