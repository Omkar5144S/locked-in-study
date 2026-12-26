package app.omkar.lockedin.nativeui.ui.ai

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.data.db.DoubtMessageEntity
import app.omkar.lockedin.data.db.DoubtThreadEntity
import app.omkar.lockedin.nativeui.ai.AiKeyStore
import app.omkar.lockedin.nativeui.ai.ByokClient
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Milestone H9: Doubt Threads panel (F9).
 * Lists persistent AI doubt threads, supports creating a new thread, and sending follow-ups
 * with the last 6 messages as context.
 */
@Composable
fun DoubtThreadsPanel(
    defaultSubject: String = "General",
    defaultChapter: String = "General",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) {
        (context.applicationContext as? Application)?.getContainer()?.doubtThreadRepository
    }
    var expanded by remember { mutableStateOf(false) }
    var threads by remember { mutableStateOf<List<DoubtThreadEntity>>(emptyList()) }
    var activeThreadId by remember { mutableStateOf<String?>(null) }
    var activeMessages by remember { mutableStateOf<List<DoubtMessageEntity>>(emptyList()) }
    var newThreadTitle by remember { mutableStateOf("") }
    var followUpText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    suspend fun refreshThreads() {
        val r = repo ?: return
        threads = withContext(Dispatchers.IO) { r.listThreads() }
    }

    suspend fun openThread(id: String) {
        val r = repo ?: return
        activeThreadId = id
        activeMessages = withContext(Dispatchers.IO) { r.getThread(id)?.messages.orEmpty() }
    }

    LaunchedEffect(expanded) {
        if (expanded) refreshThreads()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .hapticClickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Doubt Threads (${threads.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = if (expanded) "Hide" else "Open",
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
                fontWeight = FontWeight.Bold
            )
        }
        if (expanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newThreadTitle,
                    onValueChange = { newThreadTitle = it },
                    label = { Text("New thread topic") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = newThreadTitle.isNotBlank() && repo != null,
                    onClick = {
                        val title = newThreadTitle.trim()
                        newThreadTitle = ""
                        scope.launch {
                            val created = withContext(Dispatchers.IO) {
                                repo?.createThread(defaultSubject, defaultChapter, title)
                            }
                            refreshThreads()
                            created?.let { openThread(it.id) }
                        }
                    }
                ) { Text("New") }
            }
            if (threads.isEmpty()) {
                Text(
                    text = "No threads yet. Start one above to keep follow-up context.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                // Milestone G8: pinned Study Partner thread (only when BYOK key configured).
                val hasKey = remember(context) { AiKeyStore(context).activeProvider() != null }
                if (hasKey) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.primary.copy(alpha = 0.16f))
                            .hapticClickable {
                                scope.launch {
                                    val partner = withContext(Dispatchers.IO) { repo?.ensureStudyPartnerThread() }
                                    refreshThreads()
                                    partner?.let { openThread(it.id) }
                                }
                            }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Study Partner (Persistent Coach)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = palette.primary)
                        Text("Knows your weak chapters, streak & exam countdown", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
                threads.filterNot { it.id == app.omkar.lockedin.nativeui.data.DoubtThreadRepository.STUDY_PARTNER_ID }.take(15).forEach { thread ->
                    val revisit = repo?.formatRevisitCallout(thread.lastMessageAt)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.surface2.copy(alpha = 0.45f))
                            .hapticClickable { scope.launch { openThread(thread.id) } }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(thread.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                        Text(
                            text = "${thread.subject} · ${thread.chapter}" + (revisit?.let { " · $it" }.orEmpty()),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }

    val tid = activeThreadId
    if (tid != null) {
        val threadTitle = threads.firstOrNull { it.id == tid }?.title ?: "Doubt Thread"
        GlassAlertDialog(
            onDismissRequest = { activeThreadId = null; errorMsg = null },
            title = { Text(threadTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeMessages.isEmpty()) {
                        Text("Ask your first question below.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        activeMessages.forEach { msg ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (msg.role == "user") palette.primary.copy(alpha = 0.14f)
                                        else palette.surface2.copy(alpha = 0.55f)
                                    )
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = if (msg.role == "user") "You" else "AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(msg.content, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    OutlinedTextField(
                        value = followUpText,
                        onValueChange = { followUpText = it },
                        label = { Text("Follow-up question") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = followUpText.isNotBlank() && !sending && repo != null,
                        onClick = {
                            val q = followUpText.trim()
                            followUpText = ""
                            sending = true
                            errorMsg = null
                            scope.launch {
                                val r = repo ?: return@launch
                                val prompt = r.buildFollowUpPrompt(activeMessages, q)
                                withContext(Dispatchers.IO) { r.addMessage(tid, "user", q) }
                                activeMessages = withContext(Dispatchers.IO) { r.getThread(tid)?.messages.orEmpty() }
                                val res = withContext(Dispatchers.IO) {
                                    val keyStore = AiKeyStore(context)
                                    val provider = keyStore.activeProvider()
                                    if (provider == null) Result.failure(IllegalStateException("No BYOK key configured"))
                                    else ByokClient(keyStore).call(provider, prompt, "You are a concise JEE study tutor.")
                                }
                                res.onSuccess { answer ->
                                    withContext(Dispatchers.IO) { r.addMessage(tid, "assistant", answer) }
                                    activeMessages = withContext(Dispatchers.IO) { r.getThread(tid)?.messages.orEmpty() }
                                    refreshThreads()
                                }.onFailure { err ->
                                    errorMsg = err.message ?: "AI call failed."
                                }
                                sending = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (sending) "Thinking..." else "Send") }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeThreadId = null; errorMsg = null }) { Text("Close") }
            }
        )
    }
}
