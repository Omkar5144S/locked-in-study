package app.omkar.lockedin.nativeui.ui.placeholders

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.omkar.lockedin.BuildConfig
import app.omkar.lockedin.CrashLogger
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.SigningSha1Helper
import app.omkar.lockedin.nativeui.data.PyqBankLogic
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.PyqQuestion
import app.omkar.lockedin.nativeui.data.YouTubeStudyCatalogStore
import kotlinx.coroutines.launch

@Composable
fun AdminPyqEditorDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var customList by remember { mutableStateOf(PyqBankStore.loadCachedCustom(context)) }
    var editing by remember { mutableStateOf<PyqQuestion?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PyqQuestion?>(null) }
    var statusMsg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        customList = PyqBankStore.syncCustomFromFirestore(context)
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete custom PYQ?", fontWeight = FontWeight.Bold) },
            text = { Text("${target.subject} • ${target.chapter}\n\n${target.q}") },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val res = PyqBankStore.deleteCustomQuestion(context, target.id)
                            busy = false
                            pendingDelete = null
                            res.onSuccess {
                                customList = PyqBankStore.loadCachedCustom(context)
                                statusMsg = "Deleted ${target.id}"
                            }.onFailure {
                                statusMsg = it.message ?: "Delete failed"
                            }
                        }
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showForm) {
        PyqFormDialog(
            initial = editing,
            busy = busy,
            onDismiss = { showForm = false; editing = null },
            onSave = { question ->
                busy = true
                scope.launch {
                    val res = PyqBankStore.saveCustomQuestion(context, question)
                    busy = false
                    res.onSuccess {
                        customList = PyqBankStore.loadCachedCustom(context)
                        statusMsg = "Saved ${it.id}"
                        showForm = false
                        editing = null
                    }.onFailure {
                        statusMsg = it.message ?: "Save failed"
                    }
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Admin · PYQ Editor (${customList.size})", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { editing = null; showForm = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ Add Custom PYQ")
                }
                if (statusMsg.isNotBlank()) {
                    Text(statusMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (customList.isEmpty()) {
                    Text("No custom questions yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    customList.forEach { item ->
                        Surface(
                            tonalElevation = 2.dp,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${item.subject} • ${item.chapter}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text(item.q, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { editing = item; showForm = true }) { Text("Edit") }
                                    OutlinedButton(onClick = { pendingDelete = item }) { Text("Delete") }
                                }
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

@Composable
private fun PyqFormDialog(
    initial: PyqQuestion?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (PyqQuestion) -> Unit
) {
    var subject by remember(initial) { mutableStateOf(initial?.subject ?: "Physics") }
    var chapter by remember(initial) { mutableStateOf(initial?.chapter ?: "") }
    var q by remember(initial) { mutableStateOf(initial?.q ?: "") }
    var opt0 by remember(initial) { mutableStateOf(initial?.opts?.getOrNull(0) ?: "") }
    var opt1 by remember(initial) { mutableStateOf(initial?.opts?.getOrNull(1) ?: "") }
    var opt2 by remember(initial) { mutableStateOf(initial?.opts?.getOrNull(2) ?: "") }
    var opt3 by remember(initial) { mutableStateOf(initial?.opts?.getOrNull(3) ?: "") }
    var ans by remember(initial) { mutableIntStateOf(initial?.ans ?: 0) }
    var solution by remember(initial) { mutableStateOf(initial?.solution ?: "") }
    var trap by remember(initial) { mutableStateOf(initial?.trap ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Custom PYQ" else "Edit ${initial.id}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(chapter, { chapter = it }, label = { Text("Chapter") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(q, { q = it }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth())
                listOf(
                    0 to opt0,
                    1 to opt1,
                    2 to opt2,
                    3 to opt3
                ).forEach { (idx, value) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        RadioButton(selected = ans == idx, onClick = { ans = idx })
                        OutlinedTextField(
                            value = value,
                            onValueChange = { next ->
                                when (idx) {
                                    0 -> opt0 = next
                                    1 -> opt1 = next
                                    2 -> opt2 = next
                                    3 -> opt3 = next
                                }
                            },
                            label = { Text("Option ${idx + 1}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(solution, { solution = it }, label = { Text("Solution") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(trap, { trap = it }, label = { Text("Trap / Common Mistake") }, modifier = Modifier.fillMaxWidth())
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val opts = listOf(opt0.trim(), opt1.trim(), opt2.trim(), opt3.trim())
                    val err = PyqBankLogic.validateCustomQuestion(
                        subject = subject.trim(),
                        chapter = chapter.trim(),
                        q = q.trim(),
                        opts = opts,
                        ans = ans,
                        solution = solution.trim(),
                        trap = trap.trim()
                    )
                    if (err != null) {
                        errorMsg = err
                    } else {
                        errorMsg = null
                        onSave(
                            PyqQuestion(
                                id = initial?.id ?: "custom-${System.currentTimeMillis()}",
                                subject = subject.trim(),
                                chapter = chapter.trim(),
                                exam = initial?.exam ?: "JEE Main",
                                difficulty = initial?.difficulty ?: "medium",
                                q = q.trim(),
                                opts = opts,
                                ans = ans,
                                solution = solution.trim(),
                                trap = trap.trim(),
                                tags = initial?.tags ?: listOf("custom"),
                                source = "custom"
                            )
                        )
                    }
                }
            ) { Text(if (busy) "Saving…" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminDiagnosticsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ytStore = remember(context) { YouTubeStudyCatalogStore(context.applicationContext) }
    var catalog by remember { mutableStateOf(runCatching { ytStore.loadBundled() }.getOrNull()) }
    var firestoreOk by remember { mutableStateOf<Boolean?>(null) }
    var refreshStatus by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        firestoreOk = PyqBankStore.testFirestoreReachable()
    }

    val uid = PresenceAuth.getUid(context).ifBlank { "(none)" }
    val email = AccountMigrationManager.getSignedInEmail(context).ifBlank { "(guest)" }
    val signingSha1 = remember(context) { SigningSha1Helper.getAppSigningSha1(context) }
    val videoCount = catalog?.videos?.size ?: 0
    val channelCount = catalog?.channels?.size ?: 0
    val otherPct = if (videoCount > 0) {
        (catalog!!.videos.count { it.chapter.equals("Other", ignoreCase = true) } * 100) / videoCount
    } else 0
    val generatedDate = catalog?.generatedAt?.ifBlank { "(unknown)" } ?: "(unavailable)"
    val bundledPyq = remember(context) { PyqBankStore.bundledCount(context) }
    val customPyq = remember(context) { PyqBankStore.customCount(context) }
    val lastCrash = remember(context) { CrashLogger.getLastCrashDateWithinDays(context, 365) ?: "None" }
    val turnConfigured = if (BuildConfig.TURN_URLS.isNotBlank()) "yes" else "no"
    val firestoreLabel = when (firestoreOk) {
        true -> "yes"
        false -> "no"
        null -> "checking…"
    }

    val summaryText = buildString {
        appendLine("App: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Signing SHA-1: $signingSha1")
        appendLine("Firebase uid: $uid")
        appendLine("Signed-in email: $email")
        appendLine("YouTube catalog: $videoCount videos, $channelCount channels, $otherPct% Other")
        appendLine("Catalog generated: $generatedDate")
        appendLine("PYQ: $bundledPyq bundled, $customPyq custom")
        appendLine("Last crash: $lastCrash")
        appendLine("TURN configured: $turnConfigured")
        appendLine("Firestore reachable: $firestoreLabel")
    }.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Admin · Diagnostics", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DiagRow("App version", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                DiagRow("Signing SHA-1", signingSha1)
                DiagRow("Firebase uid", uid)
                DiagRow("Signed-in email", email)
                DiagRow("YouTube catalog", "$videoCount videos • $channelCount ch • $otherPct% Other")
                DiagRow("Catalog generated", generatedDate)
                DiagRow("PYQ bank", "$bundledPyq bundled • $customPyq custom")
                DiagRow("Last crash", lastCrash)
                DiagRow("TURN configured", turnConfigured)
                DiagRow("Firestore reachable", firestoreLabel)

                if (refreshStatus.isNotBlank()) {
                    Text(refreshStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                Spacer(Modifier.height(4.dp))
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = {
                        refreshStatus = "Refreshing…"
                        scope.launch {
                            val updated = ytStore.forceRefresh(BuildConfig.YOUTUBE_CATALOG_URL)
                            if (updated != null) {
                                catalog = updated
                                refreshStatus = "Updated to v${updated.version} (${updated.videos.size} videos)"
                            } else {
                                catalog = runCatching { ytStore.loadBundled() }.getOrNull()
                                refreshStatus = if (BuildConfig.YOUTUBE_CATALOG_URL.isBlank()) {
                                    "YOUTUBE_CATALOG_URL not set; using bundled catalog."
                                } else {
                                    "Already up to date."
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Refresh YouTube catalog") }

                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Signing SHA-1", signingSha1))
                        Toast.makeText(context, "SHA-1 copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Copy SHA-1") }

                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Diagnostics", summaryText))
                        Toast.makeText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Copy diagnostics") }

                OutlinedButton(
                    onClick = {
                        val latest = CrashLogger.getLatestCrashFile(context)
                        if (latest == null) {
                            Toast.makeText(context, "No crash logs recorded.", Toast.LENGTH_SHORT).show()
                        } else {
                            runCatching {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    latest
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "LOCKED-IN Study Crash Log")
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share crash log"))
                            }.onFailure {
                                Toast.makeText(context, "Could not share crash log.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Share crash log") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun DiagRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
