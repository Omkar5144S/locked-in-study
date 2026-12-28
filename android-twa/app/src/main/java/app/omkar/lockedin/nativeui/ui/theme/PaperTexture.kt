package app.omkar.lockedin.nativeui.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Random

/**
 * Static tiled paper-grain noise texture (v3.5.7 G3).
 *
 * CRITICAL:
 * - Do NOT apply [Modifier.paperTexture] inside the ink canvas composable!
 *   The ink canvas redraws on every stroke and would drag/recomposite the texture.
 *   Apply ONLY to a static background container `Box` BEHIND the canvas.
 * - Uses [ShaderBrush] + [ImageShader] with [TileMode.Repeated] and `drawRect`,
 *   never `drawImage(bitmap, alpha = ...)` (which does not tile).
 */
object PaperTextureCache {
    const val TAG = "PaperTexture"
    const val DEFAULT_SIZE_PX = 256
    const val DEFAULT_ALPHA = 0.03f
    const val MAX_POINT_ALPHA = 15 // 0..15 inclusive

    @Volatile
    private var cachedBitmap: Bitmap? = null

    @Volatile
    var lastBuildDurationMs: Long = -1L
        private set

    /**
     * Pure deterministic noise spec generator exposed for JVM unit tests.
     * Produces `(x, y, alpha)` triples for [sizePx]×[sizePx] with alpha in `0..15`.
     */
    internal fun generateNoiseAlphas(
        sizePx: Int = DEFAULT_SIZE_PX,
        pointCount: Int = (sizePx * sizePx) / 2,
        seed: Long = 0x5041504552L
    ): IntArray {
        val rng = Random(seed)
        val alphas = IntArray(pointCount.coerceAtLeast(1))
        for (i in alphas.indices) {
            alphas[i] = rng.nextInt(MAX_POINT_ALPHA + 1)
        }
        return alphas
    }

    /**
     * Generates and caches the static paper-grain [Bitmap] once per process.
     * Uses `android.graphics.Canvas.drawPoints` with random alpha 0–15.
     */
    fun getOrCreateBitmap(sizePx: Int = DEFAULT_SIZE_PX): Bitmap {
        cachedBitmap?.let { if (!it.isRecycled && it.width == sizePx) return it }
        return synchronized(this) {
            cachedBitmap?.let { if (!it.isRecycled && it.width == sizePx) return@synchronized it }
            val startMs = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
            val clamped = sizePx.coerceIn(128, 256)
            val bmp = Bitmap.createBitmap(clamped, clamped, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint().apply {
                strokeWidth = 1f
                isAntiAlias = false
            }
            val rng = Random(0x5041504552L)
            val pointsPerBucket = (clamped * clamped) / 32
            // Group drawPoints calls by alpha bucket (0..15) so generation takes <2ms once per process.
            val bucketCoords = FloatArray(pointsPerBucket * 2)
            for (alpha in 0..MAX_POINT_ALPHA) {
                if (alpha == 0) continue
                paint.setARGB(alpha, 0x1A, 0x16, 0x12)
                for (i in 0 until pointsPerBucket) {
                    bucketCoords[i * 2] = rng.nextInt(clamped).toFloat()
                    bucketCoords[i * 2 + 1] = rng.nextInt(clamped).toFloat()
                }
                canvas.drawPoints(bucketCoords, paint)
            }
            val elapsedMs = (runCatching { SystemClock.elapsedRealtime() }.getOrDefault(startMs) - startMs)
                .coerceAtLeast(0L)
            lastBuildDurationMs = elapsedMs
            runCatching {
                Log.d(TAG, "Built static ${clamped}x${clamped} paper noise bitmap once in ${elapsedMs}ms")
            }
            cachedBitmap = bmp
            bmp
        }
    }
}

/**
 * Applies a tiled static paper grain background layer at [alpha] (default `0.03f`).
 *
 * Apply ONLY on background container `Box` composables behind content — NEVER
 * on the ink canvas modifier chain or scrolling item containers.
 */
@Composable
fun Modifier.paperTexture(
    alpha: Float = PaperTextureCache.DEFAULT_ALPHA
): Modifier {
    val clampedAlpha = alpha.coerceIn(0f, 0.12f)
    val tiledBrush = remember {
        val bitmap = PaperTextureCache.getOrCreateBitmap(PaperTextureCache.DEFAULT_SIZE_PX)
        ShaderBrush(
            ImageShader(
                image = bitmap.asImageBitmap(),
                tileModeX = TileMode.Repeated,
                tileModeY = TileMode.Repeated
            )
        )
    }
    return this.drawBehind {
        drawRect(
            brush = tiledBrush,
            alpha = clampedAlpha
        )
    }
}
