package app.omkar.lockedin.nativeui.ui.ai.companion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.GeometricFocusOrb
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInColors
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Pillar 1 Compose Mascot: 3D-shaded articulated humanoid figurine rendered via
 * Canvas + GPU-deferred graphicsLayer transforms. Hops between zones, reacts
 * with Hinglish/English micro-cues, and docks into a tiny pill anytime without
 * blocking video controls.
 */
@Composable
fun RoamingCompanionMascot(
    visible: Boolean,
    docked: Boolean,
    mood: CompanionMood,
    zone: CompanionZone,
    customCue: String? = null,
    onDockToggle: (Boolean) -> Unit,
    onTapCueCycle: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (!visible) return

    val palette = LocalLockedInPalette.current
    val motionScale = rememberMotionDurationScale()
    var cueSeed by remember { mutableIntStateOf(0) }

    if (docked) {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(50))
                .background(palette.surface.copy(alpha = 0.94f))
                .border(1.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(50))
                .clickable { onDockToggle(false) }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            GeometricFocusOrb(
                size = 28.dp,
                active = mood != CompanionMood.IDLE,
                reducedMotion = motionScale == 0f
            )
            Text(
                text = "AI Guide",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        return
    }

    val phase: Float
    if (motionScale > 0f) {
        val infinite = rememberInfiniteTransition(label = "companion_hop")
        phase = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "companion_phase"
        ).value
    } else {
        phase = 0f
    }

    val targetOffsetX = when (zone) {
        CompanionZone.VIDEO_PAUSE -> -12f
        CompanionZone.WHITEBOARD_STEP, CompanionZone.ROADMAP_NEXT, CompanionZone.RECALL_GATE -> 10f
        CompanionZone.DOCK -> 0f
    }
    val hopShiftX by animateFloatAsState(
        targetValue = targetOffsetX,
        animationSpec = if (motionScale == 0f) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "companion_hop_x"
    )

    val cueText = customCue?.takeIf { it.isNotBlank() } ?: CompanionMascotLogic.pickCue(mood, cueSeed)
    val armPose = when (mood) {
        CompanionMood.CELEBRATING, CompanionMood.EXCITED -> "celebrate"
        CompanionMood.THINKING -> "think"
        CompanionMood.PROUD -> "wave"
        else -> zone.armPose
    }
    val angles = CompanionMascotLogic.armAngles(armPose, phase)
    val bobY = if (motionScale == 0f) 0f else sin(phase * 2f) * 4f
    val targetBounceAmp = when (mood) {
        CompanionMood.EXCITED -> 12f
        CompanionMood.CELEBRATING -> 10f
        CompanionMood.PROUD -> 4f
        else -> 6f
    }
    val hopBounce = if (motionScale == 0f) 0f else abs(sin(phase)) * targetBounceAmp
    val breathingScale = if (motionScale == 0f) 1f else 1f + sin(phase * 1.5f) * 0.032f
    val isBlinking = motionScale > 0f && mood != CompanionMood.CELEBRATING && mood != CompanionMood.EXCITED && sin(phase * 1.5f) > 0.96f
    val expressionAnimSpec = if (motionScale == 0f) snap<Color>() else tween(durationMillis = 200)
    val eyeColor by animateColorAsState(
        targetValue = when (mood) {
            CompanionMood.CELEBRATING, CompanionMood.EXCITED -> LockedInColors.Amber400
            CompanionMood.PROUD -> LockedInColors.Emerald400
            else -> LockedInColors.Sky400
        },
        animationSpec = expressionAnimSpec,
        label = "mascot_eye_color"
    )
    val emblemColor by animateColorAsState(
        targetValue = when (mood) {
            CompanionMood.CELEBRATING, CompanionMood.EXCITED -> LockedInColors.Amber400
            CompanionMood.PROUD -> LockedInColors.Emerald400
            CompanionMood.THINKING -> LockedInColors.Cyan300
            else -> LockedInColors.Emerald400
        },
        animationSpec = expressionAnimSpec,
        label = "mascot_emblem_color"
    )
    val targetHeadTilt = when (mood) {
        CompanionMood.THINKING -> -8f
        CompanionMood.PROUD -> -2f
        CompanionMood.EXCITED -> sin(phase * 2f) * 6f
        else -> sin(phase) * 4f
    }
    val animatedHeadTilt by animateFloatAsState(
        targetValue = targetHeadTilt,
        animationSpec = if (motionScale == 0f) snap() else tween(durationMillis = 200),
        label = "mascot_head_tilt"
    )
    val mascotAlpha by animateFloatAsState(
        targetValue = if (mood == CompanionMood.IDLE && zone == CompanionZone.DOCK) 0.72f else 1f,
        animationSpec = if (motionScale == 0f) snap() else tween(durationMillis = 360),
        label = "mascot_alpha"
    )
    val safeBottomDp = CompanionMascotLogic.safeBottomMarginDp(
        navBarHeightDp = 0f,
        senseiPillHeightDp = 0f,
        extraMarginDp = 16f
    ).dp

    Column(
        modifier = modifier.padding(bottom = safeBottomDp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Speech cue bubble + minimize button
        Row(
            modifier = Modifier
                .widthIn(max = 210.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LockedInColors.Slate9002.copy(alpha = 0.93f))
                .border(
                    1.dp,
                    if (mood == CompanionMood.CELEBRATING) LockedInColors.Emerald400 else LockedInColors.Sky400.copy(alpha = 0.6f),
                    RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = cueText,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Minimize guide",
                tint = LockedInColors.TextSecondary2,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { onDockToggle(true) }
            )
        }

        // Articulated 3D-shaded humanoid figurine on Canvas
        Canvas(
            modifier = Modifier
                .size(width = 72.dp, height = 82.dp)
                .graphicsLayer {
                    translationX = hopShiftX
                    translationY = -bobY - hopBounce
                    scaleX = breathingScale
                    scaleY = breathingScale
                    alpha = mascotAlpha
                }
                .clickable {
                    cueSeed++
                    onTapCueCycle()
                }
        ) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            // Ground shadow (scales softly with hop height)
            val shadowScale = (1f - (hopBounce / 26f)).coerceIn(0.68f, 1f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.42f * shadowScale), Color.Transparent),
                    center = Offset(cx, h * 0.93f),
                    radius = w * 0.30f * shadowScale
                ),
                topLeft = Offset(cx - w * 0.26f * shadowScale, h * 0.885f),
                size = Size(w * 0.52f * shadowScale, h * 0.09f)
            )

            // Legs
            val legW = w * 0.10f
            val legH = h * 0.18f
            drawRoundRect(
                color = LockedInColors.Blue500,
                topLeft = Offset(cx - w * 0.14f, h * 0.70f),
                size = Size(legW, legH),
                cornerRadius = CornerRadius(legW / 2f, legW / 2f)
            )
            drawRoundRect(
                color = LockedInColors.Blue500,
                topLeft = Offset(cx + w * 0.04f, h * 0.70f),
                size = Size(legW, legH),
                cornerRadius = CornerRadius(legW / 2f, legW / 2f)
            )

            // Left Articulated Arm
            rotate(degrees = angles.leftShoulderDeg * 0.35f, pivot = Offset(cx - w * 0.20f, h * 0.48f)) {
                drawRoundRect(
                    color = LockedInColors.Blue300,
                    topLeft = Offset(cx - w * 0.29f, h * 0.46f),
                    size = Size(w * 0.09f, h * 0.22f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawCircle(
                    color = Color.White,
                    radius = w * 0.045f,
                    center = Offset(cx - w * 0.245f, h * 0.69f)
                )
            }

            // 3D-shaded Torso
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(LockedInColors.Sky400, LockedInColors.Indigo600, LockedInColors.Indigo950),
                    start = Offset(cx - w * 0.18f, h * 0.42f),
                    end = Offset(cx + w * 0.20f, h * 0.73f)
                ),
                topLeft = Offset(cx - w * 0.19f, h * 0.43f),
                size = Size(w * 0.38f, h * 0.30f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
            )
            // Chest core emblem
            drawCircle(
                color = emblemColor,
                radius = w * 0.055f,
                center = Offset(cx, h * 0.58f)
            )

            // Right Articulated Arm (pointing/waving)
            rotate(degrees = angles.rightShoulderDeg * 0.35f, pivot = Offset(cx + w * 0.20f, h * 0.48f)) {
                drawRoundRect(
                    color = LockedInColors.Sky200,
                    topLeft = Offset(cx + w * 0.20f, h * 0.46f),
                    size = Size(w * 0.09f, h * 0.22f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawCircle(
                    color = Color.White,
                    radius = w * 0.045f,
                    center = Offset(cx + w * 0.245f, h * 0.69f)
                )
            }

            // Head + Antenna + Visor
            rotate(degrees = animatedHeadTilt, pivot = Offset(cx, h * 0.34f)) {
                drawLine(
                    color = LockedInColors.Blue300,
                    start = Offset(cx, h * 0.13f),
                    end = Offset(cx, h * 0.04f),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = LockedInColors.Emerald400, radius = w * 0.036f, center = Offset(cx, h * 0.04f))
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(LockedInColors.Sky100, LockedInColors.Blue400, LockedInColors.Blue700),
                        center = Offset(cx - w * 0.06f, h * 0.20f),
                        radius = w * 0.40f
                    ),
                    topLeft = Offset(cx - w * 0.24f, h * 0.12f),
                    size = Size(w * 0.48f, h * 0.32f),
                    cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
                )
                // Side ear pods for depth
                drawRoundRect(
                    color = LockedInColors.Blue700,
                    topLeft = Offset(cx - w * 0.29f, h * 0.22f),
                    size = Size(w * 0.07f, h * 0.13f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                )
                drawRoundRect(
                    color = LockedInColors.Blue700,
                    topLeft = Offset(cx + w * 0.22f, h * 0.22f),
                    size = Size(w * 0.07f, h * 0.13f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                )
                // Visor
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(LockedInColors.Slate9002, Color(0xFF0A1120))
                    ),
                    topLeft = Offset(cx - w * 0.18f, h * 0.19f),
                    size = Size(w * 0.36f, h * 0.18f),
                    cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
                )
                // Specular visor highlight arc
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(cx - w * 0.13f, h * 0.22f),
                    end = Offset(cx + w * 0.05f, h * 0.21f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
                // Eyes (with blink + 200ms mood glow)
                if (isBlinking) {
                    drawLine(eyeColor, Offset(cx - w * 0.11f, h * 0.26f), Offset(cx - w * 0.05f, h * 0.26f), strokeWidth = 2.6f, cap = StrokeCap.Round)
                    drawLine(eyeColor, Offset(cx + w * 0.05f, h * 0.26f), Offset(cx + w * 0.11f, h * 0.26f), strokeWidth = 2.6f, cap = StrokeCap.Round)
                } else {
                    drawCircle(color = eyeColor.copy(alpha = 0.28f), radius = w * 0.056f, center = Offset(cx - w * 0.08f, h * 0.26f))
                    drawCircle(color = eyeColor.copy(alpha = 0.28f), radius = w * 0.056f, center = Offset(cx + w * 0.08f, h * 0.26f))
                    drawCircle(color = eyeColor, radius = w * 0.032f, center = Offset(cx - w * 0.08f, h * 0.26f))
                    drawCircle(color = eyeColor, radius = w * 0.032f, center = Offset(cx + w * 0.08f, h * 0.26f))
                }
                // Smile / Thinking mouth
                val mouthPath = Path().apply {
                    moveTo(cx - w * 0.055f, h * 0.32f)
                    if (mood == CompanionMood.CELEBRATING || mood == CompanionMood.EXCITED || mood == CompanionMood.PROUD) {
                        quadraticTo(cx, h * 0.37f, cx + w * 0.055f, h * 0.32f)
                    } else {
                        quadraticTo(cx, h * 0.345f, cx + w * 0.055f, h * 0.32f)
                    }
                }
                drawPath(
                    path = mouthPath,
                    color = LockedInColors.Cyan300,
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                )
            }
        }
    }
}
