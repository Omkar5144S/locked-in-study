package app.omkar.lockedin.nativeui.ui.notebook

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.invisibleToUser
import app.omkar.lockedin.nativeui.ui.theme.PerformanceMode
import java.util.Locale

/**
 * Phase 3 (v3.6.15): Spatial UX, GPU-tier backdrop gating, and zero-noise motion policy.
 *
 * Performance guardrails:
 * - Zero state hoisting: ephemeral drag offsets, focus chrome alpha, and visibility flags live
 *   strictly in leaf composables or local state holders.
 * - Zero per-frame noise: no AGSL RuntimeShader, Perlin/grain synthesis, or Random stippling in
 *   draw callbacks; favor solid tonal surfaces, hardware transforms, and pre-baked tiles.
 */
@Keep
object SpatialGpuPolicy {
    const val HIGH_TIER_RAM_BYTES = 8L * 1024L * 1024L * 1024L // 8 GB flagship floor (e.g., iQOO 15)
    const val TRANSLUCENT_DOCK_ALPHA = 0.82f
    const val FALLBACK_DOCK_ALPHA = 0.95f
    const val FOCUS_ALPHA_HIDDEN_THRESHOLD = 0.001f

    @Volatile
    private var cachedIsHighTierGpu: Boolean? = null

    /**
     * Pure deterministic GPU-tier classifier.
     * Mid-range MediaTek Dimensity/Helio SKUs (e.g., Realme 15x, Vivo Y33s), low-RAM devices,
     * unknown memory reports, and sub-8 GB devices use the crisp 95% opaque fallback pill to
     * protect the 6.94 ms frame budget.
     */
    fun resolveIsHighTierGpu(
        totalRamBytes: Long,
        isLowRamDevice: Boolean,
        hardware: String?,
        model: String?
    ): Boolean {
        if (isLowRamDevice) return false
        if (totalRamBytes < HIGH_TIER_RAM_BYTES) return false
        if (PerformanceMode.isMidRangeDimensity(hardware, model)) return false
        val combined = "${hardware.orEmpty()} ${model.orEmpty()}".lowercase(Locale.ROOT)
        if (combined.contains("helio") || combined.contains("g80") || combined.contains("g85") || combined.contains("g99")) {
            return false
        }
        return true
    }

    /** Process-static GPU tier lookup (evaluated once, zero per-frame allocations). */
    fun isHighTierGpu(context: Context): Boolean {
        cachedIsHighTierGpu?.let { return it }
        return synchronized(this) {
            cachedIsHighTierGpu?.let { return@synchronized it }
            val am = runCatching {
                context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            }.getOrNull()
            val lowRam = am?.isLowRamDevice == true
            val totalRam = PerformanceMode.getTotalRamBytes(context)
            val resolved = resolveIsHighTierGpu(
                totalRamBytes = totalRam,
                isLowRamDevice = lowRam,
                hardware = Build.HARDWARE,
                model = Build.MODEL
            )
            cachedIsHighTierGpu = resolved
            resolved
        }
    }

    fun dockBackdropAlpha(isHighTierGpu: Boolean): Float =
        if (isHighTierGpu) TRANSLUCENT_DOCK_ALPHA else FALLBACK_DOCK_ALPHA

    fun focusModeTargetAlpha(isFocusMode: Boolean, dimmedAlpha: Float = 0f): Float =
        if (isFocusMode) dimmedAlpha.coerceIn(0f, 1f) else 1f

    fun isChromeInteractive(alpha: Float): Boolean =
        alpha > FOCUS_ALPHA_HIDDEN_THRESHOLD

    fun shouldHideChromeFromAccessibility(alpha: Float): Boolean =
        alpha <= FOCUS_ALPHA_HIDDEN_THRESHOLD

    /** Pure viewport-intersection check used by [Modifier.onVisibilityChanged]. */
    fun isRectVisibleInViewport(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        viewportWidth: Float,
        viewportHeight: Float
    ): Boolean {
        if (!left.isFinite() || !top.isFinite() || !right.isFinite() || !bottom.isFinite()) return false
        if (!viewportWidth.isFinite() || !viewportHeight.isFinite()) return false
        if (viewportWidth <= 0f || viewportHeight <= 0f) return false
        if (right <= left || bottom <= top) return false
        return right > 0f && bottom > 0f && left < viewportWidth && top < viewportHeight
    }

    fun sharedCardKey(deckId: String): String = "note_card_$deckId"
}

/** Static per-process flag gating translucent dock backdrops behind flagship GPU headroom. */
val LocalIsHighTierGpu = staticCompositionLocalOf { false }

/** True while Focus Mode / canvas chrome alpha remains above the hidden interaction threshold. */
val LocalFocusChromeInteractive = staticCompositionLocalOf { true }

@Composable
fun rememberIsHighTierGpu(): Boolean {
    val context = LocalContext.current
    return remember(context) { SpatialGpuPolicy.isHighTierGpu(context) }
}

/**
 * Compatibility bridge for Compose UI 1.8's `hideFromAccessibility()` while `compose-bom:2024.12.01`
 * (UI 1.7.6) is pinned. Delegates directly to `invisibleToUser()`.
 */
internal fun SemanticsPropertyReceiver.hideFromAccessibility() {
    invisibleToUser()
}

/**
 * Tracks viewport visibility for lazy list/grid items so expensive `sharedBounds` modifiers are
 * only attached while the item is actually visible. Compatible with Compose UI 1.7.6.
 */
internal fun Modifier.onVisibilityChanged(
    onChanged: (Boolean) -> Unit
): Modifier = composed {
    val latestOnChanged by rememberUpdatedState(onChanged)
    val stateHolder = remember { VisibilityStateHolder() }

    DisposableEffect(stateHolder) {
        onDispose {
            if (stateHolder.lastVisible == true) {
                stateHolder.lastVisible = false
                latestOnChanged(false)
            }
        }
    }

    this.onGloballyPositioned { coords ->
        if (!coords.isAttached) {
            if (stateHolder.lastVisible != false) {
                stateHolder.lastVisible = false
                latestOnChanged(false)
            }
            return@onGloballyPositioned
        }
        val root = coords.findRootCoordinates()
        if (!root.isAttached) return@onGloballyPositioned
        val bounds = coords.boundsInRoot()
        val visible = SpatialGpuPolicy.isRectVisibleInViewport(
            left = bounds.left,
            top = bounds.top,
            right = bounds.right,
            bottom = bounds.bottom,
            viewportWidth = root.size.width.toFloat(),
            viewportHeight = root.size.height.toFloat()
        )
        if (stateHolder.lastVisible != visible) {
            stateHolder.lastVisible = visible
            latestOnChanged(visible)
        }
    }
}

private class VisibilityStateHolder {
    var lastVisible: Boolean? = null
}
