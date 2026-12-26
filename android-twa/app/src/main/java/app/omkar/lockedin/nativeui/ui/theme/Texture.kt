package app.omkar.lockedin.nativeui.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import java.util.Random

/** Pure helpers for G3 texture gating & bounds (tested in JVM unit tests). */
fun shouldRenderNoiseOverlay(reducedMotion: Boolean): Boolean = !reducedMotion

fun clampNoiseAlpha(alpha: Float): Float = alpha.coerceIn(0.03f, 0.06f)

fun createDeterministicNoiseBitmap(sizePx: Int = 64, seed: Long = 0x4C4F434BL): Bitmap {
    val clamped = sizePx.coerceIn(16, 128)
    val rng = Random(seed)
    val pixels = IntArray(clamped * clamped)
    for (i in pixels.indices) {
        val v = rng.nextInt(256)
        pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    return Bitmap.createBitmap(pixels, clamped, clamped, Bitmap.Config.ARGB_8888)
}

/**
 * Low-alpha tiled 64x64 deterministic noise grain overlay for hero surfaces ONLY
 * (Today Hub hero, Focus ring background, achievement toast, WelcomeBackSheet).
 *
 * Do NOT apply globally to every surface. Automatically skipped when
 * [LocalReducedMotion] is enabled.
 */
@Composable
fun NoiseOverlay(
    modifier: Modifier = Modifier,
    alpha: Float = 0.04f
) {
    if (!shouldRenderNoiseOverlay(LocalReducedMotion.current)) return
    val clampedAlpha = clampNoiseAlpha(alpha)
    val noiseBrush = remember {
        val bmp = createDeterministicNoiseBitmap(sizePx = 64)
        ShaderBrush(
            ImageShader(
                image = bmp.asImageBitmap(),
                tileModeX = TileMode.Repeated,
                tileModeY = TileMode.Repeated
            )
        )
    }
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = noiseBrush,
                alpha = clampedAlpha,
                blendMode = BlendMode.Overlay
            )
        }
    }
}

/**
 * Subtle static linear gradient wash (surface -> surfaceVariant, ~3% delta) for hero surfaces.
 * Consumes [LocalColorRoles] and remains completely static under [LocalReducedMotion].
 */
@Composable
fun Modifier.heroGradientWash(
    deltaFraction: Float = 0.03f
): Modifier {
    val roles = LocalColorRoles.current
    val f = if (LocalReducedMotion.current) deltaFraction.coerceIn(0f, 0.03f) else deltaFraction.coerceIn(0f, 0.12f)
    return this.background(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                roles.surfaceVariant.copy(alpha = f * 4f)
            )
        )
    )
}

/**
 * Subtle static radial gradient wash for circular hero backgrounds (e.g. Focus ring track).
 */
@Composable
fun heroRadialWashColors(deltaFraction: Float = 0.03f): List<Color> {
    val roles = LocalColorRoles.current
    val end = lerp(roles.surface, roles.surfaceVariant, deltaFraction.coerceIn(0f, 0.12f))
    return listOf(roles.surface, end)
}
