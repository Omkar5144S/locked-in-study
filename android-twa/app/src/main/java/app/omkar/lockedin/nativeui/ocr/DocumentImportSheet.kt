package app.omkar.lockedin.nativeui.ocr
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.net.toUri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.File

private enum class ImportStage {
    SOURCE,
    CROP_ROTATE,
    OCR_TEXT,
    REVIEW,
    PRACTICE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DocumentImportSheet(
    purpose: DocumentImportPurpose,
    defaultSubject: String = "Physics",
    onDismiss: () -> Unit,
    onPyqCommitted: (Int) -> Unit = {},
    onSendToAiTutor: (question: String, subject: String) -> Unit = { _, _ -> },
    onMistakeLogged: (Int) -> Unit = {},
    initialShareUri: String? = null,
    initialShareIsPdf: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var stage by remember { mutableStateOf(ImportStage.SOURCE) }
    var isBusy by remember { mutableStateOf(false) }
    var busyMessage by remember { mutableStateOf("") }
    var pdfProgress by remember { mutableStateOf<PdfRenderProgress?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    // Image crop/rotate state
    var pendingRawImagePathOrUri by remember { mutableStateOf<String?>(null) }
    var pendingProcessedImageFile by remember { mutableStateOf<File?>(null) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var cropRect by remember { mutableStateOf(CropRect()) }
    var sourceLabel by remember { mutableStateOf("Document") }

    // OCR + AI Extraction state
    var ocrText by remember { mutableStateOf("") }
    var mlKitUnavailable by remember { mutableStateOf(false) }
    var activePendingId by remember { mutableStateOf<String?>(null) }
    var pendingQueue by remember { mutableStateOf(PendingExtractionStore.list(context)) }

    // Review state
    var drafts by remember { mutableStateOf<List<ExtractedQuestionDraft>>(emptyList()) }
    var editingDraftId by remember { mutableStateOf<String?>(null) }

    // Camera temp URI
    var cameraTempFile by remember { mutableStateOf<File?>(null) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    fun refreshPending() {
        pendingQueue = PendingExtractionStore.list(context)
    }

    fun startImageCrop(uriOrPath: String, label: String) {
        errorMessage = null
        statusMessage = null
        mlKitUnavailable = false
        pendingRawImagePathOrUri = uriOrPath
        sourceLabel = label
        rotationDeg = 0
        cropRect = CropRect()
        stage = ImportStage.CROP_ROTATE
        scope.launch {
            isBusy = true
            busyMessage = "Preparing image preview..."
            pendingProcessedImageFile = DocumentImportPipeline.processImageForOcr(
                context = context,
                uriOrPath = uriOrPath,
                rotationDegrees = 0,
                cropRect = CropRect()
            )
            isBusy = false
            busyMessage = ""
        }
    }

    fun updateImagePreview(newRot: Int, newCrop: CropRect) {
        val raw = pendingRawImagePathOrUri ?: return
        rotationDeg = newRot
        cropRect = newCrop.normalized()
        scope.launch {
            isBusy = true
            busyMessage = "Applying rotate/crop..."
            pendingProcessedImageFile = DocumentImportPipeline.processImageForOcr(
                context = context,
                uriOrPath = raw,
                rotationDegrees = rotationDeg,
                cropRect = cropRect
            )
            isBusy = false
            busyMessage = ""
        }
    }

    fun runOcrOnProcessedImage() {
        val file = pendingProcessedImageFile ?: return
        scope.launch {
            isBusy = true
            busyMessage = "Scanning text with on-device ML Kit OCR..."
            errorMessage = null
            mlKitUnavailable = false
            when (val res = DocumentImportPipeline.runMlKitOcr(context, file)) {
                is OcrResult.Success -> {
                    ocrText = res.normalizedText
                    stage = ImportStage.OCR_TEXT
                }
                is OcrResult.Empty -> {
                    ocrText = ""
                    mlKitUnavailable = false
                    errorMessage = "No readable text found. Try rotating/cropping closer or use Gemini Vision below."
                    mlKitUnavailable = true
                    stage = ImportStage.OCR_TEXT
                }
                is OcrResult.Unavailable -> {
                    ocrText = ""
                    mlKitUnavailable = true
                    errorMessage = "On-device ML Kit OCR unavailable (${res.reason}). You can approve direct Gemini Vision below."
                    stage = ImportStage.OCR_TEXT
                }
            }
            isBusy = false
            busyMessage = ""
        }
    }

    fun runGeminiExtractionFromOcr() {
        val cleanText = DocumentImportLogic.normalizeOcrText(ocrText)
        if (cleanText.isBlank()) {
            errorMessage = "OCR text is empty."
            return
        }
        scope.launch {
            val config = ByokVault.getConfigAsync(context)
            isBusy = true
            busyMessage = "Extracting structured questions via Gemini..."
            errorMessage = null
            when (val res = DocumentImportPipeline.extractQuestionsFromText(
                context = context,
                config = config,
                normalizedOcrText = cleanText,
                purpose = purpose,
                subjectHint = defaultSubject
            )) {
                is ExtractionCallResult.Success -> {
                    activePendingId?.let { PendingExtractionStore.remove(context, it) }
                    activePendingId = null
                    refreshPending()
                    drafts = res.drafts
                    statusMessage = res.warnings.take(2).joinToString(" ").takeIf { it.isNotBlank() }
                    stage = ImportStage.REVIEW
                }
                is ExtractionCallResult.NeedsSetup, is ExtractionCallResult.Offline -> {
                    val msg = if (res is ExtractionCallResult.NeedsSetup) res.message else (res as ExtractionCallResult.Offline).message
                    if (activePendingId == null) {
                        val saved = PendingExtractionStore.enqueue(
                            context = context,
                            purpose = purpose,
                            sourceLabel = sourceLabel,
                            rawOcrText = cleanText,
                            subjectHint = defaultSubject,
                            photoPath = pendingProcessedImageFile?.absolutePath
                        )
                        activePendingId = saved.id
                        refreshPending()
                    }
                    errorMessage = "$msg Saved raw OCR text to Pending Extraction queue (no fake questions generated)."
                }
                is ExtractionCallResult.Error -> {
                    errorMessage = res.message
                }
            }
            isBusy = false
            busyMessage = ""
        }
    }

    fun runApprovedVisionFallback() {
        val file = pendingProcessedImageFile ?: return
        scope.launch {
            val config = ByokVault.getConfigAsync(context)
            isBusy = true
            busyMessage = "Sending approved image to Gemini Vision..."
            errorMessage = null
            when (val res = DocumentImportPipeline.extractQuestionsFromImageVision(
                context = context,
                config = config,
                imageFile = file,
                purpose = purpose,
                subjectHint = defaultSubject
            )) {
                is ExtractionCallResult.Success -> {
                    drafts = res.drafts
                    statusMessage = res.warnings.take(2).joinToString(" ").takeIf { it.isNotBlank() }
                    stage = ImportStage.REVIEW
                }
                is ExtractionCallResult.NeedsSetup -> errorMessage = res.message
                is ExtractionCallResult.Offline -> errorMessage = "${res.message} — cannot run Gemini Vision offline."
                is ExtractionCallResult.Error -> errorMessage = res.message
            }
            isBusy = false
            busyMessage = ""
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = cameraTempFile
        if (ok && f != null && f.exists() && f.length() > 0L) {
            startImageCrop(f.absolutePath, "Camera Photo")
        } else {
            f?.delete()
        }
        cameraTempFile = null
        cameraTempUri = null
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (file, uri) = DocumentImportPipeline.createCameraCaptureUri(context)
            cameraTempFile = file
            cameraTempUri = uri
            cameraLauncher.launch(uri)
        } else {
            errorMessage = "Camera permission denied. Use Gallery or PDF instead."
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Gallery Image"
            startImageCrop(uri.toString(), name)
        }
    }

    fun startPdfImport(uri: Uri) {
        scope.launch {
            isBusy = true
            errorMessage = null
            statusMessage = null
            pdfProgress = null
            busyMessage = "Inspecting PDF..."
            when (val inspect = DocumentImportPipeline.inspectPdf(context, uri)) {
                is PdfInspectResult.Error -> {
                    errorMessage = inspect.message
                    isBusy = false
                    busyMessage = ""
                }
                is PdfInspectResult.Ok -> {
                    val plan = inspect.plan
                    val capNote = if (plan.isTruncated) {
                        "PDF has ${plan.rawPageCount} pages; capped to first ${plan.cappedPages} pages."
                    } else null
                    when (val rendered = DocumentImportPipeline.renderPdfPages(
                        context = context,
                        uri = uri,
                        onProgress = { p ->
                            pdfProgress = p
                            busyMessage = "Rendering page ${p.currentPage} of ${p.cappedPages}..."
                        }
                    )) {
                        is PdfRenderResult.Error -> {
                            errorMessage = rendered.message
                        }
                        is PdfRenderResult.Success -> {
                            val combined = StringBuilder()
                            var unavailableReason: String? = null
                            rendered.pageFiles.forEachIndexed { idx, pageFile ->
                                busyMessage = "OCR scanning page ${idx + 1} of ${rendered.pageFiles.size}..."
                                pdfProgress = PdfRenderProgress(idx + 1, plan.rawPageCount, rendered.pageFiles.size, plan.isTruncated)
                                when (val ocrRes = DocumentImportPipeline.runMlKitOcr(context, pageFile)) {
                                    is OcrResult.Success -> {
                                        if (combined.isNotEmpty()) combined.append("\n\n")
                                        combined.append("--- Page ${idx + 1} ---\n").append(ocrRes.normalizedText)
                                    }
                                    is OcrResult.Unavailable -> {
                                        unavailableReason = ocrRes.reason
                                    }
                                    is OcrResult.Empty -> Unit
                                }
                            }
                            pdfProgress = null
                            sourceLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "PDF Document"
                            pendingProcessedImageFile = rendered.pageFiles.firstOrNull()
                            ocrText = combined.toString().trim()
                            statusMessage = capNote
                            if (ocrText.isBlank() && unavailableReason != null) {
                                mlKitUnavailable = true
                                errorMessage = "ML Kit OCR unavailable ($unavailableReason). You can approve Gemini Vision on page 1 or retry later."
                            } else if (ocrText.isBlank()) {
                                errorMessage = "No readable text found in rendered PDF pages."
                            }
                            stage = ImportStage.OCR_TEXT
                        }
                    }
                    pdfProgress = null
                    isBusy = false
                    busyMessage = ""
                }
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        startPdfImport(uri)
    }

    // T4: Jump straight into crop/OCR when opened from a shared image or PDF URI.
    LaunchedEffect(initialShareUri) {
        val raw = initialShareUri
        if (raw.isNullOrBlank()) return@LaunchedEffect
        if (initialShareIsPdf) {
            startPdfImport(raw.toUri())
        } else {
            startImageCrop(raw, "Shared image")
        }
    }

    var sheetEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { sheetEntered = true }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianBg,
        contentColor = TextPrimary
    ) {
        app.omkar.lockedin.nativeui.ui.theme.SheetSlideEntry(visible = sheetEntered) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (stage != ImportStage.SOURCE) {
                        IconButton(
                            onClick = {
                                stage = when (stage) {
                                    ImportStage.PRACTICE -> ImportStage.REVIEW
                                    ImportStage.REVIEW -> ImportStage.OCR_TEXT
                                    ImportStage.OCR_TEXT -> if (pendingRawImagePathOrUri != null) ImportStage.CROP_ROTATE else ImportStage.SOURCE
                                    ImportStage.CROP_ROTATE -> ImportStage.SOURCE
                                    ImportStage.SOURCE -> ImportStage.SOURCE
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                    }
                    Column {
                        Text(
                            text = purpose.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (stage) {
                                ImportStage.SOURCE -> "Capture photo, gallery image, or PDF (max 10 pages)"
                                ImportStage.CROP_ROTATE -> "Rotate & crop before OCR"
                                ImportStage.OCR_TEXT -> "Review OCR text & extract questions"
                                ImportStage.REVIEW -> "Review, edit & confirm before saving"
                                ImportStage.PRACTICE -> "Instant Practice"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close importer", tint = TextSecondary)
                }
            }

            if (isBusy) {
                Surface(
                    color = LocalLockedInPalette.current.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright)
                            Text(busyMessage.ifBlank { "Working..." }, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        pdfProgress?.let { p ->
                            LinearProgressIndicator(
                                progress = { p.progressFraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                                trackColor = SlateElevated
                            )
                        }
                    }
                }
            }

            errorMessage?.let { err ->
                Surface(
                    color = CrimsonAlert.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, CrimsonAlert.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                ) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(18.dp)) // decorative
                        Text(err, style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
                    }
                }
            }

            statusMessage?.let { info ->
                Surface(
                    color = EmeraldDim.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, EmeraldFocus.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                ) {
                    Text(info, style = MaterialTheme.typography.bodySmall, color = EmeraldFocus, modifier = Modifier.padding(10.dp))
                }
            }

            when (stage) {
                ImportStage.SOURCE -> {
                    // Explicit Gemini privacy/BYOK disclosure
                    Surface(
                        color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, LocalLockedInPalette.current.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = "Privacy & BYOK: OCR runs locally on-device. Data is only sent to Gemini (using your BYOK key) when you explicitly tap Extract Questions or approve Vision fallback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                if (hasCam) {
                                    val (file, uri) = DocumentImportPipeline.createCameraCaptureUri(context)
                                    cameraTempFile = file
                                    cameraTempUri = uri
                                    cameraLauncher.launch(uri)
                                } else {
                                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
                            Spacer(Modifier.width(4.dp))
                            Text("Camera", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
                            Spacer(Modifier.width(4.dp))
                            Text("Gallery", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { pdfLauncher.launch("application/pdf") },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (pendingQueue.isNotEmpty()) {
                        Text(
                            text = "Pending Extractions (${pendingQueue.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberStreak,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(pendingQueue, key = { _, it -> it.id }) { _, item ->
                                Surface(
                                    color = LocalLockedInPalette.current.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "${item.sourceLabel} • Pending extraction",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = AmberStreak,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.rawOcrText.replace('\n', ' ').take(90),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                activePendingId = item.id
                                                ocrText = item.rawOcrText
                                                sourceLabel = item.sourceLabel
                                                pendingProcessedImageFile = item.photoPath?.let(::File)?.takeIf { it.exists() }
                                                stage = ImportStage.OCR_TEXT
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = "Retry pending extraction", tint = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright)
                                        }
                                        IconButton(
                                            onClick = {
                                                PendingExtractionStore.remove(context, item.id)
                                                refreshPending()
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete pending item", tint = TextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ImportStage.CROP_ROTATE -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val bmp = remember(pendingProcessedImageFile?.absolutePath) {
                            pendingProcessedImageFile?.let { f ->
                                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                BitmapFactory.decodeFile(f.absolutePath, bounds)
                                var sample = 1
                                while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) {
                                    sample *= 2
                                }
                                BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                            }
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Cropped document preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(LocalLockedInPalette.current.surface),
                                contentScale = ContentScale.Fit
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { updateImagePreview((rotationDeg + 90) % 360, cropRect) },
                                enabled = !isBusy
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
                                Spacer(Modifier.width(4.dp))
                                Text("Rotate 90°", maxLines = 1, softWrap = false)
                            }
                            FilterChip(
                                selected = cropRect.isFullFrame,
                                onClick = { updateImagePreview(rotationDeg, CropRect(0f, 0f, 1f, 1f)) },
                                label = { Text("Full") }
                            )
                            FilterChip(
                                selected = !cropRect.isFullFrame && cropRect.bottom <= 0.56f,
                                onClick = { updateImagePreview(rotationDeg, CropRect(0f, 0f, 1f, 0.52f)) },
                                label = { Text("Top Half") }
                            )
                            FilterChip(
                                selected = !cropRect.isFullFrame && cropRect.top >= 0.44f,
                                onClick = { updateImagePreview(rotationDeg, CropRect(0f, 0.48f, 1f, 1f)) },
                                label = { Text("Bottom Half") }
                            )
                        }

                        Text("Vertical Crop Window", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Top", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(46.dp))
                            Slider(
                                value = cropRect.top,
                                onValueChange = { newTop ->
                                    updateImagePreview(rotationDeg, cropRect.copy(top = newTop.coerceAtMost(cropRect.bottom - 0.1f)))
                                },
                                valueRange = 0f..0.85f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Bottom", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(46.dp))
                            Slider(
                                value = cropRect.bottom,
                                onValueChange = { newBottom ->
                                    updateImagePreview(rotationDeg, cropRect.copy(bottom = newBottom.coerceAtLeast(cropRect.top + 0.1f)))
                                },
                                valueRange = 0.15f..1f,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Button(
                            onClick = { runOcrOnProcessedImage() },
                            enabled = !isBusy && pendingProcessedImageFile != null,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary)
                        ) {
                            Text("Scan Text (Offline ML Kit OCR)", maxLines = 1, softWrap = false)
                        }
                    }
                }

                ImportStage.OCR_TEXT -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = ocrText,
                            onValueChange = { ocrText = it },
                            label = { Text("Normalized OCR Text (editable)") },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 260.dp),
                            maxLines = 12
                        )

                        Text(
                            text = "Tapping Extract sends only the text above to Gemini using your BYOK key.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )

                        Button(
                            onClick = { runGeminiExtractionFromOcr() },
                            enabled = !isBusy && ocrText.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary)
                        ) {
                            Text("Extract Questions with Gemini", maxLines = 1, softWrap = false)
                        }

                        if (mlKitUnavailable && pendingProcessedImageFile != null) {
                            OutlinedButton(
                                onClick = { runApprovedVisionFallback() },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Approve & Send Image to Gemini Vision", maxLines = 1, softWrap = false)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val clean = DocumentImportLogic.normalizeOcrText(ocrText)
                                if (clean.isNotBlank()) {
                                    PendingExtractionStore.enqueue(
                                        context = context,
                                        purpose = purpose,
                                        sourceLabel = sourceLabel,
                                        rawOcrText = clean,
                                        subjectHint = defaultSubject,
                                        photoPath = pendingProcessedImageFile?.absolutePath
                                    )
                                    refreshPending()
                                    Toast.makeText(context, "Saved to Pending Extraction queue", Toast.LENGTH_SHORT).show()
                                    stage = ImportStage.SOURCE
                                }
                            },
                            enabled = !isBusy && ocrText.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save as Pending (Extract Later)", maxLines = 1, softWrap = false)
                        }
                    }
                }

                ImportStage.REVIEW -> {
                    val accepted = DocumentImportLogic.acceptedDrafts(drafts)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${accepted.size} of ${drafts.size} selected",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { drafts = DocumentImportLogic.acceptAllNonDuplicates(drafts) }) {
                                Text("Keep Unique", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { drafts = DocumentImportLogic.rejectAll(drafts) }) {
                                Text("Clear", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(drafts, key = { _, it -> it.id }) { idx, draft ->
                            val isEditing = editingDraftId == draft.id
                            Surface(
                                color = LocalLockedInPalette.current.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        when {
                                            draft.duplicateMatch != null -> AmberStreak.copy(alpha = 0.6f)
                                            draft.isAccepted -> EmeraldFocus.copy(alpha = 0.5f)
                                            else -> SlateBorder
                                        },
                                        RoundedCornerShape(12.dp)
                                    )
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = draft.isAccepted,
                                            onCheckedChange = { drafts = DocumentImportLogic.toggleAccept(drafts, draft.id) }
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = "Q${idx + 1} • ${draft.subject} • ${draft.chapter}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = if (draft.isAnswerConfirmed) "Ans: ${draft.ansLetter}" else "Ans: Unconfirmed",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (draft.isAnswerConfirmed) EmeraldFocus else AmberStreak
                                                )
                                                if (!draft.hasFourOptions) {
                                                    Text(
                                                        text = "• ${draft.opts.size}/4 opts",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = AmberStreak
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(onClick = { editingDraftId = if (isEditing) null else draft.id }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit extracted question", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    draft.duplicateMatch?.let { dup ->
                                        Text(
                                            text = "Possible duplicate in ${dup.sourceLabel} (${(dup.similarity * 100).toInt()}% match)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberStreak
                                        )
                                    }

                                    if (!isEditing) {
                                        Text(draft.q, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                        draft.opts.forEachIndexed { oIdx, opt ->
                                            val letter = ('A' + oIdx)
                                            val isAns = draft.ansIndex == oIdx
                                            Text(
                                                text = "$letter) $opt",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isAns) EmeraldFocus else TextSecondary,
                                                fontWeight = if (isAns) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        }
                                    } else {
                                        OutlinedTextField(
                                            value = draft.q,
                                            onValueChange = { v -> drafts = DocumentImportLogic.updateDraft(drafts, draft.id) { it.copy(q = v) } },
                                            label = { Text("Question") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        val paddedOpts = List(4) { i -> draft.opts.getOrElse(i) { "" } }
                                        paddedOpts.forEachIndexed { oIdx, optVal ->
                                            val letter = ('A' + oIdx).toString()
                                            OutlinedTextField(
                                                value = optVal,
                                                onValueChange = { v ->
                                                    val next = paddedOpts.toMutableList().apply { set(oIdx, v) }
                                                        .dropLastWhile { it.isBlank() }
                                                    drafts = DocumentImportLogic.updateDraft(drafts, draft.id) { it.copy(opts = next) }
                                                },
                                                label = { Text("Option $letter") },
                                                modifier = Modifier.fillMaxWidth(),
                                                singleLine = true
                                            )
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf<Int?>(0, 1, 2, 3, null).forEach { choice ->
                                                val label = choice?.let { ('A' + it).toString() } ?: "Unconfirmed"
                                                FilterChip(
                                                    selected = draft.ansIndex == choice,
                                                    onClick = { drafts = DocumentImportLogic.updateDraft(drafts, draft.id) { it.copy(ansIndex = choice) } },
                                                    label = { Text(label) }
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = draft.subject,
                                            onValueChange = { v -> drafts = DocumentImportLogic.updateDraft(drafts, draft.id) { it.copy(subject = v) } },
                                            label = { Text("Subject") },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = draft.chapter,
                                            onValueChange = { v -> drafts = DocumentImportLogic.updateDraft(drafts, draft.id) { it.copy(chapter = v) } },
                                            label = { Text("Chapter") },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = draft.solution,
                                            onValueChange = { v -> drafts = DocumentImportLogic.updateDraft(drafts, draft.id) { it.copy(solution = v) } },
                                            label = { Text("Solution (optional)") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = draft.trap,
                                            onValueChange = { v -> drafts = DocumentImportLogic.updateDraft(drafts, draft.id) { it.copy(trap = v) } },
                                            label = { Text("Exam Trap (optional)") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (purpose == DocumentImportPurpose.PYQ_BANK) {
                        Button(
                            onClick = {
                                if (accepted.isEmpty()) {
                                    errorMessage = "Select at least one question to commit."
                                    return@Button
                                }
                                val firstError = accepted.firstNotNullOfOrNull { d ->
                                    DocumentImportLogic.validateForPyqCommit(d)?.let { "${d.q.take(28)}...: $it" }
                                }
                                if (firstError != null) {
                                    errorMessage = firstError
                                    return@Button
                                }
                                val toCommit = accepted.mapNotNull { DocumentImportLogic.toPyqQuestion(it) }
                                val added = PyqBankStore.saveImportedQuestions(context, toCommit)
                                Toast.makeText(context, "Added $added PYQs to local bank", Toast.LENGTH_SHORT).show()
                                onPyqCommitted(added)
                                onDismiss()
                            },
                            enabled = accepted.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus, contentColor = ObsidianBg)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
                            Spacer(Modifier.width(6.dp))
                            Text("Commit ${accepted.size} to PYQ Bank", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { stage = ImportStage.PRACTICE },
                                enabled = accepted.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary)
                            ) {
                                Text("Practice (${accepted.size})", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    val first = accepted.firstOrNull() ?: return@OutlinedButton
                                    val fullPrompt = buildString {
                                        append(first.q)
                                        if (first.opts.isNotEmpty()) {
                                            append("\n")
                                            first.opts.forEachIndexed { idx, opt ->
                                                append("\n").append(('A' + idx)).append(") ").append(opt)
                                            }
                                        }
                                    }
                                    onSendToAiTutor(fullPrompt, first.subject)
                                    onDismiss()
                                },
                                enabled = accepted.isNotEmpty()
                            ) {
                                Text("Solve in AI Tutor", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    val savedPhoto = pendingProcessedImageFile?.let { f ->
                                        StudyHistoryStore.saveCompressedMistakePhoto(context, Uri.fromFile(f))
                                    }
                                    var count = 0
                                    accepted.forEach { d ->
                                        val entry = StudyHistoryStore.logNotebookMistake(
                                            ctx = context,
                                            subject = d.subject,
                                            errorClass = MistakeErrorClass.CONCEPT,
                                            note = DocumentImportLogic.toMistakeNote(d)
                                        )
                                        if (savedPhoto != null) {
                                            StudyHistoryStore.setMistakePhoto(context, entry, savedPhoto)
                                        }
                                        count++
                                    }
                                    Toast.makeText(context, "Saved $count item(s) to Mistake Log", Toast.LENGTH_SHORT).show()
                                    onMistakeLogged(count)
                                    onDismiss()
                                },
                                enabled = accepted.isNotEmpty()
                            ) {
                                Text("Save to Mistake Log", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                ImportStage.PRACTICE -> {
                    val accepted = DocumentImportLogic.acceptedDrafts(drafts)
                    InstantPracticeRunner(
                        questions = accepted,
                        onBackToReview = { stage = ImportStage.REVIEW },
                        onSolveDoubt = { d ->
                            onSendToAiTutor(d.q, d.subject)
                            onDismiss()
                        }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun InstantPracticeRunner(
    questions: List<ExtractedQuestionDraft>,
    onBackToReview: () -> Unit,
    onSolveDoubt: (ExtractedQuestionDraft) -> Unit
) {
    var index by remember { mutableIntStateOf(0) }
    var selectedOpt by remember { mutableStateOf<Int?>(null) }
    val current = questions.getOrNull(index)

    if (current == null) {
        Text("No questions selected for practice.", color = TextSecondary)
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Question ${index + 1} / ${questions.size} • ${current.subject}",
                style = MaterialTheme.typography.labelMedium,
                color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onBackToReview) {
                Text("Edit List", style = MaterialTheme.typography.labelSmall)
            }
        }

        Surface(
            color = LocalLockedInPalette.current.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(current.q, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                if (current.opts.isEmpty()) {
                    Text(
                        text = "No MCQ options extracted — solve as subjective or tap Solve in AI Tutor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberStreak
                    )
                } else {
                    current.opts.forEachIndexed { oIdx, opt ->
                        val isSelected = selectedOpt == oIdx
                        val isCorrect = current.ansIndex == oIdx
                        val borderColor = when {
                            selectedOpt == null -> SlateBorder
                            current.isAnswerConfirmed && isCorrect -> EmeraldFocus
                            isSelected && current.isAnswerConfirmed && !isCorrect -> CrimsonAlert
                            isSelected -> app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                            else -> SlateBorder
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SlateElevated)
                                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                .clickable(enabled = selectedOpt == null) { selectedOpt = oIdx }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${'A' + oIdx}) $opt",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
                if (selectedOpt != null || current.opts.isEmpty()) {
                    if (!current.isAnswerConfirmed) {
                        Text("Answer: Unconfirmed in source document.", style = MaterialTheme.typography.labelSmall, color = AmberStreak)
                    }
                    if (current.solution.isNotBlank()) {
                        Text("Solution: ${current.solution}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    if (current.trap.isNotBlank()) {
                        Text("Exam Trap: ${current.trap}", style = MaterialTheme.typography.bodySmall, color = AmberStreak)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onSolveDoubt(current) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Ask AI Tutor", maxLines = 1, softWrap = false)
            }
            Button(
                onClick = {
                    index = (index + 1) % questions.size
                    selectedOpt = null
                },
                enabled = questions.size > 1,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary)
            ) {
                Text("Next", maxLines = 1, softWrap = false)
            }
        }
    }
}
