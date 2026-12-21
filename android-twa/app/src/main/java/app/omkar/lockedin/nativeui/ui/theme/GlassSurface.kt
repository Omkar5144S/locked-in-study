package app.omkar.lockedin.nativeui.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal const val GLASS_MIN_BLUR_DP = 12f
internal const val GLASS_MAX_BLUR_DP = 24f
internal const val GLASS_FALLBACK_ALPHA = 0.92f
internal const val GLASS_MAX_LAYERS = 2

internal val LocalGlassLayerDepth = staticCompositionLocalOf { 0 }

internal fun clampGlassBlurDp(blurDp: Float): Float =
    blurDp.coerceIn(GLASS_MIN_BLUR_DP, GLASS_MAX_BLUR_DP)

internal fun shouldUseGlassFallback(
    isLowRam: Boolean,
    animatorScale: Float,
    sdkInt: Int = Build.VERSION.SDK_INT,
    activeGlassLayers: Int = 0
): Boolean = isLowRam ||
    animatorScale <= 0f ||
    sdkInt < Build.VERSION_CODES.S ||
    activeGlassLayers >= GLASS_MAX_LAYERS

/**
 * Surgical glass surface for temporary planes only: bottom sheets, dialogs,
 * floating controls, and the focus HUD. Never use on lists, cards, or forms.
 *
 * Falls back to solid `surface3` at 0.92 alpha when `ANIMATOR_DURATION_SCALE == 0`,
 * on low-RAM devices, on API < 31, or when two glass layers are already active.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    blurRadius: Dp = 16.dp,
    shape: Shape = RoundedCornerShape(Dimens.radiusLg),
    content: @Composable () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    val animatorScale = rememberMotionDurationScale()
    val glassDepth = LocalGlassLayerDepth.current
    val isLowRam = remember(context) {
        runCatching {
            (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
        }.getOrDefault(false)
    }

    val useFallback = shouldUseGlassFallback(
        isLowRam = isLowRam,
        animatorScale = animatorScale,
        sdkInt = Build.VERSION.SDK_INT,
        activeGlassLayers = glassDepth
    )
    val clampedBlur = clampGlassBlurDp(blurRadius.value).dp
    val borderColor = if (palette.isLight) palette.border else LockedInColors.OverlayBorderWhite

    CompositionLocalProvider(LocalGlassLayerDepth provides (glassDepth + 1)) {
        Box(
            modifier = modifier
                .shadow(elevation = 8.dp, shape = shape, clip = false)
                .clip(shape)
                .border(1.dp, borderColor, shape)
        ) {
            if (useFallback) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(palette.surface3.copy(alpha = GLASS_FALLBACK_ALPHA))
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .blur(clampedBlur)
                        .background(palette.surface3.copy(alpha = 0.78f))
                )
            }
            content()
        }
    }
}

/**
 * ModalBottomSheet backed by [GlassSurface] so all bottom sheets share the
 * temporary glass plane and automatically fall back on low-RAM / reduced motion.
 */
/**
 * R1 shared sheet scaffold: one handle, one inset policy and swipe-dismiss for
 * every new sheet. `expanded` picks the adaptive detent (skip half-expanded on
 * roomy landscape windows, allow it on compact portrait). Reduced motion is
 * accepted so callers can propagate the system scale without duplicating state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheetScaffold(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    reducedMotion: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = expanded)
    GlassModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    blurRadius: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalLockedInPalette.current
    val sheetShape = RoundedCornerShape(topStart = Dimens.radiusLg, topEnd = Dimens.radiusLg)
    var sheetEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { sheetEntered = true }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.statusBarsPadding(),
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = palette.surface3.copy(alpha = 0.96f),
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.55f),
        dragHandle = null
    ) {
        SheetSlideEntry(visible = sheetEntered) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            blurRadius = blurRadius,
            shape = sheetShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = Dimens.space4),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BottomSheetDefaults.DragHandle(color = palette.textMuted.copy(alpha = 0.55f))
                content()
            }
        }
        }
    }
}
