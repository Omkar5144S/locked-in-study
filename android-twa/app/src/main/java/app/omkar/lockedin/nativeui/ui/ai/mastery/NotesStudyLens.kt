package app.omkar.lockedin.nativeui.ui.ai.mastery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ai.ByokVault
import kotlinx.coroutines.launch

/**
 * Selection/page actions over the current note: Explain simply, Summary,
 * 5 MCQs, 5 flashcards, Feynman check. Outputs carry note backlinks.
 */
@Composable
fun NotesStudyLens(
    noteId: String,
    noteTitle: String,
    page: Int,
    selectedText: String,
    onBack: () -> Unit,
    onOpenDeck: (List<FlashcardDraft>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var output by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var feynmanInput by remember { mutableStateOf("") }
    var feynmanGaps by remember { mutableStateOf<FeynmanResult?>(null) }

    val cachedByok by ByokVault.configFlow.collectAsState()
    LaunchedEffect(context) { ByokVault.getConfigAsync(context) }
    val hasKey = cachedByok?.isConfigured == true
    val source = selectedText.ifBlank { "(no selection)" }

    fun run(block: suspend () -> Unit) {
        busy = true
        scope.launch {
            runCatching { block() }
                .onFailure { status = it.message ?: "Failed" }
            busy = false
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Study Lens", style = MaterialTheme.typography.titleLarge)
        Text("$noteTitle • page ${page + 1}", style = MaterialTheme.typography.labelMedium)
        if (!hasKey) Text("AI actions need a BYOK key (Settings). Selection stays available offline.", style = MaterialTheme.typography.bodyMedium)
        Text(source, style = MaterialTheme.typography.bodyMedium)
        if (busy) CircularProgressIndicator()
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodyMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(enabled = hasKey && !busy, onClick = {
                run {
                    output = MasteryRepository.explain(context, "Explain simply for a JEE student, with one worked micro-example:\n$source")
                        .getOrThrow()
                }
            }) { Text("Explain simply") }
            OutlinedButton(enabled = hasKey && !busy, onClick = {
                run {
                    output = MasteryRepository.summarizeNotes(context, listOf(page to source)).getOrThrow()
                }
            }) { Text("Summary") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(enabled = hasKey && !busy, onClick = {
                run {
                    val questions = MasteryRepository.practiceQuestions(context, "Make exactly 5 MCQs from:\n$source").getOrThrow()
                    output = questions.mapIndexed { i, q ->
                        "${i + 1}. ${q.prompt}\n" + q.options.mapIndexed { j, o -> "  ${'A' + j}. $o" }.joinToString("\n") +
                            "\nAnswer: ${'A' + q.answerIndex}\n${q.explanation}"
                    }.joinToString("\n\n")
                }
            }) { Text("5 MCQs") }
            OutlinedButton(enabled = hasKey && !busy, onClick = {
                run {
                    val drafts = MasteryRepository.makeFlashcards(context, source).getOrThrow()
                        .map { MasteryDedupe.withBacklink(it, noteId, page, noteTitle) }
                    onOpenDeck(MasteryDedupe.dedupe(drafts))
                    status = "Deck ready (${drafts.size} cards, backlinked to page ${page + 1})"
                }
            }) { Text("5 flashcards") }
        }

        if (output.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(output, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }

        Text("Feynman check — explain it in your own words:", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = feynmanInput,
            onValueChange = { feynmanInput = it },
            label = { Text("Your explanation") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(enabled = hasKey && !busy && feynmanInput.isNotBlank(), onClick = {
            run {
                val result = MasteryRepository.feynman(context, feynmanInput, noteTitle).getOrThrow()
                feynmanGaps = result
                status = if (result.gaps.isEmpty()) "No gaps found. Follow-up: ${result.followUp}"
                else "Gaps: ${result.gaps.joinToString("; ") { it.gap }}"
            }
        }) { Text("Check my explanation") }

        feynmanGaps?.let { result ->
            result.gaps.forEach { gap ->
                Text("• ${gap.gap}\n  ${gap.why}", style = MaterialTheme.typography.bodyMedium)
            }
            Text("Follow-up: ${result.followUp}", style = MaterialTheme.typography.bodyMedium)
            if (result.gaps.isNotEmpty()) {
                Button(onClick = {
                    onOpenDeck(
                        FeynmanSchema.gapsToCards(result, noteId)
                            .map { MasteryDedupe.withBacklink(it, noteId, page, noteTitle) }
                    )
                }) { Text("Turn gaps into flashcards") }
            }
        }
    }
}
