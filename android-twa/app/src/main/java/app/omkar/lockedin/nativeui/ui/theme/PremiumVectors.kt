package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Geometric Focus Orb / Pulse Ring avatar (28.dp default) for the Focus card and docked AI Guide header.
 * Uses GPU draw-phase transforms only, matching Amber Terminal / Obsidian Tactical themes.
 */
@Composable
fun GeometricFocusOrb(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    active: Boolean = false,
    reducedMotion: Boolean = false
) {
    val palette = LocalLockedInPalette.current
    val pulsePhase: Float = if (reducedMotion) {
        0.5f
    } else {
        val infinite = rememberInfiniteTransition(label = "geometric_focus_orb")
        val v by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (active) 1800 else 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_phase"
        )
        v
    }

    val amberColor = LockedInColors.AmberStreak
    val indigoColor = palette.primaryBright
    val coreColor = if (active) amberColor else indigoColor

    Canvas(modifier = modifier.size(size)) {
        val strokePx = 1.75.dp.toPx()
        val rOuter = this.size.minDimension * 0.44f
        val pulseRadius = rOuter * (0.76f + 0.24f * sin(pulsePhase * 2f * PI).toFloat() * 0.5f + 0.12f)

        // Ambient core glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(coreColor.copy(alpha = if (active) 0.34f else 0.20f), Color.Transparent),
                center = center,
                radius = rOuter * 1.15f
            ),
            radius = rOuter * 1.15f,
            center = center
        )

        // Outer pulse ring (1.75dp stroke)
        drawCircle(
            color = indigoColor.copy(alpha = if (active) 0.85f else 0.55f),
            radius = pulseRadius,
            center = center,
            style = Stroke(width = strokePx)
        )

        // Rotating 2-tone arc segment
        drawArc(
            color = amberColor.copy(alpha = 0.92f),
            startAngle = pulsePhase * 360f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(center.x - rOuter, center.y - rOuter),
            size = Size(rOuter * 2f, rOuter * 2f),
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        // Inner geometric diamond core
        val d = rOuter * 0.44f
        val diamond = Path().apply {
            moveTo(center.x, center.y - d)
            lineTo(center.x + d, center.y)
            lineTo(center.x, center.y + d)
            lineTo(center.x - d, center.y)
            close()
        }
        drawPath(diamond, color = coreColor.copy(alpha = 0.28f))
        drawPath(
            diamond,
            color = coreColor,
            style = Stroke(width = strokePx, join = StrokeJoin.Round)
        )
    }
}

/**
 * Custom 2-tone geometric coin glyph (1.75dp stroke, warm amber #F59E0B).
 */
@Composable
fun PremiumCoinGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    tint: Color = AmberStreak
) {
    Canvas(modifier = modifier.size(size)) {
        val strokePx = 1.75.dp.toPx()
        val r = this.size.minDimension * 0.40f
        drawCircle(
            color = tint.copy(alpha = 0.20f),
            radius = r,
            center = center
        )
        drawCircle(
            color = tint,
            radius = r,
            center = center,
            style = Stroke(width = strokePx)
        )
        val notch = r * 0.45f
        drawLine(
            color = tint,
            start = Offset(center.x, center.y - notch),
            end = Offset(center.x, center.y + notch),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Tabular coin badge replacing raw emoji coin strings.
 */
@Composable
fun CoinVectorBadge(
    amountLabel: String,
    modifier: Modifier = Modifier,
    tint: Color = AmberStreak,
    textColor: Color = tint,
    style: TextStyle = MaterialTheme.typography.labelMedium,
    iconSize: Dp = 13.dp
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = amountLabel,
            style = style.tabular(),
            color = textColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        PremiumCoinGlyph(size = iconSize, tint = tint)
    }
}

/**
 * Geometric 2-tone rank badge replacing medal emojis in LeaderboardSheet.
 */
@Composable
fun PremiumRankBadge(
    rank: Int,
    modifier: Modifier = Modifier
) {
    val accent = when (rank) {
        1 -> LockedInColors.AmberStreak
        2 -> LockedInColors.Slate300
        3 -> LockedInColors.Amber600
        else -> TextSecondary
    }
    if (rank in 1..3) {
        Box(
            modifier = modifier
                .widthIn(min = 34.dp)
                .clip(RoundedCornerShape(Dimens.radiusXs))
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusXs))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Canvas(modifier = Modifier.size(11.dp)) {
                    val strokePx = 1.5.dp.toPx()
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val r = size.minDimension * 0.42f
                    val hex = Path()
                    for (i in 0 until 6) {
                        val a = (PI / 3.0) * i - PI / 2.0
                        val px = cx + r * cos(a).toFloat()
                        val py = cy + r * sin(a).toFloat()
                        if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
                    }
                    hex.close()
                    drawPath(hex, color = accent.copy(alpha = 0.30f))
                    drawPath(hex, color = accent, style = Stroke(width = strokePx, join = StrokeJoin.Round))
                }
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
            }
        }
    } else {
        Text(
            text = "#$rank",
            style = MaterialTheme.typography.titleSmall.tabular(),
            fontWeight = FontWeight.Bold,
            color = TextSecondary,
            modifier = modifier.widthIn(min = 34.dp)
        )
    }
}

/**
 * Custom 2-tone vector glyph (1.75dp stroke) for subject chips & insight cards.
 */
@Composable
fun SubjectVectorGlyph(
    subject: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp
) {
    val low = subject.trim().lowercase(Locale.US)
    Canvas(modifier = modifier.size(size)) {
        val strokePx = 1.75.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        val secondary = tint.copy(alpha = 0.25f)
        when {
            "phys" in low -> {
                // Orbital ring + core dot
                rotate(degrees = 28f, pivot = center) {
                    drawOval(
                        color = tint,
                        topLeft = Offset(w * 0.12f, h * 0.30f),
                        size = Size(w * 0.76f, h * 0.40f),
                        style = Stroke(width = strokePx)
                    )
                }
                rotate(degrees = -28f, pivot = center) {
                    drawOval(
                        color = tint.copy(alpha = 0.65f),
                        topLeft = Offset(w * 0.12f, h * 0.30f),
                        size = Size(w * 0.76f, h * 0.40f),
                        style = Stroke(width = strokePx * 0.85f)
                    )
                }
                drawCircle(color = tint, radius = w * 0.10f, center = center)
            }
            "chem" in low || "org" in low || "inorg" in low -> {
                // Benzene hexagon
                val r = this.size.minDimension * 0.40f
                val hex = Path()
                for (i in 0 until 6) {
                    val a = (PI / 3.0) * i - PI / 2.0
                    val px = center.x + r * cos(a).toFloat()
                    val py = center.y + r * sin(a).toFloat()
                    if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
                }
                hex.close()
                drawPath(hex, color = secondary)
                drawPath(hex, color = tint, style = Stroke(width = strokePx, join = StrokeJoin.Round))
                drawCircle(color = tint, radius = r * 0.36f, center = center, style = Stroke(width = strokePx * 0.75f))
            }
            "math" in low -> {
                // Sigma path
                val p = Path().apply {
                    moveTo(w * 0.78f, h * 0.20f)
                    lineTo(w * 0.22f, h * 0.20f)
                    lineTo(w * 0.56f, h * 0.50f)
                    lineTo(w * 0.22f, h * 0.80f)
                    lineTo(w * 0.78f, h * 0.80f)
                }
                drawPath(p, color = tint, style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            "bio" in low || "botan" in low || "zool" in low -> {
                // Double helix wave
                val p1 = Path().apply {
                    moveTo(w * 0.25f, h * 0.16f)
                    cubicTo(w * 0.78f, h * 0.35f, w * 0.22f, h * 0.65f, w * 0.75f, h * 0.84f)
                }
                val p2 = Path().apply {
                    moveTo(w * 0.75f, h * 0.16f)
                    cubicTo(w * 0.22f, h * 0.35f, w * 0.78f, h * 0.65f, w * 0.25f, h * 0.84f)
                }
                drawPath(p1, color = tint, style = Stroke(width = strokePx, cap = StrokeCap.Round))
                drawPath(p2, color = tint.copy(alpha = 0.65f), style = Stroke(width = strokePx, cap = StrokeCap.Round))
            }
            "informatic" in low || "cod" in low || "comp" in low || "ip" in low || "python" in low || "sql" in low -> {
                // Code angle brackets < >
                val left = Path().apply {
                    moveTo(w * 0.42f, h * 0.24f)
                    lineTo(w * 0.16f, h * 0.50f)
                    lineTo(w * 0.42f, h * 0.76f)
                }
                val right = Path().apply {
                    moveTo(w * 0.58f, h * 0.24f)
                    lineTo(w * 0.84f, h * 0.50f)
                    lineTo(w * 0.58f, h * 0.76f)
                }
                drawPath(left, color = tint, style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(right, color = tint, style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            else -> {
                // Geometric rounded diamond
                drawRoundRect(
                    color = secondary,
                    topLeft = Offset(w * 0.18f, h * 0.18f),
                    size = Size(w * 0.64f, h * 0.64f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.18f, h * 0.18f),
                    size = Size(w * 0.64f, h * 0.64f),
                    cornerRadius = CornerRadius(3f, 3f),
                    style = Stroke(width = strokePx)
                )
            }
        }
    }
}

/**
 * Vector cheer glyph replacing raw 🔥 / ⚡ / 🎯 emojis in study rooms while preserving wire keys.
 */
@Composable
fun CheerVectorGlyph(
    key: String,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    amberTint: Color = AmberStreak,
    indigoTint: Color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
    emeraldTint: Color = EmeraldFocus
) {
    Canvas(modifier = modifier.size(size)) {
        val strokePx = 1.75.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        when (key) {
            "⚡", "bolt" -> {
                val bolt = Path().apply {
                    moveTo(w * 0.56f, h * 0.12f)
                    lineTo(w * 0.24f, h * 0.54f)
                    lineTo(w * 0.50f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.88f)
                    lineTo(w * 0.76f, h * 0.44f)
                    lineTo(w * 0.50f, h * 0.44f)
                    close()
                }
                drawPath(bolt, color = indigoTint.copy(alpha = 0.26f))
                drawPath(bolt, color = indigoTint, style = Stroke(width = strokePx, join = StrokeJoin.Round))
            }
            "🎯", "target" -> {
                drawCircle(color = emeraldTint.copy(alpha = 0.2f), radius = w * 0.40f, center = center)
                drawCircle(color = emeraldTint, radius = w * 0.40f, center = center, style = Stroke(width = strokePx))
                drawCircle(color = emeraldTint, radius = w * 0.16f, center = center)
            }
            else -> {
                // Flame vector for "🔥" / "fire"
                val flame = Path().apply {
                    moveTo(w * 0.52f, h * 0.12f)
                    cubicTo(w * 0.78f, h * 0.38f, w * 0.80f, h * 0.72f, w * 0.50f, h * 0.86f)
                    cubicTo(w * 0.22f, h * 0.72f, w * 0.24f, h * 0.42f, w * 0.42f, h * 0.26f)
                    cubicTo(w * 0.42f, h * 0.36f, w * 0.50f, h * 0.34f, w * 0.52f, h * 0.12f)
                    close()
                }
                drawPath(flame, color = amberTint.copy(alpha = 0.28f))
                drawPath(flame, color = amberTint, style = Stroke(width = strokePx, join = StrokeJoin.Round))
            }
        }
    }
}
