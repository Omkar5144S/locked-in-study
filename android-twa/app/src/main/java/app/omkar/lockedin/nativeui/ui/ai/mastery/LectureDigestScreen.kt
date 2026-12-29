package app.omkar.lockedin.nativeui.ui.ai.mastery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
 * Lecture digest from video metadata + timestamped notes (+ optional pasted
 * transcript). Never claims an unavailable transcript was used.
 */
@Composable
fun LectureDigestScreen(
    videoId: String,
    videoTitle: String,
    timestampedNotes: List<Pair<Int, String>>,
    onBack: () -> Unit,
    onOpenDeck: (List<FlashcardDraft>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var transcript by remember { mutableStateOf("") }
    var digest by remember { mutableStateOf<LectureDigest?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val cachedByok by ByokVault.configFlow.collectAsState()
    LaunchedEffect(context) { ByokVault.getConfigAsync(context) }
    val hasKey = cachedByok?.isConfigured == true

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Lecture Digest", style = MaterialTheme.typography.titleLarge)
        Text(videoTitle, style = MaterialTheme.typography.labelMedium)
        Text("${timestampedNotes.size} timestamped notes", style = MaterialTheme.typography.bodySmall)
        if (!hasKey) Text("AI actions need a BYOK key (Settings). Notes stay offline.", style = MaterialTheme.typography.bodyMedium)
        if (busy) CircularProgressIndicator()
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodyMedium)

        timestampedNotes.take(20).forEach { (sec, text) ->
            Text("[${sec}s] $text", style = MaterialTheme.typography.bodySmall)
        }

        OutlinedTextField(
            value = transcript,
            onValueChange = { transcript = it },
            label = { Text("Paste transcript (optional)") },
            modifier = Modifier.fillMaxWidth()
        )
        if (transcript.isBlank()) {
            Text("No transcript provided — digest uses your notes only.", style = MaterialTheme.typography.labelSmall)
        }

        Button(
            enabled = hasKey && !busy,
            onClick = {
                busy = true
                scope.launch {
                    MasteryRepository.digest(
                        context = context,
                        videoId = videoId,
                        videoTitle = videoTitle,
                        notes = timestampedNotes,
                        transcript = transcript.ifBlank { null },
                        transcriptAvailable = transcript.isNotBlank()
                    ).onSuccess { d -> digest = d }
                        .onFailure { status = it.message ?: "Digest failed" }
                    busy = false
                }
            }
        ) { Text("Generate digest") }

        digest?.let { d ->
            Text(
                if (d.transcriptUsed) "Digest built from notes + transcript."
                else "Digest built from your notes only (no transcript used).",
                style = MaterialTheme.typography.labelMedium
            )
            if (d.outline.isNotEmpty()) {
                Text("Outline", style = MaterialTheme.typography.titleSmall)
                d.outline.forEach { line -> Text("• $line", style = MaterialTheme.typography.bodyMedium) }
            }
            if (d.flashcards.isNotEmpty()) {
                Text("Flashcards (${d.flashcards.size})", style = MaterialTheme.typography.titleSmall)
                d.flashcards.forEach { card -> Text("${card.front} -> ${card.back}", style = MaterialTheme.typography.bodySmall) }
                Button(onClick = { onOpenDeck(d.flashcards) }) { Text("Open flashcards") }
            }
            if (d.recallPrompts.isNotEmpty()) {
                Text("Recall prompts", style = MaterialTheme.typography.titleSmall)
                d.recallPrompts.forEach { p -> Text("${p.timestampSec}s • ${p.text}", style = MaterialTheme.typography.bodyMedium) }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Text("Cached per video (${d.videoId.take(12).ifBlank { "local" }}).", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
