package app.omkar.lockedin.nativeui.adaptive

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * Material-aligned window width size classes computed strictly from dp width
 * (never orientation alone) so split-screen, foldables, phones, and tablets
 * behave consistently across rotations.
 */
enum class WindowWidthSizeClass {
    Compact,
    Medium,
    Expanded
}

const val WINDOW_MEDIUM_MIN_WIDTH_DP = 600
const val WINDOW_EXPANDED_MIN_WIDTH_DP = 840
const val WINDOW_TWO_PANE_MIN_HEIGHT_DP = 320

fun windowWidthSizeClass(screenWidthDp: Int): WindowWidthSizeClass = when {
    screenWidthDp >= WINDOW_EXPANDED_MIN_WIDTH_DP -> WindowWidthSizeClass.Expanded
    screenWidthDp >= WINDOW_MEDIUM_MIN_WIDTH_DP -> WindowWidthSizeClass.Medium
    else -> WindowWidthSizeClass.Compact
}

@Immutable
data class WindowSize(
    val widthClass: WindowWidthSizeClass,
    val widthDp: Int,
    val heightDp: Int,
    val orientationLandscape: Boolean = false
) {
    val isCompact: Boolean get() = widthClass == WindowWidthSizeClass.Compact
    val isMedium: Boolean get() = widthClass == WindowWidthSizeClass.Medium
    val isExpanded: Boolean get() = widthClass == WindowWidthSizeClass.Expanded

    /** Medium and Expanded widths use the persistent left navigation rail. */
    val useNavRail: Boolean get() = widthClass != WindowWidthSizeClass.Compact

    /** True whenever viewport aspect is landscape or system reports landscape orientation. */
    val isLandscape: Boolean get() = widthDp > heightDp || orientationLandscape

    /** Two-pane list+detail activates when width >= 600dp and vertical space allows content. */
    val supportsTwoPane: Boolean
        get() = widthClass != WindowWidthSizeClass.Compact && heightDp >= WINDOW_TWO_PANE_MIN_HEIGHT_DP

    /**
     * Landscape deck heuristic for phone-landscape (e.g. 800x360) and tablets (>= 600dp).
     * Purely derived from dp dimensions so split-screen portrait never triggers rail chrome.
     */
    val isWide: Boolean get() = useNavRail || (widthDp > heightDp && widthDp >= WINDOW_MEDIUM_MIN_WIDTH_DP)

    /** Recommended outer horizontal padding in dp for the current width class. */
    val contentHorizontalPaddingDp: Int
        get() = when (widthClass) {
            WindowWidthSizeClass.Expanded -> 28
            WindowWidthSizeClass.Medium -> 20
            WindowWidthSizeClass.Compact -> 16
        }

    /** Recommended max readable content width in dp (null = fill available width). */
    val maxContentWidthDp: Int?
        get() = when (widthClass) {
            WindowWidthSizeClass.Expanded -> 960
            WindowWidthSizeClass.Medium -> 760
            WindowWidthSizeClass.Compact -> null
        }

    /** Recommended grid column count for card grids (notes library, templates, etc.). */
    val gridColumns: Int
        get() = when (widthClass) {
            WindowWidthSizeClass.Expanded -> 4
            WindowWidthSizeClass.Medium -> 3
            WindowWidthSizeClass.Compact -> 2
        }

    companion object {
        fun from(
            widthDp: Int,
            heightDp: Int,
            orientationLandscape: Boolean = widthDp > heightDp
        ): WindowSize = windowSizeOf(
            widthDp = widthDp,
            heightDp = heightDp,
            orientationLandscape = orientationLandscape
        )
    }
}

fun windowSizeOf(
    widthDp: Int,
    heightDp: Int,
    orientationLandscape: Boolean = false
): WindowSize = WindowSize(
    widthClass = windowWidthSizeClass(widthDp),
    widthDp = widthDp,
    heightDp = heightDp,
    orientationLandscape = orientationLandscape
)

/**
 * Computes [WindowSize] from actual laid-out root pixel bounds and display density.
 * Uses strict `widthPx > heightPx` for landscape orientation so runtime window size
 * always reflects actual screen/window geometry regardless of stale configuration caches.
 */
fun windowSizeFromPx(
    widthPx: Int,
    heightPx: Int,
    density: Float
): WindowSize {
    if (widthPx <= 0 || heightPx <= 0 || density <= 0f) {
        return windowSizeOf(widthDp = 412, heightDp = 800, orientationLandscape = false)
    }
    val widthDp = (widthPx / density).roundToInt().coerceAtLeast(1)
    val heightDp = (heightPx / density).roundToInt().coerceAtLeast(1)
    return windowSizeOf(
        widthDp = widthDp,
        heightDp = heightDp,
        orientationLandscape = widthPx > heightPx
    )
}

/**
 * Computes [WindowSize] from an Android [Configuration] snapshot.
 * Used as the immediate fallback before the first root `onSizeChanged` layout pass
 * and inside `onConfigurationChanged` / `onMultiWindowModeChanged` hooks.
 */
fun windowSizeFromConfiguration(configuration: Configuration): WindowSize {
    val widthDp = configuration.screenWidthDp.coerceAtLeast(1)
    val heightDp = configuration.screenHeightDp.coerceAtLeast(1)
    val orientationLandscape =
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || widthDp > heightDp
    return windowSizeOf(
        widthDp = widthDp,
        heightDp = heightDp,
        orientationLandscape = orientationLandscape
    )
}

/**
 * Resolves the single authoritative [WindowSize] for the shell:
 * prefers actual root measured pixels when available, falling back to configuration.
 */
fun resolveAuthoritativeWindowSize(
    measuredPx: IntSize?,
    density: Float,
    configurationWindowSize: WindowSize
): WindowSize {
    return if (measuredPx != null && measuredPx.width > 0 && measuredPx.height > 0 && density > 0f) {
        windowSizeFromPx(measuredPx.width, measuredPx.height, density)
    } else {
        configurationWindowSize
    }
}

val LocalWindowSize = compositionLocalOf {
    windowSizeOf(widthDp = 412, heightDp = 800)
}

/**
 * Single root-level read of [LocalConfiguration]. Provide via [LocalWindowSize] once
 * at the activity shell so child screens never trigger wide recompositions on config reads.
 */
@Composable
fun rememberWindowSize(): WindowSize {
    val configuration = LocalConfiguration.current
    val widthDp = configuration.screenWidthDp
    val heightDp = configuration.screenHeightDp
    val orientationLandscape =
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || widthDp > heightDp
    return remember(widthDp, heightDp, orientationLandscape) {
        windowSizeOf(
            widthDp = widthDp,
            heightDp = heightDp,
            orientationLandscape = orientationLandscape
        )
    }
}
