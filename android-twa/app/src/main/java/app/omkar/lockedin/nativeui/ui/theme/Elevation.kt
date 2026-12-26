package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp

/**
 * Pure depth helper: blends [tintColor] over [surfaceColor] using [tintAlpha].
 * Exposed for JVM unit tests and reused by [elevationSurface].
 */
fun tintedSurfaceColor(
    surfaceColor: Color,
    tintColor: Color,
    tintAlpha: Float
): Color {
    val clamped = tintAlpha.coerceIn(0f, 1f)
    if (clamped <= 0f) return surfaceColor
    return tintColor.copy(alpha = clamped).compositeOver(surfaceColor)
}

/**
 * Elevation / depth system (v3.4.1.8 G2).
 *
 * Depth = shadow (ambient + spot) + surface tint + subtle outlineVariant border.
 * - L0: flat, no shadow, no tint, no border
 * - L1: 1dp shadow + 2% tint + 1dp outlineVariant border
 * - L2: 4dp shadow + 4% tint + 1dp border
 * - L3: 8dp shadow + 6% tint + 1dp border
 * - L4: 16dp shadow + 10% tint + 1dp border (celebrate overlays only)
 */
@Composable
fun Modifier.elevationSurface(
    level: ElevationLevel,
    shape: Shape = RoundedCornerShape(LocalRadius.current.l),
    surfaceColor: Color = LocalColorRoles.current.surface,
    tintColor: Color = LocalColorRoles.current.surfaceTint,
    borderColor: Color = if (level == ElevationLevel.L1) {
        LocalColorRoles.current.outlineVariant
    } else {
        LocalColorRoles.current.outline
    }
): Modifier {
    val spec = LocalElevation.current.specFor(level)
    if (level == ElevationLevel.L0) {
        return this.background(surfaceColor, shape)
    }
    val roles = LocalColorRoles.current
    val resolvedSurface = tintedSurfaceColor(surfaceColor, tintColor, spec.tintAlpha)
    val shadowAmbient = Color.Black.copy(alpha = if (roles.isLight) 0.14f else 0.36f)
    val shadowSpot = Color.Black.copy(alpha = if (roles.isLight) 0.18f else 0.48f)
    val borderMod = if (spec.borderWidth > 0.dp) {
        Modifier.border(spec.borderWidth, borderColor, shape)
    } else {
        Modifier
    }
    return this
        .shadow(
            elevation = spec.shadowDp,
            shape = shape,
            clip = false,
            ambientColor = shadowAmbient,
            spotColor = shadowSpot
        )
        .background(resolvedSurface, shape)
        .then(borderMod)
}

/**
 * Pure elevation border helper for non-Composable tests and callers.
 */
fun elevationShadowDp(level: ElevationLevel): Float = ElevationTokens.Default.specFor(level).shadowDp.value

fun elevationTintAlpha(level: ElevationLevel): Float = ElevationTokens.Default.specFor(level).tintAlpha

fun elevationHasBorder(level: ElevationLevel): Boolean = ElevationTokens.Default.specFor(level).borderWidth > 0.dp
