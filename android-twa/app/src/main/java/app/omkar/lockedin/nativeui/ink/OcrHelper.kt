package app.omkar.lockedin.nativeui.ink

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * v3.4.1.5 G3: On-device Latin OCR helper backed by the existing
 * `com.google.android.gms:play-services-mlkit-text-recognition:19.0.1` dependency.
 */
object OcrHelper {
    private const val TAG = "OcrHelper"
    private const val MAX_BITMAP_DIM_PX = 1600

    fun sanitizeRecognizedText(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }

    suspend fun recognizeTextFromUri(context: Context, uri: Uri): String? {
        val bitmap = withContext(Dispatchers.IO) {
            decodeDownscaledBitmap(context, uri, MAX_BITMAP_DIM_PX)
        } ?: return null
        return try {
            recognizeTextFromBitmap(bitmap)
        } finally {
            runCatching { if (!bitmap.isRecycled) bitmap.recycle() }
        }
    }

    internal suspend fun recognizeTextFromBitmap(bitmap: Bitmap): String? =
        suspendCancellableCoroutine { cont ->
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        if (cont.isActive) {
                            cont.resume(sanitizeRecognizedText(visionText.text))
                        }
                    }
                    .addOnFailureListener { err ->
                        Log.e(TAG, "ML Kit text recognition failed", err)
                        if (cont.isActive) {
                            cont.resume(null)
                        }
                    }
                    .addOnCompleteListener {
                        runCatching { recognizer.close() }
                    }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to invoke ML Kit text recognition", t)
                if (cont.isActive) {
                    cont.resume(null)
                }
            }
        }

    private fun decodeDownscaledBitmap(context: Context, uri: Uri, maxDimPx: Int): Bitmap? =
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (bounds.outWidth / sample > maxDimPx * 2 || bounds.outHeight / sample > maxDimPx * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull()
}
