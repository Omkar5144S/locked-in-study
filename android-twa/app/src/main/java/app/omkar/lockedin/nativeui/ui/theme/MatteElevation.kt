package app.omkar.lockedin.nativeui.ui.theme

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tactile Focus matte elevation system (v3.5.7 G2).
 *
 * - L0 (Canvas/Base): flat. True black (`#000000`) in dark; textured paper in light.
 * - L1 (Dock/Tools): solid surface.
 *   - Dark: NO drop shadow; 1px inner top + left highlight White @ 5% alpha.
 *   - Light: soft diffuse drop shadow (blur 24dp, y 8dp, Black @ 30%).
 * - L2 (Sheets/Dialogs):
 *   - Dark: 1px inner top + left highlight White @ 5% alpha, stronger surface step vs L0.
 *   - Light: soft diffuse drop shadow (blur 32dp, y 12dp, Black @ 40%).
 *
 * SDK 26–30 fallback note:
 * `RenderEffect` is API 31+ only and is intentionally NOT used anywhere here
 * (also banned on scrolling lists and the ink canvas). On API 26–30, light-mode
 * diffuse shadows render via `android.graphics.Paint.setShadowLayer` (software
 * path on older APIs, hardware-supported on modern devices).
 */
enum class MatteElevationLevel {
    /** Canvas / base layer: flat dark true black or textured light paper. */
    L0,
    /** Dock / tools layer. */
    L1,
    /** Sheets / dialogs layer. */
    L2
}

@Immutable
data class MatteElevationSpec(
    val level: MatteElevationLevel,
    val darkSurfaceColor: Color,
    val lightSurfaceColor: Color,
    val darkHighlightAlpha: Float,
    val lightShadowBlurDp: Dp,
    val lightShadowOffsetYDp: Dp,
    val lightShadowAlpha: Float
)

object MatteElevationTokens {
    val L0 = MatteElevationSpec(
        level = MatteElevationLevel.L0,
        darkSurfaceColor = Color(0xFF000000),
        lightSurfaceColor = Color(0xFFFAF8F4),
        darkHighlightAlpha = 0f,
        lightShadowBlurDp = 0.dp,
        lightShadowOffsetYDp = 0.dp,
        lightShadowAlpha = 0f
    )

    val L1 = MatteElevationSpec(
        level = MatteElevationLevel.L1,
        darkSurfaceColor = Color(0xFF121214),
        lightSurfaceColor = Color(0xFFFFFFFF),
        darkHighlightAlpha = 0.05f,
        lightShadowBlurDp = 24.dp,
        lightShadowOffsetYDp = 8.dp,
        lightShadowAlpha = 0.30f
    )

    val L2 = MatteElevationSpec(
        level = MatteElevationLevel.L2,
        darkSurfaceColor = Color(0xFF1C1C20),
        lightSurfaceColor = Color(0xFFFFFFFF),
        darkHighlightAlpha = 0.05f,
        lightShadowBlurDp = 32.dp,
        lightShadowOffsetYDp = 12.dp,
        lightShadowAlpha = 0.40f
    )

    fun specFor(level: MatteElevationLevel): MatteElevationSpec = when (level) {
        MatteElevationLevel.L0 -> L0
        MatteElevationLevel.L1 -> L1
        MatteElevationLevel.L2 -> L2
    }
}

/**
 * L0 (Canvas/Base): flat true black in dark mode, textured paper in light mode.
 * Apply ONLY on background container composables, NEVER on the ink canvas itself.
 */
@Composable
fun Modifier.matteL0(
    isDark: Boolean = !LocalColorRoles.current.isLight
): Modifier {
    val spec = MatteElevationTokens.L0
    return if (isDark) {
        this.background(spec.darkSurfaceColor)
    } else {
        this.background(spec.lightSurfaceColor).paperTexture()
    }
}

/**
 * L1 (Dock/Tools): matte solid surface with dark inner top+left 1px highlight
 * or light diffuse shadow (blur 24dp, y 8dp, Black @ 30%).
 */
@Composable
fun Modifier.matteL1(
    shape: Shape = RoundedCornerShape(16.dp),
    cornerRadius: Dp = 16.dp,
    isDark: Boolean = !LocalColorRoles.current.isLight,
    surfaceColor: Color = if (isDark) MatteElevationTokens.L1.darkSurfaceColor else MatteElevationTokens.L1.lightSurfaceColor
): Modifier = applyMatteSurface(
    spec = MatteElevationTokens.L1,
    shape = shape,
    cornerRadius = cornerRadius,
    isDark = isDark,
    surfaceColor = surfaceColor
)

/**
 * L2 (Sheets/Dialogs): matte solid surface with stronger dark surface step +
 * 1px inner top+left highlight, or light diffuse shadow (blur 32dp, y 12dp, Black @ 40%).
 */
@Composable
fun Modifier.matteL2(
    shape: Shape = RoundedCornerShape(24.dp),
    cornerRadius: Dp = 24.dp,
    isDark: Boolean = !LocalColorRoles.current.isLight,
    surfaceColor: Color = if (isDark) MatteElevationTokens.L2.darkSurfaceColor else MatteElevationTokens.L2.lightSurfaceColor
): Modifier = applyMatteSurface(
    spec = MatteElevationTokens.L2,
    shape = shape,
    cornerRadius = cornerRadius,
    isDark = isDark,
    surfaceColor = surfaceColor
)

@Composable
private fun Modifier.applyMatteSurface(
    spec: MatteElevationSpec,
    shape: Shape,
    cornerRadius: Dp,
    isDark: Boolean,
    surfaceColor: Color
): Modifier {
    if (isDark) {
        val highlight = Color.White.copy(alpha = spec.darkHighlightAlpha)
        return this
            .background(color = surfaceColor, shape = shape)
            .drawWithContent {
                drawContent()
                // Crisp 1px inner top + left specular edge (invisible shadow replaced on true-black dark UI).
                drawLine(
                    color = highlight,
                    start = Offset(0.5f, 0.5f),
                    end = Offset(size.width - 0.5f, 0.5f),
                    strokeWidth = 1f
                )
                drawLine(
                    color = highlight,
                    start = Offset(0.5f, 0.5f),
                    end = Offset(0.5f, size.height - 0.5f),
                    strokeWidth = 1f
                )
            }
    }

    // Light mode: diffuse drop shadow rendered without RenderEffect (SDK 26–30 software fallback via setShadowLayer).
    // Cache Paint + RectF across draws to eliminate per-frame allocations in matteL1/matteL2.
    val shadowPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val shadowRect = remember { RectF() }
    return this
        .drawBehind {
            val blurPx = spec.lightShadowBlurDp.toPx()
            val offsetYPx = spec.lightShadowOffsetYDp.toPx()
            val radiusPx = cornerRadius.toPx()
            val shadowArgb = Color.Black.copy(alpha = spec.lightShadowAlpha).toArgb()
            shadowPaint.color = surfaceColor.toArgb()
            shadowPaint.setShadowLayer(blurPx, 0f, offsetYPx, shadowArgb)
            shadowRect.set(0f, 0f, size.width, size.height)
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawRoundRect(shadowRect, radiusPx, radiusPx, shadowPaint)
            }
        }
        .background(color = surfaceColor, shape = shape)
}
