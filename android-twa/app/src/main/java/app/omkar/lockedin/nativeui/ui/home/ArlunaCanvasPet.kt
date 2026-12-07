package app.omkar.lockedin.nativeui.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.StudyPetId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class EmberParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var alpha: Float,
    var radius: Float
)

private const val MAX_VELOCITY = 2400f
private const val GRAVITY_PX_S2 = 1650f
private const val RESTITUTION = 0.62f
private const val AIR_DRAG = 0.992f

@Composable
fun StudyPetPreview(
    petId: StudyPetId,
    petMood: PetMood,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "study_pet_preview")
    val flicker by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "preview_flicker"
    )
    val glow by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "preview_glow"
    )
    Canvas(modifier = modifier) {
        drawArlunaFireball(
            flickerPhase = flicker,
            glowPulse = glow,
            isFocusing = petMood == PetMood.STUDYING,
            petId = petId,
            petMood = petMood,
            velX = 0f,
            velY = 0f
        )
    }
}

@Composable
fun ArlunaCanvasPet(
    isFocusing: Boolean,
    petId: StudyPetId = StudyPetId.EMBER_FOX,
    petMood: PetMood = PetMood.IDLE,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val petSizeDp = 76.dp
    val petSizePx = with(density) { petSizeDp.toPx() }

    val infiniteTransition = rememberInfiniteTransition(label = "arluna_flame")
    val flickerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "flicker"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        var isCollapsed by rememberSaveable { mutableStateOf(false) }
        val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(petSizePx)
        val maxHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(petSizePx)
        // Keep the bubble clear of the bottom navigation and nearby interactive controls.
        val floorMarginPx = with(density) { 104.dp.toPx() }
        val maxX = (maxWidthPx - petSizePx).coerceAtLeast(0f)
        val maxY = (maxHeightPx - petSizePx - floorMarginPx).coerceAtLeast(0f)

        if (isCollapsed) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 112.dp)
                    .clip(RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp))
                    .background(Color(0xE6151926))
                    .border(
                        1.dp,
                        Color(0xFFFF8A00).copy(alpha = 0.55f),
                        RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp)
                    )
                    .clickable { isCollapsed = false }
                    .padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isFocusing) Color(0xFF10B981) else Color(0xFFFF8A00))
                )
                Text(
                    text = "‹ ${petId.displayName.substringBefore(' ')}",
                    color = Color(0xFFF8FAFC),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            return@BoxWithConstraints
        }

        var posX by remember { mutableFloatStateOf((maxX - with(density) { 16.dp.toPx() }).coerceAtLeast(0f)) }
        var posY by remember { mutableFloatStateOf(maxY) }
        var velX by remember { mutableFloatStateOf(0f) }
        var velY by remember { mutableFloatStateOf(0f) }
        var isDragging by remember { mutableStateOf(false) }
        var lastMoveNanos by remember { mutableStateOf(0L) }

        val embers = remember { mutableStateListOf<EmberParticle>() }

        // Keep mascot inside bounds on orientation/size changes
        LaunchedEffect(maxX, maxY) {
            if (!posX.isFinite()) posX = 0f else posX = posX.coerceIn(0f, maxX)
            if (!posY.isFinite()) posY = maxY else posY = posY.coerceIn(0f, maxY)
        }

        // 120Hz physics + ember trail loop
        LaunchedEffect(Unit) {
            var prevNanos = withFrameNanos { it }
            var emberAccumulator = 0f
            while (true) {
                val nowNanos = withFrameNanos { it }
                val dt = ((nowNanos - prevNanos) / 1_000_000_000f).coerceIn(0.0005f, 0.033f)
                prevNanos = nowNanos

                if (!isDragging) {
                    val nextVy = ((velY + GRAVITY_PX_S2 * dt) * AIR_DRAG)
                        .coerceIn(-MAX_VELOCITY, MAX_VELOCITY)
                    val nextVx = (velX * AIR_DRAG)
                        .coerceIn(-MAX_VELOCITY, MAX_VELOCITY)

                    var nextX = posX + nextVx * dt
                    var nextY = posY + nextVy * dt
                    var finalVx = nextVx
                    var finalVy = nextVy

                    if (nextX <= 0f) {
                        nextX = 0f
                        finalVx = abs(nextVx) * RESTITUTION
                    } else if (nextX >= maxX) {
                        nextX = maxX
                        finalVx = -abs(nextVx) * RESTITUTION
                    }

                    if (nextY <= 0f) {
                        nextY = 0f
                        finalVy = abs(nextVy) * RESTITUTION
                    } else if (nextY >= maxY) {
                        nextY = maxY
                        finalVy = if (abs(nextVy) > 90f) -abs(nextVy) * RESTITUTION else 0f
                        finalVx *= 0.90f
                        if (abs(finalVx) < 8f) finalVx = 0f
                    }

                    if (nextX.isFinite() && nextY.isFinite() &&
                        finalVx.isFinite() && finalVy.isFinite()
                    ) {
                        posX = nextX.coerceIn(0f, maxX)
                        posY = nextY.coerceIn(0f, maxY)
                        velX = finalVx.coerceIn(-MAX_VELOCITY, MAX_VELOCITY)
                        velY = finalVy.coerceIn(-MAX_VELOCITY, MAX_VELOCITY)
                    } else {
                        velX = 0f
                        velY = 0f
                    }
                }

                // Spawn glowing ember trail particles
                emberAccumulator += dt
                val spawnInterval = if (isDragging || abs(velX) > 120f || abs(velY) > 120f) 0.03f else 0.11f
                if (emberAccumulator >= spawnInterval && embers.size < 22) {
                    emberAccumulator = 0f
                    embers.add(
                        EmberParticle(
                            x = posX + petSizePx * 0.5f + (Random.nextFloat() - 0.5f) * 16f,
                            y = posY + petSizePx * 0.48f + (Random.nextFloat() - 0.5f) * 10f,
                            vx = (-velX * 0.08f + (Random.nextFloat() - 0.5f) * 45f).coerceIn(-200f, 200f),
                            vy = (-60f - Random.nextFloat() * 70f).coerceIn(-200f, 50f),
                            alpha = 0.85f,
                            radius = 2.2f + Random.nextFloat() * 2.8f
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
            }
        }

        // Ember trail layer
        Canvas(modifier = Modifier.fillMaxSize()) {
            embers.forEach { p ->
                if (p.x.isFinite() && p.y.isFinite() && p.alpha > 0f) {
                    drawCircle(
                        color = Color(0xFFFF8A00).copy(alpha = p.alpha.coerceIn(0f, 1f)),
                        radius = p.radius.coerceAtLeast(0.5f),
                        center = Offset(p.x, p.y)
                    )
                }
            }
        }

        // Swept-flame fireball mascot
        val safeOffsetX = if (posX.isFinite()) posX.roundToInt() else 0
        val safeOffsetY = if (posY.isFinite()) posY.roundToInt() else 0

        Canvas(
            modifier = Modifier
                .offset { IntOffset(safeOffsetX, safeOffsetY) }
                .size(petSizeDp)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { isCollapsed = true })
                }
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            velX = 0f
                            velY = 0f
                            lastMoveNanos = System.nanoTime()
                        },
                        onDragEnd = {
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                            velX = 0f
                            velY = 0f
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
            drawArlunaFireball(
                flickerPhase = flickerPhase,
                glowPulse = glowPulse,
                isFocusing = isFocusing || petMood == PetMood.STUDYING,
                petId = petId,
                petMood = petMood,
                velX = velX,
                velY = velY
            )
        }
    }
}

private fun DrawScope.drawArlunaFireball(
    flickerPhase: Float,
    glowPulse: Float,
    isFocusing: Boolean,
    petId: StudyPetId,
    petMood: PetMood,
    velX: Float,
    velY: Float
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.56f
    val baseRadius = w * 0.28f

    val sweepX = (-velX / MAX_VELOCITY * 9f).coerceIn(-10f, 10f)
    val flicker1 = sin(flickerPhase) * 3.5f
    val flicker2 = cos(flickerPhase * 1.4f) * 3.0f

    val (glowPrimary, glowSecondary) = when (petId) {
        StudyPetId.EMBER_FOX -> Color(0xFFFF7A00) to Color(0xFFFF3D00)
        StudyPetId.ASTRO_AXOLOTL -> Color(0xFFF472B6) to Color(0xFF818CF8)
        StudyPetId.ZEN_OWL -> Color(0xFF34D399) to Color(0xFF0EA5E9)
        StudyPetId.CYBER_CAT -> Color(0xFF22D3EE) to Color(0xFFA855F7)
    }
    val glowAlpha = when {
        petMood == PetMood.CELEBRATING -> 0.52f
        isFocusing -> 0.42f
        petMood == PetMood.SLEEPING -> 0.18f
        else -> 0.28f
    }

    // Outer ambient glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                glowPrimary.copy(alpha = glowAlpha),
                glowSecondary.copy(alpha = 0.14f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = baseRadius * 2.0f * glowPulse
        ),
        radius = baseRadius * 2.0f * glowPulse,
        center = Offset(cx, cy)
    )

    // Swept-back outer crimson-orange flame silhouette
    val outerFlame = Path().apply {
        moveTo(cx, cy + baseRadius * 0.95f)
        cubicTo(
            cx - baseRadius * 1.25f, cy + baseRadius * 0.65f,
            cx - baseRadius * 1.15f + sweepX, cy - baseRadius * 0.55f,
            cx - baseRadius * 0.42f + sweepX + flicker2, cy - baseRadius * 1.35f
        )
        quadraticTo(
            cx - baseRadius * 0.12f + sweepX, cy - baseRadius * 0.95f,
            cx + sweepX * 1.1f + flicker1, cy - baseRadius * 1.65f
        )
        quadraticTo(
            cx + baseRadius * 0.28f + sweepX, cy - baseRadius * 1.0f,
            cx + baseRadius * 0.55f + sweepX - flicker2, cy - baseRadius * 1.28f
        )
        cubicTo(
            cx + baseRadius * 1.22f + sweepX, cy - baseRadius * 0.45f,
            cx + baseRadius * 1.20f, cy + baseRadius * 0.65f,
            cx, cy + baseRadius * 0.95f
        )
        close()
    }
    drawPath(
        path = outerFlame,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFB800), Color(0xFFFF5E00), Color(0xFFD9261C))
        )
    )

    // Inner bright amber-gold core
    val innerCore = Path().apply {
        moveTo(cx, cy + baseRadius * 0.72f)
        cubicTo(
            cx - baseRadius * 0.78f, cy + baseRadius * 0.45f,
            cx - baseRadius * 0.68f + sweepX * 0.5f, cy - baseRadius * 0.42f,
            cx + sweepX * 0.6f + flicker1 * 0.5f, cy - baseRadius * 1.02f
        )
        cubicTo(
            cx + baseRadius * 0.72f + sweepX * 0.5f, cy - baseRadius * 0.42f,
            cx + baseRadius * 0.78f, cy + baseRadius * 0.45f,
            cx, cy + baseRadius * 0.72f
        )
        close()
    }
    drawPath(
        path = innerCore,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFF3B0), Color(0xFFFFB703), Color(0xFFFB8500))
        )
    )

    // Give each study companion a recognizable outline in addition to its palette.
    when (petId) {
        StudyPetId.ASTRO_AXOLOTL -> {
            val gillColor = Color(0xFFFFB4D6)
            for (side in listOf(-1f, 1f)) {
                val gillX = cx + side * baseRadius * 0.78f + sweepX * 0.35f
                for (branch in -1..1) {
                    val gillY = cy - baseRadius * 0.05f + branch * baseRadius * 0.22f
                    drawLine(
                        color = gillColor,
                        start = Offset(gillX, gillY),
                        end = Offset(gillX + side * baseRadius * 0.38f, gillY - baseRadius * 0.13f),
                        strokeWidth = baseRadius * 0.12f
                    )
                }
            }
        }
        StudyPetId.ZEN_OWL -> {
            val tuftColor = Color(0xFF6EE7B7)
            for (side in listOf(-1f, 1f)) {
                val tuft = Path().apply {
                    moveTo(cx + side * baseRadius * 0.42f, cy - baseRadius * 0.76f)
                    quadraticTo(
                        cx + side * baseRadius * 0.90f, cy - baseRadius * 1.70f,
                        cx + side * baseRadius * 0.98f, cy - baseRadius * 0.46f
                    )
                    quadraticTo(
                        cx + side * baseRadius * 0.68f, cy - baseRadius * 0.65f,
                        cx + side * baseRadius * 0.42f, cy - baseRadius * 0.76f
                    )
                    close()
                }
                drawPath(tuft, tuftColor)
            }
            val beak = Path().apply {
                moveTo(cx - baseRadius * 0.18f, cy + baseRadius * 0.26f)
                lineTo(cx, cy + baseRadius * 0.62f)
                lineTo(cx + baseRadius * 0.18f, cy + baseRadius * 0.26f)
                close()
            }
            drawPath(beak, Color(0xFFFBBF24))
        }
        StudyPetId.CYBER_CAT -> {
            val earColor = Color(0xFF67E8F9)
            for (side in listOf(-1f, 1f)) {
                val ear = Path().apply {
                    moveTo(cx + side * baseRadius * 0.32f, cy - baseRadius * 0.62f)
                    lineTo(cx + side * baseRadius * 0.52f, cy - baseRadius * 1.48f)
                    lineTo(cx + side * baseRadius * 1.02f, cy - baseRadius * 0.52f)
                    close()
                }
                drawPath(ear, earColor)
                val whiskerY = cy + baseRadius * 0.38f
                drawLine(earColor, Offset(cx + side * baseRadius * 0.68f, whiskerY), Offset(cx + side * baseRadius * 1.28f, whiskerY - baseRadius * 0.18f), baseRadius * 0.055f)
                drawLine(earColor, Offset(cx + side * baseRadius * 0.68f, whiskerY + baseRadius * 0.10f), Offset(cx + side * baseRadius * 1.30f, whiskerY + baseRadius * 0.12f), baseRadius * 0.055f)
            }
        }
        StudyPetId.EMBER_FOX -> Unit
    }

    // Expressive eyes
    val eyeOffsetX = baseRadius * 0.30f + (velX / MAX_VELOCITY * 2.5f).coerceIn(-3f, 3f)
    val eyeY = cy + baseRadius * 0.04f + (velY / MAX_VELOCITY * 1.5f).coerceIn(-2f, 2f)
    val eyeColor = Color(0xFF1A0D05)
    drawCircle(color = eyeColor, radius = baseRadius * 0.14f, center = Offset(cx - eyeOffsetX, eyeY))
    drawCircle(color = eyeColor, radius = baseRadius * 0.14f, center = Offset(cx + eyeOffsetX, eyeY))
    // Eye sparkle
    drawCircle(color = Color.White, radius = baseRadius * 0.05f, center = Offset(cx - eyeOffsetX - 1.5f, eyeY - 1.5f))
    drawCircle(color = Color.White, radius = baseRadius * 0.05f, center = Offset(cx + eyeOffsetX - 1.5f, eyeY - 1.5f))
}
