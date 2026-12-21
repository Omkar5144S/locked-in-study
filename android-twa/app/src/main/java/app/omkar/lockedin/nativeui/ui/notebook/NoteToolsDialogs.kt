package app.omkar.lockedin.nativeui.ui.notebook
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.nativeui.ai.AiKeyStore
import app.omkar.lockedin.nativeui.ai.ByokClient
import app.omkar.lockedin.nativeui.data.ConceptGraphLogic
import app.omkar.lockedin.nativeui.data.ConceptMapLogic
import app.omkar.lockedin.nativeui.data.NoteStructuringLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Milestone H8: Note Structuring dialog (F8) — BYOK AI markdown outline generator. */
@Composable
fun StructureNoteDialog(
    initialText: String = "",
    onInsertMarkdown: (title: String, markdown: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rawText by remember { mutableStateOf(initialText) }
    var isLoading by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<NoteStructuringLogic.StructuredNote?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Structure note") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Paste rough notes to structure") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = rawText.isNotBlank() && !isLoading,
                    onClick = {
                        isLoading = true
                        errorMsg = null
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                val client = ByokClient(AiKeyStore(context))
                                client.callStructureNote(rawText)
                            }
                            res.onSuccess { preview = it }
                                .onFailure { errorMsg = it.message ?: "Structure failed (check BYOK key)." }
                            isLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (isLoading) "Structuring..." else "Generate outline") }
                errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                preview?.let { note ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(note.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(note.markdown, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            preview?.let { note ->
                TextButton(onClick = {
                    onInsertMarkdown(note.title, note.markdown)
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText(note.title, note.markdown))
                    Toast.makeText(context, "Structured note copied & inserted", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }) { Text("Insert as new note") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/** Milestone H10: Concept Map Builder dialog (F10) — AI tree + ConceptGraph fallback. */
@Composable
fun ConceptMapDialog(
    initialTopic: String = "",
    onSaveMarkdown: (title: String, markdown: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf(initialTopic) }
    var isLoading by remember { mutableStateOf(false) }
    var map by remember { mutableStateOf<ConceptMapLogic.ConceptMap?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate concept map") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic or chapter (e.g. Kinematics)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = topic.isNotBlank() && !isLoading,
                    onClick = {
                        isLoading = true
                        statusMsg = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                val edges = ConceptGraphLogic.loadEdges(context)
                                val client = ByokClient(AiKeyStore(context))
                                client.callConceptMap(topic, edges).getOrElse {
                                    ConceptMapLogic.fallbackFromGraph(topic.lowercase().replace(' ', '_'), edges)
                                }
                            }
                            map = result
                            statusMsg = if (result.nodes.isEmpty()) "No nodes found for '$topic'." else "${result.nodes.size} concepts, ${result.edges.size} links"
                            isLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (isLoading) "Generating..." else "Build map") }
                statusMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                map?.let { m ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(m.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            m.nodes.forEach { n ->
                                Text("• ${n.label}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                            m.edges.forEach { e ->
                                Text("  ${e.from} —(${e.relationship})→ ${e.to}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            map?.let { m ->
                TextButton(onClick = {
                    val md = buildString {
                        appendLine("# ${m.title}")
                        appendLine()
                        m.nodes.forEach { appendLine("- ${it.label}") }
                        if (m.edges.isNotEmpty()) {
                            appendLine()
                            appendLine("## Connections")
                            m.edges.forEach { appendLine("- ${it.from} (${it.relationship}) -> ${it.to}") }
                        }
                    }
                    onSaveMarkdown(m.title, md)
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText(m.title, md))
                    scope.launch(Dispatchers.IO) {
                        val prefs = context.getSharedPreferences(
                            app.omkar.lockedin.nativeui.data.StudyHistoryStore.PREFS_NAME,
                            Context.MODE_PRIVATE
                        )
                        prefs.edit().putString("last_concept_map_md", md).apply()
                    }
                    Toast.makeText(context, "Concept map saved as markdown", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }) { Text("Save to notebook") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/** Milestone G4: Insert Diagram Template picker dialog. */
@Composable
fun DiagramTemplateDialog(
    onTemplateSelected: (app.omkar.lockedin.nativeui.data.DiagramTemplateLibrary.Template) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val templates = remember(context) {
        app.omkar.lockedin.nativeui.data.DiagramTemplateLibrary.load(context)
    }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert diagram template") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (templates.isEmpty()) {
                    Text("No templates available.", style = MaterialTheme.typography.bodySmall)
                } else {
                    templates.forEach { tpl ->
                        Card(
                            onClick = {
                                onTemplateSelected(tpl)
                                Toast.makeText(context, "Template '${tpl.name}' ready", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(tpl.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(tpl.description, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
