package app.omkar.lockedin.nativeui.ui.ai.mastery

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ocr.DocumentImportPipeline
import app.omkar.lockedin.nativeui.ocr.OcrResult
import app.omkar.lockedin.nativeui.ocr.PdfRenderResult
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import kotlinx.coroutines.launch
import java.io.File

/**
 * Universal capture hub: photo/PDF OCR, paste, or type. Raw text is always kept;
 * AI actions stay disabled offline or without a BYOK key (honest setup state).
 */
@Composable
fun CaptureHubScreen(
    onBack: () -> Unit,
    onOpenLesson: (String, String) -> Unit,
    onOpenDeck: (List<FlashcardDraft>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items = remember { mutableStateListOf<PendingCapture>() }
    var typed by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var cameraFile by remember { mutableStateOf<File?>(null) }

    val cachedByok by ByokVault.configFlow.collectAsState()
    LaunchedEffect(context) { ByokVault.getConfigAsync(context) }
    val hasKey = cachedByok?.isConfigured == true
    val aiEnabled = MasteryOfflineQueue.enabled(hasKey, offline = false)

    fun addItem(text: String, source: String, title: String = "") {
        val clean = text.trim()
        if (clean.isBlank()) return
        val item = PendingCapture(
            id = "cap_" + System.currentTimeMillis().toString(36) + "_" + items.size,
            text = clean,
            source = source,
            createdAtMs = System.currentTimeMillis(),
            title = title
        )
        items.add(0, item)
        status = "Captured (${items.size} pending)"
    }

    fun runOcrOnFile(file: File, source: String) {
        busy = true
        scope.launch {
            val processed = DocumentImportPipeline.processImageForOcr(context, file.absolutePath)
            if (processed == null) {
                status = "Could not read that image."
                busy = false
                return@launch
            }
            when (val result = DocumentImportPipeline.runMlKitOcr(context, processed)) {
                is OcrResult.Success -> addItem(result.normalizedText, source)
                is OcrResult.Unavailable -> status = "OCR unavailable: ${result.reason}"
                OcrResult.Empty -> status = "No text found in that image."
            }
            busy = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = cameraFile
        if (ok && file != null && file.exists()) runOcrOnFile(file, "photo")
        else if (!ok) status = "Camera cancelled."
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val processed = DocumentImportPipeline.processImageForOcr(context, uri.toString())
            if (processed == null) {
                status = "Could not read that image."
                busy = false
                return@launch
            }
            when (val result = DocumentImportPipeline.runMlKitOcr(context, processed)) {
                is OcrResult.Success -> addItem(result.normalizedText, "photo")
                is OcrResult.Unavailable -> status = "OCR unavailable: ${result.reason}"
                OcrResult.Empty -> status = "No text found in that image."
            }
            busy = false
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        status = "Reading PDF…"
        scope.launch {
            when (val rendered = DocumentImportPipeline.renderPdfPages(context, uri)) {
                is PdfRenderResult.Success -> {
                    val texts = mutableListOf<String>()
                    rendered.pageFiles.forEachIndexed { index, pageFile ->
                        val r = DocumentImportPipeline.runMlKitOcr(context, pageFile)
                        if (r is OcrResult.Success) texts += "[Page ${index + 1}]\n${r.normalizedText}"
                    }
                    if (texts.isEmpty()) status = "No readable text in PDF pages."
                    else addItem(texts.joinToString("\n\n"), "pdf")
                }
                is PdfRenderResult.Error -> status = rendered.message
            }
            busy = false
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Capture", style = MaterialTheme.typography.titleLarge)
        Text(
            "Photo, PDF, paste, or type. Text stays on this device; AI runs only with your BYOK key.",
            style = MaterialTheme.typography.bodySmall
        )
        if (!hasKey) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "AI actions need a BYOK key (Settings -> AI Key / BYOK). Capture still works offline.",
                    modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        if (busy) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator()
            Text("Working…")
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodyMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val (file, uri) = DocumentImportPipeline.createCameraCaptureUri(context)
                cameraFile = file
                cameraLauncher.launch(uri)
            }) { Text("Photo") }
            OutlinedButton(onClick = { galleryLauncher.launch("image/*") }) { Text("Gallery") }
            OutlinedButton(onClick = { pdfLauncher.launch("application/pdf") }) { Text("PDF") }
        }

        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text("Paste or type text") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { addItem(typed, "typed"); typed = "" },
            enabled = typed.isNotBlank()
        ) { Text("Add capture") }

        if (items.isEmpty()) {
            Text("Nothing captured yet.", style = MaterialTheme.typography.bodyMedium)
        }
        items.forEach { item ->
            CaptureItemCard(
                item = item,
                aiEnabled = aiEnabled,
                onOpenLesson = onOpenLesson,
                onOpenDeck = onOpenDeck,
                onStatus = { status = it }
            )
        }
    }
}

@Composable
private fun CaptureItemCard(
    item: PendingCapture,
    aiEnabled: Boolean,
    onOpenLesson: (String, String) -> Unit,
    onOpenDeck: (List<FlashcardDraft>) -> Unit,
    onStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember(item.id) { mutableStateOf(false) }
    var explanation by remember(item.id) { mutableStateOf("") }
    var practice by remember(item.id) { mutableStateOf<List<PracticeQuestion>>(emptyList()) }
    var busy by remember(item.id) { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                item.title.ifBlank { item.source } + " • ${item.text.length} chars",
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                item.text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Collapse" else "Review full text") }

            if (explanation.isNotBlank()) Text(explanation, style = MaterialTheme.typography.bodyMedium)
            practice.forEach { q ->
                PracticeQuestionBlock(
                    question = q,
                    onWrong = { tag ->
                        val cls = when (tag) {
                            DiagnosticTag.CONCEPT_GAP -> MistakeErrorClass.CONCEPT
                            DiagnosticTag.TRAP_MISREAD -> MistakeErrorClass.MISREAD
                            DiagnosticTag.CALC_SLIP -> MistakeErrorClass.ALGEBRA
                            DiagnosticTag.TIME_PRESSURE -> MistakeErrorClass.TIME_PRESSURE
                            null -> MistakeErrorClass.CONCEPT
                        }
                        StudyHistoryStore.logNotebookMistake(context, "General", cls, "Capture Q: ${q.prompt.take(100)}")
                        RevisionDeckStore.syncMistakeRevisionDeck(context)
                    }
                )
            }
            if (busy) CircularProgressIndicator()

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    enabled = aiEnabled && !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            MasteryRepository.explain(context, item.text)
                                .onSuccess { explanation = it }
                                .onFailure { onStatus(it.message ?: "Explain failed") }
                            busy = false
                        }
                    }
                ) { Text("Explain") }
                OutlinedButton(enabled = aiEnabled && !busy, onClick = {
                    busy = true
                    scope.launch {
                        MasteryRepository.practiceQuestions(context, item.text)
                            .onSuccess { practice = it }
                            .onFailure { onStatus(it.message ?: "Practice generation failed") }
                        busy = false
                    }
                }) { Text("3 practice Qs") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(enabled = aiEnabled && !busy, onClick = {
                    busy = true
                    scope.launch {
                        MasteryRepository.makeFlashcards(context, item.text)
                            .onSuccess { drafts ->
                                onOpenDeck(MasteryDedupe.dedupe(drafts))
                                onStatus("Flashcards ready (${drafts.size})")
                            }
                            .onFailure { onStatus(it.message ?: "Flashcards failed") }
                        busy = false
                    }
                }) { Text("Flashcards") }
                OutlinedButton(onClick = { onOpenLesson(item.text, "General") }) { Text("Guided Lesson") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = {
                    StudyHistoryStore.logNotebookMistake(
                        context, "General", MistakeErrorClass.CONCEPT,
                        "Capture (${item.source}): ${item.text.take(100)}"
                    )
                    RevisionDeckStore.syncMistakeRevisionDeck(context)
                    onStatus("Saved to Mistake Log")
                }) { Text("Save to Mistake Log") }
                TextButton(onClick = {
                    runCatching {
                        NotesStorage.createDeck(context, "Captures", item.title.ifBlank { "Capture ${item.source}" })
                    }
                    onStatus("New note created from capture (text kept above)")
                }) { Text("Save to Notes") }
            }
        }
    }
}

@Composable
private fun PracticeQuestionBlock(question: PracticeQuestion, onWrong: (DiagnosticTag?) -> Unit) {
    var picked by remember(question.id) { mutableStateOf<Int?>(null) }
    var tag by remember(question.id) { mutableStateOf<DiagnosticTag?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(question.prompt, style = MaterialTheme.typography.bodyMedium)
        question.options.forEachIndexed { index, option ->
            val isPicked = picked == index
            OutlinedButton(
                onClick = {
                    picked = index
                    if (index != question.answerIndex) onWrong(tag)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text((if (isPicked && index == question.answerIndex) "✓ " else if (isPicked) "✗ " else "") + option)
            }
        }
        if (picked != null && picked != question.answerIndex) {
            DiagnosticTagChips(selected = tag, onSelect = { tag = it; onWrong(it) })
        }
        if (picked != null) Text(question.explanation, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(2.dp))
    }
}
