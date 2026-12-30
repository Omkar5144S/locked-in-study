package app.omkar.lockedin.nativeui.ink

import android.content.Context
import android.net.Uri
import androidx.annotation.Keep
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * v3.6.5 G5: Supported OCR language packs matching Tesseract codes.
 */
@Keep
enum class OcrLanguage(val code: String, val label: String) {
    ENG("eng", "English"),
    TUR("tur", "Turkish"),
    HIN("hin", "Hindi"),
    ARA("ara", "Arabic"),
    CHI_SIM("chi_sim", "Chinese (Simplified)"),
    JPN("jpn", "Japanese"),
    KOR("kor", "Korean");

    companion object {
        val ALL_CODES: List<String> = entries.map { it.code }

        fun fromCode(code: String?): OcrLanguage? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }

        /** Parses a `+`-delimited Tesseract language string (e.g. `eng+hin+jpn`). */
        fun parseSpec(spec: String): List<OcrLanguage> {
            val parsed = spec.split('+', ',', ' ')
                .mapNotNull(::fromCode)
                .distinct()
            return parsed.ifEmpty { listOf(ENG) }
        }

        fun formatSpec(languages: List<OcrLanguage>): String =
            languages.distinct().ifEmpty { listOf(ENG) }.joinToString("+") { it.code }
    }
}

/**
 * v3.6.5 G5: Lazy-loaded OCR bridge interface so a Tesseract.js / TessTwo backend can be
 * attached without eagerly inflating startup memory or requiring cloud APIs.
 */
@Keep
interface TesseractOcrBridge {
    fun isLanguageLoaded(language: OcrLanguage): Boolean
    suspend fun recognize(imageBytes: ByteArray, languages: List<OcrLanguage>): String?
}

/**
 * v3.6.5 G5: Offline multi-language OCR coordinator running strictly off the main thread.
 * Uses a lazily attached [TesseractOcrBridge] when available, falling back seamlessly to
 * the bundled on-device [OcrHelper] (ML Kit) with zero cloud requirement.
 */
@Keep
object MultiLangOcrEngine {

    @Volatile
    private var tesseractBridge: TesseractOcrBridge? = null

    fun attachLazyBridge(bridge: TesseractOcrBridge?) {
        tesseractBridge = bridge
    }

    fun supportedLanguages(): List<OcrLanguage> = OcrLanguage.entries

    /** Cleans raw OCR output into compact readable Markdown-safe lines. */
    fun cleanOcrLines(rawText: String?): List<String> {
        if (rawText.isNullOrBlank()) return emptyList()
        return rawText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lines()
            .map { it.trim().replace(Regex("""[ \t]+"""), " ") }
            .filter { it.isNotEmpty() }
    }

    /** Formats extracted OCR lines into an insertable Markdown section (`## OCR Extract`). */
    fun formatAsMarkdownSection(
        rawText: String?,
        languages: List<OcrLanguage> = listOf(OcrLanguage.ENG),
        heading: String = "OCR Extract"
    ): String {
        val lines = cleanOcrLines(rawText)
        val langSpec = OcrLanguage.formatSpec(languages)
        if (lines.isEmpty()) {
            return "## $heading ($langSpec)\n_No readable text detected offline._"
        }
        val body = lines.joinToString("\n")
        return "## $heading ($langSpec)\n$body"
    }

    /** Runs offline OCR on [imageBytes] strictly on [dispatcher] (never main thread). */
    suspend fun recognizeBytesOffline(
        imageBytes: ByteArray,
        languages: List<OcrLanguage> = listOf(OcrLanguage.ENG),
        dispatcher: CoroutineDispatcher = Dispatchers.Default
    ): String? = withContext(dispatcher) {
        if (imageBytes.isEmpty()) return@withContext null
        val bridge = tesseractBridge ?: return@withContext null
        val safeLangs = languages.distinct().ifEmpty { listOf(OcrLanguage.ENG) }
        runCatching { bridge.recognize(imageBytes, safeLangs) }.getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    /** Runs offline "OCR image -> notes" from a content [uri] on IO/Default dispatchers. */
    suspend fun ocrUriToMarkdownSection(
        context: Context,
        uri: Uri,
        languages: List<OcrLanguage> = listOf(OcrLanguage.ENG),
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    ): String = withContext(ioDispatcher) {
        val bridge = tesseractBridge
        val bridgeText = if (bridge != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                runCatching { bridge.recognize(bytes, languages) }.getOrNull()
            } else null
        } else null
        val resolvedText = bridgeText?.takeIf { it.isNotBlank() }
            ?: OcrHelper.recognizeTextFromUri(context, uri)
        formatAsMarkdownSection(resolvedText, languages)
    }
}
