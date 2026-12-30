package app.omkar.lockedin.nativeui.syllabus

import android.content.Context
import android.util.Log
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * v3.5.43 G3: Outcome of Tier 2 handwriting OCR for a single `StrokeGroup` line.
 */
sealed interface OcrResult {
    data class Success(val text: String, val confidence: Float = 0.85f) : OcrResult
    data class Unavailable(val reason: String) : OcrResult
    data class Skipped(val reason: String) : OcrResult
}

/**
 * Abstraction for batched Tier 2 line-by-line handwriting recognition.
 * Implementations must never throw when Google Play services or ML Kit models are missing.
 */
interface HandwritingOcrEngine {
    fun isAvailable(): Boolean
    suspend fun recognizeLine(
        strokes: List<SharedStroke>,
        canvasWidthPx: Float = DEFAULT_CANVAS_WIDTH_PX,
        canvasHeightPx: Float = DEFAULT_CANVAS_HEIGHT_PX
    ): OcrResult

    companion object {
        const val DEFAULT_CANVAS_WIDTH_PX = 1080f
        const val DEFAULT_CANVAS_HEIGHT_PX = 1920f
    }
}

/**
 * v3.5.43 G3: Google ML Kit Digital Ink Recognition engine for Tier 2 passive indexing.
 *
 * - Processes one `TEXT_LINE` stroke group at a time.
 * - Never auto-downloads models in the background (requires pre-downloaded `en-US` model).
 * - Gracefully logs a warning and returns [OcrResult.Unavailable] if Google Play services
 *   or ML Kit Digital Ink is unavailable on the device.
 */
class MlKitHandwritingOcrEngine(
    private val context: Context? = null,
    private val availabilityCheck: (() -> Boolean)? = null,
    private val warningLogger: (String) -> Unit = { msg ->
        runCatching { Log.w(TAG, msg) }
    },
    private val recognizeOverride: (suspend (List<SharedStroke>, Float, Float) -> OcrResult)? = null
) : HandwritingOcrEngine {

    companion object {
        private const val TAG = "LivingSyllabusOCR"
        private const val DEFAULT_LANGUAGE_TAG = "en-US"

        /**
         * Builds an ML Kit [Ink] payload with strictly increasing timestamps for a single line.
         */
        internal fun buildInk(
            strokes: List<SharedStroke>,
            canvasWidthPx: Float,
            canvasHeightPx: Float
        ): Ink? {
            val validStrokes = strokes.filter { !it.isEraser && !it.isTape && it.points.isNotEmpty() }
            if (validStrokes.isEmpty()) return null
            val w = canvasWidthPx.coerceAtLeast(100f)
            val h = canvasHeightPx.coerceAtLeast(100f)
            val inkBuilder = Ink.builder()
            var baseTimeMs = 0L
            for (s in validStrokes) {
                val sb = Ink.Stroke.builder()
                if (s.rawPoints.isNotEmpty()) {
                    var lastT = baseTimeMs - 1L
                    for (pt in s.rawPoints) {
                        val t = (baseTimeMs + pt.timeMs.coerceAtLeast(0L)).coerceAtLeast(lastT + 1L)
                        sb.addPoint(Ink.Point.create(pt.x * w, pt.y * h, t))
                        lastT = t
                    }
                    baseTimeMs = lastT + 24L
                } else {
                    var t = baseTimeMs
                    for (pt in s.points) {
                        sb.addPoint(Ink.Point.create(pt.x * w, pt.y * h, t))
                        t += 12L
                    }
                    baseTimeMs = t + 24L
                }
                inkBuilder.addStroke(sb.build())
            }
            return inkBuilder.build()
        }
    }

    override fun isAvailable(): Boolean {
        availabilityCheck?.let { check ->
            val ok = runCatching(check).getOrDefault(false)
            if (!ok) {
                warningLogger("ML Kit Digital Ink unavailable (Play services missing); skipping Tier 2 OCR.")
            }
            return ok
        }
        val ctx = context ?: return false
        return try {
            val status = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(ctx)
            if (status != ConnectionResult.SUCCESS) {
                warningLogger("Google Play services unavailable (status=$status); skipping Tier 2 OCR.")
                false
            } else {
                val modelId = DigitalInkRecognitionModelIdentifier.fromLanguageTag(DEFAULT_LANGUAGE_TAG)
                if (modelId == null) {
                    warningLogger("ML Kit Digital Ink model identifier missing for $DEFAULT_LANGUAGE_TAG.")
                    false
                } else {
                    true
                }
            }
        } catch (t: Throwable) {
            warningLogger("ML Kit Digital Ink availability check failed (${t.javaClass.simpleName}); skipping Tier 2 OCR.")
            false
        }
    }

    override suspend fun recognizeLine(
        strokes: List<SharedStroke>,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ): OcrResult {
        if (!isAvailable()) {
            return OcrResult.Unavailable("play_services_or_mlkit_unavailable")
        }
        recognizeOverride?.let { fn ->
            return try {
                fn(strokes, canvasWidthPx, canvasHeightPx)
            } catch (t: Throwable) {
                warningLogger("Tier 2 OCR invocation failed (${t.javaClass.simpleName}); falling back to Tier 1.")
                OcrResult.Unavailable("ocr_error:${t.javaClass.simpleName}")
            }
        }
        return try {
            val modelId = DigitalInkRecognitionModelIdentifier.fromLanguageTag(DEFAULT_LANGUAGE_TAG)
                ?: return OcrResult.Unavailable("model_id_unavailable")
            val model = DigitalInkRecognitionModel.builder(modelId).build()
            val downloaded = isModelDownloaded(model)
            if (!downloaded) {
                warningLogger("ML Kit Digital Ink model ($DEFAULT_LANGUAGE_TAG) not downloaded; skipping Tier 2 OCR.")
                return OcrResult.Unavailable("model_not_downloaded")
            }
            val ink = buildInk(strokes, canvasWidthPx, canvasHeightPx)
                ?: return OcrResult.Skipped("empty_line_strokes")
            val recognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())
            try {
                recognizeWithClient(recognizer, ink)
            } finally {
                runCatching { recognizer.close() }
            }
        } catch (t: Throwable) {
            warningLogger("ML Kit Digital Ink failed (${t.javaClass.simpleName}); skipping Tier 2 OCR.")
            OcrResult.Unavailable("mlkit_error:${t.javaClass.simpleName}")
        }
    }

    private suspend fun isModelDownloaded(model: DigitalInkRecognitionModel): Boolean =
        suspendCancellableCoroutine { cont ->
            try {
                RemoteModelManager.getInstance().isModelDownloaded(model)
                    .addOnSuccessListener { ok -> if (cont.isActive) cont.resume(ok == true) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(false) }
            } catch (_: Throwable) {
                if (cont.isActive) cont.resume(false)
            }
        }

    private suspend fun recognizeWithClient(
        recognizer: com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer,
        ink: Ink
    ): OcrResult = suspendCancellableCoroutine { cont ->
        try {
            recognizer.recognize(ink)
                .addOnSuccessListener { result ->
                    val top = result.candidates.firstOrNull()
                    val text = top?.text?.trim().orEmpty()
                    if (!cont.isActive) return@addOnSuccessListener
                    if (text.isBlank()) {
                        cont.resume(OcrResult.Skipped("blank_ocr_output"))
                    } else {
                        val score = top?.score?.let { (1f - it.coerceAtLeast(0f).coerceAtMost(1f)).coerceIn(0.55f, 0.96f) } ?: 0.85f
                        cont.resume(OcrResult.Success(text = text, confidence = score))
                    }
                }
                .addOnFailureListener { err ->
                    warningLogger("ML Kit recognize() failed (${err.javaClass.simpleName}); falling back to Tier 1.")
                    if (cont.isActive) cont.resume(OcrResult.Unavailable("recognize_failed"))
                }
        } catch (t: Throwable) {
            warningLogger("ML Kit recognize() threw (${t.javaClass.simpleName}); falling back to Tier 1.")
            if (cont.isActive) cont.resume(OcrResult.Unavailable("recognize_threw"))
        }
    }
}
