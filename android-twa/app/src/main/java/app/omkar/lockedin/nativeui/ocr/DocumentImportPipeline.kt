package app.omkar.lockedin.nativeui.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import app.omkar.lockedin.nativeui.ai.AiOfflinePolicy
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokConfig
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.net.toUri

sealed class PdfInspectResult {
    data class Ok(val plan: PdfPagePlan) : PdfInspectResult()
    data class Error(val message: String) : PdfInspectResult()
}

sealed class PdfRenderResult {
    data class Success(val pageFiles: List<File>, val plan: PdfPagePlan) : PdfRenderResult()
    data class Error(val message: String) : PdfRenderResult()
}

sealed class OcrResult {
    data class Success(val normalizedText: String) : OcrResult()
    data class Unavailable(val reason: String) : OcrResult()
    data object Empty : OcrResult()
}

sealed class ExtractionCallResult {
    data class Success(
        val drafts: List<ExtractedQuestionDraft>,
        val warnings: List<String>
    ) : ExtractionCallResult()
    data class NeedsSetup(val message: String) : ExtractionCallResult()
    data class Offline(val message: String) : ExtractionCallResult()
    data class Error(val message: String) : ExtractionCallResult()
}

object DocumentImportPipeline {

    private fun workDir(context: Context): File =
        File(context.cacheDir, "doc_import").apply { mkdirs() }

    fun createCameraCaptureUri(context: Context): Pair<File, Uri> {
        val file = File(workDir(context), "cam_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    /**
     * Copies/decodes an image URI or file, applies EXIF orientation + user rotation + crop,
     * downscales to [maxDimensionPx] to bound memory, and writes a clean JPEG into cache.
     */
    suspend fun processImageForOcr(
        context: Context,
        uriOrPath: String,
        rotationDegrees: Int = 0,
        cropRect: CropRect = CropRect(),
        maxDimensionPx: Int = DocumentImportLogic.MAX_IMAGE_DIMENSION_PX
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val sourceBitmap = decodeDownscaledBitmap(context, uriOrPath, maxDimensionPx) ?: return@runCatching null
            val exifRotation = readExifRotation(context, uriOrPath)
            val totalRotation = ((exifRotation + rotationDegrees) % 360 + 360) % 360

            val rotated = if (totalRotation != 0) {
                val matrix = Matrix().apply { postRotate(totalRotation.toFloat()) }
                Bitmap.createBitmap(sourceBitmap, 0, 0, sourceBitmap.width, sourceBitmap.height, matrix, true).also {
                    if (it !== sourceBitmap) sourceBitmap.recycle()
                }
            } else {
                sourceBitmap
            }

            val normCrop = cropRect.normalized()
            val cropped = if (!normCrop.isFullFrame) {
                val x = (normCrop.left * rotated.width).roundToInt().coerceIn(0, rotated.width - 1)
                val y = (normCrop.top * rotated.height).roundToInt().coerceIn(0, rotated.height - 1)
                val w = ((normCrop.right - normCrop.left) * rotated.width).roundToInt().coerceIn(1, rotated.width - x)
                val h = ((normCrop.bottom - normCrop.top) * rotated.height).roundToInt().coerceIn(1, rotated.height - y)
                Bitmap.createBitmap(rotated, x, y, w, h).also {
                    if (it !== rotated) rotated.recycle()
                }
            } else {
                rotated
            }

            val outFile = File(workDir(context), "ocr_img_${UUID.randomUUID()}.jpg")
            outFile.outputStream().use { out ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            cropped.recycle()
            outFile.takeIf { it.exists() && it.length() > 0L }
        }.getOrNull()
    }

    suspend fun inspectPdf(context: Context, uri: Uri): PdfInspectResult = withContext(Dispatchers.IO) {
        try {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext PdfInspectResult.Error("Unable to open PDF file.")
            pfd.use {
                val renderer = PdfRenderer(it)
                renderer.use { r ->
                    val rawCount = r.pageCount
                    if (rawCount <= 0) {
                        return@withContext PdfInspectResult.Error("PDF contains 0 readable pages.")
                    }
                    PdfInspectResult.Ok(DocumentImportLogic.computePdfPagePlan(rawCount))
                }
            }
        } catch (_: SecurityException) {
            PdfInspectResult.Error("This PDF is password-protected and cannot be opened.")
        } catch (e: Exception) {
            PdfInspectResult.Error("Could not read PDF (${e.localizedMessage ?: "corrupt or unsupported file"}). ")
        }
    }

    suspend fun renderPdfPages(
        context: Context,
        uri: Uri,
        maxPages: Int = DocumentImportLogic.MAX_PDF_PAGES,
        maxDimensionPx: Int = DocumentImportLogic.MAX_IMAGE_DIMENSION_PX,
        onProgress: (PdfRenderProgress) -> Unit = {}
    ): PdfRenderResult = withContext(Dispatchers.IO) {
        try {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext PdfRenderResult.Error("Unable to open PDF file.")
            pfd.use {
                val renderer = PdfRenderer(it)
                renderer.use { r ->
                    val rawCount = r.pageCount
                    if (rawCount <= 0) {
                        return@withContext PdfRenderResult.Error("PDF contains 0 readable pages.")
                    }
                    val plan = DocumentImportLogic.computePdfPagePlan(rawCount, maxPages)
                    val files = ArrayList<File>(plan.cappedPages)
                    val dir = workDir(context)
                    for (idx in 0 until plan.cappedPages) {
                        onProgress(
                            PdfRenderProgress(
                                currentPage = idx + 1,
                                totalRawPages = plan.rawPageCount,
                                cappedPages = plan.cappedPages,
                                isTruncated = plan.isTruncated
                            )
                        )
                        val page = r.openPage(idx)
                        try {
                            val longest = max(page.width, page.height).coerceAtLeast(1)
                            val scale = (maxDimensionPx.toFloat() / longest.toFloat()).coerceAtMost(2.5f)
                            val targetW = (page.width * scale).roundToInt().coerceAtLeast(1)
                            val targetH = (page.height * scale).roundToInt().coerceAtLeast(1)
                            val bmp = createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            try {
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val outFile = File(dir, "pdf_p${idx + 1}_${UUID.randomUUID()}.jpg")
                                outFile.outputStream().use { out ->
                                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                                }
                                if (outFile.exists() && outFile.length() > 0L) {
                                    files.add(outFile)
                                }
                            } finally {
                                bmp.recycle()
                            }
                        } finally {
                            page.close()
                        }
                    }
                    if (files.isEmpty()) {
                        PdfRenderResult.Error("Failed to render any PDF pages.")
                    } else {
                        PdfRenderResult.Success(files, plan)
                    }
                }
            }
        } catch (_: SecurityException) {
            PdfRenderResult.Error("This PDF is password-protected and cannot be opened.")
        } catch (e: Exception) {
            PdfRenderResult.Error("Could not render PDF (${e.localizedMessage ?: "corrupt or unsupported file"}). ")
        }
    }

    suspend fun runMlKitOcr(context: Context, imageFile: File): OcrResult {
        val bmp = withContext(Dispatchers.IO) {
            decodeDownscaledBitmap(context, imageFile.absolutePath, DocumentImportLogic.MAX_IMAGE_DIMENSION_PX)
        } ?: return OcrResult.Unavailable("Could not decode image for OCR.")

        return suspendCancellableCoroutine { cont ->
            try {
                val image = InputImage.fromBitmap(bmp, 0)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        bmp.recycle()
                        val normalized = DocumentImportLogic.normalizeOcrText(visionText.text)
                        if (cont.isActive) {
                            if (normalized.isBlank()) cont.resume(OcrResult.Empty)
                            else cont.resume(OcrResult.Success(normalized))
                        }
                    }
                    .addOnFailureListener { err ->
                        bmp.recycle()
                        if (cont.isActive) {
                            val mlCode = (err as? MlKitException)?.errorCode
                            val msg = err.localizedMessage ?: "ML Kit OCR unavailable"
                            val isUnavailable = mlCode == MlKitException.UNAVAILABLE ||
                                mlCode == MlKitException.MODEL_HASH_MISMATCH ||
                                msg.contains("unavailable", ignoreCase = true) ||
                                msg.contains("module", ignoreCase = true) ||
                                msg.contains("waiting", ignoreCase = true) ||
                                msg.contains("play services", ignoreCase = true)
                            if (isUnavailable) {
                                cont.resume(OcrResult.Unavailable(msg))
                            } else {
                                cont.resume(OcrResult.Unavailable(msg))
                            }
                        }
                    }
            } catch (e: Exception) {
                bmp.recycle()
                if (cont.isActive) {
                    cont.resume(OcrResult.Unavailable(e.localizedMessage ?: "ML Kit OCR unavailable"))
                }
            }
        }
    }

    suspend fun extractQuestionsFromText(
        context: Context,
        config: ByokConfig,
        normalizedOcrText: String,
        purpose: DocumentImportPurpose,
        subjectHint: String
    ): ExtractionCallResult {
        if (!config.isConfigured) {
            return ExtractionCallResult.NeedsSetup("No BYOK API key configured. OCR text saved to Pending queue.")
        }
        val systemPrompt = buildExtractionSystemPrompt(purpose, subjectHint)
        val userPrompt = buildString {
            append("Extract all exam/practice questions present in the OCR text below.\n")
            append("Subject hint: ").append(subjectHint.ifBlank { "General" }).append("\n\n")
            append("OCR TEXT:\n")
            append(normalizedOcrText.take(24_000))
        }
        val response = AiRestClient.generateStructuredJson(
            config = config,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            maxOutputTokens = 4096
        )
        return handleAiExtractionResponse(context, response, subjectHint)
    }

    /**
     * User-approved Gemini Vision fallback when ML Kit OCR is unavailable.
     * Never call without explicit user approval in the UI.
     */
    suspend fun extractQuestionsFromImageVision(
        context: Context,
        config: ByokConfig,
        imageFile: File,
        purpose: DocumentImportPurpose,
        subjectHint: String
    ): ExtractionCallResult {
        if (!config.isConfigured) {
            return ExtractionCallResult.NeedsSetup("No BYOK API key configured.")
        }
        val bytes = withContext(Dispatchers.IO) {
            runCatching { imageFile.readBytes() }.getOrNull()
        } ?: return ExtractionCallResult.Error("Unable to read image file.")

        val systemPrompt = buildExtractionSystemPrompt(purpose, subjectHint)
        val userPrompt = "Read this study sheet/question image and extract all questions into the strict JSON schema. Subject hint: ${subjectHint.ifBlank { "General" }}."
        val response = AiRestClient.generateStructuredJsonWithImage(
            config = config,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            jpegBytes = bytes,
            maxOutputTokens = 4096
        )
        return handleAiExtractionResponse(context, response, subjectHint)
    }

    private suspend fun handleAiExtractionResponse(
        context: Context,
        response: app.omkar.lockedin.nativeui.ai.AiRestResponse,
        subjectHint: String
    ): ExtractionCallResult {
        if (!response.ok) {
            return if (AiOfflinePolicy.isOffline(response)) {
                ExtractionCallResult.Offline(AiOfflinePolicy.NEEDS_INTERNET)
            } else {
                ExtractionCallResult.Error(AiOfflinePolicy.messageFor(response, "Extraction failed."))
            }
        }
        return when (val parsed = DocumentImportLogic.parseExtractedQuestionsJson(
            rawJson = response.text,
            defaultSubject = subjectHint.ifBlank { "General" }
        )) {
            is ExtractionParseResult.Failure -> ExtractionCallResult.Error(parsed.reason)
            is ExtractionParseResult.Success -> {
                val (existingPyqs, existingMistakes) = withContext(Dispatchers.IO) {
                    val pyqs = runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(emptyList())
                    val mistakes = runCatching { StudyHistoryStore.getAllFlaggedMistakes(context).mistakes }.getOrDefault(emptyList())
                    pyqs to mistakes
                }
                val deduped = DocumentImportLogic.detectDuplicates(parsed.questions, existingPyqs, existingMistakes)
                ExtractionCallResult.Success(deduped, parsed.warnings)
            }
        }
    }

    private fun buildExtractionSystemPrompt(purpose: DocumentImportPurpose, subjectHint: String): String = """
        You are a strict academic question extractor for JEE/NEET/Board study sheets (${purpose.label}).
        Return ONLY valid JSON: {"questions": [ ... ]} where each item has:
        - "q": string (exact question text)
        - "opts": array of up to 4 strings for options A, B, C, D (leave [] or only the options actually present; NEVER invent missing options)
        - "ans": "A" | "B" | "C" | "D" | "" (ONLY set A/B/C/D if the answer is explicitly stated in the text/key; NEVER guess or invent an answer—use "" if unknown)
        - "subject": string (e.g. Physics, Chemistry, Maths, Biology, or "$subjectHint")
        - "chapter": string (concise chapter name if identifiable, else "General")
        - "exam": string (e.g. "JEE Main", "JEE Advanced", "NEET", "DPP", or "Reference")
        - "difficulty": "easy" | "medium" | "hard"
        - "solution": string (brief solution if present or clearly derivable, else "")
        - "trap": string (key exam trap if relevant, else "")
        Never fabricate questions or options that are not in the source.
    """.trimIndent()

    private fun decodeDownscaledBitmap(context: Context, uriOrPath: String, maxDimensionPx: Int): Bitmap? {
        val file = File(uriOrPath)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (file.exists() && file.isFile) {
            BitmapFactory.decodeFile(file.absolutePath, bounds)
        } else {
            val uri = uriOrPath.toUri()
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDimensionPx * 2 || bounds.outHeight / sample > maxDimensionPx * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = if (file.exists() && file.isFile) {
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } else {
            val uri = uriOrPath.toUri()
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } ?: return null

        val longest = max(decoded.width, decoded.height)
        if (longest <= maxDimensionPx) return decoded
        val ratio = maxDimensionPx.toFloat() / longest.toFloat()
        val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
        return decoded.scale(targetW, targetH, true).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    private fun readExifRotation(context: Context, uriOrPath: String): Int {
        return runCatching {
            val file = File(uriOrPath)
            val exif = if (file.exists() && file.isFile) {
                ExifInterface(file.absolutePath)
            } else {
                context.contentResolver.openInputStream(uriOrPath.toUri())?.use { ExifInterface(it) }
            } ?: return@runCatching 0
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
    }
}
